package com.github.andreyasadchy.xtra.model.gql.drops

import com.github.andreyasadchy.xtra.model.gql.Error
import kotlinx.serialization.Serializable

@Serializable
class ClaimDropResponse(val errors: List<Error>? = null, val data: Data? = null) {
    @Serializable class Data(val claimDropRewards: Payload? = null)
    @Serializable class Payload(val status: String? = null, val isUserAccountConnected: Boolean? = null)

    fun result(): DropClaimResult {
        val payload = data?.claimDropRewards
        return when {
            errors?.any { it.message == "failed integrity check" } == true -> DropClaimResult.INTEGRITY
            !errors.isNullOrEmpty() -> DropClaimResult.FAILED
            payload?.status == "DROP_INSTANCE_ALREADY_CLAIMED" -> DropClaimResult.CLAIMED
            payload?.status != "ELIGIBLE_FOR_ALL" -> DropClaimResult.FAILED
            // Twitch says "eligible" to a viewer without a linked game account too, and awards nothing.
            payload.isUserAccountConnected == false -> DropClaimResult.NOT_LINKED
            else -> DropClaimResult.CLAIMED
        }
    }
}

enum class DropClaimResult {
    CLAIMED,

    /** Accepted without a linked game account. Only the inventory tells whether the reward was given. */
    NOT_LINKED,

    /** Twitch wants an integrity check first. Nothing was claimed. */
    INTEGRITY,
    FAILED,
}
