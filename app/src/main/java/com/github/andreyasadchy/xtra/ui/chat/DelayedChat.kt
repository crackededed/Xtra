package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage

/**
 * Live chat held back by [delayMs], because it arrives before the video it is about.
 * Chat connections add to it from their own threads; [release] runs on the main thread.
 */
internal class DelayedChat(
    private val elapsedMs: () -> Long,
    private val wallMs: () -> Long,
) {
    private class Entry(val receivedAt: Long, val message: ChatMessage)

    private val entries = ArrayDeque<Entry>()

    /** Applies to waiting messages too. */
    @Volatile var delayMs = 0L

    /** Whether chat is delayed, or still catching up after the delay was turned off. */
    val isActive: Boolean get() = delayMs > 0L || synchronized(entries) { entries.isNotEmpty() }

    /** False when the message should be shown now: chat isn't delayed, or it is a notice about the connection, which has no time. */
    fun hold(message: ChatMessage): Boolean = synchronized(entries) {
        if (timeOf(message) == null || !isActive) return false
        entries.add(Entry(elapsedMs(), message))
        true
    }

    /** Holds the messages of a channel's history that are too recent to show yet, and returns the others. */
    fun holdRecent(history: List<ChatMessage>): List<ChatMessage> = synchronized(entries) {
        if (delayMs == 0L) return history
        val waiting = entries.mapNotNullTo(HashSet()) { LiveChatLog.keyOf(it.message) }
        val now = elapsedMs()
        val (recent, older) = history.filterNot { LiveChatLog.keyOf(it) in waiting }
            .partition { message -> timeOf(message)?.let { wallMs() - it < delayMs } == true }
        // A clock that is behind must not hold them any longer than a message that just arrived.
        val merged = (recent.map { Entry(now - (wallMs() - timeOf(it)!!).coerceAtLeast(0L), it) } + entries).sortedBy { it.receivedAt }
        entries.clear()
        entries.addAll(merged)
        older
    }

    /** Takes out the messages that have waited long enough, oldest first. */
    fun release(): List<ChatMessage> = synchronized(entries) {
        if (entries.isEmpty()) return emptyList()
        val until = elapsedMs() - delayMs
        buildList { while (entries.isNotEmpty() && entries.first().receivedAt <= until) add(entries.removeFirst().message) }
    }

    fun find(id: String): ChatMessage? = synchronized(entries) { entries.lastOrNull { it.message.id == id }?.message }

    /** A moderator deleted this message before it was shown. */
    fun remove(id: String) = removeWhere { it.id == id }

    /** A moderator removed a viewer's messages, or everyone's without a [userId] and [userLogin]. Notices stay. */
    fun removeSentBy(userId: String?, userLogin: String?) = removeWhere {
        it.systemMsg == null && ((userId == null && userLogin == null) ||
            (userId != null && it.userId == userId) || (userLogin != null && it.userLogin.equals(userLogin, true)))
    }

    fun clear() = synchronized(entries) { entries.clear() }

    private fun removeWhere(predicate: (ChatMessage) -> Boolean) = synchronized(entries) {
        entries.removeAll { predicate(it.message.replyParent ?: it.message) }
        Unit
    }

    private fun timeOf(message: ChatMessage): Long? = message.timestamp ?: message.replyParent?.timestamp

    companion object {
        const val POLL_MS = 250L
    }
}
