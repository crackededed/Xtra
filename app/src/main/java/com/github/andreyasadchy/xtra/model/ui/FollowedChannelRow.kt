package com.github.andreyasadchy.xtra.model.ui

data class FollowedChannelRow(val channel: User, val pinned: Boolean = false)

/** Pins stay at the top even if the corresponding follow arrives on a later page. */
internal fun placeFollowedChannelPins(
    channels: List<User>,
    pins: List<User>,
    firstPage: Boolean,
): List<FollowedChannelRow> {
    val pinIds = pins.mapNotNullTo(hashSetOf()) { it.id }
    val unpinned = channels.filterNot { it.id in pinIds }.map { FollowedChannelRow(it) }
    if (!firstPage || pins.isEmpty()) return unpinned
    val channelsById = channels.associateBy { it.id }
    return pins.map { pin -> FollowedChannelRow(channelsById[pin.id] ?: pin, pinned = true) } + unpinned
}
