package com.github.andreyasadchy.xtra.repository

import com.github.andreyasadchy.xtra.model.gql.drops.ClaimDropResponse
import com.github.andreyasadchy.xtra.model.gql.drops.DropClaimResult
import com.github.andreyasadchy.xtra.model.gql.drops.DropsInventory
import com.github.andreyasadchy.xtra.model.gql.drops.DropsInventoryResponse
import com.github.andreyasadchy.xtra.util.C
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.io.IOException
import java.time.Instant
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [28])
@ConscryptMode(ConscryptMode.Mode.OFF)
class DropsRepositoryTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val headers = mapOf(C.HEADER_TOKEN to "OAuth fixture")
    private val graphQL = mock<GraphQLRepository>()
    private fun repository(client: OkHttpClient = OkHttpClient()) = DropsRepository(graphQL, client, json)
    private fun inventory(body: String) = json.decodeFromString<DropsInventoryResponse>(body).result()

    private fun answering(code: Int = 200, body: String, onRequest: (String) -> Unit = {}) = OkHttpClient.Builder().addInterceptor { chain ->
        assertTrue(chain.request().body!!.isOneShot())
        onRequest(Buffer().also { chain.request().body!!.writeTo(it) }.readUtf8())
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("fixture")
            .body(body.toResponseBody()).build()
    }.build()

    // Twitch's answer on December 23, 2026, shortened and with made-up ids.
    private fun answer(connected: Boolean, link: String = "https://account.example/link", self: String = SELF, type: String = "DIRECT_ENTITLEMENT") = """
        {"data":{"currentUser":{"id":"1","inventory":{"dropCampaignsInProgress":[null,{"id":"campaign","detailsURL":"https://a.example",
        "accountLinkURL":"$link","startAt":"2026-12-22T16:01:00Z","endAt":"2027-01-01T04:59:59.999Z","imageURL":"https://img/campaign",
        "name":"DbD | Terrifier ","status":"ACTIVE","self":{"isAccountConnected":$connected},
        "game":{"id":"491487","slug":"dead-by-daylight","name":"Dead by Daylight","boxArtURL":"https://img/box"},
        "eventBasedDrops":[],"timeBasedDrops":[{"id":"drop","name":"Badge","preconditionDrops":null,"requiredMinutesWatched":60,"requiredSubs":0,
        "benefitEdges":[{"benefit":{"id":"b","imageAssetURL":"https://img/badge","name":"Season's Beatings Badge","distributionType":"$type"},"entitlementLimit":1}],
        "self":$self}]}],"gameEventDrops":[]}}},"extensions":{"operationName":"Inventory"}}
    """

    @Test fun `a campaign keeps its rewards, progress, end and link address`() {
        val campaign = (inventory(answer(connected = false)) as DropsInventory.Loaded).campaigns.single()
        assertEquals("DbD | Terrifier", campaign.name)
        assertEquals("Dead by Daylight", campaign.gameName)
        assertEquals("https://img/box", campaign.imageUrl)
        assertEquals(Instant.parse("2027-01-01T04:59:59.999Z").toEpochMilli(), campaign.endsAt)
        assertEquals("https://account.example/link", campaign.linkUrl)
        val drop = campaign.drops.single()
        assertEquals("Season's Beatings Badge", drop.name)
        assertEquals(9, drop.watchedMinutes)
        assertEquals(60, drop.requiredMinutes)
        assertFalse(drop.claimable)
        assertTrue(drop.unlocked)
    }

    @Test fun `only an unlinked account gets a link, and only to a secure address`() {
        fun link(body: String) = (inventory(body) as DropsInventory.Loaded).campaigns.single().linkUrl
        assertNull(link(answer(connected = true)))
        assertNull(link(answer(connected = false, link = "intent://account.example")))
        assertNull(link(answer(connected = false, link = "")))
    }

    @Test fun `a reward can be claimed once Twitch names it, and only once`() {
        fun claimable(self: String) = (inventory(answer(true, self = self)) as DropsInventory.Loaded).campaigns.single().drops.single().claimable
        assertTrue(claimable("""{"currentMinutesWatched":60,"isClaimed":false,"dropInstanceID":"claim"}"""))
        assertFalse(claimable("""{"currentMinutesWatched":60,"isClaimed":false,"dropInstanceID":null}"""))
        assertFalse(claimable("""{"currentMinutesWatched":59,"isClaimed":false,"dropInstanceID":"claim"}"""))
        assertFalse(claimable("""{"currentMinutesWatched":60,"isClaimed":true,"dropInstanceID":"claim"}"""))
    }

    @Test fun `without a linked account only Twitch's own badges and emotes can be claimed`() {
        val complete = """{"currentMinutesWatched":60,"isClaimed":false,"dropInstanceID":"claim"}"""
        fun drop(connected: Boolean, type: String) =
            (inventory(answer(connected, self = complete, type = type)) as DropsInventory.Loaded).campaigns.single().drops.single()
        assertTrue(drop(connected = false, "DIRECT_ENTITLEMENT").run { earned && needsLink && !claimable })
        assertTrue(drop(connected = true, "DIRECT_ENTITLEMENT").claimable)
        assertTrue(drop(connected = false, "BADGE").claimable)
        assertTrue(drop(connected = false, "EMOTE").claimable)
        // Without a usable link address the account still isn't linked.
        val noLink = inventory(answer(connected = false, link = "", self = complete)) as DropsInventory.Loaded
        assertFalse(noLink.campaigns.single().drops.single().claimable)
    }

    @Test fun `answers without a list say why`() {
        assertEquals(DropsInventory.Loaded(emptyList()), inventory("""{"data":{"currentUser":{"inventory":{"dropCampaignsInProgress":null}}}}"""))
        assertEquals(DropsInventory.SignedOut, inventory("""{"data":{"currentUser":null}}"""))
        assertEquals(DropsInventory.SignedOut, inventory("""{"error":"Unauthorized","status":401,"message":"The \"Authorization\" token is invalid."}"""))
        assertEquals(DropsInventory.IntegrityCheck, inventory("""{"errors":[{"message":"failed integrity check"}],"data":{"currentUser":null}}"""))
        assertEquals(DropsInventory.Unavailable, inventory("""{"errors":[{"message":"PersistedQueryNotFound"}]}"""))
        assertEquals(DropsInventory.Unavailable, inventory("""{"data":{"currentUser":{"inventory":null}}}"""))
    }

    @Test fun `loading without a token asks nothing`() = runTest {
        assertEquals(DropsInventory.SignedOut, repository().load(null, emptyMap()))
        verifyNoInteractions(graphQL)
    }

    @Test fun `a claim is sent once and names only the reward`() = runTest {
        val requests = AtomicInteger()
        val client = answering(body = """{"data":{"claimDropRewards":{"status":"ELIGIBLE_FOR_ALL"}}}""") {
            requests.incrementAndGet()
            val body = json.parseToJsonElement(it).jsonObject
            assertEquals("DropsPage_ClaimDropRewards", body.getValue("operationName").jsonPrimitive.content)
            val input = body.getValue("variables").jsonObject.getValue("input").jsonObject
            assertEquals(setOf("dropInstanceID"), input.keys)
            assertEquals("claim", input.getValue("dropInstanceID").jsonPrimitive.content)
        }
        assertEquals(DropClaimResult.CLAIMED, repository(client).claim(headers, "claim"))
        assertEquals(1, requests.get())
    }

    @Test fun `only Twitch's own confirmation counts as claimed`() {
        fun result(body: String) = json.decodeFromString(ClaimDropResponse.serializer(), body).result()
        assertEquals(DropClaimResult.CLAIMED, result("""{"data":{"claimDropRewards":{"status":"ELIGIBLE_FOR_ALL","isUserAccountConnected":true}}}"""))
        assertEquals(DropClaimResult.CLAIMED, result("""{"data":{"claimDropRewards":{"status":"DROP_INSTANCE_ALREADY_CLAIMED"}}}"""))
        // Twitch's real answer on December 23, 2026 to a claim that awarded nothing.
        assertEquals(DropClaimResult.NOT_LINKED, result("""{"data":{"claimDropRewards":{"status":"ELIGIBLE_FOR_ALL","isUserAccountConnected":false}}}"""))
        assertEquals(DropClaimResult.INTEGRITY, result("""{"errors":[{"message":"failed integrity check"}],"data":{"claimDropRewards":null}}"""))
        assertEquals(DropClaimResult.FAILED, result("""{"data":{"claimDropRewards":null}}"""))
        assertEquals(DropClaimResult.FAILED, result("""{"data":{"claimDropRewards":{"status":"SOMETHING_NEW"}}}"""))
        assertEquals(DropClaimResult.FAILED, result("""{"errors":[{"message":"service timeout"}],"data":{"claimDropRewards":{"status":"ELIGIBLE_FOR_ALL"}}}"""))
    }

    @Test fun `a refused claim is not claimed, and a lost answer is not retried`() = runTest {
        assertEquals(DropClaimResult.FAILED, repository(answering(401, "{}")).claim(headers, "claim"))
        val count = AtomicInteger()
        val broken = OkHttpClient.Builder().addInterceptor { count.incrementAndGet(); throw IOException("fixture") }.build()
        try {
            repository(broken).claim(headers, "claim")
            fail("Expected an unclear answer")
        } catch (_: IOException) {
        }
        assertEquals(1, count.get())
    }

    @Test fun `claims are never logged`() {
        val logger = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BODY }
        val client = repository(OkHttpClient.Builder().addInterceptor(logger).addNetworkInterceptor(logger).build()).mutationClient
        assertTrue((client.interceptors + client.networkInterceptors).none { it is HttpLoggingInterceptor })
    }

    private companion object {
        const val SELF = """{"hasPreconditionsMet":true,"currentMinutesWatched":9,"currentSubs":0,"isClaimed":false,"dropInstanceID":null}"""
    }
}
