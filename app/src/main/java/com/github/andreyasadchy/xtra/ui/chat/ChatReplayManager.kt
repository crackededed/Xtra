package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.Badge
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.chat.TwitchEmote
import com.github.andreyasadchy.xtra.model.chat.VideoChatMessage
import com.github.andreyasadchy.xtra.repository.GraphQLRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlin.math.max

class ChatReplayManager(
    private val networkLibrary: String?,
    private val gqlHeaders: Map<String, String>,
    private val graphQLRepository: GraphQLRepository,
    private val json: Json,
    private val enableIntegrity: Boolean,
    private val videoId: String,
    private val startTime: Long,
    private val getCurrentPosition: () -> Long?,
    private val getCurrentSpeed: () -> Float?,
    private val coroutineScope: CoroutineScope,
    private val listener: Listener,
    /** Whether the recording is still being written, so its last page of chat isn't final. */
    private val isRecordingGrowing: () -> Boolean = { false },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private var cursor: String? = null
    private val list = mutableListOf<VideoChatMessage>()
    private var started = false
    private var isLoading = false
    private var loadJob: Job? = null
    private var messageJob: Job? = null
    private var lastCheckedPosition = 0L
    private var playbackSpeed: Float? = null
    private var lastOffsetSeconds: Int? = null
    /** Messages already queued, by ID, with their offset in seconds. */
    private val recentIds = LinkedHashMap<String, Int>()
    var isActive = true

    fun start() {
        if (!started && isActive) {
            started = true
            val currentPosition = getCurrentPosition() ?: 0
            lastCheckedPosition = currentPosition
            playbackSpeed = getCurrentSpeed()
            list.clear()
            coroutineScope.launch {
                listener.clearMessages()
            }
            load(currentPosition + startTime)
        }
    }

    fun stop() {
        loadJob?.cancel()
        messageJob?.cancel()
        isActive = false
    }

    /**
     * Loads the page at [position], or the one after [cursor]. A failed request is tried again
     * for as long as the replay runs, because nothing else would ask for that page.
     */
    private fun load(position: Long? = null) {
        isLoading = true
        loadJob = coroutineScope.launch {
            var offset = position?.div(1000)?.toInt()
            var failures = 0
            var hasPage = false
            while (true) {
                val requestCursor = if (offset == null) cursor else null
                val result = try {
                    withContext(ioDispatcher) { fetch(offset, requestCursor) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    delay(RETRY_DELAYS_MS[failures.coerceAtMost(RETRY_DELAYS_MS.lastIndex)])
                    failures++
                    // Playback went on without the first page: start where the viewer is now.
                    if (position != null && !hasPage) {
                        offset = ((getCurrentPosition() ?: 0) + startTime).div(1000).toInt()
                    }
                    continue
                }
                failures = 0
                when (result) {
                    Result.IntegrityFailed -> {
                        listener.getIntegrityToken()
                        break
                    }
                    Result.Unavailable -> break
                    is Result.Page -> {
                        hasPage = true
                        add(result.messages)
                        // A cursor that doesn't move on is no better than none.
                        cursor = result.cursor.takeIf { it != requestCursor }
                        if (!cursor.isNullOrBlank()) {
                            // Only a delivered message asks for the next page, so go on past an empty one.
                            if (list.isNotEmpty()) break
                            offset = null
                        } else {
                            // Twitch gives the last page no cursor, and a request without one returns
                            // the start of the recording. New messages have to be asked for by time.
                            if (!isRecordingGrowing()) break
                            delay(GROWING_POLL_MS)
                            while (list.size > LOAD_THRESHOLD) delay(QUEUE_CHECK_MS)
                            // Without any message yet, ask from the same place again: one may have come in since.
                            offset = lastOffsetSeconds ?: offset ?: ((getCurrentPosition() ?: 0) + startTime).div(1000).toInt()
                        }
                    }
                }
            }
            isLoading = false
        }
    }

    private fun add(messages: List<VideoChatMessage>) {
        messageJob?.cancel()
        messages.forEach { message ->
            // Pages asked for by time overlap the one before.
            if (message.id == null || recentIds.put(message.id, message.offsetSeconds ?: 0) == null) list.add(message)
            message.offsetSeconds?.let { lastOffsetSeconds = max(lastOffsetSeconds ?: 0, it) }
        }
        // Forget old messages, but in a fast chat keep all that the next page asked for by time can repeat.
        val oldest = (lastOffsetSeconds ?: 0) - OVERLAP_SECONDS
        val ids = recentIds.iterator()
        while (recentIds.size > MIN_RECENT_IDS && ids.hasNext() && ids.next().value < oldest) ids.remove()
        startJob()
    }

    private sealed interface Result {
        /** [cursor] is null when Twitch has nothing after this page yet. */
        class Page(val messages: List<VideoChatMessage>, val cursor: String?) : Result
        object IntegrityFailed : Result

        /** The video no longer exists. */
        object Unavailable : Result
    }

    private suspend fun fetch(offset: Int?, cursor: String?): Result {
        return try {
            fetchQuery(offset, cursor)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            fetchPersisted(offset, cursor)
        }
    }

    private suspend fun fetchQuery(offset: Int?, cursor: String?): Result {
        val response = graphQLRepository.loadQueryVideoComments(networkLibrary, gqlHeaders, videoId, offset = offset, cursor = cursor)
        if (enableIntegrity && response.errors?.any { it.message == "failed integrity check" } == true) {
            return Result.IntegrityFailed
        }
        val comments = response.data!!.video!!.comments!!
        val messages = comments.edges!!.mapNotNull { comment ->
            comment?.node.let { item ->
                item?.message?.let { message ->
                    val chatMessage = StringBuilder()
                    val emotes = message.fragments?.mapNotNull { fragment ->
                        fragment?.text?.let { text ->
                            fragment.emote?.emoteID?.let { id ->
                                TwitchEmote(
                                    id = id,
                                    begin = chatMessage.codePointCount(0, chatMessage.length),
                                    end = chatMessage.codePointCount(0, chatMessage.length) + text.lastIndex
                                )
                            }.also { chatMessage.append(text) }
                        }
                    }
                    val badges = message.userBadges?.mapNotNull { badge ->
                        badge?.setID?.let { setId ->
                            badge.version?.let { version ->
                                Badge(
                                    setId = setId,
                                    version = version,
                                )
                            }
                        }
                    }
                    VideoChatMessage(
                        id = item.id,
                        offsetSeconds = item.contentOffsetSeconds,
                        userId = item.commenter?.id,
                        userLogin = item.commenter?.login,
                        userName = item.commenter?.displayName,
                        message = chatMessage.toString(),
                        color = message.userColor,
                        emotes = emotes,
                        badges = badges,
                        fullMsg = null
                    )
                }
            }
        }
        return Result.Page(messages, if (comments.pageInfo?.hasNextPage != false) comments.edges.lastOrNull()?.cursor?.toString() else null)
    }

    private suspend fun fetchPersisted(offset: Int?, cursor: String?): Result {
        val response = graphQLRepository.loadVideoMessages(networkLibrary, gqlHeaders, videoId, offset = offset, cursor = cursor)
        if (enableIntegrity && response.errors?.any { it.message == "failed integrity check" } == true) {
            return Result.IntegrityFailed
        }
        if (response.errors.isNullOrEmpty() && response.data != null && response.data.video == null) {
            return Result.Unavailable
        }
        val comments = response.data!!.video!!.comments
        val messages = comments.edges.mapNotNull { comment ->
            comment.node.let { item ->
                item.message?.let { message ->
                    val chatMessage = StringBuilder()
                    val emotes = message.fragments?.mapNotNull { fragment ->
                        fragment.text?.let { text ->
                            fragment.emote?.emoteID?.let { id ->
                                TwitchEmote(
                                    id = id,
                                    begin = chatMessage.codePointCount(0, chatMessage.length),
                                    end = chatMessage.codePointCount(0, chatMessage.length) + text.lastIndex
                                )
                            }.also { chatMessage.append(text) }
                        }
                    }
                    val badges = message.userBadges?.mapNotNull { badge ->
                        badge.setID?.let { setId ->
                            badge.version?.let { version ->
                                Badge(
                                    setId = setId,
                                    version = version,
                                )
                            }
                        }
                    }
                    VideoChatMessage(
                        id = item.id,
                        offsetSeconds = item.contentOffsetSeconds,
                        userId = item.commenter?.id,
                        userLogin = item.commenter?.login,
                        userName = item.commenter?.displayName,
                        message = chatMessage.toString(),
                        color = message.userColor,
                        emotes = emotes,
                        badges = badges,
                        fullMsg = json.encodeToString(item)
                    )
                }
            }
        }
        return Result.Page(messages, if (comments.pageInfo?.hasNextPage != false) comments.edges.lastOrNull()?.cursor else null)
    }

    private fun startJob() {
        messageJob = coroutineScope.launch {
            while (isActive) {
                val message = list.firstOrNull() ?: break
                if (message.offsetSeconds != null) {
                    var currentPosition: Long
                    val messageOffset = message.offsetSeconds.times(1000)
                    while (
                        (getCurrentPosition() ?: 0).let { position ->
                            lastCheckedPosition = position
                            currentPosition = position + startTime
                            currentPosition < messageOffset
                        }
                    ) {
                        delay(chatReplayDelayMillis(messageOffset - currentPosition, playbackSpeed))
                    }
                    if (!isActive) {
                        break
                    }
                    listener.onChatMessage(
                        ChatMessage(
                            id = message.id,
                            userId = message.userId,
                            userLogin = message.userLogin,
                            userName = message.userName,
                            message = message.message,
                            color = message.color,
                            emotes = message.emotes,
                            badges = message.badges,
                            bits = 0,
                            fullMsg = message.fullMsg
                        )
                    )
                    if (list.size <= LOAD_THRESHOLD && !cursor.isNullOrBlank() && !isLoading) {
                        load()
                    }
                } else if (!isActive) break
                list.remove(message)
            }
        }
    }

    fun updatePosition(position: Long) {
        if (started && isActive && lastCheckedPosition != position) {
            if (position - lastCheckedPosition !in 0..20000) {
                loadJob?.cancel()
                messageJob?.cancel()
                list.clear()
                cursor = null
                lastOffsetSeconds = null
                recentIds.clear()
                coroutineScope.launch {
                    listener.clearMessages()
                }
                load(position + startTime)
            } else {
                messageJob?.cancel()
                startJob()
            }
            lastCheckedPosition = position
        }
    }

    fun updateSpeed(speed: Float) {
        if (started && isActive && playbackSpeed != speed) {
            playbackSpeed = speed
            messageJob?.cancel()
            startJob()
        }
    }

    interface Listener {
        suspend fun onChatMessage(message: ChatMessage) {}
        suspend fun clearMessages() {}
        suspend fun getIntegrityToken() {}
    }

    private companion object {
        /** Messages left in the queue when the next page is asked for. */
        const val LOAD_THRESHOLD = 25
        const val GROWING_POLL_MS = 10_000L
        const val QUEUE_CHECK_MS = 1_000L
        const val MIN_RECENT_IDS = 500
        const val OVERLAP_SECONDS = 120
        val RETRY_DELAYS_MS = longArrayOf(2_000, 5_000, 10_000, 20_000, 30_000, 60_000)
    }
}
