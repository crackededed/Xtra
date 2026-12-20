package com.github.andreyasadchy.xtra.ui.view

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.chat.NamePaint
import com.github.andreyasadchy.xtra.model.chat.StvUser
import com.github.andreyasadchy.xtra.ui.UiTestRender
import com.github.andreyasadchy.xtra.ui.chat.ChatAdapter
import com.github.andreyasadchy.xtra.ui.chat.ChatMessageStore
import com.github.andreyasadchy.xtra.ui.chat.ChatOverlayStyle
import com.github.andreyasadchy.xtra.ui.chat.EmoteNameIndex
import com.github.andreyasadchy.xtra.ui.chat.MessageClickedChatAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w360dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NamePaintImageSpanTest {

    private val darkContext = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.BaseDarkTheme)
    private val lightContext = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.BaseLightTheme)

    @Test
    fun `oversized image paint masks strictly to username glyphs across backgrounds`() {
        val cases = listOf(
            BackgroundCase("name-paint-image-dark", darkContext, 0xFF121212.toInt(), null, Color.WHITE),
            BackgroundCase("name-paint-image-light", lightContext, Color.WHITE, null, 0xFF1A1A1A.toInt()),
            BackgroundCase("name-paint-image-alternating", darkContext, 0xFF121212.toInt(), 0x10FFFFFF, Color.WHITE),
            BackgroundCase(
                "name-paint-image-selected",
                darkContext,
                0xFF121212.toInt(),
                darkContext.getColor(R.color.chatMessageSelected),
                Color.WHITE,
            ),
        )
        for (case in cases) {
            val expectedBg = case.rowBg?.let { ColorUtils.compositeColors(it, case.baseBg) } ?: case.baseBg
            val drawable = solidBitmapDrawable(360, 80, Color.MAGENTA)
            val textView = buildPaintedRow(case.context, "Joffa", ": hello world", drawable, case.textColor, case.rowBg)
            val container = FrameLayout(case.context).apply {
                setBackgroundColor(case.baseBg)
                addView(textView, FrameLayout.LayoutParams(360, FrameLayout.LayoutParams.WRAP_CONTENT))
            }
            val bitmap = layoutAndRender(container, 360)
            if (case.previewName == "name-paint-image-dark" || case.previewName == "name-paint-image-light") {
                UiTestRender.save(container, case.previewName)
            }
            try {
                val nameStart = textView.paddingLeft
                val nameEnd = ceil(textView.paddingLeft + textView.paint.measureText("Joffa")).toInt()
                val colonEnd = ceil(textView.paddingLeft + textView.paint.measureText("Joffa: ")).toInt()
                val nameRegion = scanPixels(bitmap, nameStart, 0, nameEnd.coerceAtMost(bitmap.width), bitmap.height)
                val afterName = scanPixels(bitmap, (nameEnd + 1).coerceAtMost(bitmap.width), 0, bitmap.width, bitmap.height)
                val messageRegion = scanPixels(bitmap, colonEnd.coerceAtMost(bitmap.width), 0, bitmap.width, bitmap.height)

                assertTrue("${case.previewName}: expected magenta glyph pixels inside username", nameRegion.magenta > 10)
                assertTrue(
                    "${case.previewName}: expected unobstructed background pixels around username glyphs",
                    nameRegion.matching(expectedBg) > 20,
                )
                assertEquals("${case.previewName}: magenta paint must not leak past username", 0, afterName.magenta)
                assertTrue(
                    "${case.previewName}: message text must remain visible after username",
                    messageRegion.differingFrom(expectedBg) > 20,
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    @Test
    fun `animated drawable updates painted glyph color without affecting surrounding pixels`() {
        val drawable = FrameSwitchingDrawable(width = 320, height = 64, frameColor = Color.MAGENTA)
        val baseBg = 0xFF121212.toInt()
        val textView = buildPaintedRow(darkContext, "Joffa", ": animated check", drawable, Color.WHITE, null)
        val container = FrameLayout(darkContext).apply {
            setBackgroundColor(baseBg)
            addView(textView, FrameLayout.LayoutParams(360, FrameLayout.LayoutParams.WRAP_CONTENT))
        }

        val frame0 = layoutAndRender(container, 360)
        drawable.frameColor = Color.CYAN
        val frame1 = renderOnly(container)
        try {
            val nameStart = textView.paddingLeft
            val nameEnd = ceil(textView.paddingLeft + textView.paint.measureText("Joffa")).toInt()
            val f0Name = scanPixels(frame0, nameStart, 0, nameEnd, frame0.height)
            val f1Name = scanPixels(frame1, nameStart, 0, nameEnd, frame1.height)
            assertTrue("frame 0 should paint magenta glyphs", f0Name.magenta > 10)
            assertEquals("frame 0 should have no cyan glyphs", 0, f0Name.cyan)
            assertTrue("frame 1 should paint cyan glyphs", f1Name.cyan > 10)
            assertEquals("frame 1 should have no magenta glyphs", 0, f1Name.magenta)

            for (y in 0 until frame0.height) {
                for (x in (nameEnd + 1) until frame0.width) {
                    assertEquals("pixel ($x,$y) after username must stay identical across frames", frame0.getPixel(x, y), frame1.getPixel(x, y))
                }
            }
        } finally {
            frame0.recycle()
            frame1.recycle()
        }
    }

    @Test
    fun `handles intrinsicless small and transparent-hole drawables cleanly`() {
        val baseBg = 0xFF121212.toInt()

        // 1. ColorDrawable (intrinsicWidth == -1, intrinsicHeight == -1)
        val colorView = buildPaintedRow(darkContext, "Joffa", ": solid", ColorDrawable(Color.MAGENTA), Color.WHITE, null)
        val colorBitmap = layoutAndRender(wrap(colorView, baseBg), 360)
        try {
            val nameEnd = ceil(colorView.paddingLeft + colorView.paint.measureText("Joffa")).toInt()
            val nameRegion = scanPixels(colorBitmap, colorView.paddingLeft, 0, nameEnd, colorBitmap.height)
            val afterRegion = scanPixels(colorBitmap, nameEnd + 1, 0, colorBitmap.width, colorBitmap.height)
            assertTrue("ColorDrawable should paint glyphs", nameRegion.magenta > 10)
            assertTrue("ColorDrawable should keep background around glyphs", nameRegion.matching(baseBg) > 20)
            assertEquals("ColorDrawable must not leak past username", 0, afterRegion.magenta)
        } finally {
            colorBitmap.recycle()
        }

        // 2. Small drawable (16x16) scales up to cover the full username
        val smallView = buildPaintedRow(darkContext, "WideUserName", ": hi", solidBitmapDrawable(16, 16, Color.MAGENTA), Color.WHITE, null)
        val smallBitmap = layoutAndRender(wrap(smallView, baseBg), 360)
        try {
            val nameWidth = smallView.paint.measureText("WideUserName")
            val halfX = smallView.paddingLeft + (nameWidth / 2f).toInt()
            val nameEnd = ceil(smallView.paddingLeft + nameWidth).toInt()
            val leftHalf = scanPixels(smallBitmap, smallView.paddingLeft, 0, halfX, smallBitmap.height)
            val rightHalf = scanPixels(smallBitmap, halfX, 0, nameEnd, smallBitmap.height)
            val afterRegion = scanPixels(smallBitmap, nameEnd + 1, 0, smallBitmap.width, smallBitmap.height)
            assertTrue("small drawable should cover left half of name", leftHalf.magenta > 10)
            assertTrue("small drawable should cover right half of name", rightHalf.magenta > 10)
            assertEquals("small drawable must not leak past username", 0, afterRegion.magenta)
        } finally {
            smallBitmap.recycle()
        }

        // 3. Transparent left half falls back to username color; opaque right half paints cyan
        val splitDrawable = SplitHalfDrawable(200, 40, Color.TRANSPARENT, Color.CYAN)
        val fallbackColor = Color.YELLOW
        val holeBuilder = SpannableStringBuilder("WWWWWWWW: hi").apply {
            setSpan(ForegroundColorSpan(fallbackColor), 0, "WWWWWWWW".length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(NamePaintImageSpan("WWWWWWWW", null, splitDrawable), 0, "WWWWWWWW".length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val holeView = ChatMessageTextView(darkContext).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(8, 6, 8, 6)
            text = holeBuilder
        }
        val holeBitmap = layoutAndRender(wrap(holeView, baseBg), 360)
        try {
            val nameWidth = holeView.paint.measureText("WWWWWWWW")
            val leftEnd = holeView.paddingLeft + (nameWidth * 0.4f).toInt()
            val rightStart = holeView.paddingLeft + (nameWidth * 0.6f).toInt()
            val nameEnd = ceil(holeView.paddingLeft + nameWidth).toInt()
            val leftRegion = scanPixels(holeBitmap, holeView.paddingLeft, 0, leftEnd, holeBitmap.height)
            val rightRegion = scanPixels(holeBitmap, rightStart, 0, nameEnd, holeBitmap.height)
            val afterRegion = scanPixels(holeBitmap, nameEnd + 1, 0, holeBitmap.width, holeBitmap.height)
            assertTrue("transparent region should fall back to readable username color", leftRegion.yellow > 10)
            assertTrue("opaque region should show drawable cyan", rightRegion.cyan > 10)
            assertEquals("split drawable must not leak cyan past username", 0, afterRegion.cyan)
            assertEquals("split drawable must not leak yellow past username", 0, afterRegion.yellow)
        } finally {
            holeBitmap.recycle()
        }
    }

    @Test
    fun `clear floating chat halo bold shadows faded alpha and scaled wrapper behave safely`() {
        // Clear halo floating chat on a transparent canvas
        val haloView = buildPaintedRow(darkContext, "Joffa", ": clear", solidBitmapDrawable(360, 80, Color.MAGENTA), Color.WHITE, null).apply {
            setOverlayTreatment(ChatOverlayStyle.Treatment.HALO)
            setPadding(10, 3, 10, 3)
        }
        val haloBitmap = layoutAndRender(haloView, 360, transparent = true)
        UiTestRender.save(haloView, "name-paint-image-clear-halo")
        try {
            val nameStart = haloView.paddingLeft
            val nameEnd = ceil(haloView.paddingLeft + haloView.paint.measureText("Joffa")).toInt()
            val nameRegion = scanPixels(haloBitmap, nameStart, 0, nameEnd, haloBitmap.height)
            val afterRegion = scanPixels(haloBitmap, nameEnd + 1, 0, haloBitmap.width, haloBitmap.height)
            assertTrue("Clear halo row should render magenta paint inside glyphs", nameRegion.magenta > 10)
            assertTrue("Clear halo row should keep transparent pixels outside glyphs", nameRegion.transparent > 10)
            assertEquals("Clear halo row must not leak magenta past username", 0, afterRegion.magenta)
        } finally {
            haloBitmap.recycle()
        }

        // Faded caller paint (no shadow) preserves semitransparent alpha and local drawable bounds
        val boundsRecordingDrawable = BoundsRecordingDrawable(300, 60, Color.MAGENTA)
        val fadedSpan = NamePaintImageSpan("Joffa", null, boundsRecordingDrawable)
        val shadowSpan = NamePaintImageSpan(
            "Joffa",
            listOf(NamePaint.Shadow(xOffset = 1f, yOffset = 1f, radius = 1f, color = Color.RED)),
            boundsRecordingDrawable,
        )
        val fadeBitmap = Bitmap.createBitmap(240, 48, Bitmap.Config.ARGB_8888)
        val fadeCanvas = Canvas(fadeBitmap)
        val callerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            color = Color.WHITE
            alpha = 128
        }
        val expectedCallerColor = callerPaint.color
        try {
            fadedSpan.draw(fadeCanvas, "Joffa", 0, 5, 10f, 4, 28, 36, callerPaint)
            val bounds = boundsRecordingDrawable.lastBounds
            assertNotNull("wrapper drawable should receive non-null bounds", bounds)
            assertEquals("drawable bounds should start at local origin (0,0)", 0, bounds!!.left)
            assertEquals("drawable bounds should start at local origin (0,0)", 0, bounds.top)
            assertTrue("drawable width should be >= intrinsic/cover width", bounds.width() > 0)
            val region = scanPixels(fadeBitmap, 10, 4, ceil(10f + callerPaint.measureText("Joffa")).toInt(), 36)
            assertTrue("faded paint should draw semitransparent magenta glyph pixels", region.semitransparentMagenta > 5)
            assertTrue("faded paint must not emit fully opaque pixels", region.opaque == 0)

            // 7TV shadow draw leaves caller paint untouched
            shadowSpan.draw(fadeCanvas, "Joffa", 0, 5, 10f, 4, 28, 36, callerPaint)
            assertEquals("caller paint alpha must stay unchanged", 128, callerPaint.alpha)
            assertEquals("caller paint color must stay unchanged", expectedCallerColor, callerPaint.color)
            assertEquals("caller paint shadow color must stay unchanged", 0, callerPaint.shadowLayerColor)
        } finally {
            fadeBitmap.recycle()
        }

        // Bold style span on TextView renders cleanly without clipping
        val boldBuilder = SpannableStringBuilder("Joffa: bold").apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(NamePaintImageSpan("Joffa", null, solidBitmapDrawable(320, 64, Color.MAGENTA)), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val boldView = ChatMessageTextView(darkContext).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(8, 6, 8, 6)
            text = boldBuilder
        }
        val boldBitmap = layoutAndRender(wrap(boldView, 0xFF121212.toInt()), 360)
        try {
            val nameEnd = ceil(boldView.paddingLeft + boldView.paint.measureText("Joffa") + 6).toInt()
            val after = scanPixels(boldBitmap, nameEnd, 0, boldBitmap.width, boldBitmap.height)
            assertEquals("bold name paint must not leak past username", 0, after.magenta)
        } finally {
            boldBitmap.recycle()
        }
    }

    @Test
    fun `live chat and message history adapters render painted usernames and unobstructed messages`() {
        val baseBg = 0xFF121212.toInt()
        val paint = NamePaint(id = "p1", type = "URL", imageUrl = "https://example.invalid/paint.webp")
        val stvUsers = mapOf("42" to StvUser(userId = "42", paintId = "p1"))
        val store = ChatMessageStore().apply {
            append(ChatMessage(id = "m1", userId = "42", userLogin = "joffa", userName = "Joffa", color = "#FFFFFF", message = "hello chat"))
            drain()
        }

        val chatAdapter = ChatAdapter(
            messages = store.messages, isAlternateRow = store::isAlternateRow,
            localTwitchEmotes = emptyList(), thirdPartyEmotes = EmoteNameIndex(),
            globalBadges = emptyList(), channelBadges = emptyList(), cheerEmotes = emptyList(),
            namePaints = listOf(paint), stvBadges = emptyList(), personalEmoteSets = emptyMap(), stvUsers = stvUsers,
            enableTimestamps = false, timestampFormat = null, firstMsgVisibility = 1, firstChatMsg = "",
            redeemedChatMsg = "", redeemedNoMsg = "", rewardChatMsg = "", replyMessage = "",
            useRandomColors = false, useReadableColors = true, isLightTheme = false, nameDisplay = null,
            useBoldNames = false, showNamePaints = true, showStvBadges = false, showPersonalEmotes = false,
            showSystemMessageEmotes = false, chatUrl = null, getEmoteBytes = null, messageTextSize = 14f,
            emoteSize = 24, badgeSize = 18, emoteQuality = "1", animateGifs = false, enableOverlayEmotes = false,
            translateMessage = { _, _ -> }, showLanguageDownloadDialog = { _, _ -> }, channelId = null,
            loggedInUser = "viewer", messageClickListener = null, replyClickListener = null, imageClickListener = null,
        )
        val chatHolder = chatAdapter.onCreateViewHolder(FrameLayout(darkContext), 0)
        chatAdapter.onBindViewHolder(chatHolder, 0)
        chatHolder.imageBinder.cancel()
        applyPaintSpan(chatHolder.textView, "Joffa", solidBitmapDrawable(360, 80, Color.MAGENTA))
        val chatBitmap = layoutAndRender(wrap(chatHolder.itemView, baseBg), 360)
        try {
            assertPaintedRowReadable(chatBitmap, chatHolder.textView, "Joffa", baseBg)
        } finally {
            chatBitmap.recycle()
        }

        val historyAdapter = MessageClickedChatAdapter(
            messages = store.messages,
            localTwitchEmotes = emptyList(), thirdPartyEmotes = EmoteNameIndex(),
            globalBadges = emptyList(), channelBadges = emptyList(), cheerEmotes = emptyList(),
            namePaints = listOf(paint), stvBadges = emptyList(), personalEmoteSets = emptyMap(), stvUsers = stvUsers,
            enableTimestamps = false, timestampFormat = null, firstMsgVisibility = 1, firstChatMsg = "",
            redeemedChatMsg = "", redeemedNoMsg = "", rewardChatMsg = "", replyMessage = "",
            replyClick = {}, imageClick = { _, _, _, _, _, _, _ -> },
            useRandomColors = false, useReadableColors = true, isLightTheme = false, nameDisplay = null,
            useBoldNames = false, showNamePaints = true, showStvBadges = false, showPersonalEmotes = false,
            showSystemMessageEmotes = false, chatUrl = null, getEmoteBytes = null, messageTextSize = 14f,
            emoteSize = 24, badgeSize = 18, emoteQuality = "1", animateGifs = false, enableOverlayEmotes = false,
            translateAllMessages = false, translateMessage = { _, _ -> }, showLanguageDownloadDialog = { _, _ -> },
            random = Random(0), userColors = HashMap(), savedColors = HashMap(),
            savedLocalTwitchEmotes = mutableMapOf(), savedLocalBadges = mutableMapOf(),
            savedLocalCheerEmotes = mutableMapOf(), savedLocalEmotes = mutableMapOf(),
            loggedInUser = "viewer", selectedMessage = store.messages.first(),
        )
        val historyHolder = historyAdapter.onCreateViewHolder(FrameLayout(darkContext), 0)
        historyAdapter.onBindViewHolder(historyHolder, 0)
        historyHolder.imageBinder.cancel()
        applyPaintSpan(historyHolder.textView, "Joffa", solidBitmapDrawable(360, 80, Color.MAGENTA))
        val historyContainer = wrap(historyHolder.itemView, baseBg)
        val historyBitmap = layoutAndRender(historyContainer, 360)
        UiTestRender.save(historyContainer, "name-paint-image-history")
        try {
            val expectedBg = ColorUtils.compositeColors(darkContext.getColor(R.color.chatMessageSelected), baseBg)
            assertPaintedRowReadable(historyBitmap, historyHolder.textView, "Joffa", expectedBg)
        } finally {
            historyBitmap.recycle()
        }
    }

    private fun applyPaintSpan(textView: android.widget.TextView, name: String, drawable: Drawable) {
        val builder = SpannableStringBuilder(textView.text)
        val start = builder.indexOf(name)
        assertTrue("expected username '$name' in row text '${builder}'", start >= 0)
        builder.setSpan(NamePaintImageSpan(name, null, drawable), start, start + name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        textView.text = builder
    }

    private fun assertPaintedRowReadable(bitmap: Bitmap, textView: android.widget.TextView, name: String, expectedBg: Int) {
        val start = textView.paddingLeft
        val nameEnd = ceil(start + textView.paint.measureText(name)).toInt()
        val colonEnd = ceil(start + textView.paint.measureText("$name: ")).toInt()
        val nameRegion = scanPixels(bitmap, start, 0, nameEnd.coerceAtMost(bitmap.width), bitmap.height)
        val afterName = scanPixels(bitmap, (nameEnd + 1).coerceAtMost(bitmap.width), 0, bitmap.width, bitmap.height)
        val messageRegion = scanPixels(bitmap, colonEnd.coerceAtMost(bitmap.width), 0, bitmap.width, bitmap.height)
        assertTrue("expected magenta glyph pixels inside '$name'", nameRegion.magenta > 10)
        assertTrue("expected background pixels around '$name' glyphs", nameRegion.matching(expectedBg) > 20)
        assertEquals("paint must not leak past '$name'", 0, afterName.magenta)
        assertTrue("message text after '$name: ' must be visible", messageRegion.differingFrom(expectedBg) > 20)
    }

    private fun buildPaintedRow(
        context: android.content.Context,
        name: String,
        suffix: String,
        drawable: Drawable,
        textColor: Int,
        rowBg: Int?,
    ): ChatMessageTextView {
        val builder = SpannableStringBuilder(name + suffix).apply {
            setSpan(ForegroundColorSpan(textColor), 0, name.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(NamePaintImageSpan(name, null, drawable), 0, name.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return ChatMessageTextView(context).apply {
            textSize = 14f
            setTextColor(textColor)
            setPadding(8, 6, 8, 6)
            rowBg?.let(::setBackgroundColor)
            text = builder
        }
    }

    private fun wrap(view: View, baseBg: Int): FrameLayout = FrameLayout(view.context).apply {
        setBackgroundColor(baseBg)
        addView(view, FrameLayout.LayoutParams(360, FrameLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun layoutAndRender(view: View, width: Int, transparent: Boolean = false): Bitmap {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        view.layout(0, 0, width, view.measuredHeight)
        return renderOnly(view, transparent)
    }

    private fun renderOnly(view: View, transparent: Boolean = false): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        if (transparent) bitmap.eraseColor(Color.TRANSPARENT)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun solidBitmapDrawable(width: Int, height: Int, color: Int): BitmapDrawable {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        return BitmapDrawable(darkContext.resources, bitmap)
    }

    private fun scanPixels(bitmap: Bitmap, left: Int, top: Int, right: Int, bottom: Int): PixelStats {
        val stats = PixelStats()
        for (y in top.coerceAtLeast(0) until bottom.coerceAtMost(bitmap.height)) {
            for (x in left.coerceAtLeast(0) until right.coerceAtMost(bitmap.width)) {
                val pixel = bitmap.getPixel(x, y)
                val a = Color.alpha(pixel)
                val r = Color.red(pixel)
                val g = Color.green(pixel)
                val b = Color.blue(pixel)
                if (a == 0) stats.transparent++
                if (a == 255) stats.opaque++
                if (a > 0 && r > 180 && g < 80 && b > 180) {
                    stats.magenta++
                    if (a in 1..200) stats.semitransparentMagenta++
                }
                if (a > 0 && r < 80 && g > 180 && b > 180) stats.cyan++
                if (a > 0 && r > 180 && g > 180 && b < 80) stats.yellow++
                stats.pixels.add(pixel)
            }
        }
        return stats
    }

    private class BackgroundCase(
        val previewName: String,
        val context: android.content.Context,
        val baseBg: Int,
        val rowBg: Int?,
        val textColor: Int,
    )

    private class PixelStats {
        var magenta = 0
        var semitransparentMagenta = 0
        var cyan = 0
        var yellow = 0
        var transparent = 0
        var opaque = 0
        val pixels = ArrayList<Int>()

        fun matching(color: Int, tolerance: Int = 6): Int = pixels.count { closeTo(it, color, tolerance) }
        fun differingFrom(color: Int, tolerance: Int = 18): Int = pixels.count { !closeTo(it, color, tolerance) }

        private fun closeTo(a: Int, b: Int, tol: Int): Boolean =
            abs(Color.alpha(a) - Color.alpha(b)) <= tol &&
                abs(Color.red(a) - Color.red(b)) <= tol &&
                abs(Color.green(a) - Color.green(b)) <= tol &&
                abs(Color.blue(a) - Color.blue(b)) <= tol
    }

    private class FrameSwitchingDrawable(
        private val width: Int,
        private val height: Int,
        var frameColor: Int,
    ) : Drawable() {
        private val paint = Paint()
        override fun getIntrinsicWidth(): Int = width
        override fun getIntrinsicHeight(): Int = height
        override fun draw(canvas: Canvas) {
            paint.color = frameColor
            canvas.drawRect(bounds, paint)
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class SplitHalfDrawable(
        private val width: Int,
        private val height: Int,
        private val leftColor: Int,
        private val rightColor: Int,
    ) : Drawable() {
        private val paint = Paint()
        override fun getIntrinsicWidth(): Int = width
        override fun getIntrinsicHeight(): Int = height
        override fun draw(canvas: Canvas) {
            val mid = (bounds.left + bounds.right) / 2
            paint.color = leftColor
            canvas.drawRect(bounds.left.toFloat(), bounds.top.toFloat(), mid.toFloat(), bounds.bottom.toFloat(), paint)
            paint.color = rightColor
            canvas.drawRect(mid.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat(), paint)
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private class BoundsRecordingDrawable(
        private val width: Int,
        private val height: Int,
        private val drawableColor: Int,
    ) : Drawable() {
        private val paint = Paint().apply { color = drawableColor }
        var lastBounds: Rect? = null
        override fun getIntrinsicWidth(): Int = width
        override fun getIntrinsicHeight(): Int = height
        override fun draw(canvas: Canvas) {
            lastBounds = Rect(bounds)
            canvas.drawRect(bounds, paint)
        }
        override fun setAlpha(alpha: Int) { paint.alpha = alpha }
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
