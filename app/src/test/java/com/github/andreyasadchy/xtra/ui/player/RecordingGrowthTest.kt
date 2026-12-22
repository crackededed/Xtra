package com.github.andreyasadchy.xtra.ui.player

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class RecordingGrowthTest {

    private fun player(loaded: Boolean, dynamic: Boolean): Player {
        val timeline = mock<Timeline>()
        whenever(timeline.isEmpty).thenReturn(!loaded)
        return mock<Player>().also {
            whenever(it.currentTimeline).thenReturn(timeline)
            whenever(it.isCurrentMediaItemDynamic).thenReturn(dynamic)
        }
    }

    @Test fun `the playlist decides once it is loaded`() {
        assertEquals(true, player(loaded = true, dynamic = true).isPlaylistGrowing(remote = false))
        assertEquals(false, player(loaded = true, dynamic = false).isPlaylistGrowing(remote = false))
    }

    @Test fun `without a playlist to read there is no answer`() {
        assertNull(null.isPlaylistGrowing(remote = false))
        assertNull(player(loaded = false, dynamic = false).isPlaylistGrowing(remote = false))
        assertNull(player(loaded = true, dynamic = false).isPlaylistGrowing(remote = true))
    }
}
