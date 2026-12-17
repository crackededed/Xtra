package com.github.andreyasadchy.xtra.ui.player

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.appcompat.app.AppCompatActivity
import androidx.test.platform.app.InstrumentationRegistry
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.FragmentPlayerBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerSpeedPopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerVolumeOverlayBinding
import com.github.andreyasadchy.xtra.model.VideoQuality
import com.github.andreyasadchy.xtra.model.ui.Game
import com.github.andreyasadchy.xtra.ui.UiTestRender
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.main.TvResumeStore
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [28], qualifiers = "w960dp-h540dp-land-television-mdpi")
class PlayerTvRemoteTest {
    private lateinit var activity: ActivityController<AppCompatActivity>
    private val context: Context get() = ContextThemeWrapper(activity.get(), R.style.BaseDarkTheme)

    @Before fun setup() {
        // Native Robolectric windows default to touch mode. Start in remote mode
        // before attachment so ordinary (non-touch-focusable) controls can focus.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        activity = Robolectric.buildActivity(AppCompatActivity::class.java).apply {
            get().setTheme(R.style.BaseDarkTheme)
        }.setup().visible()
        context.prefs().edit { clear() }
    }

    @After fun teardown() {
        activity.pause().stop().destroy()
    }

    @Test fun `first center reveals controls without playing and next center invokes focused action`() {
        val (fragment, binding) = player()
        var clicks = 0
        binding.playerControls.playPause.setOnClickListener { clicks++ }
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        measure(binding.root, 960, 540)
        assertTrue(binding.playerControls.playPause.hasFocus())
        assertTrue(fragment.dispatchTvKeyEvent(KeyEvent(0, 100, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 1)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertEquals(0, clicks)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val event = key(action, KeyEvent.KEYCODE_DPAD_CENTER)
            assertFalse(fragment.dispatchTvKeyEvent(event))
            assertTrue(binding.root.dispatchKeyEvent(event))
        }
        assertEquals(1, clicks)
        UiTestRender.save(binding.playerControls.root, "tv-player-focused-controls")
    }

    @Test fun `live controls use a visible action when play pause is hidden`() {
        val (fragment, binding) = player()
        binding.playerControls.playPause.visibility = View.GONE
        binding.playerControls.quality.visibility = View.VISIBLE
        var clicks = 0
        binding.playerControls.quality.setOnClickListener { clicks++ }
        reveal(fragment)
        measure(binding.root, 960, 540)
        assertTrue(binding.playerControls.quality.isFocused)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            val event = key(action, KeyEvent.KEYCODE_DPAD_CENTER)
            assertFalse(fragment.dispatchTvKeyEvent(event))
            assertTrue(binding.root.dispatchKeyEvent(event))
        }
        assertEquals(1, clicks)
    }

    @Test fun `TV More quality keeps D-pad focus while options change`() =
        assertMoreQualityHandlesOptions(usingDpad = true)

    @Test
    @Config(qualifiers = "w392dp-h800dp-port-mdpi")
    fun `phone More quality remains open until the selector can open`() =
        assertMoreQualityHandlesOptions(usingDpad = false)

    private fun assertMoreQualityHandlesOptions(usingDpad: Boolean) {
        context.prefs().edit { putBoolean(C.PLAYER_MENU_QUALITY, true) }
        val (fragment, binding) = player()
        Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
        val model = Mockito.mock(PlayerViewModel::class.java)
        Mockito.doReturn(MutableStateFlow<List<Game>?>(null)).`when`(model).gamesList
        ReflectionHelpers.setField(fragment, "viewModel\$delegate", lazyOf(model))
        val menuButton = binding.playerControls.menu
        menuButton.visibility = View.VISIBLE
        binding.playerControls.quality.visibility = View.GONE
        val width = if (usingDpad) 960 else 392
        val height = if (usingDpad) 540 else 800
        binding.playerLayout.layoutParams = FrameLayout.LayoutParams(width, height)
        measure(binding.root, width, height)
        if (usingDpad) reveal(fragment)
        invoke(fragment, "showMorePopup")
        measure(binding.root, width, height)
        idle(250)
        val moreCard = requireNotNull(binding.root.findViewById<View>(R.id.morePopupCard))
        val row = requireNotNull(moreCard.findViewById<View>(R.id.menuQuality))
        val value = requireNotNull(moreCard.findViewById<TextView>(R.id.qualityValue))
        fun selectQuality() {
            if (usingDpad) {
                assertTrue(row.requestFocus())
                press(row, KeyEvent.KEYCODE_DPAD_CENTER)
            } else {
                assertTrue(row.performClick())
            }
            idle(250)
        }

        assertEquals(View.GONE, value.visibility)
        selectQuality()
        assertTrue(moreCard.isShown)
        assertEquals(context.getString(R.string.quality_options_unavailable), ShadowToast.getTextOfLatestToast())
        if (usingDpad) assertTrue(row.hasFocus())

        val quality = VideoQuality(name = "720p")
        Mockito.doReturn(listOf(quality)).`when`(model).qualities
        Mockito.doReturn(quality).`when`(model).quality
        fragment.setQualityText()
        assertEquals(View.VISIBLE, value.visibility)
        assertFalse(value.text.isNullOrBlank())

        Mockito.doReturn(null as List<VideoQuality>?).`when`(model).qualities
        Mockito.doReturn(null as VideoQuality?).`when`(model).quality
        fragment.setQualityText()
        assertEquals(View.GONE, value.visibility)
        assertEquals("", value.text.toString())
        selectQuality()
        assertTrue(moreCard.isShown)

        Mockito.doReturn(true).`when`(fragment).isRemotePlayback()
        fragment.setQualityText()
        assertEquals(context.getString(R.string.cast_auto_quality), value.text.toString())
        selectQuality()
        assertTrue(moreCard.isShown)
        assertEquals(context.getString(R.string.cast_quality_managed), ShadowToast.getTextOfLatestToast())
        Mockito.doReturn(false).`when`(fragment).isRemotePlayback()
        fragment.setQualityText()
        assertEquals(View.GONE, value.visibility)

        // The options are usable even if no selected-quality label is available.
        Mockito.doReturn(listOf(quality)).`when`(model).qualities
        selectQuality()
        assertFalse(moreCard.isAttachedToWindow)
        assertNotNull(binding.root.findViewById<View>(R.id.qualityPopupCard))
        val back = ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback")
        back.handleOnBackPressed()
        idle(250)
        assertNull(binding.root.findViewById<View>(R.id.qualityPopupCard))
        if (usingDpad) assertTrue(menuButton.hasFocus())
    }

    @Test fun `closing a popup restores its visible quick control`() {
        assertVolumePopupFocusRestored(quickControlVisible = true)
    }

    @Test fun `closing a More popup with its quick control hidden restores visible player focus`() {
        assertVolumePopupFocusRestored(quickControlVisible = false)
    }

    @Test fun `More Volume anchors near the menu button instead of the bottom when quick volume is hidden`() {
        val (fragment, binding) = player()
        Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
        binding.playerLayout.layoutParams = FrameLayout.LayoutParams(1060, 596)
        binding.playerControls.root.visibility = View.VISIBLE
        binding.playerControls.volume.visibility = View.GONE
        binding.playerControls.menu.visibility = View.VISIBLE
        measure(binding.root, 1060, 2376)

        fragment.showVolumeOverlay()
        measure(binding.root, 1060, 2376)
        idle(250)

        assertSame(binding.playerControls.menu, ReflectionHelpers.getField<View?>(fragment, "activePopupTrigger"))
        val lp = binding.playerPopupHost.playerPopupPanelContainer.layoutParams as FrameLayout.LayoutParams
        assertTrue("Expected Stream volume popup anchored near top controls, got topMargin=${lp.topMargin}", lp.topMargin < 400)
        ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback").handleOnBackPressed()
        idle(250)
        assertTrue(binding.playerControls.menu.isFocused)
    }

    @Test fun `remote input refreshes idle timeout and Back hides controls before minimize`() {
        val (fragment, binding) = player()
        reveal(fragment)
        idle(2500)
        assertFalse(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
        idle(1000)
        assertEquals(View.VISIBLE, binding.playerControls.root.visibility)
        val back = ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback")
        Mockito.doNothing().`when`(fragment).minimize()
        back.handleOnBackPressed()
        assertEquals(View.GONE, binding.playerControls.root.visibility)
        Mockito.verify(fragment, Mockito.never()).minimize()
        back.handleOnBackPressed()
        Mockito.verify(fragment).minimize()
        reveal(fragment)
        idle(3400)
        assertEquals(View.GONE, binding.playerControls.root.visibility)
    }

    @Test fun `late resume waits for TV volume and checks the gap again after dismissal`() {
        activity.windowFocusChanged(true)
        val accounts = context.tokenPrefs()
        accounts.edit {
            putString(C.USER_ID, "42")
            putString(C.PLAYER_TWITCH_VOD_RESUME, "42")
        }
        try {
            for (stillAhead in listOf(false, true)) {
                val (fragment, binding) = player()
                Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
                Mockito.doReturn(activity.get().lifecycle).`when`(fragment).lifecycle
                Mockito.doReturn(true).`when`(fragment).isAdded
                Mockito.doReturn(100_000L).`when`(fragment).getCurrentPosition()
                Mockito.doReturn(600_000L).`when`(fragment).getDuration()
                val model = Mockito.mock(PlayerViewModel::class.java)
                Mockito.doReturn(MutableStateFlow(true)).`when`(model).loaded
                ReflectionHelpers.setField(fragment, "viewModel\$delegate", lazyOf(model))
                ReflectionHelpers.setField(fragment, "videoType", PlayerFragment.VIDEO)
                binding.playerControls.volume.visibility = View.VISIBLE
                reveal(fragment)
                fragment.showVolumeOverlay()
                measure(binding.root, 960, 540)
                idle(250)
                VodResumePolicy.markReadSucceeded(fragment.requireArguments(), "42")
                ReflectionHelpers.setField(fragment, "pendingVodResumeSeconds", 120L)
                invoke(fragment, "tryShowPendingVodResumePrompt")
                assertNotNull(binding.root.findViewById<View>(R.id.volumeOverlayCard))
                assertNull(binding.root.findViewById<View>(R.id.vodResumePopupCard))
                if (!stillAhead) Mockito.doReturn(110_000L).`when`(fragment).getCurrentPosition()
                val back = ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback")
                back.handleOnBackPressed()
                idle(500)
                val resume = binding.root.findViewById<View>(R.id.vodResumeAcceptButton)
                assertEquals(stillAhead, resume != null)
                if (stillAhead) {
                    assertTrue(requireNotNull(resume).hasFocus())
                    back.handleOnBackPressed()
                    idle(250)
                    assertTrue(VodResumePolicy.isPromptHandled(fragment.requireArguments()))
                    Mockito.verify(fragment, Mockito.never()).minimize()
                }
            }
        } finally {
            accounts.edit {
                remove(C.USER_ID)
                remove(C.PLAYER_TWITCH_VOD_RESUME)
            }
        }
    }

    @Test fun `late resume waits while a TV dialog holds window focus and opens when focus returns`() {
        val accounts = context.tokenPrefs()
        accounts.edit {
            putString(C.USER_ID, "42")
            putString(C.PLAYER_TWITCH_VOD_RESUME, "42")
        }
        try {
            val (fragment, binding) = player()
            Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
            Mockito.doReturn(activity.get().lifecycle).`when`(fragment).lifecycle
            Mockito.doReturn(true).`when`(fragment).isAdded
            Mockito.doReturn(100_000L).`when`(fragment).getCurrentPosition()
            Mockito.doReturn(600_000L).`when`(fragment).getDuration()
            val model = Mockito.mock(PlayerViewModel::class.java)
            Mockito.doReturn(MutableStateFlow(true)).`when`(model).loaded
            ReflectionHelpers.setField(fragment, "viewModel\$delegate", lazyOf(model))
            ReflectionHelpers.setField(fragment, "videoType", PlayerFragment.VIDEO)
            VodResumePolicy.markReadSucceeded(fragment.requireArguments(), "42")
            ReflectionHelpers.setField(fragment, "pendingVodResumeSeconds", 120L)

            activity.windowFocusChanged(false)
            invoke(fragment, "tryShowPendingVodResumePrompt")
            assertNull(binding.root.findViewById<View>(R.id.vodResumePopupCard))

            activity.windowFocusChanged(true)
            fragment.onHostWindowFocusChanged(true)
            measure(binding.root, 960, 540)
            idle(250)
            assertNotNull(binding.root.findViewById<View>(R.id.vodResumePopupCard))
        } finally {
            accounts.edit {
                remove(C.USER_ID)
                remove(C.PLAYER_TWITCH_VOD_RESUME)
            }
        }
    }

    @Test fun `transient short player duration does not suppress Twitch resume prompt or clamp writes`() {
        val accounts = context.tokenPrefs()
        accounts.edit {
            putString(C.USER_ID, "42")
            putString(C.PLAYER_TWITCH_VOD_RESUME, "42")
            putBoolean(C.PLAYER_TWITCH_VOD_RESUME_WRITE, true)
        }
        try {
            val (fragment, binding) = player()
            val args = Bundle().apply {
                putString("videoId", "2959811934")
                putInt("durationSeconds", 49_445)
                putString("thumbnail", "https://static-cdn.jtvnw.net/cf_vods/thumb0-1280x720.jpg")
            }
            VodResumePolicy.resolveAndPersistEligibility(
                arguments = args,
                isOnlineVod = true,
                isLiveRewind = false,
                useVideoPositions = true,
                ignoreSavedPosition = false,
                explicitOffsetMs = -1L,
                videoId = "2959811934",
            )
            VodResumePolicy.markReadSucceeded(args, "42")
            Mockito.doReturn(args).`when`(fragment).arguments
            Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
            Mockito.doReturn(activity.get().lifecycle).`when`(fragment).lifecycle
            Mockito.doReturn(true).`when`(fragment).isAdded
            Mockito.doReturn(9_000L).`when`(fragment).getCurrentPosition()
            // Twitch VoDs frequently report a transient 30 s HLS window before the full manifest resolves.
            Mockito.doReturn(30_000L).`when`(fragment).getDuration()
            val model = Mockito.mock(PlayerViewModel::class.java)
            Mockito.doReturn(MutableStateFlow(true)).`when`(model).loaded
            Mockito.doReturn(
                MutableStateFlow<PlayerViewModel.VodResumeReadState>(
                    PlayerViewModel.VodResumeReadState.Succeeded(
                        videoId = "2959811934",
                        accountId = "42",
                        remoteSeconds = 4L,
                    )
                )
            ).`when`(model).vodResumeReadState
            val sync = Mockito.mock(com.github.andreyasadchy.xtra.repository.TwitchVodResumeSync::class.java)
            val account = com.github.andreyasadchy.xtra.repository.TwitchVodResumeRepository.Account("42", mapOf("Authorization" to "OAuth x"))
            val expectedWrite = com.github.andreyasadchy.xtra.repository.TwitchVodResumeSync.WriteRequest(
                account = account,
                videoId = "2959811934",
                seconds = 30L,
            )
            Mockito.doReturn(account).`when`(sync).snapshotAccount()
            Mockito.doReturn(null).`when`(sync).acceptedBaselineSeconds("42", "2959811934")
            Mockito.doReturn(true).`when`(sync).enqueueWrite(expectedWrite)
            ReflectionHelpers.setField(fragment, "viewModel\$delegate", lazyOf(model))
            ReflectionHelpers.setField(fragment, "twitchVodResumeSync", sync)
            ReflectionHelpers.setField(fragment, "videoType", PlayerFragment.VIDEO)
            ReflectionHelpers.setField(fragment, "pendingVodResumeSeconds", 49L)

            activity.windowFocusChanged(true)
            invoke(fragment, "tryShowPendingVodResumePrompt")
            measure(binding.root, 960, 540)
            idle(250)
            assertNotNull(binding.root.findViewById<View>(R.id.vodResumePopupCard))
            assertFalse(VodResumePolicy.isPromptHandled(args))

            val maybeWrite = PlayerFragment::class.java.getDeclaredMethod(
                "maybeWriteTwitchVodResume",
                java.lang.Long.TYPE,
                VodResumeWriteTrigger::class.java,
            ).apply { isAccessible = true }
            maybeWrite.invoke(fragment, 30_000L, VodResumeWriteTrigger.CLOSE_OR_STOP)
            Mockito.verify(sync).enqueueWrite(expectedWrite)
        } finally {
            accounts.edit {
                remove(C.USER_ID)
                remove(C.PLAYER_TWITCH_VOD_RESUME)
                remove(C.PLAYER_TWITCH_VOD_RESUME_WRITE)
            }
        }
    }

    @Test fun `foreign TV checkpoint save does not write Room positions or overwrite another account`() {
        val accounts = context.tokenPrefs()
        val store = TvResumeStore(accounts)
        accounts.edit { putString(C.USER_ID, "22") }
        store.save("22", 77L, 300, 50_000L, eligible = true)
        try {
            val (fragment, _) = player()
            val args = Bundle().apply {
                putString("videoId", "77")
                putInt("durationSeconds", 300)
                putString(TvResumeStore.ARG_OWNER, "11")
                putBoolean(TvResumeStore.ARG_USE_CHECKPOINT, true)
            }
            Mockito.doReturn(args).`when`(fragment).arguments
            Mockito.doReturn(120_000L).`when`(fragment).getCurrentPosition()
            val model = Mockito.mock(PlayerViewModel::class.java)
            Mockito.doReturn(MutableStateFlow(true)).`when`(model).loaded
            ReflectionHelpers.setField(fragment, "viewModel\$delegate", lazyOf(model))
            ReflectionHelpers.setField(fragment, "videoType", PlayerFragment.VIDEO)

            invoke(fragment, "savePosition")
            Mockito.verify(model, Mockito.never()).saveVideoPosition(Mockito.anyLong(), Mockito.anyLong())
            assertEquals(50_000L, store.current()?.positionMs)
        } finally {
            accounts.edit {
                remove(C.USER_ID)
                remove(TvResumeStore.KEY)
            }
        }
    }

    @Test fun `inactive minimized controller-disabled and phone players leave key handling unchanged`() {
        val (fragment, binding) = player()
        val event = key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)
        fragment.isMaximized = false
        assertFalse(fragment.dispatchTvKeyEvent(event))
        fragment.isMaximized = true
        ReflectionHelpers.setField(fragment, "useController", false)
        assertFalse(fragment.dispatchTvKeyEvent(event))
        ReflectionHelpers.setField(fragment, "useController", true)
        binding.root.visibility = View.GONE
        assertFalse(fragment.dispatchTvKeyEvent(event))
        binding.root.visibility = View.VISIBLE
        val phone = ContextThemeWrapper(context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            uiMode = Configuration.UI_MODE_TYPE_NORMAL
        }), R.style.BaseDarkTheme)
        Mockito.doReturn(phone).`when`(fragment).context
        assertFalse(fragment.dispatchTvKeyEvent(event))
        assertEquals(View.GONE, binding.playerControls.root.visibility)
        binding.playerControls.root.visibility = View.VISIBLE
        Mockito.doNothing().`when`(fragment).minimize()
        ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback").handleOnBackPressed()
        Mockito.verify(fragment).minimize()
        Mockito.doReturn(context).`when`(fragment).context
        assertFalse(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)))
        ReflectionHelpers.setField(fragment, "_binding", null)
        assertFalse(fragment.dispatchTvKeyEvent(event))
    }

    @Test fun `TV Info key toggles controls and Menu key toggles More popup`() {
        val (fragment, binding) = player()
        var menuClicks = 0
        binding.playerControls.menu.visibility = View.VISIBLE
        binding.playerControls.menu.setOnClickListener { menuClicks++ }

        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_INFO)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_INFO)))
        assertEquals(View.VISIBLE, binding.playerControls.root.visibility)

        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_INFO)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_INFO)))
        assertEquals(View.GONE, binding.playerControls.root.visibility)

        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU)))
        assertEquals(View.VISIBLE, binding.playerControls.root.visibility)
        assertEquals(1, menuClicks)
    }

    @Test fun `TV Rewind and Fast Forward keys trigger seek buttons only when seekable`() {
        val (fragment, binding) = player()
        var rewinds = 0
        var forwards = 0
        binding.playerControls.rewind.setOnClickListener { rewinds++ }
        binding.playerControls.fastForward.setOnClickListener { forwards++ }

        binding.playerControls.rewind.visibility = View.GONE
        binding.playerControls.fastForward.visibility = View.GONE
        assertFalse(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_REWIND)))
        assertFalse(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)))
        assertEquals(0, rewinds)
        assertEquals(0, forwards)

        binding.playerControls.rewind.visibility = View.VISIBLE
        binding.playerControls.fastForward.visibility = View.VISIBLE
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_REWIND)))
        assertTrue(fragment.dispatchTvKeyEvent(KeyEvent(0, 100, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_REWIND, 1)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_REWIND)))
        assertEquals(View.VISIBLE, binding.playerControls.root.visibility)
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)))
        assertTrue(fragment.dispatchTvKeyEvent(KeyEvent(0, 100, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD, 1)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD)))
        assertEquals(1, rewinds)
        assertEquals(1, forwards)
    }

    @Test fun `TV close delegates full player removal and mini-player center restores once`() {
        val (fragment, binding) = player()
        val mainActivity = Mockito.mock(MainActivity::class.java)
        Mockito.doReturn(mainActivity).`when`(fragment).activity
        invoke(fragment, "configureTvPlayerControls")
        assertEquals(View.VISIBLE, binding.playerControls.closePlayer.visibility)
        binding.playerControls.closePlayer.performClick()
        Mockito.verify(mainActivity).closePlayer(fragment)
        Mockito.verify(fragment, Mockito.never()).close()

        fragment.isMaximized = false
        Mockito.doNothing().`when`(fragment).maximize()
        invoke(fragment, "focusTvMiniPlayer")
        assertTrue(binding.slidingLayout.hasFocus())
        press(binding.slidingLayout, KeyEvent.KEYCODE_DPAD_CENTER)
        Mockito.verify(fragment).maximize()
    }

    @Test fun `TV popup focus stays inside while phone focus search is unchanged`() {
        for (television in listOf(true, false)) {
            val themed = ContextThemeWrapper(context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                uiMode = if (television) Configuration.UI_MODE_TYPE_TELEVISION else Configuration.UI_MODE_TYPE_NORMAL
            }), R.style.BaseDarkTheme)
            val root = FrameLayout(themed)
            val outside = Button(themed).apply { text = "Behind player" }
            root.addView(outside, FrameLayout.LayoutParams(140, 60).apply { leftMargin = 0; topMargin = 180 })
            val popup = LayoutInflater.from(themed).inflate(R.layout.layout_player_popup_host, root, false) as ViewGroup
            root.addView(popup)
            val panel = popup.findViewById<FrameLayout>(R.id.playerPopupPanelContainer)
            panel.layoutParams = FrameLayout.LayoutParams(300, 150).apply { leftMargin = 200; topMargin = 150 }
            val inside = Button(themed).apply { text = "Popup choice" }
            panel.addView(inside, FrameLayout.LayoutParams(140, 60).apply { topMargin = 30 })
            activity.get().setContentView(root)
            measure(root, 960, 540)
            assertTrue(inside.requestFocus())
            assertSame(if (television) inside else outside, inside.focusSearch(View.FOCUS_LEFT))
        }
    }

    @Test fun `remote sliders update playback and saved settings without touch callbacks`() {
        val speedBinding = LayoutPlayerSpeedPopupBinding.inflate(LayoutInflater.from(context))
        var speed = 1f
        val speedBinder = PlayerSpeedPopupBinder(context, speedBinding, 1f, 384, { speed = it }, {})
        speedBinder.bind()
        speedBinding.root.prepareTvPlayerFocus()
        activity.get().setContentView(speedBinding.root)
        measure(speedBinding.root, 384, 400)
        assertTrue(speedBinding.speedSlider.requestFocus())
        press(speedBinding.speedSlider, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(speed > 1f)
        assertEquals(speed, context.prefs().getFloat(C.PLAYER_SPEED, 1f), 0.001f)
        UiTestRender.save(speedBinding.root, "tv-speed-focused-slider")
        speedBinder.dispose()

        val volumeBinding = LayoutPlayerVolumeOverlayBinding.inflate(LayoutInflater.from(context))
        var volume = 0.6f
        var dismissals = 0
        val volumeBinder = PlayerVolumePopupBinder(context, volumeBinding, PlayerVolumeOverlayState(), volume, 1500, { volume = it }, { dismissals++ })
        volumeBinder.bind()
        volumeBinding.root.prepareTvPlayerFocus()
        activity.get().setContentView(volumeBinding.root)
        measure(volumeBinding.root, 384, 150)
        assertTrue(volumeBinding.volumeOverlaySlider.requestFocus())
        press(volumeBinding.volumeOverlaySlider, KeyEvent.KEYCODE_DPAD_LEFT)
        assertTrue(volume < 0.6f)
        assertEquals(volume, context.prefs().getInt(C.PLAYER_VOLUME, 100) / 100f, 0.001f)
        idle(1000)
        volumeBinder.onRemoteInteraction()
        idle(1000)
        assertEquals(0, dismissals)
        idle(600)
        assertEquals(1, dismissals)
        volumeBinder.dispose()
    }

    @Test fun `stream button follows D-pad and mute changes without toggling device volume`() {
        context.prefs().edit { putInt(C.PLAYER_VOLUME, 50) }
        val (fragment, binding) = player()
        Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
        val trigger = binding.playerControls.volume
        trigger.visibility = View.VISIBLE
        reveal(fragment)
        fragment.showVolumeOverlay()
        measure(binding.root, 960, 540)
        idle(250)
        val popup = LayoutPlayerVolumeOverlayBinding.bind(binding.root.findViewById(R.id.volumeOverlayCard))

        fun assertState(icon: Int, state: String, action: Int) {
            assertEquals(icon, shadowOf(trigger.drawable).createdFromResId)
            assertEquals(icon, shadowOf(popup.volumeOverlayMute.drawable).createdFromResId)
            assertEquals(context.getString(R.string.stream_volume), trigger.contentDescription)
            assertEquals(state, ViewCompat.getStateDescription(trigger))
            assertEquals(context.getString(action), popup.volumeOverlayMute.contentDescription)
        }

        assertState(R.drawable.baseline_volume_up_black_24, "50%", R.string.mute_stream)
        assertTrue(popup.volumeOverlaySlider.requestFocus())
        press(popup.volumeOverlaySlider, KeyEvent.KEYCODE_DPAD_LEFT)
        assertState(R.drawable.ic_gesture_volume_down, "49%", R.string.mute_stream)
        assertTrue(popup.volumeOverlayMute.performClick())
        assertState(R.drawable.baseline_volume_off_black_24, context.getString(R.string.gesture_feedback_muted), R.string.unmute_stream)
        assertEquals(0, context.prefs().getInt(C.PLAYER_VOLUME, -1))
        assertTrue(popup.volumeOverlayMute.performClick())
        assertState(R.drawable.ic_gesture_volume_down, "49%", R.string.mute_stream)
        assertEquals(49, context.prefs().getInt(C.PLAYER_VOLUME, -1))
        fragment.hideVolumeOverlay()
    }

    @Test
    @Config(qualifiers = "w392dp-h800dp-port-mdpi")
    fun `phone drag holds the popup and persists the user choice not a temporary player mute`() {
        val popup = LayoutPlayerVolumeOverlayBinding.inflate(LayoutInflater.from(context))
        val slider = popup.volumeOverlaySlider
        var volume = 0.29f
        var dismissals = 0
        val binder = PlayerVolumePopupBinder(
            context, popup, PlayerVolumeOverlayState(), volume, 1500, { volume = it }, { dismissals++ },
        )
        binder.bind()
        activity.get().setContentView(popup.root, FrameLayout.LayoutParams(360, 152))
        measure(popup.root, 360, 152)
        assertEquals("29%", popup.volumeOverlayPercent.text.toString())
        assertTrue(popup.volumeOverlayMute.performClick())
        assertEquals(0f, volume, 0f)
        assertTrue(popup.volumeOverlayMute.performClick())
        assertEquals(0.29f, volume, 0f)

        fun touch(action: Int, x: Float) {
            val event = MotionEvent.obtain(0, 0, action, slider.width * x, slider.height / 2f, 0)
            try {
                assertTrue(slider.dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
        }

        touch(MotionEvent.ACTION_DOWN, 0.50f)
        touch(MotionEvent.ACTION_MOVE, 0.70f)
        val chosen = slider.value.toInt()
        assertTrue(chosen > 50)
        binder.setPlaybackPercent(0)
        idle(1600)
        assertEquals(0, dismissals)
        assertEquals(chosen.toFloat(), slider.value, 0f)
        touch(MotionEvent.ACTION_UP, 0.70f)
        assertEquals(0f, slider.value, 0f)
        assertEquals(chosen, context.prefs().getInt(C.PLAYER_VOLUME, -1))
        assertEquals(chosen / 100f, volume, 0f)
        idle(1600)
        assertEquals(1, dismissals)

        touch(MotionEvent.ACTION_DOWN, 0.50f)
        touch(MotionEvent.ACTION_MOVE, 0.30f)
        val interrupted = slider.value.toInt()
        assertTrue(interrupted in 1..49)
        binder.dispose()
        assertEquals(interrupted, context.prefs().getInt(C.PLAYER_VOLUME, -1))
    }

    @Test fun `speed changes during a live rewind keep the saved VoD speed`() {
        context.prefs().edit { putFloat(C.PLAYER_SPEED, 1.5f) }
        val speedBinding = LayoutPlayerSpeedPopupBinding.inflate(LayoutInflater.from(context))
        var speed = 1.5f
        val binder = PlayerSpeedPopupBinder(context, speedBinding, 1.5f, 384, { speed = it }, {}, persistSpeed = false)
        binder.bind()
        speedBinding.root.prepareTvPlayerFocus()
        activity.get().setContentView(speedBinding.root)
        measure(speedBinding.root, 384, 400)
        assertTrue(speedBinding.speedSlider.requestFocus())
        press(speedBinding.speedSlider, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertTrue(speed > 1.5f)
        assertEquals(1.5f, context.prefs().getFloat(C.PLAYER_SPEED, 1f), 0.001f)
        binder.dispose()
    }

    @Test fun `toolbar speed rounds the remote slider value and keeps compact labels`() {
        val (fragment, playerBinding) = player()
        val updateSpeed = PlayerFragment::class.java.getDeclaredMethod("updatePlaybackSpeedUi", java.lang.Float::class.java).apply {
            isAccessible = true
        }
        for ((speed, label) in listOf(1f to "1x", 1.5f to "1.5x", 1.25f to "1.25x")) {
            updateSpeed.invoke(fragment, speed)
            assertEquals(label, playerBinding.playerControls.speed.text.toString())
        }
        val popup = LayoutPlayerSpeedPopupBinding.inflate(LayoutInflater.from(context))
        val binder = PlayerSpeedPopupBinder(context, popup, 1f, 384, { updateSpeed.invoke(fragment, it) }, {})
        binder.bind()
        popup.root.prepareTvPlayerFocus()
        activity.get().setContentView(popup.root)
        measure(popup.root, 384, 400)
        assertTrue(popup.speedSlider.requestFocus())
        press(popup.speedSlider, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals(1.05f, popup.speedSlider.value, 0.0001f)
        assertEquals("1.05x", popup.currentSpeedText.text.toString())
        assertEquals("1.05x", playerBinding.playerControls.speed.text.toString())
        binder.dispose()
    }

    private fun player(): Pair<PlayerFragment, FragmentPlayerBinding> {
        val binding = FragmentPlayerBinding.inflate(LayoutInflater.from(context))
        val fragment = Mockito.mock(PlayerFragment::class.java, Mockito.withSettings().useConstructor().defaultAnswer(Mockito.CALLS_REAL_METHODS))
        Mockito.doReturn(context).`when`(fragment).context
        Mockito.doReturn(activity.get()).`when`(fragment).activity
        Mockito.doReturn(binding.root).`when`(fragment).view
        Mockito.doReturn(Bundle()).`when`(fragment).arguments
        ReflectionHelpers.setField(fragment, "_binding", binding)
        binding.playerLayout.layoutParams = FrameLayout.LayoutParams(960, 540)
        binding.playerControls.root.prepareTvPlayerFocus()
        activity.get().setContentView(binding.root)
        measure(binding.root, 960, 540)
        return fragment to binding
    }

    private fun assertVolumePopupFocusRestored(quickControlVisible: Boolean) {
        val (fragment, binding) = player()
        Mockito.doReturn(LayoutInflater.from(context)).`when`(fragment).layoutInflater
        binding.playerControls.playPause.visibility = View.GONE
        binding.playerControls.quality.visibility = View.VISIBLE
        // More can open Volume even when its quick control is disabled in preferences.
        binding.playerControls.volume.visibility = if (quickControlVisible) View.VISIBLE else View.GONE
        reveal(fragment)
        fragment.showVolumeOverlay()
        measure(binding.root, 960, 540)
        idle(250)
        val expectedTrigger = if (quickControlVisible) binding.playerControls.volume else binding.playerControls.menu
        assertSame(expectedTrigger, ReflectionHelpers.getField<View?>(fragment, "activePopupTrigger"))
        assertTrue("Opening a popup must move remote focus into its content", binding.playerPopupHost.playerPopupPanelContainer.hasFocus())

        ReflectionHelpers.getField<OnBackPressedCallback>(fragment, "backPressedCallback").handleOnBackPressed()
        idle(250)

        assertEquals(View.GONE, binding.playerPopupHost.root.visibility)
        val expected = if (quickControlVisible) binding.playerControls.volume else binding.playerControls.quality
        assertTrue("Dismissal must restore a visible control immediately", expected.isFocused)
        assertFalse("The next remote key must continue native control navigation", fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)))
    }

    private fun reveal(fragment: PlayerFragment) {
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)))
        assertTrue(fragment.dispatchTvKeyEvent(key(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)))
    }

    private fun press(view: View, code: Int) {
        view.dispatchKeyEvent(key(KeyEvent.ACTION_DOWN, code))
        view.dispatchKeyEvent(key(KeyEvent.ACTION_UP, code))
    }

    private fun key(action: Int, code: Int) = KeyEvent(action, code)
    private fun invoke(fragment: PlayerFragment, name: String) =
        PlayerFragment::class.java.getDeclaredMethod(name).apply { isAccessible = true }.invoke(fragment)
    private fun idle(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis))
    private fun measure(view: View, width: Int, height: Int) {
        view.layoutDirection = View.LAYOUT_DIRECTION_LTR
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
    }
}
