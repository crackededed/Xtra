package com.github.andreyasadchy.xtra.repository

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TwitchVodResumeSyncTest {

    private val account = TwitchVodResumeRepository.Account("42", mapOf("Authorization" to "OAuth tok", "Client-ID" to "cid"))

    @Test fun `latest pending write replaces older queued write and runs after in-flight finishes`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val written = mutableListOf<Long>()
        val accepted = mutableListOf<Long>()

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, null) },
            writeOp = { _, _, seconds, _ ->
                written.add(seconds)
                if (seconds == 100L) {
                    firstStarted.complete(Unit)
                    releaseFirst.await()
                }
                seconds
            },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 100L) { accepted.add(it) }))
        firstStarted.await()
        // Queue two newer writes while first is in flight: 200 should be replaced by 300.
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 200L) { accepted.add(it) }))
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 300L) { accepted.add(it) }))

        releaseFirst.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(100L, 300L), written)
        assertEquals(listOf(100L, 300L), accepted)
    }

    @Test fun `reopen read waits for in-flight close write on the same video`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val writeStarted = CompletableDeferred<Unit>()
        val releaseWrite = CompletableDeferred<Unit>()
        var remoteValue: Long? = 10L
        val events = mutableListOf<String>()

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ ->
                events.add("read:$remoteValue")
                TwitchVodResumeRepository.Position(id, remoteValue)
            },
            writeOp = { _, _, seconds, _ ->
                events.add("write-start:$seconds")
                writeStarted.complete(Unit)
                releaseWrite.await()
                remoteValue = seconds
                events.add("write-end:$seconds")
                seconds
            },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 250L))
        writeStarted.await()

        val readDeferred = async(dispatcher) { sync.readPosition("1001", account) }
        testScheduler.runCurrent()
        assertFalse("Read must wait while close write holds per-video mutex", readDeferred.isCompleted)

        releaseWrite.complete(Unit)
        advanceUntilIdle()

        val readResult = readDeferred.await()
        assertEquals(250L, readResult.getOrNull()?.seconds)
        assertEquals(listOf("write-start:250", "write-end:250", "read:250"), events)
    }

    @Test fun `rate limit triggers fixed cooldown and unsupported operation breaks account for session`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var now = 10_000L
        var nextFailure: TwitchVodResumeRepository.Failure? = TwitchVodResumeRepository.Failure.RATE_LIMITED
        var readCalls = 0

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ ->
                readCalls++
                nextFailure?.let { throw TwitchVodResumeRepository.ResumeException(it) }
                TwitchVodResumeRepository.Position(id, 50L)
            },
            writeOp = { _, _, seconds, _ -> seconds },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { now },
            dispatcher = dispatcher,
        )

        assertTrue(sync.readPosition("1", account).isFailure)
        assertEquals(TwitchVodResumeRepository.Failure.RATE_LIMITED, sync.currentAccountFailure("42"))
        // Blocked during cooldown
        assertTrue(sync.readPosition("1", account).isFailure)
        assertEquals(1, readCalls)

        // After cooldown expires, requests resume
        now += TwitchVodResumeSync.COOLDOWN_MS + 1L
        nextFailure = TwitchVodResumeRepository.Failure.UNSUPPORTED_OPERATION
        assertTrue(sync.readPosition("1", account).isFailure)
        assertEquals(2, readCalls)
        assertEquals(TwitchVodResumeRepository.Failure.UNSUPPORTED_OPERATION, sync.currentAccountFailure("42"))

        // Even far in the future, session circuit breaker stays tripped
        now += TwitchVodResumeSync.COOLDOWN_MS * 10L
        assertFalse(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1", 99L)))
        assertTrue(sync.readPosition("1", account).isFailure)
        assertEquals(2, readCalls)
    }

    @Test fun `sign out or account change drops queued write and callback`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var currentUserId: String? = "42"
        var writeExecuted = false
        var acceptedCalled = false

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, null) },
            writeOp = { _, _, seconds, isCurrent ->
                writeExecuted = true
                if (!isCurrent()) throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.SESSION_CHANGED)
                seconds
            },
            currentAccountIdProvider = { currentUserId },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        currentUserId = "99"
        assertFalse(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1", 120L) { acceptedCalled = true }))
        advanceUntilIdle()
        assertFalse(writeExecuted)
        assertFalse(acceptedCalled)
    }

    @Test fun `queued backward write is skipped after earlier forward write succeeds`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val written = mutableListOf<Long>()

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, 100L) },
            writeOp = { _, _, seconds, _ ->
                written.add(seconds)
                if (seconds == 600L) {
                    firstStarted.complete(Unit)
                    releaseFirst.await()
                }
                seconds
            },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 600L))
        firstStarted.await()
        // Seek backward to 300 and close while 600 is still in flight.
        sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 300L))
        releaseFirst.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf(600L), written)
    }

    @Test fun `lost reply after Twitch commits cannot let a queued backward seek overwrite progress`() = runTest {
        checkLostWrite(timeout = false)
    }

    @Test fun `timeout protects the dispatched position until a fresh read reconciles it`() = runTest {
        checkLostWrite(timeout = true)
    }

    private suspend fun TestScope.checkLostWrite(timeout: Boolean) {
        var remote = 100L
        val written = mutableListOf<Long>()
        val accepted = mutableListOf<Long>()
        val firstStarted = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, remote) },
            writeOp = { _, _, seconds, _ ->
                written += seconds
                if (seconds == 600L) {
                    firstStarted.complete(Unit)
                    if (timeout) awaitCancellation()
                    remote = seconds
                    release.await()
                    throw TwitchVodResumeRepository.ResumeException(
                        TwitchVodResumeRepository.Failure.NETWORK,
                        mutationUncertain = true,
                    )
                }
                remote = seconds
                seconds
            },
            currentAccountIdProvider = { account.id },
            accountSnapshotProvider = { account },
            clockMs = { testScheduler.currentTime },
            dispatcher = StandardTestDispatcher(testScheduler),
            writeTimeoutMs = 1000L,
        )
        fun enqueue(seconds: Long) {
            assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", seconds) { accepted += it }))
        }

        assertEquals(100L, sync.readPosition("1001", account).getOrThrow().seconds)
        enqueue(600L)
        firstStarted.await()
        enqueue(300L)
        release.complete(Unit)
        advanceUntilIdle()
        enqueue(400L)
        advanceUntilIdle()
        assertEquals(listOf(600L), written)
        assertTrue(accepted.isEmpty())
        assertEquals(100L, sync.acceptedBaselineSeconds(account.id, "1001"))

        if (timeout) {
            // This request never reached Twitch. A fresh read lets progress below 600 sync again.
            assertEquals(100L, sync.readPosition("1001", account).getOrThrow().seconds)
            enqueue(400L)
            advanceUntilIdle()
            assertEquals(listOf(400L), accepted)
        } else {
            assertEquals(600L, remote)
            enqueue(620L)
            advanceUntilIdle()
            assertEquals(listOf(620L), accepted)
        }
    }

    @Test fun `uncertainty stays with one account and video and survives a failed read`() = runTest {
        val other = TwitchVodResumeRepository.Account("99", account.headers)
        var active = account
        val written = mutableListOf<String>()
        val sync = TwitchVodResumeSync(
            readOp = { _, _, _ -> throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.NETWORK) },
            writeOp = { user, video, seconds, _ ->
                written += "${user.id}:$video:$seconds"
                if (seconds == 600L) {
                    throw TwitchVodResumeRepository.ResumeException(
                        TwitchVodResumeRepository.Failure.NETWORK,
                        mutationUncertain = video == "1",
                    )
                }
                seconds
            },
            currentAccountIdProvider = { active.id },
            accountSnapshotProvider = { active },
            clockMs = { testScheduler.currentTime },
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        fun write(video: String, seconds: Long) {
            assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(active, video, seconds)))
            advanceUntilIdle()
        }
        write("1", 600L)
        assertTrue(sync.readPosition("1").isFailure)
        write("1", 300L)
        write("2", 600L) // Failed before dispatch, so it must not block a lower write.
        write("2", 300L)
        active = other
        write("1", 300L)
        assertEquals(listOf("42:1:600", "42:2:600", "42:2:300", "99:1:300"), written)
    }

    @Test fun `reopen read waits for immediately queued write and honors cooldown opened by that write`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var readCalls = 0

        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ ->
                readCalls++
                TwitchVodResumeRepository.Position(id, 50L)
            },
            writeOp = { _, _, _, _ ->
                throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.RATE_LIMITED)
            },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        // Enqueue write, then immediately call readPosition BEFORE the write coroutine even runs.
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 200L)))
        val readDeferred = async(dispatcher) { sync.readPosition("1001", account) }
        advanceUntilIdle()

        val result = readDeferred.await()
        assertTrue(result.isFailure)
        assertEquals(0, readCalls)
        assertEquals(TwitchVodResumeRepository.Failure.RATE_LIMITED, sync.currentAccountFailure("42"))
    }

    @Test fun `re-signing in with a new token clears broken circuit state for the same account`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        var shouldReject = true
        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ ->
                if (shouldReject) throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.TOKEN_REJECTED)
                TwitchVodResumeRepository.Position(id, 45L)
            },
            writeOp = { _, _, seconds, _ -> seconds },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { account },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        assertTrue(sync.readPosition("1001", account).isFailure)
        assertEquals(TwitchVodResumeRepository.Failure.TOKEN_REJECTED, sync.currentAccountFailure("42"))

        // Same account ID, fresh OAuth token after re-login
        shouldReject = false
        val refreshedAccount = TwitchVodResumeRepository.Account(
            "42",
            mapOf("Authorization" to "OAuth fresh-token", "Client-ID" to "cid"),
        )
        val result = sync.readPosition("1001", refreshedAccount)
        assertTrue(result.isSuccess)
        assertEquals(45L, result.getOrNull()?.seconds)
        assertEquals(45L, sync.acceptedBaselineSeconds("42", "1001"))
    }

    @Test fun `late failure from an older token does not block a freshly signed-in token`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val oldReadStarted = CompletableDeferred<Unit>()
        val releaseOldRead = CompletableDeferred<Unit>()
        val freshAccount = TwitchVodResumeRepository.Account(
            "42",
            mapOf("Authorization" to "OAuth fresh-token", "Client-ID" to "cid"),
        )
        var currentSnapshot = account

        val sync = TwitchVodResumeSync(
            readOp = { acct, id, _ ->
                if (acct.headers["Authorization"] == "OAuth tok") {
                    oldReadStarted.complete(Unit)
                    releaseOldRead.await()
                    throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.TOKEN_REJECTED)
                }
                TwitchVodResumeRepository.Position(id, 77L)
            },
            writeOp = { _, _, seconds, _ -> seconds },
            currentAccountIdProvider = { "42" },
            accountSnapshotProvider = { currentSnapshot },
            clockMs = { 1_000L },
            dispatcher = dispatcher,
        )

        val oldRead = async(dispatcher) { sync.readPosition("1001", account) }
        oldReadStarted.await()

        // User re-signs in with a fresh token while the old token's call is still in flight.
        currentSnapshot = freshAccount
        sync.snapshotAccount()

        // Old call completes late with TOKEN_REJECTED.
        releaseOldRead.complete(Unit)
        assertTrue(oldRead.await().isFailure)

        // Fresh token must NOT be blocked by the stale token's late failure.
        assertEquals(null, sync.currentAccountFailure("42"))
        val freshRead = sync.readPosition("1001", freshAccount)
        assertTrue(freshRead.isSuccess)
        assertEquals(77L, freshRead.getOrNull()?.seconds)
    }

    @Test fun `a rate limit drops same-account queued writes without retrying`() = runTest {
        val writes = mutableListOf<Long>()
        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, null) },
            writeOp = { _, _, seconds, _ ->
                writes += seconds
                throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.RATE_LIMITED)
            },
            currentAccountIdProvider = { account.id },
            accountSnapshotProvider = { account },
            clockMs = { testScheduler.currentTime },
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 100L)))
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(account, "1001", 200L)))
        advanceUntilIdle()
        assertTrue(sync.isBlockedForAccount(account.id))
        assertEquals(listOf(100L), writes)
        assertTrue(sync.readPosition("1001").isFailure)
    }

    @Test fun `a delayed failure from account A must not discard account B's pending progress`() = runTest {
        val other = TwitchVodResumeRepository.Account("99", mapOf("Authorization" to "OAuth other", "Client-ID" to "cid"))
        var active = other
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val writes = mutableListOf<String>()
        val sync = TwitchVodResumeSync(
            readOp = { _, id, _ -> TwitchVodResumeRepository.Position(id, 50L) },
            writeOp = { user, _, seconds, _ ->
                writes += "${user.id}:$seconds"
                if (user.id == account.id) {
                    started.complete(Unit)
                    finish.await()
                    throw TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.RATE_LIMITED)
                }
                seconds
            },
            currentAccountIdProvider = { active.id },
            accountSnapshotProvider = { active },
            clockMs = { testScheduler.currentTime },
            dispatcher = StandardTestDispatcher(testScheduler),
        )
        assertTrue(sync.readPosition("1001").isSuccess)
        active = account
        assertTrue(sync.readPosition("1001").isSuccess)
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(active, "1001", 600L)))
        started.await()
        active = other
        assertTrue(sync.enqueueWrite(TwitchVodResumeSync.WriteRequest(active, "1001", 300L)))
        finish.complete(Unit)
        advanceUntilIdle()
        assertTrue(sync.isBlockedForAccount(account.id))
        assertFalse(sync.isBlockedForAccount(other.id))
        assertEquals(listOf("42:600", "99:300"), writes)
        assertEquals(300L, sync.acceptedBaselineSeconds(other.id, "1001"))
    }
}
