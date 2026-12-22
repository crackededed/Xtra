package com.github.andreyasadchy.xtra.ui.chat

import android.app.Application
import android.os.Bundle
import android.os.Looper
import androidx.core.content.edit
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.model.misc.RecentMessagesResponse
import com.github.andreyasadchy.xtra.repository.PlayerRepository
import com.github.andreyasadchy.xtra.ui.player.LiveDvr
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.chat.ChatReadWebSocket
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [23, 28])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChatNetworkRestorationTest {
    @Test fun `overlapping history loads coalesce and reconnect retries only interrupted history`() = runBlocking<Unit> {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.prefs()
        val original = prefs.getBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, true)
            .takeIf { prefs.contains(C.CHAT_USE_GQL_RECENT_MESSAGES) }
        prefs.edit { putBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, false) }
        val player: PlayerRepository = mock()
        val pending = CompletableDeferred<RecentMessagesResponse>()
        whenever(player.loadRecentMessages("OkHttp", "example", "100")).doSuspendableAnswer { pending.await() }
        val model = model(player)
        ReflectionHelpers.setField(model, "chatReadJob", Job())
        val looper = shadowOf(Looper.getMainLooper())
        try {
            model.loadRecentMessages("OkHttp", "123", "example")
            model.loadRecentMessages("OkHttp", "123", "example")
            looper.idle()
            verify(player, times(1)).loadRecentMessages("OkHttp", "example", "100")

            model.onNetworkLost()
            pending.complete(RecentMessagesResponse(emptyList()))
            looper.idle()
            model.resumeLive("123", "example")
            looper.idle()
            verify(player, times(2)).loadRecentMessages("OkHttp", "example", "100")

            model.resumeLive("123", "example")
            looper.idle()
            verify(player, times(2)).loadRecentMessages("OkHttp", "example", "100")
        } finally {
            pending.cancel()
            ReflectionHelpers.callInstanceMethod<Unit>(model, "onCleared")
            prefs.edit {
                if (original == null) remove(C.CHAT_USE_GQL_RECENT_MESSAGES)
                else putBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, original)
            }
        }
    }

    @Test fun `a reconnect adds the missed messages to the saved chat but not to the chat on screen`() = runBlocking<Unit> {
        val app = RuntimeEnvironment.getApplication()
        val prefs = app.prefs()
        val original = prefs.getBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, true)
            .takeIf { prefs.contains(C.CHAT_USE_GQL_RECENT_MESSAGES) }
        prefs.edit { putBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, false) }
        val player: PlayerRepository = mock()
        whenever(player.loadRecentMessages("OkHttp", "example", "800")).thenReturn(RecentMessagesResponse(listOf(
            "@display-name=Ann;id=seen;rm-received-ts=1000;tmi-sent-ts=1000;user-id=1 :ann!ann@ann.tmi.twitch.tv PRIVMSG #example :before",
            "@display-name=Ben;id=missed;rm-received-ts=2000;tmi-sent-ts=2000;user-id=2 :ben!ben@ben.tmi.twitch.tv PRIVMSG #example :during",
        )))
        val log = LiveChatLog { null }
        log.add(ChatMessage(id = "seen", message = "before", timestamp = 1000))
        val liveDvr: LiveDvr = mock { on { chatLog("123") } doReturn log }
        val model = model(player, liveDvr)
        ReflectionHelpers.setField(model, "savedChatChannel", "123")
        ReflectionHelpers.setField(model, "recentMessagesLoaded", true)
        val looper = shadowOf(Looper.getMainLooper())
        try {
            model.onChatJoined("123", "example")
            looper.idle()
            verify(player, never()).loadRecentMessages(any(), any(), any())
            model.onChatJoined("123", "example")
            looper.idle()
            assertEquals(listOf("seen", "missed"), log.between(0, 5000).map { it.id })
            assertTrue(model.chatMessages.isEmpty())
        } finally {
            ReflectionHelpers.callInstanceMethod<Unit>(model, "onCleared")
            prefs.edit {
                if (original == null) remove(C.CHAT_USE_GQL_RECENT_MESSAGES)
                else putBoolean(C.CHAT_USE_GQL_RECENT_MESSAGES, original)
            }
        }
    }

    @Test fun `disconnecting stops the chat of a rewind and reconnecting continues it`() {
        val log = LiveChatLog { null }
        log.add(ChatMessage(id = "1", message = "hello", timestamp = 1000))
        val liveDvr: LiveDvr = mock { on { openChatLog("123") } doReturn log }
        val model = model(liveDvr = liveDvr)
        val looper = shadowOf(Looper.getMainLooper())
        var now = 1000L
        ReflectionHelpers.setField(model, "savedChatChannel", "123")
        model.rewindClock = { now }
        try {
            model.startLiveChatReplay()
            looper.idleFor(Duration.ofSeconds(1))
            assertEquals(listOf("1"), model.chatMessages.map { it.id })

            model.disconnect()
            log.add(ChatMessage(id = "2", message = "later", timestamp = 2000))
            now = 3000
            looper.idleFor(Duration.ofSeconds(1))
            assertEquals("only the notice", listOf<String?>(null), model.chatMessages.map { it.id })

            model.startLiveChatReplay()
            looper.idleFor(Duration.ofSeconds(1))
            assertEquals(listOf("1", "2"), model.chatMessages.map { it.id })
        } finally {
            ReflectionHelpers.callInstanceMethod<Unit>(model, "onCleared")
        }
    }

    @Test fun `live chat waits for the chosen delay, but the viewer's own message does not`() {
        val context = RuntimeEnvironment.getApplication()
        context.prefs().edit().putInt(C.CHAT_DELAY, 5).commit()
        context.tokenPrefs().edit().putString(C.USER_ID, "me").commit()
        val model = model()
        val looper = shadowOf(Looper.getMainLooper())
        fun shown() = model.chatMessages.map { it.id }
        fun receive(id: String, user: String = "other") =
            model.onMessage(ChatMessage(id = id, userId = user, message = id, timestamp = System.currentTimeMillis()))
        try {
            model.updateChatDelay()
            receive("a channel page is not delayed")
            looper.idleFor(Duration.ofSeconds(1))
            assertEquals(1, shown().size)

            ReflectionHelpers.setField(model, "canDelayChat", true)
            model.updateChatDelay()
            receive("1")
            receive("mine", user = "me")
            looper.idleFor(Duration.ofSeconds(2))
            assertEquals(listOf("mine"), shown().drop(1))
            looper.idleFor(Duration.ofSeconds(4))
            assertEquals(listOf("mine", "1"), shown().drop(1))

            receive("2")
            context.prefs().edit().putInt(C.CHAT_DELAY, 0).commit()
            looper.idleFor(Duration.ofSeconds(1))
            assertEquals(listOf("mine", "1", "2"), shown().drop(1))
        } finally {
            context.tokenPrefs().edit().remove(C.USER_ID).commit()
            ReflectionHelpers.callInstanceMethod<Unit>(model, "onCleared")
        }
    }

    private fun model(player: PlayerRepository = mock(), liveDvr: LiveDvr = mock()) = spy(ChatViewModel(RuntimeEnvironment.getApplication(),
        mock(), mock(), mock(), player, null, Json, liveDvr)).also {
        doNothing().whenever(it).startLiveChat(anyOrNull(), any())
    }

    private fun fragment(model: ChatViewModel, live: Boolean = true) = spy(ChatFragment().also {
        ReflectionHelpers.setField(it, "viewModel\$delegate", lazyOf(model))
        it.arguments = Bundle().apply {
            putBoolean("isLive", live)
            putString("channel_id", "123")
            putString("channel_login", "example")
        }
    }).also { doReturn(true).whenever(it).isResumed }

    @Test fun `network loss cancels active retry jobs and validated restoration reconnects live chat`() {
        val model = model()
        val read = Job()
        val write = Job()
        val pubSub = Job()
        val stv = Job()
        val reader = mock<ChatReadWebSocket>()
        ReflectionHelpers.setField(model, "started", true)
        ReflectionHelpers.setField(model, "chatReadJob", read)
        ReflectionHelpers.setField(model, "chatWriteJob", write)
        ReflectionHelpers.setField(model, "pubSubJob", pubSub)
        ReflectionHelpers.setField(model, "stvEventApiJob", stv)
        ReflectionHelpers.setField(model, "chatReadWebSocket", reader)
        val fragment = fragment(model)
        fragment.onNetworkLost()
        assertFalse(read.isActive)
        assertFalse(write.isActive)
        assertFalse(pubSub.isActive)
        assertFalse(stv.isActive)
        runBlocking { verify(reader, timeout(2000)).disconnect(read) }
        fragment.onNetworkRestored()
        verify(model).startLiveChat("123", "example")
    }

    @Test fun `manual disconnect and replay remain excluded while an active connection is preserved`() {
        val model = model()
        val active = Job()
        ReflectionHelpers.setField(model, "chatReadJob", active)
        val live = fragment(model)
        live.onNetworkRestored()
        verify(model, never()).startLiveChat(anyOrNull(), any())
        fragment(model, live = false).onNetworkLost()
        assertTrue("Replay must not cancel the live job", active.isActive)
        model.autoReconnect = false
        live.onNetworkLost()
        live.onNetworkRestored()
        verify(model, never()).startLiveChat(anyOrNull(), any())
        assertFalse(model.autoReconnect)
    }
}
