package com.github.andreyasadchy.xtra.ui.main

import android.content.SharedPreferences
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.util.C

/** Account storage is outside the importable settings. No inference from older, ownerless rows. */
internal class TvResumeStore(private val accounts: SharedPreferences) {
    val owner: String
        get() = accounts.getString(C.USER_ID, null)?.takeIf { it.isNotBlank() } ?: TvResumeMarker.GUEST

    fun current(): TvResumeMarker? =
        TvResumeMarker.decode(accounts.getString(KEY, null), owner)

    /**
     * The fragment persists its owner and video ID, then reads the latest matching local
     * checkpoint on a new start (including process recreation). No shared Room fallback.
     */
    fun automaticPosition(openedBy: String?, videoId: String?, durationSeconds: Int): Long? =
        current()?.takeIf { it.owner == openedBy && it.accepts(videoId, durationSeconds) }?.positionMs

    fun save(openedBy: String?, id: Long, durationSeconds: Int, positionMs: Long, eligible: Boolean) {
        if (openedBy == null || openedBy != owner) return
        val candidate = TvResumeMarker(openedBy, id, durationSeconds, positionMs)
        if (eligible && id > 0L && candidate.unfinished()) {
            accounts.edit { putString(KEY, candidate.encode()) }
        } else if (current()?.videoId == id) {
            clear()
        }
    }

    fun clear() = accounts.edit { remove(KEY) }

    companion object {
        // Keep only the active account's checkpoint, even if sign-in changes while
        // MainActivity is paused or destroyed.
        private val accountListener = SharedPreferences.OnSharedPreferenceChangeListener { accounts, key ->
            if (key == C.USER_ID || key == null) dropForeignMarker(accounts)
        }

        fun watchAccount(accounts: SharedPreferences) {
            accounts.registerOnSharedPreferenceChangeListener(accountListener)
            dropForeignMarker(accounts)
        }

        private fun dropForeignMarker(accounts: SharedPreferences) {
            val store = TvResumeStore(accounts)
            if (accounts.contains(KEY) && store.current() == null) store.clear()
        }

        const val KEY = "tv_continue_watching"
        const val ARG_OWNER = "tv_resume_original_owner"
        const val ARG_USE_CHECKPOINT = "tv_resume_use_checkpoint"
        const val ARG_PREVIOUS_SOURCE = "tv_resume_previous_source_request"
        const val ARG_DURATION = "tv_resume_duration_seconds"

        // These player modes can reuse a retained service's position based on a bare
        // video ID. Keep the new shortcut exclusive to the guarded Media3 source path.
        fun supportsPlayer(settings: SharedPreferences): Boolean =
            settings.getString(C.PLAYER, "ExoPlayer") != "MediaPlayer" &&
                !settings.getBoolean(C.DEBUG_USE_CUSTOM_PLAYBACK_SERVICE, false)
    }
}
