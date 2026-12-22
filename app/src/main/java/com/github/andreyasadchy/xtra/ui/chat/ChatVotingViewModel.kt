package com.github.andreyasadchy.xtra.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.andreyasadchy.xtra.model.gql.chat.ChatVoteResult
import com.github.andreyasadchy.xtra.repository.ChannelPointRewardsRepository
import com.github.andreyasadchy.xtra.repository.ChatVotingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/** The viewer's vote in one poll, as far as this screen knows. */
internal data class PollVote(
    val pollId: String,
    /**
     * The choice voted for, being voted for while [sending], or the only one that may be tried
     * again after an [PollNotice.UNCONFIRMED] answer. Null when Twitch only said "already voted".
     */
    val choiceId: String? = null,
    val sending: Boolean = false,
    /** No more voting here: show the results. */
    val closed: Boolean = false,
    val notice: PollNotice? = null,
)

internal enum class PollNotice { ALREADY_VOTED, ENDED, NOT_ALLOWED, RATE_LIMITED, FAILED, UNCONFIRMED, LOGIN }

/** A prediction Twitch confirmed: the viewer's [points] in total on [outcomeId]. */
internal data class PredictionVote(val eventId: String, val outcomeId: String, val points: Int)

/** A spend sent without a clear answer. Only this exact spend, with its transaction id, may be sent again. */
data class PendingPrediction(val accountId: String, val eventId: String, val outcomeId: String, val points: Int, val transactionId: String) {
    fun encode() = listOf(accountId, eventId, outcomeId, points.toString(), transactionId).joinToString(SEPARATOR)

    companion object {
        private const val SEPARATOR = "\n"
        fun decode(value: String): PendingPrediction? = value.split(SEPARATOR).takeIf { it.size == 5 }?.let {
            PendingPrediction(it[0], it[1], it[2], it[3].toIntOrNull() ?: return null, it[4])
        }
    }
}

internal enum class PredictionNotice {
    LOGIN, LOAD_FAILED, MINIMUM, INSUFFICIENT, MAX_POINTS, OTHER_OUTCOME, ENDED, TERMS, REGION, NOT_ALLOWED,
    RATE_LIMITED, FAILED,

    /** Twitch didn't accept the viewer's token (expired or revoked). */
    SIGN_IN_AGAIN,

    /** This spend was sent without a clear answer: only the same amount may be sent again. */
    UNCONFIRMED,

    /** An earlier spend on another outcome of this event has no clear answer yet. */
    UNCONFIRMED_OTHER,
}

/** The prediction sheet: one outcome of one event. */
internal data class PredictionSheetState(
    val eventId: String? = null,
    val outcomeId: String? = null,
    val balance: Int? = null,
    val busy: Boolean = false,
    val sending: Boolean = false,
    val notice: PredictionNotice? = null,
    /** With [PredictionNotice.MAX_POINTS]: how many more points Twitch allows on this prediction. */
    val pointsLeft: Int? = null,
    /** Set once Twitch confirms the prediction: the sheet closes. */
    val placed: Boolean = false,
    /** The latest send repeats an unclear spend, so its button keeps "Try again". */
    val retrying: Boolean = false,
)

/**
 * Voting from the chat cards (#129), shared by the chat screen and its prediction sheet.
 *
 * A poll vote is the viewer's free vote: one tap sends it. A prediction spends Channel Points,
 * so it follows the rewards rules: web token only, a fresh balance read, the same session
 * before and after, and an unclear answer is never sent again under a new id.
 */
