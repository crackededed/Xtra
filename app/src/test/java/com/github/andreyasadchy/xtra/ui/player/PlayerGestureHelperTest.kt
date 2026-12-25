package com.github.andreyasadchy.xtra.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock

class PlayerGestureHelperTest {

    private val helper = PlayerGestureHelper(mock())

    @Test
    fun `formatDuration formats seconds correctly`() {
        assertEquals("0:45", helper.formatDuration(45_000))
    }

    @Test
    fun `formatDuration formats minutes and seconds correctly`() {
        assertEquals("5:30", helper.formatDuration(330_000))
    }

    @Test
    fun `formatDuration formats hours correctly`() {
        assertEquals("1:23:45", helper.formatDuration(5_025_000))
    }

    @Test
    fun `formatDuration handles zero`() {
        assertEquals("0:00", helper.formatDuration(0))
    }
}
