package com.github.andreyasadchy.xtra.ui.main

/** One local checkpoint, never a copy of the title, thumbnail or playback URL. */
internal data class TvResumeMarker(
    val owner: String,
    val videoId: Long,
    val durationSeconds: Int,
    val positionMs: Long,
) {
    fun encode(): String = "$owner:$videoId:$durationSeconds:$positionMs"

    fun unfinished(duration: Int = durationSeconds): Boolean =
        positionMs > 0 && positionMs < duration * 1000L

    fun accepts(returnedId: String?, freshDuration: Int?): Boolean =
        returnedId == videoId.toString() && unfinished(freshDuration?.takeIf { it > 0 } ?: durationSeconds)

    companion object {
        const val GUEST = "guest"

        fun decode(raw: String?, currentOwner: String): TvResumeMarker? {
            val fields = raw?.split(':', limit = 4) ?: return null
            // The previous draft stored an ID without its position or proof of ownership.
            // Never fill in that position from the shared video_positions table.
            if (fields.size != 4 || fields[0] != currentOwner) return null
            if (currentOwner != GUEST && currentOwner.toLongOrNull()?.let { it > 0 } != true) return null
            val id = fields[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
            val duration = fields[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val position = fields[3].toLongOrNull() ?: return null
            return TvResumeMarker(currentOwner, id, duration, position).takeIf { it.unfinished() }
        }
    }
}
