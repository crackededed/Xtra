package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import kotlinx.coroutines.delay
import java.util.Collections

/**
 * Shows the saved chat of a live stream at the moment being watched. [clock] gives the broadcast
 * time of that moment, or null while it isn't known. Asking it often enough covers pausing,
 * seeking, speed and gaps in the saved video, without separate events for each.
 */
internal class LiveChatReplay(
    private val log: LiveChatLog,
    private val clock: () -> Long?,
    private val ownUserId: String?,
    private val show: (ChatMessage) -> Unit,
    private val clear: () -> Unit,
) {
    private var shownUntil: Long? = null
    private var shownVersion = 0
    private val shownEarly = Collections.synchronizedSet(HashSet<ChatMessage>())

    suspend fun run() {
        while (true) {
            step()
            delay(POLL_MS)
        }
    }

    /** The viewer's own new message appears at once. Every other message waits for its moment. */
    fun showsNow(message: ChatMessage): Boolean {
        val own = ownUserId != null && (message.replyParent ?: message).userId == ownUserId
        if (own) shownEarly.add(message)
        return own
    }

    fun step() {
        val now = clock() ?: return
        val until = shownUntil
        val version = log.historyVersion
        if (until == null || version != shownVersion || now < until - JITTER_MS || now > until + SEEK_MS) {
            shownVersion = version
            shownUntil = now
            clear()
            shownEarly.clear()
            log.before(now, HISTORY_MESSAGES).forEach(show)
        } else if (now > until) {
            shownUntil = now
            log.between(until, now).filterNot(shownEarly::remove).forEach(show)
        }
    }

    companion object {
        const val POLL_MS = 250L
        const val SEEK_MS = 20_000L
        const val JITTER_MS = 1_000L
        const val HISTORY_MESSAGES = 50
    }
}
