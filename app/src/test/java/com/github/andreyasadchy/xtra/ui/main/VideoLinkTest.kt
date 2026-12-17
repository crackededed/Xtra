package com.github.andreyasadchy.xtra.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoLinkTest {
    private val video = "https://www.twitch.tv/videos/123456"

    private fun videoLinkOffsetMs(url: String) = requireNotNull(parseVideoLink(url)).offsetMs

    @Test fun `path excludes a trailing slash query or fragment and rejects unrelated domains`() {
        assertEquals(VideoLink("123456", 0L), parseVideoLink("$video/?t=0"))
        assertEquals(VideoLink("123456", null), parseVideoLink("$video#x"))
        assertEquals(VideoLink("123", 60_000L), parseVideoLink("https://twitch.tv/videos/123?t=1m"))
        assertNull(parseVideoLink("https://nottwitch.tv/videos/123"))
        assertNull(parseVideoLink("https://twitch.tv.example.org/videos/123"))
        assertNull(parseVideoLink("https://example.org/?return=https://twitch.tv/videos/123"))
        assertNull(parseVideoLink("https://www.twitch.tv/videos/not-a-number"))
        assertNull(parseVideoLink("https://www.twitch.tv/videos/123/other"))
    }

    @Test fun `plain links and share tags preserve saved progress`() {
        assertNull(videoLinkOffsetMs(video))
        assertNull(videoLinkOffsetMs("$video?tt_medium=share"))
        assertNull(videoLinkOffsetMs("$video#?t=10m"))
    }

    @Test fun `explicit timestamps include zero and can follow share tags`() {
        assertEquals(0L, videoLinkOffsetMs("$video?t=0s"))
        assertEquals(0L, videoLinkOffsetMs("$video?t=0"))
        assertEquals(90_000L, videoLinkOffsetMs("$video?t=90"))
        assertEquals(3_723_000L, videoLinkOffsetMs("$video?tt_medium=share&t=1h02m03s&tt_content=vod"))
        assertEquals(120_000L, videoLinkOffsetMs("$video?t=2m#fragment"))
    }

    @Test fun `invalid or overflowing timestamps never overwrite local progress with zero`() {
        for (invalid in listOf("", "not-a-time", "-1s", "4m2", "999999h", "99999999999999999999999")) {
            assertNull(videoLinkOffsetMs("$video?t=$invalid"))
        }
    }
}
