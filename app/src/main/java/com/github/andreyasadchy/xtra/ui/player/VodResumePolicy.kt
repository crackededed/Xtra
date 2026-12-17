package com.github.andreyasadchy.xtra.ui.player

import android.os.Bundle
import kotlin.math.abs

internal enum class VodResumeWriteTrigger {
    USER_PAUSE,
    CLOSE_OR_STOP,
}

/**
 * Plain-Kotlin state machine and policy rules for opt-in Twitch VoD resume sync.
 *
 * Persists eligibility, baseline ownership, and handled flags into fragment arguments [Bundle]
 * so `Don't keep activities` / process recreation preserves explicit-offset gating and never
 * shows a dismissed prompt twice.
 */
internal object VodResumePolicy {

    const val PROMPT_FORWARD_DEADBAND_MS = 15_000L
    const val WRITE_DELTA_MIN_SECONDS = 10L
    const val PAUSE_WRITE_MIN_INTERVAL_MS = 15_000L
    const val NEAR_END_CLAMP_MARGIN_MS = 15_000L
    const val TOUCH_BANNER_TIMEOUT_MS = 8_000L
    const val TV_POPUP_INACTIVITY_TIMEOUT_MS = 18_000L

    private const val ARG_ELIGIBLE_DECIDED = "vod_resume_eligible_decided"
    private const val ARG_ELIGIBLE = "vod_resume_eligible"
    private const val ARG_READ_SUCCEEDED_ACCOUNT = "vod_resume_read_succeeded_account"
    private const val ARG_PROMPT_HANDLED = "vod_resume_prompt_handled"
    private const val ARG_HAS_BASELINE = "vod_resume_has_baseline"
    private const val ARG_BASELINE_SECONDS = "vod_resume_baseline_seconds"

    /**
     * Matches [networkVideoResumePosition]'s processing-thumbnail check: if the VoD does not yet
     * have a final HTTP(S) thumbnail (or shows Twitch's 404_processing placeholder), its advertised
     * duration can still grow, so near-end clamping and completion gating are disabled.
     */
    fun isProcessingVoD(thumbnailUrl: String?): Boolean {
        val hasFinalThumbnail = thumbnailUrl != null &&
            (thumbnailUrl.startsWith("https://") || thumbnailUrl.startsWith("http://")) &&
            !thumbnailUrl.startsWith("https://vod-secure.twitch.tv/_404/404_processing")
        return !hasFinalThumbnail
    }

    /**
     * Computes eligibility ONCE on first [PlayerFragment.startPlayer] before `KEY_IGNORE_SAVED_POSITION`
     * and `KEY_OFFSET` are cleared, and stores the result in [arguments].
     */
    fun resolveAndPersistEligibility(
        arguments: Bundle,
        isOnlineVod: Boolean,
        isLiveRewind: Boolean,
        useVideoPositions: Boolean,
        ignoreSavedPosition: Boolean,
        explicitOffsetMs: Long,
        videoId: String?,
    ): Boolean {
        if (arguments.getBoolean(ARG_ELIGIBLE_DECIDED, false)) {
            return arguments.getBoolean(ARG_ELIGIBLE, false)
        }
        val validVideoId = !videoId.isNullOrEmpty() && videoId.length <= 32 && videoId.all { it in '0'..'9' }
        val eligible = isOnlineVod &&
            !isLiveRewind &&
            useVideoPositions &&
            !ignoreSavedPosition &&
            explicitOffsetMs == -1L &&
            validVideoId
        arguments.putBoolean(ARG_ELIGIBLE_DECIDED, true)
        arguments.putBoolean(ARG_ELIGIBLE, eligible)
        return eligible
    }

    fun isEligible(arguments: Bundle): Boolean =
        arguments.getBoolean(ARG_ELIGIBLE_DECIDED, false) && arguments.getBoolean(ARG_ELIGIBLE, false)

    fun readSucceededAccountId(arguments: Bundle): String? =
        arguments.getString(ARG_READ_SUCCEEDED_ACCOUNT)?.takeIf { it.isNotBlank() }

    fun isReadSucceededFor(arguments: Bundle, accountId: String): Boolean =
        accountId.isNotBlank() && readSucceededAccountId(arguments) == accountId

    fun markReadSucceeded(arguments: Bundle, accountId: String) {
        if (accountId.isNotBlank()) {
            arguments.putString(ARG_READ_SUCCEEDED_ACCOUNT, accountId)
        }
    }

    fun isPromptHandled(arguments: Bundle): Boolean = arguments.getBoolean(ARG_PROMPT_HANDLED, false)
    fun markPromptHandled(arguments: Bundle) { arguments.putBoolean(ARG_PROMPT_HANDLED, true) }

