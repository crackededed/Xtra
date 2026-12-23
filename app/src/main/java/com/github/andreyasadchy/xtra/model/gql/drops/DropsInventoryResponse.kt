package com.github.andreyasadchy.xtra.model.gql.drops

import com.github.andreyasadchy.xtra.model.gql.Error
import com.github.andreyasadchy.xtra.model.ui.Drop
import com.github.andreyasadchy.xtra.model.ui.DropCampaign
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import kotlinx.serialization.Serializable

/** Twitch's private Inventory answer. Every field is optional: Twitch can change it at any time. */
@Serializable
class DropsInventoryResponse(
    val errors: List<Error>? = null,
    /** Set instead of [data] when the gateway refuses the request. */
    val status: Int? = null,
    val data: Data? = null,
) {
    @Serializable class Data(val currentUser: User? = null)
    @Serializable class User(val inventory: Inventory? = null)
    @Serializable class Inventory(val dropCampaignsInProgress: List<Campaign?>? = null)
    @Serializable class Campaign(
        val id: String? = null,
        val name: String? = null,
        val accountLinkURL: String? = null,
        val endAt: String? = null,
        val imageURL: String? = null,
        val game: Game? = null,
        val self: CampaignSelf? = null,
        val timeBasedDrops: List<TimeBasedDrop?>? = null,
    )
    @Serializable class CampaignSelf(val isAccountConnected: Boolean? = null)
    @Serializable class Game(val name: String? = null, val boxArtURL: String? = null)
    @Serializable class TimeBasedDrop(
        val id: String? = null,
        val name: String? = null,
        val requiredMinutesWatched: Int? = null,
        val requiredSubs: Int? = null,
        val benefitEdges: List<BenefitEdge?>? = null,
        val self: DropSelf? = null,
    )
    @Serializable class BenefitEdge(val benefit: Benefit? = null)
    @Serializable class Benefit(val name: String? = null, val imageAssetURL: String? = null, val distributionType: String? = null)
    @Serializable class DropSelf(
        val hasPreconditionsMet: Boolean? = null,
        val currentMinutesWatched: Int? = null,
        val isClaimed: Boolean? = null,
        val dropInstanceID: String? = null,
    )

    fun result(): DropsInventory {
        val inventory = data?.currentUser?.inventory
        return when {
            errors?.any { it.message == "failed integrity check" } == true -> DropsInventory.IntegrityCheck
            status == 401 || errors?.any { it.message.equals("unauthenticated", true) } == true -> DropsInventory.SignedOut
            !errors.isNullOrEmpty() || data == null -> DropsInventory.Unavailable
            // Twitch answers an anonymous request without a user instead of with an error.
            data.currentUser == null -> DropsInventory.SignedOut
            inventory == null -> DropsInventory.Unavailable
            // The list is null for a viewer without any campaign.
            else -> DropsInventory.Loaded(inventory.dropCampaignsInProgress.orEmpty().mapNotNull { it?.campaign() })
        }
    }

    private fun Campaign.campaign(): DropCampaign? {
        val id = id?.takeIf { it.isNotBlank() } ?: return null
        val unlinked = self?.isAccountConnected == false
        val linkUrl = accountLinkURL?.takeIf { unlinked && it.startsWith("https://", true) }
        val drops = timeBasedDrops.orEmpty().mapNotNull { it?.drop(unlinked) }.takeIf { it.isNotEmpty() } ?: return null
        return DropCampaign(
            id = id,
            name = name?.trim()?.takeIf { it.isNotEmpty() } ?: game?.name.orEmpty(),
            gameName = game?.name?.takeIf { it.isNotBlank() },
            imageUrl = game?.boxArtURL ?: imageURL,
            endsAt = endAt?.let { TwitchApiHelper.parseIso8601DateUTC(it) },
            linkUrl = linkUrl,
            drops = drops,
        )
    }

    private fun TimeBasedDrop.drop(unlinked: Boolean): Drop? {
        val id = id?.takeIf { it.isNotBlank() } ?: return null
        val benefits = benefitEdges.orEmpty().mapNotNull { it?.benefit }
        return Drop(
            id = id,
            name = benefits.mapNotNull { it.name?.trim()?.takeIf(String::isNotEmpty) }.distinct().joinToString()
                .ifEmpty { name?.trim().orEmpty() },
            imageUrl = benefits.firstNotNullOfOrNull { it.imageAssetURL },
            watchedMinutes = (self?.currentMinutesWatched ?: 0).coerceAtLeast(0),
            requiredMinutes = (requiredMinutesWatched ?: 0).coerceAtLeast(0),
            requiredSubs = (requiredSubs ?: 0).coerceAtLeast(0),
            unlocked = self?.hasPreconditionsMet != false,
            claimed = self?.isClaimed == true,
            // Twitch gives its own badges and emotes to the Twitch account, without a game account.
            needsLink = unlinked && benefits.none { it.distributionType == "BADGE" || it.distributionType == "EMOTE" },
            claimId = self?.dropInstanceID?.takeIf { it.isNotBlank() },
        )
    }
}

sealed interface DropsInventory {
    data class Loaded(val campaigns: List<DropCampaign>) : DropsInventory

    /** Twitch doesn't accept the saved sign-in. */
    data object SignedOut : DropsInventory
    data object IntegrityCheck : DropsInventory
    data object Unavailable : DropsInventory
}
