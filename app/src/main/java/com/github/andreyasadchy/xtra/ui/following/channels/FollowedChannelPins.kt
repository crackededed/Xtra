package com.github.andreyasadchy.xtra.ui.following.channels

import android.content.SharedPreferences
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.model.ui.User
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Local shortcuts, stored separately from account follows and viewing statistics. */
internal class FollowedChannelPins(private val preferences: SharedPreferences, accountId: String?) {
    private val key = "following_pins_${accountId?.let { "account_$it" } ?: "local"}"

    fun read(): List<User> {
        val saved = preferences.getString(key, null) ?: return emptyList()
        val entries = try {
            JSONArray(saved)
        } catch (_: JSONException) {
            return emptyList()
        }
        return (0 until entries.length()).mapNotNull { index ->
            val item = entries.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            User(
                id = id,
                login = item.optString("login").takeIf { it.isNotBlank() },
                name = item.optString("name").takeIf { it.isNotBlank() },
                profileImageURL = item.optString("image").takeIf { it.isNotBlank() },
            )
        }.distinctBy { it.id }
    }

    fun write(channels: List<User>) {
        val entries = JSONArray()
        for (channel in channels) {
            entries.put(JSONObject().apply {
                put("id", channel.id)
                put("login", channel.login)
                put("name", channel.name)
                put("image", channel.profileImageURL)
            })
        }
        preferences.edit { putString(key, entries.toString()) }
    }
}
