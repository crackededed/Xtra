package com.github.andreyasadchy.xtra.model.ui

/** A Drops campaign the viewer has started, as listed in their Twitch inventory. */
data class DropCampaign(
    val id: String,
    val name: String,
    val gameName: String?,
    val imageUrl: String?,
    val endsAt: Long?,
    /** Where to link the game account. Null when it is already linked or Twitch gave no web address. */
    val linkUrl: String?,
    val drops: List<Drop>,
) {
    /** A reward is earned and not claimed, even if claiming it needs a linked account first. */
    val waiting: Boolean get() = drops.any { it.earned }

    fun ended(now: Long): Boolean = endsAt != null && endsAt <= now
}

/** One reward of a [DropCampaign]. */
data class Drop(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val watchedMinutes: Int,
    val requiredMinutes: Int,
    val requiredSubs: Int,
    /** False until an earlier reward of the campaign is claimed. */
    val unlocked: Boolean,
    val claimed: Boolean,
    /** Twitch only gives this reward to a linked game account, and none is linked. */
    val needsLink: Boolean,
    /** Names the earned reward when claiming it. Twitch sends it once the reward is earned. */
    val claimId: String?,
) {
    val earned: Boolean
        get() = !claimed && !claimId.isNullOrBlank() && watchedMinutes >= requiredMinutes

    val claimable: Boolean get() = earned && !needsLink
}
