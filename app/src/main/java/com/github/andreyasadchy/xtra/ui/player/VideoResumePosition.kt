package com.github.andreyasadchy.xtra.ui.player

/** A retained source is reusable by a scoped request only if it was already accepted for this screen. */
internal fun mustReseedTvSource(expectedSource: String?, retainedSource: String?): Boolean =
    expectedSource.isNullOrBlank() || expectedSource != retainedSource

/** A newly scoped TV start must not inherit a retained source merely by matching its video ID. */
internal inline fun videoSourceStartPosition(
    checkpointMs: Long?,
    continuesCurrent: Boolean,
    retainedPosition: () -> Long,
    requestedPosition: () -> Long,
): Long = checkpointMs ?: if (continuesCurrent) retainedPosition() else requestedPosition()

/** Apply only to automatic resume, never an explicit timestamp or an active session. */
internal fun videoResumePosition(savedPositionMs: Long?, durationMs: Long?): Long {
    val position = savedPositionMs ?: 0L
    return if (durationMs != null && durationMs > 0L && position >= durationMs) 0L else position
}

/** Processing VoDs can grow beyond their advertised duration. Cached bookmark art
 * and absent art cannot establish completion either, so preserve their position. */
internal fun networkVideoResumePosition(savedPositionMs: Long?, durationMs: Long?, thumbnailUrl: String?): Long {
    val hasFinalThumbnail = thumbnailUrl != null &&
            (thumbnailUrl.startsWith("https://") || thumbnailUrl.startsWith("http://")) &&
            !thumbnailUrl.startsWith("https://vod-secure.twitch.tv/_404/404_processing")
    return videoResumePosition(savedPositionMs, durationMs.takeIf { hasFinalThumbnail })
}
