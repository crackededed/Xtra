package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage

/**
 * The live chat that belongs to the video in the local rewind buffer, in the order it was sent.
 * Chat connections write to it from their own threads while a rewind reads it on the main thread.
 *
 * [oldestVideoTime] is the broadcast time of the oldest saved video, or null when none is saved.
 * Older messages are dropped, except for a little history to show above that moment.
 */
class LiveChatLog(private val oldestVideoTime: () -> Long?) {
    private class Entry(val time: Long, val key: String?, val message: ChatMessage)

    private val entries = ArrayDeque<Entry>()
    private val keys = HashSet<String>()

    /** Changes when older messages arrive, so a rewind can show what it has missed. */
    @Volatile var historyVersion = 0
        private set

    val size: Int get() = synchronized(entries) { entries.size }

    /** False when the message has no time to place it by. A message already saved is not saved again. */
    fun add(message: ChatMessage): Boolean {
        val time = timeOf(message) ?: return false
        synchronized(entries) {
            insert(time, message)
            trim()
        }
        return true
    }

    /** Adds messages loaded from the channel's history, which overlap what is already saved. */
    fun addHistory(messages: List<ChatMessage>) = synchronized(entries) {
        var added = false
        messages.forEach { message -> timeOf(message)?.let { if (insert(it, message)) added = true } }
        trim()
        if (added) historyVersion++
    }

    private fun insert(time: Long, message: ChatMessage): Boolean {
        val key = keyOf(message)
        if (key != null && !keys.add(key)) return false
        entries.add(indexAfter(time), Entry(time, key, message))
        return true
    }

    private fun trim() {
        val oldest = oldestVideoTime()
        val limit = if (oldest != null) MAX_MESSAGES else MAX_MESSAGES_WITHOUT_VIDEO
        while (entries.size > limit || (oldest != null && entries.isNotEmpty() && entries.first().time < oldest - HISTORY_MS)) {
            entries.removeFirst().key?.let(keys::remove)
        }
    }

    fun find(id: String): ChatMessage? = synchronized(entries) { entries.lastOrNull { it.message.id == id }?.message }

    /** A moderator deleted this message. Its key stays, so loading history again doesn't bring it back. */
    fun remove(id: String) = removeWhere { (it.replyParent ?: it).id == id }

    /** A moderator removed a viewer's messages, or everyone's without a [userId] and [userLogin]. Notices stay. */
    fun removeSentBy(userId: String?, userLogin: String?, until: Long?) = synchronized(entries) {
        val everyone = userId == null && userLogin == null
        entries.removeAll { entry ->
            val sender = entry.message.replyParent ?: entry.message
            sender.systemMsg == null && (until == null || entry.time <= until) &&
                (everyone || (userId != null && sender.userId == userId) || (userLogin != null && sender.userLogin.equals(userLogin, true)))
        }
        Unit
    }

    private fun removeWhere(predicate: (ChatMessage) -> Boolean) = synchronized(entries) {
        entries.removeAll { predicate(it.message) }
        Unit
    }

    /** Messages sent after [after], up to and including [until]. */
    fun between(after: Long, until: Long): List<ChatMessage> = synchronized(entries) {
        slice(indexAfter(after), indexAfter(until))
    }

    /** The last [count] messages sent up to and including [until]. */
    fun before(until: Long, count: Int): List<ChatMessage> = synchronized(entries) {
        val end = indexAfter(until)
        slice((end - count).coerceAtLeast(0), end)
    }

    private fun slice(from: Int, to: Int): List<ChatMessage> = (from until to).map { entries[it].message }

    /** Where a message sent at [time] goes: after those sent at the same time. */
    private fun indexAfter(time: Long): Int {
        var low = 0
        var high = entries.size
        while (low < high) {
            val middle = (low + high) ushr 1
            if (entries[middle].time <= time) low = middle + 1 else high = middle
        }
        return low
    }

    companion object {
        /** About 15 to 25 MB in the fastest chats. A small buffer at low quality can span many hours. */
        const val MAX_MESSAGES = 15_000

        /** Chat connects before the player saves its first video, and some players save none. */
        const val MAX_MESSAGES_WITHOUT_VIDEO = 1_000
        const val HISTORY_MS = 60_000L

        // The quoted line above a reply is a message of its own, sent together with the reply.
        private fun timeOf(message: ChatMessage): Long? = message.timestamp ?: message.replyParent?.timestamp

        internal fun keyOf(message: ChatMessage): String? = message.id
            ?: message.replyParent?.id?.let { "reply $it" }
            ?: message.systemMsg?.let { "${message.timestamp} $it" }
    }
}
