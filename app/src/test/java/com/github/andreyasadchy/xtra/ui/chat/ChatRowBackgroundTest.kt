package com.github.andreyasadchy.xtra.ui.chat

import android.app.Application
import android.graphics.drawable.ColorDrawable
import android.view.ContextThemeWrapper
import android.widget.FrameLayout
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.model.chat.ChannelPointReward
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChatRowBackgroundTest {
    private val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.BaseDarkTheme)
    private val messages = mutableListOf(ChatMessage(message = "first"), ChatMessage(message = "second"))

    @Test fun `recycled rows clear shading and floating chat keeps its own surface`() {
        for (light in listOf(false, true)) {
            val adapter = adapter(light)
            val holder = adapter.onCreateViewHolder(FrameLayout(context), 0)
            fun background(row: Int): Int? {
                adapter.onBindViewHolder(holder, row)
                return (holder.textView.background as? ColorDrawable)?.color
            }
            assertNull(background(1))
            val original = holder.textView.text.toString()
            adapter.alternatingBackgrounds = true
            val shade = if (light) 0x0D000000 else 0x10FFFFFF
            assertEquals(shade, background(1))
            assertEquals(original, holder.textView.text.toString())
            assertNull(background(0))
            adapter.setOverlayStyle(ChatOverlayStyle(ChatOverlayStyle.Treatment.HALO, false, 1f, false), true)
            assertNull(background(1))
            adapter.setOverlayStyle(null, true)
            assertEquals(shade, background(1))
            adapter.alternatingBackgrounds = false
            assertNull(background(1))
        }
    }

    @Test fun `message highlights win over the alternating background`() {
        val adapter = adapter(false).apply { alternatingBackgrounds = true }
        val holder = adapter.onCreateViewHolder(FrameLayout(context), 0)
        for ((message, color) in listOf(
            ChatMessage(message = "hello", isFirst = true) to R.color.chatMessageFirst,
            ChatMessage(message = "hello", reward = ChannelPointReward(id = "1")) to R.color.chatMessageReward,
            ChatMessage(message = "hello", systemMsg = "notice") to R.color.chatMessageNotice,
            ChatMessage(message = "@viewer", userId = "1", userLogin = "other") to R.color.chatMessageMention,
        )) {
            messages[1] = message
            adapter.onBindViewHolder(holder, 1)
            assertEquals(context.getColor(color), (holder.textView.background as ColorDrawable).color)
        }
    }

    private fun adapter(light: Boolean) = ChatAdapter(
        messages = messages, isAlternateRow = { it % 2 == 1 },
        localTwitchEmotes = emptyList(), thirdPartyEmotes = EmoteNameIndex(),
        globalBadges = emptyList(), channelBadges = emptyList(), cheerEmotes = emptyList(),
        namePaints = emptyList(), stvBadges = emptyList(), personalEmoteSets = emptyMap(), stvUsers = emptyMap(),
        enableTimestamps = false, timestampFormat = null, firstMsgVisibility = 1, firstChatMsg = "",
        redeemedChatMsg = "", redeemedNoMsg = "", rewardChatMsg = "", replyMessage = "",
        useRandomColors = false, useReadableColors = true, isLightTheme = light, nameDisplay = null,
        useBoldNames = false, showNamePaints = false, showStvBadges = false, showPersonalEmotes = false,
        showSystemMessageEmotes = false, chatUrl = null, getEmoteBytes = null, messageTextSize = 14f,
        emoteSize = 24, badgeSize = 18, emoteQuality = "1", animateGifs = false, enableOverlayEmotes = false,
        translateMessage = { _, _ -> }, showLanguageDownloadDialog = { _, _ -> }, channelId = null,
        loggedInUser = "viewer", messageClickListener = null, replyClickListener = null, imageClickListener = null,
    )
}
