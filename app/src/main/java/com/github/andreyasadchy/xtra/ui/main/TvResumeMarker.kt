package com.github.andreyasadchy.xtra.ui.main

/** One local pointer, never a copy of the position, title, thumbnail or playback URL. */
internal data class TvResumeMarker(val owner: String, val videoId: Long, val durationSeconds: Int) {
    fun encode(): String = "$owner:$videoId:$durationSeconds"

    fun unfinished(positionMs: Long?, duration: Int = durationSeconds): Boolean =
        positionMs != null && positionMs > 0 && positionMs < duration * 1000L

    fun accepts(returnedId: String?, positionMs: Long?, freshDuration: Int?): Boolean =
        returnedId == videoId.toString() && unfinished(positionMs, freshDuration ?: durationSeconds)

    companion object {
        const val GUEST = "guest"

        fun decode(raw: String?, currentOwner: String): TvResumeMarker? {
            val fields = raw?.split(':', limit = 3) ?: return null
            if (fields.size != 3 || fields[0] != currentOwner) return null
            if (currentOwner != GUEST && currentOwner.toLongOrNull()?.let { it > 0 } != true) return null
            val id = fields[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
            val duration = fields[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return TvResumeMarker(currentOwner, id, duration)
        }
    }
}
