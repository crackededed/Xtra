package com.github.andreyasadchy.xtra.ui.chat

import android.app.Application
import android.graphics.drawable.ColorDrawable
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.model.chat.ChannelPointReward
import com.github.andreyasadchy.xtra.model.chat.ChatMessage
import com.github.andreyasadchy.xtra.ui.UiTestRender
import com.google.android.material.color.MaterialColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [28])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ChatRowBackgroundTest {
    private val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.BaseDarkTheme)
    private val store = ChatMessageStore().apply {
        append(ChatMessage(message = "first"))
        append(ChatMessage(userName = "Chatter", color = "#3366CC", message = "second"))
        drain()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [34], qualifiers = "w360dp-mdpi")
    fun `portrait chat keeps the same layout with alternating backgrounds`() {
        store.clear()
        store.append(ChatMessage(userName = "Alice", color = "#CC5577", message = "Which map is next?"))
        store.append(ChatMessage(userName = "Rowan", color = "#3366CC", message = "That last round was so close, I had to go back and watch it again."))
        store.append(ChatMessage(userName = "Lee", color = "#319774", message = "Two seconds left!"))
        store.append(ChatMessage(userName = "Alice", color = "#CC5577", message = "What a finish"))
        store.drain()
        for ((name, theme) in listOf("light" to R.style.BaseLightTheme, "dark" to R.style.BaseDarkTheme)) {
            val adapter = adapter(name == "light")
            val rows = LinearLayout(ContextThemeWrapper(context, theme)).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(MaterialColors.getColor(this, android.R.attr.colorBackground))
            }
            val holders = List(adapter.itemCount) { adapter.onCreateViewHolder(rows, 0).also { rows.addView(it.itemView) } }
            fun render(enabled: Boolean): Int {
                adapter.alternatingBackgrounds = enabled
                holders.forEachIndexed { index, holder -> adapter.onBindViewHolder(holder, index) }
                rows.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
                rows.layout(0, 0, 360, rows.measuredHeight)
                UiTestRender.save(rows, "chat-$name-alternating-$enabled")
                return rows.height
            }
            assertEquals(render(false), render(true))
        }
    }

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
            fun usernameColor() = (holder.textView.text as Spanned)
                .getSpans(0, 1, ForegroundColorSpan::class.java).single().foregroundColor
            val originalColor = usernameColor()
            adapter.alternatingBackgrounds = true
            val shade = if (light) 0x0D000000 else 0x10FFFFFF
            assertEquals(shade, background(1))
            assertEquals(original, holder.textView.text.toString())
            assertEquals(originalColor, usernameColor())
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
            store.messages[1] = message
            adapter.onBindViewHolder(holder, 1)
            assertEquals(context.getColor(color), (holder.textView.background as ColorDrawable).color)
        }
    }

    private fun adapter(light: Boolean) = ChatAdapter(
        messages = store.messages, isAlternateRow = store::isAlternateRow,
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
