package com.github.andreyasadchy.xtra.ui.player

import kotlin.math.roundToInt

/**
 * Remembers the stream volume that mute should restore. Keeping this state
 * independent of views makes first-open and repeated mute/unmute behavior
 * deterministic across every playback backend.
 */
internal class PlayerVolumeOverlayState(initialNonZeroPercent: Int = 100) {

    companion object {
        // Keep every 1% step intact across the player's Float boundary (e.g. 29%).
        // Even a very quiet positive stream is not muted.
        fun percent(volume: Float): Int =
            if (volume > 0f) (volume * 100f).roundToInt().coerceIn(1, 100) else 0
    }

    private var lastNonZeroPercent = initialNonZeroPercent.coerceIn(1, 100)

    fun remember(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        if (clamped > 0) {
            lastNonZeroPercent = clamped
        }
    }

    fun targetAfterToggle(currentPercent: Int): Int {
        val clamped = currentPercent.coerceIn(0, 100)
        return if (clamped > 0) {
            remember(clamped)
            0
        } else {
            lastNonZeroPercent
        }
    }
}
