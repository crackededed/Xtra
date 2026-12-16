package com.github.andreyasadchy.xtra.ui.main

import android.content.SharedPreferences
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.model.ui.Video
import com.github.andreyasadchy.xtra.util.C
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** TV rail only. Moving away cancels the lookup, including while its network call is unwinding. */
internal class TvContinueWatching(
    private val navigation: TvNavigationFocus,
    private val scope: CoroutineScope,
    private val accounts: SharedPreferences,
    private val settings: SharedPreferences,
    private val canOpen: () -> Boolean,
    private val position: (Long) -> Flow<Long?>,
    private val fetch: suspend (Long) -> Video?,
    private val open: (Video) -> Unit,
) : DefaultLifecycleObserver {
    private val store = TvResumeStore(accounts)
    private var observing: Job? = null
    private var lookup: Job? = null
    private var request = 0L
    private var resumed = false
    private val button = navigation.installResumeAction()
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == C.USER_ID || key == C.PLAYER_USE_VIDEOPOSITIONS || key == TvResumeStore.KEY || key == null) {
            scope.launch { refresh() }
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        resumed = true
        accounts.registerOnSharedPreferenceChangeListener(listener)
        settings.registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    override fun onPause(owner: LifecycleOwner) {
        resumed = false
        accounts.unregisterOnSharedPreferenceChangeListener(listener)
        settings.unregisterOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    private fun current(): TvResumeMarker? {
        if (!resumed || !canOpen() || !settings.getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) return null
        return store.current()
    }

    fun refresh() {
        observing?.cancel()
        hide()
        val marker = current() ?: return
        observing = scope.launch {
            position(marker.videoId).distinctUntilChanged().collect { saved ->
                if (marker == current() && marker.unfinished(saved)) {
                    button.setOnClickListener { resume(marker) }
                    button.setOnFocusChangeListener { _, focused -> if (!focused) lookup?.cancel() }
                    button.isVisible = true
                } else hide()
            }
        }
    }

    private fun hide() {
        lookup?.cancel()
        if (button.hasFocus()) navigation.focusNavigation()
        button.isVisible = false
        button.setOnClickListener(null)
    }

    private fun resume(marker: TvResumeMarker) {
        if (lookup?.isActive == true || marker != current()) return
        val currentRequest = ++request
        lookup = scope.launch {
            button.setText(R.string.loading)
            try {
                val video = try {
                    fetch(marker.videoId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
                ensureActive()
                val saved = position(marker.videoId).first()
                ensureActive()
                if (marker != current() || !button.hasFocus()) return@launch
                if (video != null && marker.accepts(video.id, saved, video.durationSeconds)) {
                    open(video)
                } else {
                    Toast.makeText(button.context, R.string.tv_resume_failed, Toast.LENGTH_SHORT).show()
                }
            } finally {
                if (currentRequest == request) button.setText(R.string.resume)
            }
        }
    }
}
