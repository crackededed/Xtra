package com.github.andreyasadchy.xtra.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerVolumeOverlayStateTest {

    @Test
    fun `every slider step survives playback and mute round trips`() {
        val state = PlayerVolumeOverlayState()
        for (percent in 1..100) {
            val current = PlayerVolumeOverlayState.percent(percent / 100f)
            assertEquals(percent, current)
            assertEquals(0, state.targetAfterToggle(current))
            assertEquals(percent, state.targetAfterToggle(0))
        }
    }

    @Test
    fun `only zero or lower is muted and positive playback clamps at full volume`() {
        assertEquals(0, PlayerVolumeOverlayState.percent(-0.2f))
        assertEquals(0, PlayerVolumeOverlayState.percent(0f))
        assertEquals(1, PlayerVolumeOverlayState.percent(0.001f))
        assertEquals(49, PlayerVolumeOverlayState.percent(0.49f))
        assertEquals(50, PlayerVolumeOverlayState.percent(0.5f))
        assertEquals(100, PlayerVolumeOverlayState.percent(1.2f))
    }

    @Test
    fun `first mute restores the volume observed when the overlay opened`() {
        val state = PlayerVolumeOverlayState()

        state.remember(25)

        assertEquals(0, state.targetAfterToggle(25))
        assertEquals(25, state.targetAfterToggle(0))
    }

    @Test
    fun `slider changes replace the remembered non-zero volume`() {
        val state = PlayerVolumeOverlayState()

        state.remember(40)
        state.remember(65)

        assertEquals(0, state.targetAfterToggle(65))
        assertEquals(65, state.targetAfterToggle(0))
    }

    @Test
    fun `zero does not overwrite the remembered volume`() {
        val state = PlayerVolumeOverlayState(initialNonZeroPercent = 30)

        state.remember(0)

        assertEquals(30, state.targetAfterToggle(0))
    }
}
