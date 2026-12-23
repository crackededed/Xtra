package com.github.andreyasadchy.xtra.model.gql.drops

import com.github.andreyasadchy.xtra.model.gql.Error
import kotlinx.serialization.Serializable

@Serializable
class ClaimDropResponse(val errors: List<Error>? = null, val data: Data? = null) {
    @Serializable class Data(val claimDropRewards: Payload? = null)
    @Serializable class Payload(val status: String? = null)

    /** True only when Twitch says the reward is the viewer's, now or from an earlier claim. */
    fun claimed(): Boolean = errors.isNullOrEmpty() && data?.claimDropRewards?.status in CLAIMED
}

private val CLAIMED = setOf("ELIGIBLE_FOR_ALL", "DROP_INSTANCE_ALREADY_CLAIMED")
