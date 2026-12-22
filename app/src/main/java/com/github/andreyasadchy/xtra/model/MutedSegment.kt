package com.github.andreyasadchy.xtra.model

/** Part of a VoD that Twitch muted, in milliseconds from the start of the recording. */
data class MutedSegment(val startMs: Long, val endMs: Long) {

    companion object {
        /** Builds sorted, non-overlapping parts from Twitch's `offset to duration` pairs in seconds. */
        fun fromSeconds(parts: List<Pair<Int?, Int?>>): List<MutedSegment> {
            val merged = mutableListOf<MutedSegment>()
            parts.mapNotNull { (offset, duration) ->
                if (offset == null || duration == null || offset < 0 || duration <= 0) return@mapNotNull null
                MutedSegment(offset * 1000L, (offset.toLong() + duration) * 1000L)
            }.sortedBy { it.startMs }.forEach { part ->
                val last = merged.lastOrNull()
                if (last != null && part.startMs <= last.endMs) {
                    merged[merged.lastIndex] = last.copy(endMs = maxOf(last.endMs, part.endMs))
                } else {
                    merged.add(part)
                }
            }
            return merged
        }
    }
}
