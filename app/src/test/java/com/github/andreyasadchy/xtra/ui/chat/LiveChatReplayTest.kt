package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.chat.Reply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveChatReplayTest {
    private var oldestVideo: Long? = 0L
    private val log = LiveChatLog { oldestVideo }
    private var clock: Long? = null
    private val screen = mutableListOf<String?>()
    private val replay = LiveChatReplay(log, { clock }, "me", { screen += it.message ?: it.systemMsg }, { screen.clear() })

    private fun message(second: Int, user: String = "user", text: String = "$second") =
        ChatMessage(id = "id-$text", userId = user, userLogin = user, message = text, timestamp = second * 1000L)

    private fun stepAt(second: Int): List<String?> {
        clock = second * 1000L
        replay.step()
        return screen.toList()
    }

    private fun texts(until: Int = Int.MAX_VALUE) = log.before(until * 1000L, Int.MAX_VALUE).map { it.message ?: it.systemMsg }

    // The saved chat.

    @Test fun `messages are kept in the order they were sent`() {
        listOf(3, 1, 2, 2).forEach { log.add(message(it)) }
        assertEquals(listOf("1", "2", "3"), texts())
    }

    @Test fun `a message without a time is not kept`() {
        assertFalse(log.add(ChatMessage(systemMsg = "Connected")))
        assertEquals(0, log.size)
    }

    @Test fun `a quoted line stays with its reply`() {
        val reply = message(5)
        log.add(ChatMessage(reply = Reply(message = "quoted"), isReply = true, replyParent = reply))
        log.add(reply)
        log.add(message(6))
        assertEquals(3, log.size)
        log.remove("id-5")
        assertEquals(listOf("6"), texts())
    }

    @Test fun `history fills a gap without repeating what is saved`() {
        log.add(message(1))
        log.add(message(9))
        val version = log.historyVersion
        log.addHistory(listOf(message(1), message(5), message(9)))
        assertEquals(listOf("1", "5", "9"), texts())
        assertEquals(version + 1, log.historyVersion)
        log.addHistory(listOf(message(5)))
        assertEquals("nothing new", version + 1, log.historyVersion)
    }

    @Test fun `chat older than the saved video is dropped after a minute`() {
        (0..200).forEach { log.add(message(it)) }
        oldestVideo = 100_000
        log.add(message(201))
        assertEquals("40", texts().first())
    }

    @Test fun `chat is limited with and without video`() {
        oldestVideo = null
        repeat(LiveChatLog.MAX_MESSAGES_WITHOUT_VIDEO + 5) { log.add(message(it)) }
        assertEquals(LiveChatLog.MAX_MESSAGES_WITHOUT_VIDEO, log.size)
        oldestVideo = 0L
        repeat(LiveChatLog.MAX_MESSAGES + 5) { log.add(ChatMessage(id = "b$it", message = "b$it", timestamp = 5_000_000L + it)) }
        assertEquals(LiveChatLog.MAX_MESSAGES, log.size)
    }

    @Test fun `what a moderator removes does not come back, not even with the history`() {
        listOf(message(1, "bad"), message(2, "good"), message(3, "bad")).forEach(log::add)
        assertNotNull(log.find("id-2"))
        log.remove("id-2")
        assertNull(log.find("id-2"))
        log.removeSentBy("bad", null, 3_000)
        log.add(message(4, "bad"))
        log.addHistory(listOf(message(1, "bad"), message(2, "good")))
        assertEquals("only what was sent after the timeout", listOf("4"), texts())
    }

    @Test fun `clearing the chat keeps the notices`() {
        log.add(message(1))
        log.add(ChatMessage(systemMsg = "Cleared", timestamp = 2_000))
        log.removeSentBy(null, null, 2_000)
        assertEquals(listOf("Cleared"), texts())
    }

    // Showing it.

    @Test fun `a rewind shows earlier messages, then each one at its moment`() {
        (0..100).forEach { log.add(message(it)) }
        assertEquals((11..60).map { "$it" }, stepAt(60))
        assertEquals("nothing new while paused", 50, stepAt(60).size)
        assertEquals("61", stepAt(61).last())
        assertEquals(listOf("61", "62", "63"), stepAt(63).takeLast(3))
        assertEquals(53, screen.size)
    }

    @Test fun `nothing shows until the moment is known`() {
        log.add(message(1))
        replay.step()
        assertTrue(screen.isEmpty())
    }

    @Test fun `seeking either way starts over there`() {
        (0..300).forEach { log.add(message(it)) }
        stepAt(200)
        assertEquals((71..120).map { "$it" }, stepAt(120))
        assertEquals((201..250).map { "$it" }, stepAt(250))
    }

    @Test fun `a small step back does not repeat messages`() {
        (0..10).forEach { log.add(message(it)) }
        stepAt(10)
        clock = 9_500
        replay.step()
        assertEquals(11, screen.size)
        log.add(message(11))
        assertEquals(12, stepAt(11).size)
    }

    @Test fun `messages received during the rewind wait for their moment`() {
        log.add(message(10))
        stepAt(10)
        val live = message(40)
        log.add(live)
        assertFalse(replay.showsNow(live))
        assertEquals(listOf("10"), stepAt(25))
        assertEquals(listOf("10", "40"), stepAt(40))
    }

    @Test fun `the viewer's own message shows at once and only once`() {
        log.add(message(10))
        stepAt(10)
        val own = message(20, "me")
        log.add(own)
        assertTrue(replay.showsNow(own))
        screen += own.message
        assertEquals(listOf("10", "20"), stepAt(20))
        stepAt(30)
        assertEquals("back in place after a seek", listOf("10", "20"), stepAt(25))
    }

    @Test fun `history that arrives late is shown`() {
        log.add(message(10))
        assertEquals(listOf("10"), stepAt(10))
        log.addHistory(listOf(message(8), message(9)))
        assertEquals(listOf("8", "9", "10"), stepAt(10))
    }
}
