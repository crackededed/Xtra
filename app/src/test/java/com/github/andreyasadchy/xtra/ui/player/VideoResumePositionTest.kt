package com.github.andreyasadchy.xtra.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoResumePositionTest {
    @Test fun `TV start may continue only its exact retained request`() {
        assertTrue(mustReseedTvSource(null, "old-source"))
        assertTrue(mustReseedTvSource("", ""))
        assertTrue(mustReseedTvSource("new-source", "old-source"))
        assertTrue(mustReseedTvSource("new-source", null))
        assertFalse(mustReseedTvSource("same-request", "same-request"))
    }

    @Test fun `validated TV seed wins over same-ID retained position without reading it`() {
        assertEquals(7_000L, videoSourceStartPosition(7_000L, true,
            { error("must not read the previous owner's player position") }, { 45_000L }))
        assertEquals(45_000L, videoSourceStartPosition(null, true, { 45_000L }, { 0L }))
        assertEquals(8_000L, videoSourceStartPosition(null, false, { error("different video") }, { 8_000L }))
    }

    @Test fun `completed and overrun positions restart exactly at zero`() {
        assertEquals(0L, videoResumePosition(60_000L, 60_000L))
        assertEquals(0L, videoResumePosition(60_001L, 60_000L))
    }

    @Test fun `unfinished videos retain even the last millisecond`() {
        assertEquals(59_999L, videoResumePosition(59_999L, 60_000L))
        assertEquals(0L, videoResumePosition(null, 60_000L))
        assertEquals(0L, videoResumePosition(0L, 60_000L))
    }

    @Test fun `unknown zero and invalid durations never infer completion`() {
        for (duration in listOf(null, 0L, -1L, Long.MIN_VALUE)) {
            assertEquals(60_000L, videoResumePosition(60_000L, duration))
        }
    }

    @Test fun `long recordings use long millisecond arithmetic`() {
        val duration = Int.MAX_VALUE.toLong() * 1000L
        assertEquals(duration - 1, videoResumePosition(duration - 1, duration))
        assertEquals(0L, videoResumePosition(duration, duration))
    }
}