@HiltViewModel
class ChatVotingViewModel @Inject constructor(
    private val voting: ChatVotingRepository,
    private val rewards: ChannelPointRewardsRepository,
    private val savedState: SavedStateHandle,
    private val sessions: ChannelPointRewardsSessionProvider,
    private val unconfirmed: UnconfirmedPredictions,
) : ViewModel() {
    private val _poll = MutableStateFlow<PollVote?>(null)
    internal val poll = _poll.asStateFlow()
    private val voteIds = mutableMapOf<String, String>()

    private val _prediction = MutableStateFlow<PredictionVote?>(null)
    internal val prediction = _prediction.asStateFlow()
    private val _sheet = MutableStateFlow(PredictionSheetState())
    internal val sheet = _sheet.asStateFlow()
    init {
        // After process death the process-wide list is empty; this screen's saved copy refills it.
        savedState.get<ArrayList<String>>(PENDING)?.mapNotNull { PendingPrediction.decode(it) }?.forEach {
            if (unconfirmed.find(it.accountId, it.eventId) == null) unconfirmed.put(it)
        }
    }
    private var sheetJob: Job? = null
    private var revision = 0L

    /** Casts the viewer's free vote for [choiceId]. Taps while one is on its way are ignored. */
    internal fun vote(session: ChannelPointRewardsSession, pollId: String, choiceId: String) {
        val current = _poll.value?.takeIf { it.pollId == pollId }
        if (current?.sending == true || current?.closed == true) return
        // After an unclear answer only that choice, under its vote id, may go again.
        if (current?.notice == PollNotice.UNCONFIRMED && current.choiceId != null && current.choiceId != choiceId) return
        val accountId = session.accountId
        if (!session.canRedeem || accountId == null) return
        // Same id for the same choice, so a retry after an unclear answer can't count twice.
        if (voteIds.keys.any { !it.startsWith("$pollId:") }) voteIds.clear()
        val voteId = voteIds.getOrPut("$pollId:$choiceId") { UUID.randomUUID().toString() }
        _poll.value = PollVote(pollId, choiceId, sending = true)
        viewModelScope.launch {
            val result = try {
                voting.vote(session.headers, accountId, pollId, choiceId, voteId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ChatVoteResult.Unknown
            }
            if (_poll.value?.pollId != pollId) return@launch
            _poll.value = when (result) {
                is ChatVoteResult.Done -> PollVote(pollId, choiceId, closed = true)
                is ChatVoteResult.Refused -> when (result.code) {
                    // This vote id was already sent: that earlier try counted.
                    "VOTE_ID_CONFLICT" -> PollVote(pollId, choiceId, closed = true)
                    "TOKENS_REQUIRED", "MULTI_CHOICE_VOTE_FORBIDDEN" -> PollVote(pollId, closed = true, notice = PollNotice.ALREADY_VOTED)
                    "POLL_NOT_ACTIVE", "POLL_NOT_FOUND" -> PollVote(pollId, closed = true, notice = PollNotice.ENDED)
                    "USER_FORBIDDEN", "INVALID_CHANNEL_ID" -> PollVote(pollId, closed = true, notice = PollNotice.NOT_ALLOWED)
                    "RATE_LIMITED", "HTTP_429" -> PollVote(pollId, notice = PollNotice.RATE_LIMITED)
                    ChatVoteResult.UNAUTHENTICATED, "HTTP_401" -> PollVote(pollId, notice = PollNotice.LOGIN)
                    else -> PollVote(pollId, notice = PollNotice.FAILED)
                }
                ChatVoteResult.Unknown -> PollVote(pollId, choiceId, notice = PollNotice.UNCONFIRMED)
            }
        }
    }

    /** Opens the sheet for [outcomeId] and reads the viewer's balance. */
    internal fun openPrediction(session: ChannelPointRewardsSession, eventId: String, outcomeId: String) {
        val state = _sheet.value
        // A spend on its way is never cancelled; the card offers no outcome until it's answered.
        if (state.sending) return
        if (state.eventId == eventId && state.outcomeId == outcomeId && (state.busy || state.balance != null)) return
        revision++
        sheetJob?.cancel()
        _sheet.value = PredictionSheetState(eventId, outcomeId, notice = unconfirmedNotice(session, eventId, outcomeId))
        refreshBalance(session)
    }

    internal fun refreshBalance(session: ChannelPointRewardsSession) {
        val state = _sheet.value
        if (state.busy || state.eventId == null) return
        if (!session.canRedeem) {
            _sheet.value = state.copy(notice = PredictionNotice.LOGIN)
            return
        }
        val requestRevision = ++revision
        _sheet.value = state.copy(busy = true)
        sheetJob = viewModelScope.launch {
            val balance = try {
                loadBalance(session)
            } catch (e: CancellationException) {
                if (revision == requestRevision) _sheet.value = _sheet.value.copy(busy = false)
                throw e
            } catch (e: Exception) {
                null
            }
            if (revision != requestRevision) return@launch
            val notice = if (balance == null &&
                state.notice != PredictionNotice.UNCONFIRMED && state.notice != PredictionNotice.UNCONFIRMED_OTHER
            ) PredictionNotice.LOAD_FAILED else state.notice
            _sheet.value = _sheet.value.copy(busy = false, balance = balance, notice = notice)
        }
    }

    /** The unconfirmed spend on this event, if any: only it may be sent (again). */
    internal fun pendingFor(session: ChannelPointRewardsSession, eventId: String) =
        session.accountId?.let { unconfirmed.find(it, eventId) }

    /** Only the sheet's "Predict <points>" button, which names the amount, invokes this. */
    internal fun predict(session: ChannelPointRewardsSession, eventId: String, outcomeId: String, points: Int) {
        val state = _sheet.value
        if (state.busy || state.eventId != eventId || state.outcomeId != outcomeId) return
        val accountId = session.accountId
        if (!session.canRedeem || accountId == null || session.channelId.isNullOrBlank()) {
            _sheet.value = state.copy(notice = PredictionNotice.LOGIN)
            return
        }
        val retry = pendingFor(session, eventId)
        if (retry != null && (retry.outcomeId != outcomeId || retry.points != points)) {
            _sheet.value = state.copy(notice = unconfirmedNotice(session, eventId, outcomeId))
            return
        }
        if (points < MIN_POINTS) {
            _sheet.value = state.copy(notice = PredictionNotice.MINIMUM)
            return
        }
        // Set synchronously, before launch, to reject repeated taps.
        _sheet.value = state.copy(busy = true, notice = null, pointsLeft = null, retrying = retry != null)
        val requestRevision = ++revision
        sheetJob = viewModelScope.launch {
            var dispatched = false
            try {
                // A retry skips the balance check: if the first try went through, the balance
                // already shows the spend, and Twitch answers the reused id without spending again.
                if (retry == null) {
                    val balance = loadBalance(session)
                    if (revision != requestRevision) return@launch
                    val notice = when {
                        balance == null -> PredictionNotice.LOAD_FAILED
                        balance < points -> PredictionNotice.INSUFFICIENT
                        else -> null
                    }
                    if (notice != null) {
                        _sheet.value = _sheet.value.copy(busy = false, balance = balance ?: _sheet.value.balance, notice = notice)
                        return@launch
                    }
                    _sheet.value = _sheet.value.copy(balance = balance)
                }
                if (sessions.current(session.channelId, session.channelLogin) != session) {
                    _sheet.value = _sheet.value.copy(busy = false, notice = PredictionNotice.LOGIN)
                    return@launch
                }
                // Saved before sending; a restored screen never sends it by itself.
                val spend = retry ?: PendingPrediction(accountId, eventId, outcomeId, points, UUID.randomUUID().toString())
                unconfirmed.put(spend)
                saveUnconfirmed()
                dispatched = true
                _sheet.value = _sheet.value.copy(sending = true)
                val result = try {
                    voting.predict(session.headers, eventId, outcomeId, points, spend.transactionId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    ChatVoteResult.Unknown
                }
                // A retry stands for the earlier, unclear try. An answer from before the prediction
                // was looked at says nothing about that try, so its id stays the only one allowed.
                // A balance refusal can also reflect points spent by the earlier try.
                val ambiguousBalance = retry != null && result is ChatVoteResult.Refused && result.code in BALANCE_CHANGED
                val settled = when (result) {
                    ChatVoteResult.Unknown -> false
                    is ChatVoteResult.Refused -> retry == null || (!notLookedAt(result.code) && !ambiguousBalance)
                    is ChatVoteResult.Done -> true
                }
                if (settled) {
                    unconfirmed.remove(spend)
                    saveUnconfirmed()
                }
                if (result is ChatVoteResult.Done) {
                    val earlier = _prediction.value?.takeIf { it.eventId == eventId && it.outcomeId == outcomeId }?.points ?: 0
                    _prediction.value = PredictionVote(eventId, outcomeId, result.points ?: (earlier + points))
                }
                if (revision != requestRevision) return@launch
                _sheet.value = when (result) {
                    is ChatVoteResult.Done -> _sheet.value.copy(busy = false, sending = false, placed = true, balance = null)
                    is ChatVoteResult.Refused -> _sheet.value.copy(
                        busy = false, sending = false,
                        notice = if (ambiguousBalance) PredictionNotice.UNCONFIRMED else predictionNotice(result.code),
                        pointsLeft = if (!ambiguousBalance && result.maxPoints != null && result.pointsSpent != null) {
                            (result.maxPoints - result.pointsSpent).coerceAtLeast(0)
                        } else null,
                    )
                    ChatVoteResult.Unknown -> _sheet.value.copy(busy = false, sending = false, notice = PredictionNotice.UNCONFIRMED)
                }
                // The balance shown was read before this spend; these answers mean it may have changed.
                if (result is ChatVoteResult.Refused && result.code in BALANCE_CHANGED) refreshBalance(session)
            } catch (e: CancellationException) {
                if (revision == requestRevision) {
                    _sheet.value = _sheet.value.copy(busy = false, sending = false, notice = if (dispatched) PredictionNotice.UNCONFIRMED else _sheet.value.notice)
                }
                throw e
            } catch (e: Exception) {
                if (revision == requestRevision) {
                    _sheet.value = _sheet.value.copy(busy = false, sending = false, notice = if (dispatched) PredictionNotice.UNCONFIRMED else PredictionNotice.LOAD_FAILED)
                }
            }
        }
    }

    /** The sheet closed. A spend on its way keeps going; its answer still reaches the card. */
    internal fun closeSheet() {
        if (_sheet.value.sending) return
        revision++
        sheetJob?.cancel()
        _sheet.value = PredictionSheetState()
    }

    private fun unconfirmedNotice(session: ChannelPointRewardsSession, eventId: String, outcomeId: String) =
        pendingFor(session, eventId)?.let { if (it.outcomeId == outcomeId) PredictionNotice.UNCONFIRMED else PredictionNotice.UNCONFIRMED_OTHER }

    private suspend fun loadBalance(session: ChannelPointRewardsSession) =
        rewards.load(session.networkLibrary, session.headers, session.channelLogin!!)?.balance

    private fun saveUnconfirmed() {
        savedState[PENDING] = ArrayList(unconfirmed.all().map { it.encode() })
    }

    private fun predictionNotice(code: String) = when (code) {
        "NOT_ENOUGH_POINTS" -> PredictionNotice.INSUFFICIENT
        "MAX_POINTS_PER_EVENT" -> PredictionNotice.MAX_POINTS
        "MULTIPLE_OUTCOMES" -> PredictionNotice.OTHER_OUTCOME
        "EVENT_NOT_ACTIVE", "NOT_FOUND" -> PredictionNotice.ENDED
        "MUST_ACCEPT_TOS" -> PredictionNotice.TERMS
        "REGION_LOCKED", "CATEGORY_REGION_LOCKED" -> PredictionNotice.REGION
        "FORBIDDEN", "EVENT_MANAGER", "SPECTATOR_MODE_INELIGIBLE", "SPECTATOR_MODE_DUPLICATE" -> PredictionNotice.NOT_ALLOWED
        "RATE_LIMITED", "HTTP_429" -> PredictionNotice.RATE_LIMITED
        ChatVoteResult.UNAUTHENTICATED, "HTTP_401" -> PredictionNotice.SIGN_IN_AGAIN
        else -> PredictionNotice.FAILED
    }

    /** Refused by the gateway, or before Twitch looked at the prediction itself. */
    private fun notLookedAt(code: String) = code.startsWith("HTTP_") || code in NOT_LOOKED_AT

    companion object {
        /** Twitch's smallest prediction. */
        internal const val MIN_POINTS = 10
        private const val PENDING = "unconfirmedPredictions"
        private val NOT_LOOKED_AT = setOf("RATE_LIMITED", ChatVoteResult.INTEGRITY, ChatVoteResult.UNAUTHENTICATED)
        private val BALANCE_CHANGED = setOf("NOT_ENOUGH_POINTS", "MAX_POINTS_PER_EVENT")
    }
}
