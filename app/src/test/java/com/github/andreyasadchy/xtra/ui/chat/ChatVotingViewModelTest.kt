package com.github.andreyasadchy.xtra.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.github.andreyasadchy.xtra.model.gql.chat.ChatVoteResult
import com.github.andreyasadchy.xtra.model.ui.ChannelPointRewardCatalog
import com.github.andreyasadchy.xtra.repository.ChannelPointRewardsRepository
import com.github.andreyasadchy.xtra.repository.ChatVotingRepository
import com.github.andreyasadchy.xtra.util.C
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class ChatVotingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val voting: ChatVotingRepository = mock()
    private val rewards: ChannelPointRewardsRepository = mock()
    private val sessions: ChannelPointRewardsSessionProvider = mock()
    private val saved = SavedStateHandle()
    private val unconfirmed = UnconfirmedPredictions()
    private val session = ChannelPointRewardsSession("viewer", "channel", "streamer", "OkHttp", mapOf(C.HEADER_TOKEN to "fixture", C.HEADER_CLIENT_ID to "web-client"))
    private lateinit var vm: ChatVotingViewModel

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
        whenever(sessions.current("channel", "streamer")).thenReturn(session)
        vm = ChatVotingViewModel(voting, rewards, saved, sessions, unconfirmed)
    }

    @After fun teardown() = Dispatchers.resetMain()

    private suspend fun balance(points: Int?) {
        whenever(rewards.load("OkHttp", session.headers, "streamer")).thenReturn(points?.let { ChannelPointRewardCatalog(it, emptyList()) })
    }

    // Polls

    @Test fun `a vote is sent once however often the choice is tapped`() = runTest {
        val answer = CompletableDeferred<ChatVoteResult>()
        whenever(voting.vote(any(), any(), any(), any(), any())).doSuspendableAnswer { answer.await() }
        vm.vote(session, "poll", "a")
        assertTrue(vm.poll.value!!.sending)
        vm.vote(session, "poll", "a")
        vm.vote(session, "poll", "b")
        answer.complete(ChatVoteResult.Done())
        advanceUntilIdle()
        verify(voting, times(1)).vote(eq(session.headers), eq("viewer"), eq("poll"), eq("a"), any())
        assertEquals(PollVote("poll", "a", closed = true), vm.poll.value)
        // Voted: no more votes in this poll.
        vm.vote(session, "poll", "b")
        advanceUntilIdle()
        verify(voting, times(1)).vote(any(), any(), any(), any(), any())
    }

    @Test fun `trying the same choice again after an unclear answer reuses its vote id`() = runTest {
        whenever(voting.vote(any(), any(), any(), any(), any())).doSuspendableAnswer { throw IOException("fixture") }
        vm.vote(session, "poll", "a")
        advanceUntilIdle()
        assertEquals(PollVote("poll", "a", notice = PollNotice.UNCONFIRMED), vm.poll.value)
        // Another choice waits until Twitch answers this one.
        vm.vote(session, "poll", "b")
        advanceUntilIdle()
        vm.vote(session, "poll", "a")
        advanceUntilIdle()
        val ids = argumentCaptor<String>()
        verify(voting, times(2)).vote(any(), any(), eq("poll"), eq("a"), ids.capture())
        assertEquals(1, ids.allValues.toSet().size)
        verify(voting, never()).vote(any(), any(), any(), eq("b"), any())
    }

    @Test fun `Twitch's answers decide whether voting stays open`() = runTest {
        val cases = mapOf(
            "VOTE_ID_CONFLICT" to PollVote("poll", "a", closed = true),
            "TOKENS_REQUIRED" to PollVote("poll", closed = true, notice = PollNotice.ALREADY_VOTED),
            "MULTI_CHOICE_VOTE_FORBIDDEN" to PollVote("poll", closed = true, notice = PollNotice.ALREADY_VOTED),
            "POLL_NOT_ACTIVE" to PollVote("poll", closed = true, notice = PollNotice.ENDED),
            "USER_FORBIDDEN" to PollVote("poll", closed = true, notice = PollNotice.NOT_ALLOWED),
            "RATE_LIMITED" to PollVote("poll", notice = PollNotice.RATE_LIMITED),
            "HTTP_429" to PollVote("poll", notice = PollNotice.RATE_LIMITED),
            // A gateway refusal may be a passing integrity or token problem: voting stays open.
            "HTTP_403" to PollVote("poll", notice = PollNotice.FAILED),
            ChatVoteResult.INTEGRITY to PollVote("poll", notice = PollNotice.FAILED),
            ChatVoteResult.UNAUTHENTICATED to PollVote("poll", notice = PollNotice.LOGIN),
        )
        for ((code, expected) in cases) {
            val model = ChatVotingViewModel(voting, rewards, SavedStateHandle(), sessions, UnconfirmedPredictions())
            whenever(voting.vote(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Refused(code))
            model.vote(session, "poll", "a")
            advanceUntilIdle()
            assertEquals(code, expected, model.poll.value)
        }
    }

    @Test fun `an answer for an older poll doesn't touch the vote in a newer one`() = runTest {
        val old = CompletableDeferred<ChatVoteResult>()
        whenever(voting.vote(any(), any(), eq("old"), any(), any())).doSuspendableAnswer { old.await() }
        whenever(voting.vote(any(), any(), eq("new"), any(), any())).thenReturn(ChatVoteResult.Done())
        vm.vote(session, "old", "a")
        dispatcher.scheduler.runCurrent()
        vm.vote(session, "new", "b")
        advanceUntilIdle()
        old.complete(ChatVoteResult.Refused("POLL_NOT_ACTIVE"))
        advanceUntilIdle()
        assertEquals(PollVote("new", "b", closed = true), vm.poll.value)
    }

    @Test fun `a viewer without a web token can't vote`() = runTest {
        vm.vote(session.copy(headers = emptyMap()), "poll", "a")
        vm.vote(session.copy(accountId = null), "poll", "a")
        advanceUntilIdle()
        verifyNoInteractions(voting)
        assertNull(vm.poll.value)
    }

    // Predictions

    @Test fun `opening the sheet reads the balance and spends nothing`() = runTest {
        balance(1200)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        assertEquals(1200, vm.sheet.value.balance)
        verifyNoInteractions(voting)
    }

    @Test fun `a prediction checks a fresh balance, sends once and records the viewer's total`() = runTest {
        balance(1200)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Done(300))
        vm.predict(session, "event", "yes", 100)
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        verify(rewards, times(2)).load("OkHttp", session.headers, "streamer")
        verify(voting, times(1)).predict(eq(session.headers), eq("event"), eq("yes"), eq(100), any())
        assertTrue(vm.sheet.value.placed)
        assertEquals(PredictionVote("event", "yes", 300), vm.prediction.value)
        assertNull(vm.pendingFor(session, "event"))
    }

    @Test fun `too few points, a short balance or a changed account never spend`() = runTest {
        balance(50)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        vm.predict(session, "event", "yes", ChatVotingViewModel.MIN_POINTS - 1)
        advanceUntilIdle()
        assertEquals(PredictionNotice.MINIMUM, vm.sheet.value.notice)
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        assertEquals(PredictionNotice.INSUFFICIENT, vm.sheet.value.notice)
        balance(1000)
        whenever(sessions.current("channel", "streamer")).thenReturn(session.copy(accountId = "someone-else"))
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        assertEquals(PredictionNotice.LOGIN, vm.sheet.value.notice)
        verify(voting, never()).predict(any(), any(), any(), any(), any())
    }

    @Test fun `an unclear answer can only be sent again as the same spend, with the same transaction id`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer { throw IOException("fixture") }
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        assertEquals(PredictionNotice.UNCONFIRMED, vm.sheet.value.notice)
        val pending = vm.pendingFor(session, "event")!!
        // Saved before sending, so it survives the process.
        assertEquals(listOf(pending.encode()), saved.get<ArrayList<String>>("unconfirmedPredictions"))

        // Another amount, or another outcome, is refused until Twitch answers this one.
        vm.predict(session, "event", "yes", 200)
        advanceUntilIdle()
        vm.closeSheet()
        vm.openPrediction(session, "event", "no")
        advanceUntilIdle()
        assertEquals(PredictionNotice.UNCONFIRMED_OTHER, vm.sheet.value.notice)
        vm.predict(session, "event", "no", 100)
        advanceUntilIdle()
        verify(voting, times(1)).predict(any(), any(), any(), any(), any())

        // The same spend goes again under its first id, without a balance check.
        vm.closeSheet()
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        balance(0)
        // What the repository makes of DUPLICATE_TRANSACTION: the first try went through.
        whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Done())
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        val ids = argumentCaptor<String>()
        verify(voting, times(2)).predict(any(), eq("event"), eq("yes"), eq(100), ids.capture())
        assertEquals(listOf(pending.transactionId, pending.transactionId), ids.allValues)
        assertTrue(vm.sheet.value.placed)
        assertEquals(PredictionVote("event", "yes", 100), vm.prediction.value)
        assertNull(vm.pendingFor(session, "event"))
    }

    @Test fun `an unclear spend outlives the chat screen, as after signing in or switching channels`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer { throw IOException("fixture") }
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        val pending = vm.pendingFor(session, "event")!!
        // A new screen with no saved state, in the same process.
        val next = ChatVotingViewModel(voting, rewards, SavedStateHandle(), sessions, unconfirmed)
        assertEquals(pending, next.pendingFor(session, "event"))
        next.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        assertEquals(PredictionNotice.UNCONFIRMED, next.sheet.value.notice)
        next.predict(session, "event", "yes", 250)
        advanceUntilIdle()
        verify(voting, times(1)).predict(any(), any(), any(), any(), any())
    }

    @Test fun `only a retry is marked as one while it is sent`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        var during: PredictionSheetState? = null
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer {
            during = vm.sheet.value
            throw IOException("fixture")
        }
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        // The first try is already saved as unconfirmed while it is sent, but it isn't a retry.
        assertTrue(during!!.sending)
        assertFalse(during!!.retrying)
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer {
            during = vm.sheet.value
            ChatVoteResult.Done()
        }
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        assertTrue(during!!.sending)
        assertTrue(during!!.retrying)
        assertTrue(vm.sheet.value.placed)
    }

    @Test fun `a retry refused before Twitch looked at it keeps the unclear spend`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer { throw IOException("fixture") }
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        val pending = vm.pendingFor(session, "event")!!
        val codes = listOf("RATE_LIMITED", "HTTP_429", "HTTP_403", ChatVoteResult.INTEGRITY, ChatVoteResult.UNAUTHENTICATED)
        for (code in codes) {
            whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Refused(code))
            vm.predict(session, "event", "yes", 100)
            advanceUntilIdle()
            // The first try may still have spent: only it may go again.
            assertEquals(code, pending, vm.pendingFor(session, "event"))
        }
        vm.predict(session, "event", "yes", 200)
        advanceUntilIdle()
        assertEquals(PredictionNotice.UNCONFIRMED, vm.sheet.value.notice)
        val ids = argumentCaptor<String>()
        verify(voting, times(codes.size + 1)).predict(any(), eq("event"), eq("yes"), eq(100), ids.capture())
        assertEquals(List(codes.size + 1) { pending.transactionId }, ids.allValues)
        verify(voting, never()).predict(any(), any(), any(), eq(200), any())
    }

    @Test fun `an unclear spend restored after process death is never sent by itself`() = runTest {
        val pending = PendingPrediction("viewer", "event", "yes", 100, "tx")
        val restored = ChatVotingViewModel(
            voting, rewards, SavedStateHandle(mapOf("unconfirmedPredictions" to arrayListOf(pending.encode()))), sessions, UnconfirmedPredictions(),
        )
        advanceUntilIdle()
        verifyNoInteractions(voting)
        assertEquals(pending, restored.pendingFor(session, "event"))
        // Another account's spend is not this viewer's.
        assertNull(restored.pendingFor(session.copy(accountId = "other"), "event"))
    }

    @Test fun `balance refusals after an unclear spend preserve its transaction`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Unknown)
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        val pending = vm.pendingFor(session, "event")!!

        val refusals = listOf(ChatVoteResult.Refused("NOT_ENOUGH_POINTS"), ChatVoteResult.Refused("MAX_POINTS_PER_EVENT", 250, 200))
        for (refusal in refusals) {
            if (refusal.maxPoints != null) balance(null)
            whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(refusal)
            vm.predict(session, "event", "yes", 100)
            advanceUntilIdle()
            assertEquals(refusal.code, pending, vm.pendingFor(session, "event"))
            assertEquals(refusal.code, PredictionNotice.UNCONFIRMED, vm.sheet.value.notice)
            assertNull(vm.sheet.value.pointsLeft)
        }

        vm.predict(session, "event", "yes", 200)
        advanceUntilIdle()
        val ids = argumentCaptor<String>()
        verify(voting, times(3)).predict(any(), eq("event"), eq("yes"), eq(100), ids.capture())
        assertEquals(List(3) { pending.transactionId }, ids.allValues)
        verify(voting, never()).predict(any(), any(), any(), eq(200), any())
    }

    @Test fun `Twitch's refusals become the sheet's notices`() = runTest {
        val cases = mapOf(
            "NOT_ENOUGH_POINTS" to PredictionNotice.INSUFFICIENT,
            "MULTIPLE_OUTCOMES" to PredictionNotice.OTHER_OUTCOME,
            "EVENT_NOT_ACTIVE" to PredictionNotice.ENDED,
            "MUST_ACCEPT_TOS" to PredictionNotice.TERMS,
            "REGION_LOCKED" to PredictionNotice.REGION,
            "EVENT_MANAGER" to PredictionNotice.NOT_ALLOWED,
            "HTTP_429" to PredictionNotice.RATE_LIMITED,
            ChatVoteResult.INTEGRITY to PredictionNotice.FAILED,
            // Nothing ran, so the spend is not left unconfirmed.
            ChatVoteResult.UNAUTHENTICATED to PredictionNotice.SIGN_IN_AGAIN,
        )
        balance(1000)
        for ((code, notice) in cases) {
            val model = ChatVotingViewModel(voting, rewards, SavedStateHandle(), sessions, UnconfirmedPredictions())
            model.openPrediction(session, "event", "yes")
            advanceUntilIdle()
            whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Refused(code))
            model.predict(session, "event", "yes", 100)
            advanceUntilIdle()
            assertEquals(code, notice, model.sheet.value.notice)
            assertFalse(model.sheet.value.busy)
            assertNull(model.pendingFor(session, "event"))
        }
    }

    @Test fun `the most a viewer can still add is shown`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        whenever(voting.predict(any(), any(), any(), any(), any())).thenReturn(ChatVoteResult.Refused("MAX_POINTS_PER_EVENT", 250_000, 249_950))
        vm.predict(session, "event", "yes", 100)
        advanceUntilIdle()
        assertEquals(PredictionNotice.MAX_POINTS, vm.sheet.value.notice)
        assertEquals(50, vm.sheet.value.pointsLeft)
    }

    @Test fun `a spend on its way survives closing the sheet and opening another outcome`() = runTest {
        balance(1000)
        vm.openPrediction(session, "event", "yes")
        advanceUntilIdle()
        val answer = CompletableDeferred<ChatVoteResult>()
        whenever(voting.predict(any(), any(), any(), any(), any())).doSuspendableAnswer { answer.await() }
        vm.predict(session, "event", "yes", 100)
        dispatcher.scheduler.runCurrent()
        assertTrue(vm.sheet.value.sending)
        vm.closeSheet()
        vm.openPrediction(session, "event", "no")
        answer.complete(ChatVoteResult.Done(100))
        advanceUntilIdle()
        assertEquals(PredictionVote("event", "yes", 100), vm.prediction.value)
    }
}
