package com.github.andreyasadchy.xtra.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VodResumeInteractionTest {
    @Test fun `TV popup can outlive its lead but must not seek backward`() {
        val start = 100_000L
        val target = requireNotNull(VodResumePolicy.promptTargetMs(115L, start, 600_000L, false, false, false))
        assertEquals(115_000L, target)
        assertTrue(VodResumePolicy.isStillAhead(target, start + 1_000L))
        assertFalse(VodResumePolicy.isStillAhead(target, target))
        assertFalse(VodResumePolicy.isStillAhead(target, start + VodResumePolicy.TV_POPUP_INACTIVITY_TIMEOUT_MS - 1))
    }

    @Test fun `a touch prompt cannot undo a seek or trust unavailable playback`() {
        assertFalse(VodResumePolicy.isStillAhead(115_000L, 300_000L))
        assertFalse(VodResumePolicy.isStillAhead(115_000L, null))
        assertFalse(VodResumePolicy.isStillAhead(115_000L, -1L))
    }

    @Test fun `restored baseline alone never permits an update while the fresh read is unavailable`() {
        for (trigger in VodResumeWriteTrigger.entries) {
            assertFalse(VodResumePolicy.shouldDispatchWrite(false, 300L, 100L, trigger, 0L, 60_000L))
            assertFalse(VodResumePolicy.shouldDispatchWrite(true, 300L, 600L, trigger, 0L, 60_000L))
            assertTrue(VodResumePolicy.shouldDispatchWrite(true, 610L, 600L, trigger, 0L, 60_000L))
        }
    }
}
