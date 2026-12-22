package com.github.andreyasadchy.xtra.ui.view

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import com.github.andreyasadchy.xtra.model.MutedSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [28], qualifiers = "mdpi")
class VodTimeBarTest {

    // 1000 px of track between 8 px insets, so 1 px is 1 s of a 1000 s video.
    private val bar = VodTimeBar(RuntimeEnvironment.getApplication()).apply {
        setDuration(1_000_000)
        measure(
            View.MeasureSpec.makeMeasureSpec(1016, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(26, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, 1016, 26)
    }

    private fun draw(): Bitmap = Bitmap.createBitmap(1016, 26, Bitmap.Config.ARGB_8888).also { bar.draw(Canvas(it)) }

    private fun Bitmap.at(second: Int) = getPixel(8 + second, 13)

    @Test
    fun `muted part is red and the rest of the bar is not`() {
        bar.setMutedSegments(listOf(MutedSegment(300_000, 480_000)))
        val image = draw()
        assertEquals(VodTimeBar.MUTED_COLOR, image.at(301))
        assertEquals(VodTimeBar.MUTED_COLOR, image.at(478))
        assertNotEquals(VodTimeBar.MUTED_COLOR, image.at(298))
        assertNotEquals(VodTimeBar.MUTED_COLOR, image.at(482))
    }

    @Test
    fun `red stays inside the height of the bar`() {
        bar.setMutedSegments(listOf(MutedSegment(300_000, 480_000)))
        val image = draw()
        val red = (0 until 26).filter { image.getPixel(400, it) == VodTimeBar.MUTED_COLOR }
        assertEquals(listOf(11, 12, 13, 14), red)
    }

    @Test
    fun `scrubber stays visible over a muted part that was played`() {
        bar.setMutedSegments(listOf(MutedSegment(300_000, 480_000)))
        bar.setPosition(400_000)
        val image = draw()
        assertEquals(VodTimeBar.MUTED_COLOR, image.at(350))
        assertEquals(VodTimeBar.MUTED_COLOR, image.at(450))
        assertEquals(0xFFFFFFFF.toInt(), image.at(400))
    }

    @Test
    fun `bar without muted parts or duration has no red`() {
        fun redPixels() = draw().let { image -> (0 until 1016).count { image.getPixel(it, 13) == VodTimeBar.MUTED_COLOR } }
        assertEquals(0, redPixels())
        bar.setMutedSegments(listOf(MutedSegment(300_000, 480_000)))
        assertTrue(redPixels() > 0)
        bar.setDuration(0)
        assertEquals(0, redPixels())
        bar.setDuration(1_000_000)
        bar.setMutedSegments(emptyList())
        assertEquals(0, redPixels())
    }

    @Test
    fun `mark bounds clamp to the video and keep short parts visible`() {
        assertEquals(900f to 1000f, VodTimeBar.markBounds(MutedSegment(90_000, 500_000), 100_000, 0f, 1000f, 2f))
        assertEquals(500f to 502f, VodTimeBar.markBounds(MutedSegment(50_000, 50_001), 100_000, 0f, 1000f, 2f))
        assertEquals(998f to 1000f, VodTimeBar.markBounds(MutedSegment(99_999, 100_000), 100_000, 0f, 1000f, 2f))
        assertNull(VodTimeBar.markBounds(MutedSegment(100_000, 110_000), 100_000, 0f, 1000f, 2f))
        assertNull(VodTimeBar.markBounds(MutedSegment(0, 1_000), 0, 0f, 1000f, 2f))
    }

    @Test
    fun `twitch parts are cleaned, sorted and merged`() {
        assertEquals(
            listOf(MutedSegment(0, 360_000), MutedSegment(7_020_000, 7_200_000)),
            MutedSegment.fromSeconds(listOf(7020 to 180, 180 to 180, 0 to 180, null to 180, 60 to null, 500 to 0, -5 to 10)),
        )
    }
}
