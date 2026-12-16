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

    fun save(openedBy: String?, id: Long, durationSeconds: Int, positionMs: Long, eligible: Boolean) {
        if (openedBy == null || openedBy != owner) return
        val candidate = TvResumeMarker(openedBy, id, durationSeconds)
        if (eligible && id > 0L && candidate.unfinished(positionMs)) {
            accounts.edit { putString(KEY, candidate.encode()) }
        } else if (current()?.videoId == id) {
            clear()
        }
    }

    fun clear() = accounts.edit { remove(KEY) }

    companion object {
        // The global positions table has no owner. Invalidate the pointer even if sign-in
        // changes while MainActivity is paused or destroyed and the same user returns.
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
    }
}
