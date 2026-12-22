package com.github.andreyasadchy.xtra.ui.player

import android.util.TypedValue
import android.widget.TextView
import androidx.core.widget.TextViewCompat
import kotlin.math.max
import kotlin.math.roundToInt

private const val MAX_SP = 15f
private const val MIN_DP = 11f
private const val MIN_SP = 7f

/**
 * Sizes the player title for its fixed-height line. A long title shrinks no further than 11dp,
 * and stays larger than that for a large system font. XML can only state one of the two limits.
 */
internal fun TextView.keepPlayerTitleReadable() {
    fun px(unit: Int, value: Float) = TypedValue.applyDimension(unit, value, resources.displayMetrics)
    val maxPx = px(TypedValue.COMPLEX_UNIT_SP, MAX_SP).roundToInt()
    val minPx = max(px(TypedValue.COMPLEX_UNIT_DIP, MIN_DP), px(TypedValue.COMPLEX_UNIT_SP, MIN_SP)).roundToInt()
    if (minPx >= maxPx) return
    TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, minPx, maxPx, 1, TypedValue.COMPLEX_UNIT_PX)
}
