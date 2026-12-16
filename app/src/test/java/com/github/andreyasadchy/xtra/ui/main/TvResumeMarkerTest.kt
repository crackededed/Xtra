package com.github.andreyasadchy.xtra.ui.main

import org.junit.Assert.*
import org.junit.Test

class TvResumeMarkerTest {
    private val marker = TvResumeMarker("121", 321L, 300)

    @Test fun `pointer round trips but never reveals a different account or signed out session`() {
        assertEquals(marker, TvResumeMarker.decode(marker.encode(), "121"))
        assertNull(TvResumeMarker.decode(marker.encode(), "122"))
        assertNull(TvResumeMarker.decode(marker.encode(), TvResumeMarker.GUEST))
        val guest = marker.copy(owner = TvResumeMarker.GUEST)
        assertEquals(guest, TvResumeMarker.decode(guest.encode(), TvResumeMarker.GUEST))
        assertNull(TvResumeMarker.decode(guest.encode(), "121"))
    }

    @Test fun `missing malformed and invalid markers do not enable a button`() {
        listOf(null, "", "121", "121:1", "121:1:0", "121:1:-1", "121:0:1", "121:-1:2",
            "121:3:huge", "121:2:3:4", "121:12345678901234567890123:60").forEach {
            assertNull(it, TvResumeMarker.decode(it, "121"))
        }
        assertNull(TvResumeMarker.decode("invalid:123:60", "invalid"))
    }

    @Test fun `only positive unfinished positions qualify including the last millisecond`() {
        listOf(null, -1L, 0L, 300_000L, Long.MAX_VALUE).forEach { assertFalse(marker.unfinished(it)) }
        assertTrue(marker.unfinished(1L))
        assertTrue(marker.unfinished(299_999L))
        assertTrue(marker.copy(durationSeconds = Int.MAX_VALUE).unfinished(3_000_000_000L))
    }

    @Test fun `stale or missing response ID is rejected and refreshed duration must still permit resume`() {
        assertFalse(marker.accepts(null, 123L, 300))
        assertFalse(marker.accepts("123", 123L, 300))
        assertFalse(marker.accepts("321", null, 300))
        assertFalse(marker.accepts("321", 100_000L, 100))
        assertTrue(marker.accepts("321", 100_000L, 200))
        assertTrue(marker.accepts("321", 100_000L, null))
    }
}
