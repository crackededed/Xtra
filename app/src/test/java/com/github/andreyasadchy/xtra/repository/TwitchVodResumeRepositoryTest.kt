package com.github.andreyasadchy.xtra.repository

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.ArrayDeque

class TwitchVodResumeRepositoryTest {

    private data class QueuedResponse(
        val code: Int = 200,
        val body: String = "",
        val offline: Boolean = false,
    )

    private val responses = ArrayDeque<QueuedResponse>()
    private val recordedRequests = mutableListOf<Request>()
    private var nowMs = 100_000L
    private lateinit var repository: TwitchVodResumeRepository
    private val account = TwitchVodResumeRepository.Account(
        id = "42",
        headers = mapOf("Authorization" to "OAuth secret-token", "Client-ID" to "client-1"),
    )

    @Before fun setUp() {
        responses.clear()
        recordedRequests.clear()
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                recordedRequests.add(request)
                val next = responses.poll()
                    ?: error("Unexpected HTTP request to ${request.url}")
                if (next.offline) throw IOException("offline")
                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(next.code)
                    .message("Mock")
                    .body(next.body.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()
        repository = TwitchVodResumeRepository(
            okHttpClient = client,
            json = Json { ignoreUnknownKeys = true },
            clockMs = { nowMs },
            validateUrl = "https://id.twitch.test/oauth2/validate",
            graphqlUrl = "https://gql.twitch.test/gql",
        )
    }

    @Test fun `validation is cached in memory up to one hour so subsequent writes use one call`() = runBlocking {
        // 1. validate
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1","expires_in":7200}"""))
        // 2. read (unwatched null position)
        responses.add(QueuedResponse(body = """[{"data":{"video":{"id":"1001","self":{"viewingHistory":{"position":null}}}}}]"""))
        // 3. write (should reuse cached validation -> no second validate call!)
        responses.add(QueuedResponse(body = """[{"data":{"updateUserViewedVideo":{"video":{"id":"1001"}}}}]"""))

        val pos = repository.read(account, "1001") { true }
        assertNull(pos.seconds)
        val written = repository.write(account, "1001", 321L) { true }
        assertEquals(321L, written)
        assertEquals(3, recordedRequests.size)
        assertEquals("/oauth2/validate", recordedRequests[0].url.encodedPath)
        assertEquals("/gql", recordedRequests[1].url.encodedPath)
        assertEquals("/gql", recordedRequests[2].url.encodedPath)
    }

    @Test fun `429 and PersistedQueryNotFound mark mutation as refused before running`() = runBlocking {
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1","expires_in":3600}"""))
        responses.add(QueuedResponse(code = 429))

        val rateLimitError = runCatching { repository.write(account, "1001", 10L) { true } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.RATE_LIMITED, rateLimitError.failure)
        assertFalse(rateLimitError.mutationUncertain)

        responses.add(QueuedResponse(body = """[{"errors":[{"message":"PersistedQueryNotFound"}]}]"""))
        val unsupportedError = runCatching { repository.write(account, "1001", 10L) { true } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.UNSUPPORTED_OPERATION, unsupportedError.failure)
        assertFalse(unsupportedError.mutationUncertain)
    }

    @Test fun `500 error marks mutation uncertain and classifies as SERVER_ERROR`() = runBlocking {
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1","expires_in":3600}"""))
        responses.add(QueuedResponse(code = 500))

        val err = runCatching { repository.write(account, "1001", 10L) { true } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.SERVER_ERROR, err.failure)
        assertTrue(err.mutationUncertain)
    }

    @Test fun `client mismatch fails validation cleanly`() = runBlocking {
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"wrong-client","expires_in":3600}"""))
        val err = runCatching { repository.read(account, "1001") { true } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.CLIENT_MISMATCH, err.failure)
    }

    @Test fun `revoking consent while validation is in flight prevents the mutation`() = runBlocking {
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1"}"""))
        val error = runCatching { repository.write(account, "1001", 321L) { recordedRequests.isEmpty() } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.SESSION_CHANGED, error.failure)
        assertFalse(error.mutationUncertain)
        assertEquals(listOf("/oauth2/validate"), recordedRequests.map { it.url.encodedPath })
    }

    @Test fun `an offline validation never reaches GraphQL and a later open can recover`() = runBlocking {
        responses.add(QueuedResponse(offline = true))
        val error = runCatching { repository.read(account, "1001") { true } }
            .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
        assertEquals(TwitchVodResumeRepository.Failure.NETWORK, error.failure)
        assertEquals(1, recordedRequests.size)
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1"}"""))
        responses.add(QueuedResponse(body = """[{"data":{"video":{"id":"1001","self":{"viewingHistory":{"position":600}}}}}]"""))
        assertEquals(600L, repository.read(account, "1001") { true }.seconds)
        assertEquals(3, recordedRequests.size)
    }

    @Test fun `bad private API responses are not unwatched videos`() = runBlocking {
        responses.add(QueuedResponse(body = """{"user_id":"42","client_id":"client-1"}"""))
        for (malformed in listOf(
            """[{"data":{"video":{"id":"1001","self":{}}}}]""",
            """[{"data":{"video":{"id":"1002","self":{"viewingHistory":null}}}}]""",
            """[{"data":{"video":{"id":"1001","self":{"viewingHistory":{"position":"600"}}}}}]""",
            """[{"data":{"video":{"id":"1001","self":{"viewingHistory":{"position":-1}}}}}]""",
            "not JSON",
        )) {
            responses.add(QueuedResponse(body = malformed))
            val error = runCatching { repository.read(account, "1001") { true } }
                .exceptionOrNull() as TwitchVodResumeRepository.ResumeException
            assertEquals(TwitchVodResumeRepository.Failure.INVALID_RESPONSE, error.failure)
        }
    }
}
