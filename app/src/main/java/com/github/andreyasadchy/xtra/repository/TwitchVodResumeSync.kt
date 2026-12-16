package com.github.andreyasadchy.xtra.repository

import android.content.Context
import com.github.andreyasadchy.xtra.ui.player.VodResumePolicy
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Application-scoped coordinator for opt-in Twitch VoD resume reads and writes.
 *
 * Enforces:
 * - Per-video write drain gate + mutex so a reopen read waits for any already-queued writes on
 *   that video (even before their coroutine starts) and rechecks cooldown/account under the lock.
 * - Single in-flight write per video plus one latest-pending write slot (coalescing, never retrying).
 * - Per-(accountId, videoId) accepted baseline rechecked right before every write dispatch so a
 *   queued earlier timestamp can never move Twitch progress backward.
 * - Per-account session circuit breaker on permanent/auth failures (`UNSUPPORTED_OPERATION`,
 *   `TOKEN_REJECTED`, `ACCOUNT_MISMATCH`, `CLIENT_MISMATCH`).
 * - Per-account fixed cooldown on `RATE_LIMITED` (429) and `SERVER_ERROR` (5xx).
 * - API 23 compatible map operations (no `computeIfAbsent` / `removeIf`).
 */
@Singleton
class TwitchVodResumeSync internal constructor(
    private val readOp: suspend (TwitchVodResumeRepository.Account, String, () -> Boolean) -> TwitchVodResumeRepository.Position,
    private val writeOp: suspend (TwitchVodResumeRepository.Account, String, Long, () -> Boolean) -> Long,
    private val currentAccountIdProvider: () -> String?,
    private val accountSnapshotProvider: () -> TwitchVodResumeRepository.Account?,
    private val clockMs: () -> Long,
    dispatcher: CoroutineDispatcher,
    private val writeTimeoutMs: Long = WRITE_TIMEOUT_MS,
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        repository: TwitchVodResumeRepository,
    ) : this(
        // Check again at the actual request boundary. A queued operation can outlive Settings.
        readOp = { account, videoId, current ->
            val consent = TwitchVodResumeConsent(context.tokenPrefs())
            repository.read(account, videoId) {
                current() && context.prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true) && consent.canRead(account.id)
            }
        },
        writeOp = { account, videoId, seconds, current ->
            val consent = TwitchVodResumeConsent(context.tokenPrefs())
            repository.write(account, videoId, seconds) {
                current() && context.prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true) && consent.canWrite(account.id)
            }
        },
        currentAccountIdProvider = { context.tokenPrefs().getString(C.USER_ID, null)?.takeIf { it.isNotBlank() } },
        accountSnapshotProvider = {
            val userId = context.tokenPrefs().getString(C.USER_ID, null)?.takeIf { it.isNotBlank() }
            val headers = TwitchApiHelper.getGQLHeaders(context, true)
            if (userId != null && !headers[C.HEADER_TOKEN].isNullOrBlank()) {
                TwitchVodResumeRepository.Account(userId, headers)
            } else {
                null
            }
        },
        clockMs = System::currentTimeMillis,
        dispatcher = Dispatchers.IO,
    )

    data class WriteRequest(
        val account: TwitchVodResumeRepository.Account,
        val videoId: String,
        val seconds: Long,
        val onAccepted: ((Long) -> Unit)? = null,
    )

    private class AccountCircuitState {
        @Volatile var tokenKey: String? = null
        @Volatile var brokenFailure: TwitchVodResumeRepository.Failure? = null
        @Volatile var cooldownUntilMs: Long = 0L
        @Volatile var lastFailure: TwitchVodResumeRepository.Failure? = null
    }

    private class VideoChannelState {
        val mutex = Mutex()
        // Guarded by mutex. A lost response can hide a committed write, but is not an acknowledgement.
        val uncertainSecondsByAccount = mutableMapOf<String, Long>()
        val slotLock = Any()
        var writeInFlight = false
        var latestPending: WriteRequest? = null
        var writeDrainSignal: CompletableDeferred<Unit>? = null
    }

    private val backgroundScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val accountStates = ConcurrentHashMap<String, AccountCircuitState>()
    private val videoStates = ConcurrentHashMap<String, VideoChannelState>()
    private val acceptedBaselines = ConcurrentHashMap<String, Long>()

    private fun baselineKey(accountId: String, videoId: String): String = "$accountId:$videoId"

    private fun <K : Any, V : Any> getOrPut(map: ConcurrentHashMap<K, V>, key: K, create: () -> V): V =
        map[key] ?: create().let { created -> map.putIfAbsent(key, created) ?: created }

    private fun recordBaseline(accountId: String, videoId: String, seconds: Long) {
        val key = baselineKey(accountId, videoId)
        while (true) {
            val existing = acceptedBaselines[key]
            if (existing != null && existing >= seconds) return
            val swapped = if (existing == null) {
                acceptedBaselines.putIfAbsent(key, seconds) == null
            } else {
                acceptedBaselines.replace(key, existing, seconds)
            }
            if (swapped) return
        }
    }

    private fun tokenKeyOf(account: TwitchVodResumeRepository.Account): String {
        val auth = account.headers.entries.lastOrNull { it.key.equals("Authorization", true) }?.value.orEmpty()
        val client = account.headers.entries.lastOrNull { it.key.equals("Client-ID", true) }?.value.orEmpty()
        return "$client:${auth.hashCode()}"
    }

    /** Clears sticky auth/cooldown circuit state if the user re-signed in with a new token. */
    private fun refreshAccountToken(account: TwitchVodResumeRepository.Account) {
        val state = getOrPut(accountStates, account.id) { AccountCircuitState() }
        val key = tokenKeyOf(account)
        synchronized(state) {
            val previous = state.tokenKey
            if (previous != null && previous != key) {
                state.brokenFailure = null
                state.cooldownUntilMs = 0L
                state.lastFailure = null
            }
            state.tokenKey = key
        }
    }

    private fun isTokenCurrent(account: TwitchVodResumeRepository.Account): Boolean {
        val state = accountStates[account.id] ?: return true
        val key = tokenKeyOf(account)
        return synchronized(state) { state.tokenKey == null || state.tokenKey == key }
    }

    fun acceptedBaselineSeconds(accountId: String, videoId: String): Long? =
        acceptedBaselines[baselineKey(accountId, videoId)]

    fun snapshotAccount(): TwitchVodResumeRepository.Account? = accountSnapshotProvider()?.also(::refreshAccountToken)

    fun currentAccountFailure(accountId: String? = currentAccountIdProvider()): TwitchVodResumeRepository.Failure? {
        if (accountId.isNullOrBlank()) return null
        val state = accountStates[accountId] ?: return null
        return synchronized(state) {
            state.brokenFailure ?: state.lastFailure?.takeIf { clockMs() < state.cooldownUntilMs }
        }
    }

    fun isBlockedForAccount(accountId: String): Boolean {
        val state = accountStates[accountId] ?: return false
        return synchronized(state) {
            if (state.brokenFailure != null) true else clockMs() < state.cooldownUntilMs
        }
    }

    private fun blockedFailure(accountId: String): TwitchVodResumeRepository.Failure? {
        val state = accountStates[accountId] ?: return null
        return synchronized(state) {
            state.brokenFailure ?: if (clockMs() < state.cooldownUntilMs) {
                state.lastFailure ?: TwitchVodResumeRepository.Failure.RATE_LIMITED
            } else {
                null
            }
        }
    }

    /**
     * Reads the remote Twitch VoD position for [videoId], waiting first for any already-queued
     * writes on [videoId] to drain and rechecking account/cooldown state under the per-video mutex.
     */
    suspend fun readPosition(
        videoId: String,
        account: TwitchVodResumeRepository.Account? = snapshotAccount(),
    ): Result<TwitchVodResumeRepository.Position> {
        if (account == null) {
            return Result.failure(TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.SIGN_IN_REQUIRED))
        }
        refreshAccountToken(account)
        blockedFailure(account.id)?.let {
            return Result.failure(TwitchVodResumeRepository.ResumeException(it))
        }
        val videoState = getOrPut(videoStates, videoId) { VideoChannelState() }
        while (true) {
            val pendingDrain = synchronized(videoState.slotLock) { videoState.writeDrainSignal }
            if (pendingDrain != null) {
                pendingDrain.await()
            } else {
                break
            }
        }
        return videoState.mutex.withLock {
            blockedFailure(account.id)?.let {
                return@withLock Result.failure(TwitchVodResumeRepository.ResumeException(it))
            }
            if (currentAccountIdProvider() != account.id || !isTokenCurrent(account)) {
                return@withLock Result.failure(
                    TwitchVodResumeRepository.ResumeException(TwitchVodResumeRepository.Failure.SESSION_CHANGED),
                )
            }
            try {
                val position = readOp(account, videoId) {
                    currentAccountIdProvider() == account.id && isTokenCurrent(account)
                }
                position.seconds?.let { recordBaseline(account.id, videoId, it) }
                videoState.uncertainSecondsByAccount.remove(account.id)
                Result.success(position)
            } catch (error: CancellationException) {
                throw error
            } catch (error: TwitchVodResumeRepository.ResumeException) {
                recordFailure(account, error.failure)
                Result.failure(error)
            }
        }
    }

    /**
     * Enqueues a write for [request.videoId] in the application-scoped background scope.
     * At most one write is in flight per video; newer requests replace the single latest-pending
     * slot rather than piling up or dropping the freshest position.
     */
    fun enqueueWrite(request: WriteRequest): Boolean {
        refreshAccountToken(request.account)
        if (isBlockedForAccount(request.account.id)) return false
        if (currentAccountIdProvider() != request.account.id) return false
        val videoState = getOrPut(videoStates, request.videoId) { VideoChannelState() }
        val startedSignal = synchronized(videoState.slotLock) {
            if (videoState.writeInFlight) {
                videoState.latestPending = request
                null
            } else {
                videoState.writeInFlight = true
                CompletableDeferred<Unit>().also { videoState.writeDrainSignal = it }
            }
        }
        if (startedSignal != null) {
            launchWriteLoop(videoState, request, startedSignal)
        }
        return true
    }

    private fun launchWriteLoop(
        videoState: VideoChannelState,
        initial: WriteRequest,
        mySignal: CompletableDeferred<Unit>,
    ) {
        backgroundScope.launch {
            var current: WriteRequest? = initial
            try {
                while (current != null) {
                    val request = current
                    if (!isBlockedForAccount(request.account.id) &&
                        currentAccountIdProvider() == request.account.id &&
                        isTokenCurrent(request.account)
                    ) {
                        videoState.mutex.withLock {
                            if (!isBlockedForAccount(request.account.id) &&
                                currentAccountIdProvider() == request.account.id &&
                                isTokenCurrent(request.account)
                            ) {
                                val accountId = request.account.id
                                val baseline = listOfNotNull(
                                    acceptedBaselines[baselineKey(accountId, request.videoId)],
                                    videoState.uncertainSecondsByAccount[accountId],
                                ).maxOrNull()
                                val stillValidForward = baseline == null ||
                                    (request.seconds >= baseline &&
                                        request.seconds - baseline >= VodResumePolicy.WRITE_DELTA_MIN_SECONDS)
                                if (stillValidForward) {
                                    try {
                                        val accepted = withTimeout(writeTimeoutMs) {
                                            writeOp(request.account, request.videoId, request.seconds) {
                                                currentAccountIdProvider() == request.account.id &&
                                                    isTokenCurrent(request.account)
                                            }
                                        }
                                        recordBaseline(accountId, request.videoId, accepted)
                                        videoState.uncertainSecondsByAccount.remove(accountId)
                                        if (currentAccountIdProvider() == request.account.id &&
                                            isTokenCurrent(request.account)
                                        ) {
                                            request.onAccepted?.invoke(accepted)
                                        }
                                    } catch (_: TimeoutCancellationException) {
                                        // A later read or a confirmed forward write can settle this position.
                                        videoState.uncertainSecondsByAccount[accountId] = request.seconds
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: TwitchVodResumeRepository.ResumeException) {
                                        if (error.mutationUncertain) {
                                            videoState.uncertainSecondsByAccount[accountId] = request.seconds
                                        }
                                        recordFailure(request.account, error.failure)
                                    }
                                }
                            }
                        }
                    }
                    current = synchronized(videoState.slotLock) {
                        // A pending write may belong to a different account. Recheck that
                        // request's own session and circuit at the top of the next iteration.
                        val next = videoState.latestPending
                        videoState.latestPending = null
                        if (next == null && videoState.writeDrainSignal === mySignal) {
                            videoState.writeInFlight = false
                            mySignal.complete(Unit)
                            videoState.writeDrainSignal = null
                        }
                        next
                    }
                }
            } finally {
                synchronized(videoState.slotLock) {
                    if (videoState.writeDrainSignal === mySignal) {
                        videoState.latestPending = null
                        videoState.writeInFlight = false
                        mySignal.complete(Unit)
                        videoState.writeDrainSignal = null
                    }
                }
            }
        }
    }

    private fun recordFailure(
        account: TwitchVodResumeRepository.Account,
        failure: TwitchVodResumeRepository.Failure,
    ) {
        val state = getOrPut(accountStates, account.id) { AccountCircuitState() }
        val requestTokenKey = tokenKeyOf(account)
        synchronized(state) {
            // Ignore late failures from an older token after re-login refreshed credentials.
            if (state.tokenKey != null && state.tokenKey != requestTokenKey) return
            state.lastFailure = failure
            when (failure) {
                TwitchVodResumeRepository.Failure.UNSUPPORTED_OPERATION,
                TwitchVodResumeRepository.Failure.TOKEN_REJECTED,
                TwitchVodResumeRepository.Failure.ACCOUNT_MISMATCH,
                TwitchVodResumeRepository.Failure.CLIENT_MISMATCH,
                -> state.brokenFailure = failure

                TwitchVodResumeRepository.Failure.RATE_LIMITED,
                TwitchVodResumeRepository.Failure.SERVER_ERROR,
                -> state.cooldownUntilMs = clockMs() + COOLDOWN_MS

                else -> Unit
            }
        }
    }

    companion object {
        internal const val WRITE_TIMEOUT_MS = 10_000L
        internal const val COOLDOWN_MS = 5L * 60L * 1000L
    }
}
