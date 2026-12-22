package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DelayedChatTest {
    private var now = 100_000L
    private var clockError = 0L
    private val chat = DelayedChat({ now }, { now + clockError }).apply { delayMs = 5_000 }

    private fun message(id: String, at: Long = now, user: String = "user") =
        ChatMessage(id = id, userId = user, userLogin = user, message = id, timestamp = at)

    private fun released(after: Long = 0): List<String?> {
        now += after
        return chat.release().map { it.id }
    }

    @Test fun `messages wait for the delay and keep their order`() {
        assertTrue(chat.hold(message("a")))
        now += 1_000
        assertTrue(chat.hold(message("b")))
        assertEquals(emptyList<String>(), released(after = 3_999))
        assertEquals(listOf("a"), released(after = 1))
        assertEquals(listOf("b"), released(after = 1_000))
    }

    @Test fun `without a delay nothing waits`() {
        chat.delayMs = 0
        assertFalse(chat.hold(message("a")))
        assertEquals(listOf("h"), chat.holdRecent(listOf(message("h"))).map { it.id })
    }

    @Test fun `a connection notice is shown at once`() {
        assertFalse(chat.hold(ChatMessage(systemMsg = "Connected")))
    }

    @Test fun `turning the delay off releases what waits before anything newer`() {
        chat.hold(message("a"))
        chat.delayMs = 0
        assertTrue("stays behind the waiting message", chat.hold(message("b")))
        assertEquals(listOf("a", "b"), released())
        assertFalse(chat.hold(message("c")))
    }

    @Test fun `changing the delay applies to waiting messages`() {
        chat.hold(message("a"))
        chat.delayMs = 10_000
        assertEquals(emptyList<String>(), released(after = 6_000))
        chat.delayMs = 2_000
        assertEquals(listOf("a"), released())
    }

    @Test fun `recent history waits and does not repeat a waiting message`() {
        chat.hold(message("live"))
        val shown = chat.holdRecent(listOf(message("old", at = now - 60_000), message("new", at = now - 2_000), message("live")))
        assertEquals(listOf("old"), shown.map { it.id })
        assertEquals(listOf("new"), released(after = 3_000))
        assertEquals(listOf("live"), released(after = 2_000))
    }

    @Test fun `a clock that is behind holds history no longer than the delay`() {
        clockError = -600_000
        chat.holdRecent(listOf(message("a")))
        assertEquals(listOf("a"), released(after = 5_000))
    }

    @Test fun `messages a moderator removed while they waited never appear`() {
        listOf(message("a"), message("b", user = "spammer"), message("c"), ChatMessage(systemMsg = "Raid", userId = "spammer", timestamp = now)).forEach(chat::hold)
        assertEquals("a", chat.find("a")?.id)
        chat.remove("a")
        chat.removeSentBy("spammer", null)
        assertEquals(listOf("c", null), released(after = 5_000))
        chat.hold(message("d"))
        chat.removeSentBy(null, null)
        assertEquals(emptyList<String>(), released(after = 5_000))
    }
}
