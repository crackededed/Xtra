package com.github.andreyasadchy.xtra.ui.player

import androidx.media3.common.Player

/**
 * Whether the playlist being played is still being added to, or null when the player can't say:
 * nothing is loaded yet, or a Cast receiver plays it and only reports a duration.
 */
internal fun Player?.isPlaylistGrowing(remote: Boolean): Boolean? =
    if (this == null || remote || currentTimeline.isEmpty) null else isCurrentMediaItemDynamic
