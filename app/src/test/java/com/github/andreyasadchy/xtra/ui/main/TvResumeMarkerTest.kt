package com.github.andreyasadchy.xtra.ui.main

import org.junit.Assert.*
import org.junit.Test

class TvResumeMarkerTest {
    private val marker = TvResumeMarker("121", 321L, 300, 100_000L)

    @Test fun `checkpoint round trips but never reveals a different account or signed out session`() {
        assertEquals(marker, TvResumeMarker.decode(marker.encode(), "121"))
        assertNull(TvResumeMarker.decode(marker.encode(), "122"))
        assertNull(TvResumeMarker.decode(marker.encode(), TvResumeMarker.GUEST))
        val guest = marker.copy(owner = TvResumeMarker.GUEST)
        assertEquals(guest, TvResumeMarker.decode(guest.encode(), TvResumeMarker.GUEST))
        assertNull(TvResumeMarker.decode(guest.encode(), "121"))
    }

    @Test fun `old id-only pointers malformed fields and invalid positions are rejected`() {
        listOf(null, "", "121", "121:1", "121:3:60", "121:1:0:1", "121:1:-1:1", "121:0:1:1",
            "121:-1:2:1", "121:3:huge:1", "121:2:3:4:5", "121:12345678901234567890123:60:1",
            "121:1:60:0", "121:1:60:-1", "121:1:60:60000", "121:1:60:9223372036854775807").forEach {
            assertNull(it, TvResumeMarker.decode(it, "121"))
        }
        assertNull(TvResumeMarker.decode("invalid:123:60:123", "invalid"))
    }

    @Test fun `positive unfinished positions qualify including the last millisecond`() {
        listOf(-1L, 0L, 300_000L, Long.MAX_VALUE).forEach {
            assertFalse(marker.copy(positionMs = it).unfinished())
        }
        assertTrue(marker.copy(positionMs = 1L).unfinished())
        assertTrue(marker.copy(positionMs = 299_999L).unfinished())
        assertTrue(marker.copy(durationSeconds = Int.MAX_VALUE, positionMs = 3_000_000_000L).unfinished())
    }

    @Test fun `stale or missing response ID is rejected and refreshed duration must still permit resume`() {
        assertFalse(marker.accepts(null, 300))
        assertFalse(marker.accepts("123", 300))
        assertFalse(marker.accepts("321", 100))
        assertTrue(marker.accepts("321", 200))
        assertTrue(marker.accepts("321", null))
        assertTrue(marker.accepts("321", 0))
    }
}
