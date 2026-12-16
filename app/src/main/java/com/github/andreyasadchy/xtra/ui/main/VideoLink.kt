package com.github.andreyasadchy.xtra.ui.main

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val videoTimestamp = Regex("(?:(\\d{1,6})h)?(?:(\\d{1,8})m)?(?:(\\d{1,10})s)?")

/** No timestamp means use saved progress. Explicit zero means start from the beginning. */
internal data class VideoLink(val id: String, val offsetMs: Long?)

internal fun parseVideoLink(url: String): VideoLink? {
    val link = url.toHttpUrlOrNull() ?: return null
    if (link.host != "twitch.tv" && !link.host.endsWith(".twitch.tv")) return null
    val path = link.pathSegments.dropLastWhile { it.isEmpty() }
    if (path.size != 2 || path.first() != "videos") return null
    val id = path.last().takeIf { it.length in 1..32 && it.all { c -> c in '0'..'9' } } ?: return null
    return VideoLink(id, videoTimestampMs(link.queryParameter("t")))
}

private fun videoTimestampMs(value: String?): Long? {
    if (value.isNullOrBlank()) return null
    val seconds = if (value.all { it in '0'..'9' }) {
        value.toLongOrNull() ?: return null
    } else {
        val (h, m, s) = videoTimestamp.matchEntire(value)?.destructured ?: return null
        (h.toLongOrNull() ?: 0L) * 3600 + (m.toLongOrNull() ?: 0L) * 60 + (s.toLongOrNull() ?: 0L)
    }
    return seconds.takeIf { it <= Int.MAX_VALUE }?.times(1_000L)
}
