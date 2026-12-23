package com.github.andreyasadchy.xtra.repository

import com.github.andreyasadchy.xtra.model.gql.drops.ClaimDropResponse
import com.github.andreyasadchy.xtra.model.gql.drops.DropClaimResult
import com.github.andreyasadchy.xtra.model.gql.drops.DropsInventory
import com.github.andreyasadchy.xtra.util.C
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The viewer's Drops, through the private operations of twitch.tv's own Drops page. Twitch
 * counts the minutes from ordinary signed-in playback, so nothing here reports watch time.
 */
@Singleton
class DropsRepository @Inject constructor(
    private val graphQLRepository: GraphQLRepository,
    okHttpClient: OkHttpClient,
    private val json: Json,
) {
    // Claims take the same path as votes and rewards: sent once, never logged.
    internal val mutationClient = okHttpClient.oneShotMutationClient()

    suspend fun load(networkLibrary: String?, headers: Map<String, String>): DropsInventory {
        if (headers[C.HEADER_TOKEN].isNullOrBlank()) return DropsInventory.SignedOut
        return graphQLRepository.loadDropsInventory(networkLibrary, headers).result()
    }

    /** Claims one earned reward. Claiming it again is harmless: Twitch answers that it already is. */
    suspend fun claim(headers: Map<String, String>, claimId: String): DropClaimResult {
        require(!headers[C.HEADER_TOKEN].isNullOrBlank() && claimId.isNotBlank())
        return when (val reply = mutationClient.sendOnce(headers, claimBody(claimId))) {
            is MutationReply.Refused -> DropClaimResult.FAILED
            is MutationReply.Answered -> json.decodeFromString(ClaimDropResponse.serializer(), reply.body).result()
        }
    }

    internal fun claimBody(claimId: String) = buildJsonObject {
        putJsonObject("extensions") {
            putJsonObject("persistedQuery") {
                put("sha256Hash", "a455deea71bdc9015b78eb49f4acfbce8baa7ccbedd28e549bb025bd0f751930")
                put("version", 1)
            }
        }
        put("operationName", "DropsPage_ClaimDropRewards")
        putJsonObject("variables") {
            putJsonObject("input") {
                put("dropInstanceID", claimId)
            }
        }
    }.toString()
}
