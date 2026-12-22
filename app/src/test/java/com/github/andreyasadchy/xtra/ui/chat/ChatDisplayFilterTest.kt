package com.github.andreyasadchy.xtra.ui.chat

import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.chat.Reply
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDisplayFilterTest {
    private val filter = ChatDisplayFilter(" @Bot , spammer", "cat, follow now, C++")

    @Test fun `users match their exact login case insensitively`() {
        assertTrue(filter.hides(ChatMessage(userLogin = "BOT", message = "hi")))
        assertFalse(filter.hides(ChatMessage(userLogin = "robot", message = "hi")))
    }

    @Test fun `words and phrases match at boundaries and punctuation is literal`() {
        assertTrue(filter.hides(ChatMessage(userLogin = "viewer", message = "The CAT!")))
        assertTrue(filter.hides(ChatMessage(userLogin = "viewer", message = "Please follow now.")))
        assertTrue(filter.hides(ChatMessage(userLogin = "viewer", message = "I use C++.")))
        assertFalse(filter.hides(ChatMessage(userLogin = "viewer", message = "category c")))
    }

    @Test fun `reply headers cannot show a filtered parent or quote and notices remain`() {
        val parent = ChatMessage(userLogin = "spammer", message = "hello")
        val quote = Reply(userLogin = "viewer", message = "good morning")
        assertTrue(filter.hides(ChatMessage(reply = quote, isReply = true, replyParent = parent)))
        assertTrue(filter.hides(ChatMessage(reply = Reply(userLogin = "bot"), isReply = true)))
        assertFalse(filter.hides(ChatMessage(userLogin = "bot", systemMsg = "Subscribed")))
        assertFalse(filter.hides(ChatMessage(systemMsg = "Room status")))
    }

    @Test fun `a notice keeps its system text while hiding its matching user-supplied body`() {
        val line = filter.visibleLine(ChatMessage(userLogin = "viewer", systemMsg = "Subscribed", message = "A cat!"))!!
        assertEquals("Subscribed", line.systemMsg)
        assertNull(line.message)
        assertTrue(filter.hidesContent("bot", "Deleted body"))
        assertTrue(filter.hidesContent("viewer", "A cat!"))
    }

    @Test fun `case folding handles non-ASCII phrases`() {
        assertTrue(ChatDisplayFilter(null, "café").hides(ChatMessage(userLogin = "viewer", message = "CAFÉ")))
    }
}
