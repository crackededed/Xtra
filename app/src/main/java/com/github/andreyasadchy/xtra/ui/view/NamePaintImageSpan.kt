package com.github.andreyasadchy.xtra.ui.view

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.ReplacementSpan
import androidx.core.graphics.ColorUtils
import com.github.andreyasadchy.xtra.model.chat.NamePaint
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * A name painted with an image: the image shows through the name's glyphs
 * only, so whatever is behind the row (an app surface, a highlight, or video)
 * stays visible around them.
 */
class NamePaintImageSpan(
    private val name: String,
    private val shadows: List<NamePaint.Shadow>?,
    val drawable: Drawable,
) : ReplacementSpan() {

    private val maskPaint = Paint()
    private val shadowPaint = Paint()
    private val basePaint = Paint().apply { style = Paint.Style.FILL }
    private val imageLayerPaint = Paint().apply { xfermode = KEEP_INSIDE_GLYPHS }
    private val textBounds = Rect()

    override fun getSize(paint: Paint, text: CharSequence?, start: Int, end: Int, fm: Paint.FontMetricsInt?): Int {
        if (fm != null) {
            val paintFm = paint.fontMetrics
            fm.ascent = paintFm.ascent.toInt()
            fm.bottom = paintFm.bottom.toInt()
            fm.descent = paintFm.descent.toInt()
            fm.leading = paintFm.leading.toInt()
            fm.top = paintFm.top.toInt()
        }
        return ceil(paint.measureText(name)).toInt()
    }

    override fun draw(canvas: Canvas, text: CharSequence?, start: Int, end: Int, x: Float, top: Int, y: Int, bottom: Int, paint: Paint) {
        if (name.isEmpty()) return
        val yOffset = y.toFloat()
        val pass = ChatHaloPass.current
        if (pass != ChatHaloPass.NONE) {
            // A Clear row outlines the name like its other text; the paint goes on top.
            val color = paint.color
            paint.color = ColorUtils.setAlphaComponent(Color.BLACK, Color.alpha(color))
            canvas.drawText(name, x, yOffset, paint)
            paint.color = color
            if (pass == ChatHaloPass.SOFT) return
        }
        val paintAlpha = paint.alpha
        if (paintAlpha == 0) return
        shadows?.forEach { shadow ->
            shadowPaint.set(paint)
            val scaledShadowAlpha = (Color.alpha(shadow.color) * paintAlpha + 127) / 255
            shadowPaint.setShadowLayer(
                shadow.radius,
                shadow.xOffset,
                shadow.yOffset,
                ColorUtils.setAlphaComponent(shadow.color, scaledShadowAlpha),
            )
            canvas.drawText(name, x, yOffset, shadowPaint)
        }
        val advance = paint.measureText(name)
        paint.getTextBounds(name, 0, name.length, textBounds)
        val rawLeft = if (textBounds.isEmpty) x else min(x, x + textBounds.left)
        val rawRight = if (textBounds.isEmpty) x + advance else max(x + advance, x + textBounds.right)
        val rawTop = if (textBounds.isEmpty) top else min(top, y + textBounds.top)
        val rawBottom = if (textBounds.isEmpty) bottom else max(bottom, y + textBounds.bottom)
        val clipLeft = floor(rawLeft).toInt() - 1
        val clipRight = ceil(rawRight).toInt() + 1
        val clipTop = rawTop - 1
        val clipBottom = rawBottom + 1
        val clipWidth = clipRight - clipLeft
        val clipHeight = clipBottom - clipTop
        if (clipWidth <= 0 || clipHeight <= 0) return

        val drawableWidth = drawable.intrinsicWidth
        val drawableHeight = drawable.intrinsicHeight
        val drawWidth: Int
        val drawHeight: Int
        val drawLeft: Int
        val drawTop: Int
        if (drawableWidth > 0 && drawableHeight > 0) {
            val scale = max(
                clipWidth.toFloat() / drawableWidth.toFloat(),
                clipHeight.toFloat() / drawableHeight.toFloat(),
            )
            drawWidth = max(clipWidth, ceil(drawableWidth * scale).toInt())
            drawHeight = max(clipHeight, ceil(drawableHeight * scale).toInt())
            drawLeft = clipLeft - (drawWidth - clipWidth) / 2
            drawTop = clipTop - (drawHeight - clipHeight) / 2
        } else {
            drawWidth = clipWidth
            drawHeight = clipHeight
            drawLeft = clipLeft
            drawTop = clipTop
        }

        // Draw the glyph mask first, then composite the base color and image with SRC_IN so
        // nothing escapes the letters (Skia treats DST_IN with opaque drawText as a no-op).
        val layerLeft = clipLeft.toFloat()
        val layerTop = clipTop.toFloat()
        val layerRight = clipRight.toFloat()
        val layerBottom = clipBottom.toFloat()
        val outerLayer = canvas.saveLayer(layerLeft, layerTop, layerRight, layerBottom, null)
        try {
            maskPaint.set(paint)
            maskPaint.style = Paint.Style.FILL
            maskPaint.color = Color.BLACK
            maskPaint.alpha = paintAlpha
            maskPaint.shader = null
            maskPaint.xfermode = null
            maskPaint.clearShadowLayer()
            canvas.drawText(name, x, yOffset, maskPaint)

            val innerLayer = canvas.saveLayer(layerLeft, layerTop, layerRight, layerBottom, imageLayerPaint)
            try {
                // TextLine skips non-metric CharacterStyle spans when invoking ReplacementSpan.draw(),
                // so read the username's ForegroundColorSpan directly for transparent-region fallback.
                val fallbackColor = (text as? Spanned)
                    ?.getSpans(start, end, ForegroundColorSpan::class.java)
                    ?.lastOrNull()
                    ?.foregroundColor
                    ?: paint.color
                basePaint.color = ColorUtils.setAlphaComponent(fallbackColor, 255)
                canvas.drawRect(layerLeft, layerTop, layerRight, layerBottom, basePaint)
                canvas.save()
                try {
                    canvas.translate(drawLeft.toFloat(), drawTop.toFloat())
                    drawable.setBounds(0, 0, drawWidth, drawHeight)
                    drawable.draw(canvas)
                } finally {
                    canvas.restore()
                }
            } finally {
                canvas.restoreToCount(innerLayer)
            }
        } finally {
            canvas.restoreToCount(outerLayer)
        }
    }

    private companion object {
        val KEEP_INSIDE_GLYPHS = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }
}
