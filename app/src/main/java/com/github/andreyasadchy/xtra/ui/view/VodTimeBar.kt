package com.github.andreyasadchy.xtra.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.TimeBar
import com.github.andreyasadchy.xtra.model.MutedSegment

/** Player seek bar that also marks the muted parts of a VoD in red. */
@OptIn(UnstableApi::class)
class VodTimeBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : DefaultTimeBar(context, attrs) {

    private val density = resources.displayMetrics.density
    private val mutedPaint = Paint().apply { color = MUTED_COLOR }
    private var mutedSegments = emptyList<MutedSegment>()
    private var durationMs = 0L
    private var positionMs = 0L
    private var scrubPositionMs: Long? = null

    init {
        addListener(
            object : TimeBar.OnScrubListener {
                override fun onScrubStart(timeBar: TimeBar, position: Long) {
                    scrubPositionMs = position
                }

                override fun onScrubMove(timeBar: TimeBar, position: Long) {
                    scrubPositionMs = position
                }

                override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                    scrubPositionMs = null
                }
            }
        )
    }

    fun setMutedSegments(segments: List<MutedSegment>) {
        if (mutedSegments == segments) return
        mutedSegments = segments
        invalidate()
    }

    override fun setDuration(duration: Long) {
        durationMs = if (duration == C.TIME_UNSET) 0 else duration
        super.setDuration(duration)
    }

    override fun setPosition(position: Long) {
        positionMs = position
        super.setPosition(position)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mutedSegments.isEmpty() || durationMs <= 0) return
        // Same track as DefaultTimeBar with its default sizes, which the player layout uses.
        val inset = DEFAULT_SCRUBBER_DRAGGED_SIZE_DP / 2 * density
        val barLeft = paddingLeft + inset
        val barRight = width - paddingRight - inset
        if (barRight <= barLeft) return
        val barHeight = DEFAULT_BAR_HEIGHT_DP * density
        val top = (height - barHeight) / 2
        // The base class has already drawn the scrubber, so leave a gap instead of covering it.
        val scrubberSize = if (scrubPositionMs != null || isFocused) DEFAULT_SCRUBBER_DRAGGED_SIZE_DP else DEFAULT_SCRUBBER_ENABLED_SIZE_DP
        val scrubberRadius = scrubberSize / 2 * density
        val scrubberFraction = ((scrubPositionMs ?: positionMs).toFloat() / durationMs).coerceIn(0f, 1f)
        val scrubberX = barLeft + (barRight - barLeft) * scrubberFraction
        for (segment in mutedSegments) {
            val (left, right) = markBounds(segment, durationMs, barLeft, barRight, MIN_MARK_DP * density) ?: continue
            val beforeScrubber = minOf(right, scrubberX - scrubberRadius)
            if (beforeScrubber > left) canvas.drawRect(left, top, beforeScrubber, top + barHeight, mutedPaint)
            val afterScrubber = maxOf(left, scrubberX + scrubberRadius)
            if (right > afterScrubber) canvas.drawRect(afterScrubber, top, right, top + barHeight, mutedPaint)
        }
    }

    companion object {
        const val MUTED_COLOR = 0xFFFF3B30.toInt()
        private const val MIN_MARK_DP = 2

        /** Left and right edge of a mark on the bar, or null when it starts after the end of the video. */
        fun markBounds(segment: MutedSegment, durationMs: Long, barLeft: Float, barRight: Float, minWidth: Float): Pair<Float, Float>? {
            if (durationMs <= 0 || segment.startMs >= durationMs) return null
            val barWidth = barRight - barLeft
            val left = barLeft + barWidth * (segment.startMs.toFloat() / durationMs)
            val right = barLeft + barWidth * (segment.endMs.toFloat() / durationMs).coerceAtMost(1f)
            if (right - left >= minWidth) return left to right
            val start = left.coerceAtMost(barRight - minWidth).coerceAtLeast(barLeft)
            return start to (start + minWidth).coerceAtMost(barRight)
        }
    }
}