    fun getRemoteBaselineSeconds(arguments: Bundle): Long? =
        if (arguments.getBoolean(ARG_HAS_BASELINE, false)) arguments.getLong(ARG_BASELINE_SECONDS, 0L) else null

    fun setRemoteBaselineSeconds(arguments: Bundle, seconds: Long?) {
        if (seconds == null) {
            arguments.putBoolean(ARG_HAS_BASELINE, false)
            arguments.remove(ARG_BASELINE_SECONDS)
        } else {
            arguments.putBoolean(ARG_HAS_BASELINE, true)
            arguments.putLong(ARG_BASELINE_SECONDS, seconds)
        }
    }

    /**
     * Decides whether to offer resuming to [remoteSeconds].
     *
     * Returns `remoteSeconds * 1000L` when the prompt should be shown, or `null` otherwise.
     * - Unwatched (`remoteSeconds == null`) never prompts.
     * - Already handled or hidden by Spoiler Shield never prompts.
     * - Remote positions at or beyond a known final duration never prompt (matching `videoResumePosition`).
     * - Forward deadband: requires `remoteMs - currentPositionMs >= 15s`.
     */
    fun promptTargetMs(
        remoteSeconds: Long?,
        currentPositionMs: Long,
        durationMs: Long,
        isProcessing: Boolean,
        spoilerHidden: Boolean,
        promptAlreadyHandled: Boolean,
    ): Long? {
        if (remoteSeconds == null || promptAlreadyHandled || spoilerHidden) return null
        if (remoteSeconds < 0L) return null
        val remoteMs = remoteSeconds * 1000L
        if (!isProcessing && durationMs > 0L && remoteMs >= durationMs) return null
        val clampedCurrent = currentPositionMs.coerceAtLeast(0L)
        if (remoteMs - clampedCurrent < PROMPT_FORWARD_DEADBAND_MS) return null
        return remoteMs
    }

    /** Recheck at tap time without reapplying the 15-second threshold used to offer the prompt. */
    fun isStillAhead(targetMs: Long, currentPositionMs: Long?): Boolean =
        currentPositionMs != null && currentPositionMs >= 0L && targetMs > currentPositionMs

    /**
     * Normalizes a playback position into seconds for Twitch writes, clamping positions within
     * the final 15 s of a finished VoD down to `duration - 15 s` so completed-VoD heuristics
     * are not triggered prematurely. Disabled while [isProcessing] is true.
     */
    fun normalizeWriteSeconds(
        positionMs: Long,
        durationMs: Long,
        isProcessing: Boolean,
    ): Long? {
        if (positionMs < 0L) return null
        val effectiveMs = if (!isProcessing && durationMs > NEAR_END_CLAMP_MARGIN_MS) {
            val capMs = durationMs - NEAR_END_CLAMP_MARGIN_MS
            if (positionMs > capMs) capMs else positionMs
        } else {
            positionMs
        }
        return effectiveMs / 1000L
    }

    /**
     * Evaluates whether a write should be dispatched under the unified baseline & cadence rules:
     * - Requires [readSettled] (read-before-write gate).
     * - If [remoteBaselineSeconds] is non-null:
     *   - Never overwrite a further remote baseline (`targetSeconds < remoteBaselineSeconds`).
     *   - Require at least [WRITE_DELTA_MIN_SECONDS] change from the baseline.
     * - For [VodResumeWriteTrigger.USER_PAUSE], require at least [PAUSE_WRITE_MIN_INTERVAL_MS]
     *   since [lastPauseWriteMs]. [VodResumeWriteTrigger.CLOSE_OR_STOP] is never throttled by
     *   a recent pause write.
     */
    fun shouldDispatchWrite(
        readSettled: Boolean,
        targetSeconds: Long?,
        remoteBaselineSeconds: Long?,
        trigger: VodResumeWriteTrigger,
        lastPauseWriteMs: Long,
        nowMs: Long,
    ): Boolean {
        if (!readSettled || targetSeconds == null || targetSeconds < 0L) return false
        if (remoteBaselineSeconds != null) {
            if (targetSeconds < remoteBaselineSeconds) return false
            if (abs(targetSeconds - remoteBaselineSeconds) < WRITE_DELTA_MIN_SECONDS) return false
        }
        if (trigger == VodResumeWriteTrigger.USER_PAUSE &&
            lastPauseWriteMs > 0L &&
            nowMs - lastPauseWriteMs < PAUSE_WRITE_MIN_INTERVAL_MS
        ) {
            return false
        }
        return true
    }
}
