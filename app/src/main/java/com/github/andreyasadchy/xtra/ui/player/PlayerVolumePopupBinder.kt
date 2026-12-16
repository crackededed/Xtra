package com.github.andreyasadchy.xtra.ui.player

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerVolumeOverlayBinding
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import com.google.android.material.slider.Slider
import kotlin.math.roundToInt

/** Owns the stream-volume controls while they are attached to the player popup host. */
internal class PlayerVolumePopupBinder(
    private val context: Context,
    private val binding: LayoutPlayerVolumeOverlayBinding,
    private val state: PlayerVolumeOverlayState,
    initialValue: Float,
    private val dismissDelayMs: Long,
    private val onVolumeChanged: (Float) -> Unit,
    private val onDismissRequested: () -> Unit,
) {
    private var percent = PlayerVolumeOverlayState.percent(initialValue)
    private var trackingTouch = false
    private var unsavedTouch = false
    private var deferredPlaybackPercent: Int? = null
    private val dismissRunnable = Runnable(onDismissRequested)

    private val changeListener = Slider.OnChangeListener { _, value, fromUser ->
        if (fromUser) {
            // D-pad, keyboard and accessibility actions have no touch-stop callback.
            applyUserChoice(value.roundToInt(), persist = !trackingTouch)
        }
    }

    private val touchListener = object : Slider.OnSliderTouchListener {
        override fun onStartTrackingTouch(slider: Slider) {
            trackingTouch = true
            binding.root.removeCallbacks(dismissRunnable)
        }

        override fun onStopTrackingTouch(slider: Slider) {
            trackingTouch = false
            if (unsavedTouch) savePercent()
            deferredPlaybackPercent?.let(::setPlaybackPercent)
            deferredPlaybackPercent = null
            onRemoteInteraction()
        }
    }

    fun bind() {
        state.remember(percent)
        applyTheme()
        binding.volumeOverlaySlider.addOnChangeListener(changeListener)
        binding.volumeOverlaySlider.addOnSliderTouchListener(touchListener)
        binding.volumeOverlayMute.setOnClickListener {
            applyUserChoice(state.targetAfterToggle(percent), persist = true)
        }
        render()
        onRemoteInteraction()
    }

    private fun applyUserChoice(value: Int, persist: Boolean) {
        val next = value.coerceIn(0, 100)
        // Material Slider snaps on ACTION_UP before onStopTrackingTouch; a no-op
        // lift at the same value must not wipe a deferred player-driven update.
        if (trackingTouch && next == percent) return
        percent = next
        deferredPlaybackPercent = null
        state.remember(percent)
        if (persist) savePercent() else unsavedTouch = true
        onVolumeChanged(percent / 100f)
        render()
        onRemoteInteraction()
    }

    private fun savePercent() {
        context.prefs().edit { putInt(C.PLAYER_VOLUME, percent) }
        unsavedTouch = false
    }

    // Player-driven changes (such as temporary silencing) are not user settings.
    // They must not restart the dismiss timer or pull a slider out from under a finger.
    fun setPlaybackPercent(value: Int) {
        if (trackingTouch) {
            deferredPlaybackPercent = value
            return
        }
        if (percent == value) return
        percent = value
        state.remember(percent)
        render()
    }

    fun dispose() {
        // Removal can interrupt a drag before Material sends its stop callback.
        if (unsavedTouch) savePercent()
        binding.root.removeCallbacks(dismissRunnable)
        binding.volumeOverlaySlider.removeOnChangeListener(changeListener)
        binding.volumeOverlaySlider.removeOnSliderTouchListener(touchListener)
        binding.volumeOverlayMute.setOnClickListener(null)
    }

    fun onRemoteInteraction() {
        binding.root.removeCallbacks(dismissRunnable)
        if (!trackingTouch) binding.root.postDelayed(dismissRunnable, dismissDelayMs)
    }

    private fun render() {
        binding.volumeOverlaySlider.value = percent.toFloat()
        binding.volumeOverlayPercent.text = "$percent%"
        binding.volumeOverlayMute.setImageResource(PlayerGestureFeedbackState.volumeIcon(percent))
        binding.volumeOverlayMute.contentDescription = context.getString(
            if (percent == 0) R.string.unmute_stream else R.string.mute_stream,
        )
    }

    private fun applyTheme() {
        val colors = PlayerPanelTheme.resolve(context)
        val density = context.resources.displayMetrics.density
        binding.volumeOverlayCard.apply {
            setCardBackgroundColor(colors.panel)
            strokeWidth = density.toInt().coerceAtLeast(1)
            setStrokeColor(colors.panelStroke)
        }
        binding.volumeOverlayTitle.setTextColor(colors.onPanel)
        binding.volumeOverlayPercent.setTextColor(colors.onPanel)
        binding.volumeOverlayMute.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(colors.controlFill)
        }
        binding.volumeOverlayMute.imageTintList = ColorStateList.valueOf(colors.onPanel)
        binding.volumeOverlaySlider.thumbTintList = ColorStateList.valueOf(colors.sliderActive)
        binding.volumeOverlaySlider.trackActiveTintList = ColorStateList.valueOf(colors.sliderActive)
        binding.volumeOverlaySlider.trackInactiveTintList = ColorStateList.valueOf(colors.sliderInactive)
        binding.volumeOverlaySlider.haloTintList = ColorStateList.valueOf(Color.TRANSPARENT)
    }
}
