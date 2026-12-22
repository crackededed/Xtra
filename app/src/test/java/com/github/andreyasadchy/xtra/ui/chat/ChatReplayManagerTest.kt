package com.github.andreyasadchy.xtra.ui.chat

import com.apollographql.apollo.api.ApolloResponse
import com.github.andreyasadchy.xtra.graphql.VideoCommentsQuery
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.gql.video.VideoMessagesResponse
import com.github.andreyasadchy.xtra.repository.GraphQLRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.IOException
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class ChatReplayManagerTest {
    private val repository = mock<GraphQLRepository>()
    private val shown = mutableListOf<Int>()
    private val requests = mutableListOf<Pair<Int?, String?>>()

    /** The comments the recording holds so far. Their number divided by [perSecond] is their offset. */
    private var comments = listOf<Int>()
    private var perSecond = 1
    /** How much earlier than asked a page by time starts. */
    private var overlapSeconds = 5
    private var pageSize = 50
    private var failNext = 0
    /** The number of the request that fails, counting from 1. */
    private var failRequest = 0
    /** Comments that were deleted: Twitch still lists them, without a message. */
    private var deleted = emptySet<Int>()
    private var growing = false
    private var emptyPageAfter: String? = null
    private var stuckCursor = false

    /**
     * Pages like Twitch: by time a page starts a little early, the last page has no usable
     * cursor, and a request with neither time nor cursor returns the start of the recording.
     */
    private suspend fun stubTwitch() {
        whenever(repository.loadQueryVideoComments(anyOrNull(), any(), anyOrNull(), anyOrNull(), anyOrNull())).thenAnswer {
            val offset = it.getArgument<Int?>(3)
            val cursor = it.getArgument<String?>(4)
            requests += offset to cursor
            if (failNext > 0) {
                failNext--
                throw IOException("offline")
            }
            if (requests.size == failRequest) throw IOException("offline")
            val rest = when {
                offset != null -> comments.filter { comment -> comment / perSecond >= offset - overlapSeconds }
                !cursor.isNullOrEmpty() -> comments.filter { comment -> comment > cursor.toInt() }
                else -> comments
            }
            val hidden = cursor != null && cursor == emptyPageAfter
            page(rest.take(pageSize), rest.size > pageSize, hidden, cursor.takeIf { hidden && stuckCursor })
        }
        whenever(repository.loadVideoMessages(anyOrNull(), any(), anyOrNull(), anyOrNull(), anyOrNull()))
            .thenAnswer { throw IOException("offline") }
    }

    private fun page(comments: List<Int>, more: Boolean, hidden: Boolean, cursor: String?) =
        ApolloResponse.Builder(VideoCommentsQuery(), UUID.randomUUID())
            .data(VideoCommentsQuery.Data(VideoCommentsQuery.Video(VideoCommentsQuery.Comments(
                comments.map {
                    VideoCommentsQuery.Edge(cursor ?: if (more) "$it" else "", VideoCommentsQuery.Node(
                        VideoCommentsQuery.Commenter("Fixture", "123", "fixture"), it / perSecond, "id-$it",
                        if (hidden || it in deleted) null else VideoCommentsQuery.Message(
                            listOf(VideoCommentsQuery.Fragment(null, "$it")), emptyList(), null)))
                },
                VideoCommentsQuery.PageInfo(more))))).build()

    private fun TestScope.replay(positionMs: () -> Long) = ChatReplayManager(
        null, emptyMap(), repository, Json, false, "vod", 0L, positionMs, { 1f }, backgroundScope,
        object : ChatReplayManager.Listener {
            override suspend fun onChatMessage(message: ChatMessage) { shown += message.message!!.toInt() }
        },
        { growing }, StandardTestDispatcher(testScheduler),
    )

    @Test fun `a failed page is asked for again`() = runTest {
        comments = (0..200 step 2).toList()
        pageSize = 30
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        runCurrent()
        failNext = 3
        advanceTimeBy(150_000)
        assertEquals((0..148 step 2).toList(), shown.filter { it < 150 })
        assertEquals(shown.distinct(), shown)
        replay.stop()
    }

    @Test fun `a replay that starts offline begins where playback has got to`() = runTest {
        comments = (0..300).toList()
        stubTwitch()
        failNext = 4 // 2 + 5 + 10 + 20 seconds
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(40_000)
        assertEquals((32..39).toList(), shown)
        replay.stop()
    }

    @Test fun `chat follows a recording that is still growing without repeats`() = runTest {
        growing = true
        comments = (0..30).toList()
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        runCurrent()
        repeat(300) {
            // The recording stays 30 seconds ahead of playback.
            comments = (0..30 + (currentTime / 1000).toInt()).toList()
            advanceTimeBy(1_000)
        }
        assertEquals((0..299).toList(), shown)
        assertTrue("never without a time or cursor: $requests", requests.none { it.first == null && it.second.isNullOrEmpty() })
        replay.stop()
    }

    @Test fun `a quiet recording that resumes chatting is still followed`() = runTest {
        growing = true
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(60_000)
        assertTrue(shown.isEmpty())
        comments = listOf(70)
        advanceTimeBy(20_000)
        assertEquals(listOf(70), shown)
        replay.stop()
    }

    @Test fun `the first message of a quiet recording is not skipped`() = runTest {
        growing = true
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(2_000)
        comments = listOf(3)
        advanceTimeBy(20_000)
        assertEquals(listOf(3), shown)
        replay.stop()
    }

    @Test fun `a fast chat is not repeated when a page by time starts far back`() = runTest {
        growing = true
        perSecond = 20
        overlapSeconds = 45
        stubTwitch()
        val replay = replay { currentTime }
        repeat(100) {
            comments = (0 until (30 + (currentTime / 1000).toInt()) * perSecond).toList()
            if (it == 0) replay.start()
            advanceTimeBy(1_000)
        }
        assertEquals((0 until 100 * perSecond).toList(), shown)
        replay.stop()
    }

    @Test fun `a cursor that does not move on does not end the chat of a growing recording`() = runTest {
        growing = true
        comments = (0..90).toList()
        pageSize = 1
        emptyPageAfter = "0"
        stuckCursor = true
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(5_000)
        assertEquals(listOf(0), shown)
        emptyPageAfter = null
        advanceTimeBy(15_500)
        assertEquals((0..20).toList(), shown)
        replay.stop()
    }

    @Test fun `a finished recording is not asked again after its last page`() = runTest {
        comments = (0..30).toList()
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(600_000)
        assertEquals((0..30).toList(), shown)
        assertEquals(1, requests.size)
        replay.stop()
    }

    @Test fun `the last messages load after the broadcast ends`() = runTest {
        growing = true
        comments = (0..20).toList()
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(5_000)
        growing = false
        comments = (0..25).toList()
        advanceTimeBy(600_000)
        assertEquals((0..25).toList(), shown)
        assertEquals(2, requests.size)
        replay.stop()
    }

    @Test fun `a page without messages does not end the chat`() = runTest {
        comments = (0..90).toList()
        pageSize = 1
        emptyPageAfter = "0"
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(20_500)
        assertEquals(listOf(0) + (2..20), shown)
        replay.stop()
    }

    @Test fun `a failed request after a first page without messages does not end the chat`() = runTest {
        comments = (0..90).toList()
        pageSize = 1
        deleted = setOf(0)
        failRequest = 2
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(20_500)
        assertEquals((1..20).toList(), shown)
        replay.stop()
    }

    @Test fun `a failed request does not skip the first message of a quiet recording`() = runTest {
        growing = true
        failRequest = 2
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(2_000)
        comments = listOf(3)
        advanceTimeBy(40_000)
        assertEquals(listOf(3), shown)
        replay.stop()
    }

    @Test fun `seeking back while waiting at the edge loads that moment once`() = runTest {
        growing = true
        comments = (0..100).toList()
        stubTwitch()
        var shift = 90_000L
        val replay = replay { currentTime + shift }
        replay.start()
        advanceTimeBy(5_500)
        shown.clear()
        shift -= 60_000
        replay.updatePosition(currentTime + shift)
        advanceTimeBy(3_000)
        assertEquals((30..38).toList(), shown)
        replay.stop()
    }

    @Test fun `a deleted video is not retried`() = runTest {
        stubTwitch()
        failNext = Int.MAX_VALUE
        whenever(repository.loadVideoMessages(anyOrNull(), any(), anyOrNull(), anyOrNull(), anyOrNull()))
            .thenReturn(VideoMessagesResponse(data = VideoMessagesResponse.Data(null)))
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(600_000)
        assertEquals(1, requests.size)
        replay.stop()
    }

    @Test fun `a seek after stopping loads nothing`() = runTest {
        growing = true
        comments = (0..100).toList()
        stubTwitch()
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(3_000)
        replay.stop()
        val sent = requests.size
        replay.updatePosition(90_000)
        advanceTimeBy(600_000)
        assertEquals(sent, requests.size)
    }

    @Test fun `stopping ends the retries`() = runTest {
        stubTwitch()
        failNext = Int.MAX_VALUE
        val replay = replay { currentTime }
        replay.start()
        advanceTimeBy(3_000)
        replay.stop()
        val sent = requests.size
        advanceTimeBy(600_000)
        assertEquals(sent, requests.size)
    }
}
