package com.github.andreyasadchy.xtra.ui.player

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.TypedValue
import android.view.GestureDetector
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.RoundedCorner
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewPropertyAnimator
import android.view.ViewTreeObserver
import android.view.inputmethod.InputMethodManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.core.os.bundleOf
import androidx.core.net.toUri
import androidx.core.os.BundleCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.TimeBar
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.DialogClipCreatedBinding
import com.github.andreyasadchy.xtra.databinding.DialogClipOptionsBinding
import com.github.andreyasadchy.xtra.databinding.FragmentPlayerBinding
import com.github.andreyasadchy.xtra.databinding.LayoutFloatingChatPopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerMorePopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerQualityPopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerSpeedPopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerTvChannelSwitcherPopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerVodResumeBannerBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerVodResumePopupBinding
import com.github.andreyasadchy.xtra.databinding.LayoutPlayerVolumeOverlayBinding
import com.github.andreyasadchy.xtra.model.VideoQuality
import com.github.andreyasadchy.xtra.model.ui.Clip
import com.github.andreyasadchy.xtra.model.ui.OfflineVideo
import com.github.andreyasadchy.xtra.model.ui.Stream
import com.github.andreyasadchy.xtra.model.ui.Video
import com.github.andreyasadchy.xtra.repository.AuthRepository
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeConsent
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeSync
import com.github.andreyasadchy.xtra.ui.channel.ChannelPagerFragmentDirections
import com.github.andreyasadchy.xtra.ui.chat.ChannelPointsDialog
import com.github.andreyasadchy.xtra.ui.chat.ChatFragment
import com.github.andreyasadchy.xtra.ui.chat.PredictionSheet
import com.github.andreyasadchy.xtra.ui.common.BaseNetworkFragment
import com.github.andreyasadchy.xtra.ui.common.IntegrityDialog
import com.github.andreyasadchy.xtra.ui.common.RadioButtonDialogFragment
import com.github.andreyasadchy.xtra.ui.common.SpoilerShield
import com.github.andreyasadchy.xtra.ui.common.SpoilerSubject
import com.github.andreyasadchy.xtra.ui.download.DownloadDialog
import com.github.andreyasadchy.xtra.ui.game.GameMediaFragmentDirections
import com.github.andreyasadchy.xtra.ui.game.GamePagerFragmentDirections
import com.github.andreyasadchy.xtra.ui.login.ClipAuthorization
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.login.RevokeTarget
import com.github.andreyasadchy.xtra.ui.main.MainActivity
import com.github.andreyasadchy.xtra.ui.main.TvResumeStore
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.addWindowGlobalLayoutListener
import com.github.andreyasadchy.xtra.util.getAlertDialogBuilder
import com.github.andreyasadchy.xtra.util.isKeyboardShown
import com.github.andreyasadchy.xtra.util.isTelevision
import com.github.andreyasadchy.xtra.util.applyTvFocusOutline
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.restingOrientation
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.color.MaterialColors
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import java.util.Locale

@OptIn(UnstableApi::class)
@AndroidEntryPoint
abstract class PlayerFragment : BaseNetworkFragment(), RadioButtonDialogFragment.OnSortOptionChanged, IntegrityDialog.CallbackListener, PlayerGestureCallback {

    private var _binding: FragmentPlayerBinding? = null
    private val systemUiListener = PlayerSystemUiListener()
    private val hideGestureRunnable = Runnable {
        // Floating chat comes back while the slider fades out.
        floatingChat?.setDucked(false)
        _binding?.playerLayout?.findViewById<View>(R.id.gestureFeedback)?.let { feedback ->
            feedback.animate().cancel()
            if (feedback.isVisible) {
                feedback.animate()
                    .alpha(0f)
                    .setDuration(PlayerSurfacePolicy.FEEDBACK_FADE_MS)
                    .withEndAction {
                        feedback.visibility = View.GONE
                        feedback.alpha = 1f
                        PlayerSurfacePolicy.resetFeedback(feedback)
                    }
                    .start()
            } else {
                PlayerSurfacePolicy.resetFeedback(feedback)
            }
        }
    }
    protected val binding get() = _binding!!
    protected val viewModel: PlayerViewModel by viewModels()
    protected var chatFragment: ChatFragment? = null
    protected val prefs get() = requireContext().prefs()

    protected var videoType: String? = null
    override var isPortrait = false
    override var isMaximized = true
    private var isChatOpen = true
    private var pipChatRequested = false
    private var pipPresentation: PlayerPipPolicy.Presentation? = null
    private var pipSupported = false
    private var presentationPreferenceListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    /** What the player last bound, so a Spoiler Shield rule change can re-evaluate it. */
    private var boundTitle: String? = null
    private var boundGameId: String? = null
    private var boundGameName: String? = null

    /** The latest live title, kept apart from the view, which may hide titles or show a label. */
    private var reportedTitle: String? = null
    private var streamInfoReported = false
    private val pipLayoutListener = ViewTreeObserver.OnGlobalLayoutListener { refreshPipPresentation() }
    private var isKeyboardShown = false
    protected var displayMode = PlayerDisplayMode.FIT
    /** Fit-relative pinch zoom kept with Fit; 1 is plain Fit. See [PinchZoomController]. */
    private var displayZoom = 1f
    /**
     * Extended zoom's magnification relative to Fill, kept with Fill only while
     * full-screen landscape playback lasts; 1 is plain Fill. The pan places the
     * magnified picture as shares of its size (see [PlayerMagnifyGeometry]).
     */
    private var magnification = 1f
    private var magnifyPanX = 0f
    private var magnifyPanY = 0f
    private lateinit var displayModeStore: PlayerDisplayModeStore
    protected var videoAspectRatio = 0f
    private var chatWidthLandscape = 0
    /** Latest half-open hinge, or null when the device is flat, closed or not foldable. */
    private var foldHinge: FoldHinge? = null
    /** The split currently applied, or null while the normal layout is in use. */
    private var foldLayout: PlayerFoldLayout? = null
    private var foldImeVisible = false
    /** Tabletop docked the viewer's floating chat; it floats again once the posture ends. */
    private var foldDockedFloatingChat = false

    private var activePointerId = -1
    private var lastX = 0f
    private var lastY = 0f
    private var velocityTracker: VelocityTracker? = null
    private var isTap = false
    private var tapEventTime = 0L
    private var startTranslationX = 0f
    private var startTranslationY = 0f
    private var statusBarSwipe = false
    override var isEdgeSwipe = false
    override var isSideEdgeSwipe = false
    private var gestureInsets: androidx.core.graphics.Insets? = null
    private var chatStatusBarSwipe = false
    private var isAnimating = false
    private var moveAnimation: ViewPropertyAnimator? = null
    protected var useController = true
    protected var controllerAutoHide = true
    private var controllerHideOnTouch = true
    private val controllerHideAction = Runnable {
        if (view != null && activePlayerPopup == null && !floatingChatHoldsControls) hideController()
    }
    private var controllerIsAnimating = false
    private var controllerAnimation: ViewPropertyAnimator? = null
    private var tvRevealKeyCode: Int? = null
    private var lastLiveStartMs: Long? = null
    private var streamEnded = false
    private var stoppedWhileLive = false
    private var seekPreview: SeekPreview? = null
    private var backgroundColor: Int? = null
    private var backgroundVisible = false
    private val brightnessState = PlayerBrightnessState()
    
    // Gesture conflict prevention: track state at gesture start
    override var controlsVisibleAtGestureStart = false
    private var isSwipeGestureInProgress = false

    // Gesture arbitration and pinch display-mode control
    private var controllerTapDetector: GestureDetector? = null
    private lateinit var gestureArbiter: PlayerGestureArbiter
    private val pinchController = PinchDisplayModeController()
    private val pinchZoomController = PinchZoomController()
    /** The current pinch zooms freely between Fit and Fill instead of toggling. */
    private var pinchZooming = false
    /** Fit-relative zoom the pinch's renderer shows at unit scale: 1 for Fit, the Fill ratio for Fill. */
    private var pinchZoomBase = 1f
    /** Last drawn pinch zoom (Fit-relative), focus (relative to the player's center) and pan. */
    private var pinchDrawnZoom = 1f
    private var pinchFocusX = 0f
    private var pinchFocusY = 0f
    private var pinchTranslationX = 0f
    private var pinchTranslationY = 0f
    /** The pinch has magnified past Fill, so the picture follows the fingers until it drops below Fill. */
    private var pinchAnchoring = false
    private var pinchInProgress = false
    private var pinchPointerId1 = -1
    private var pinchPointerId2 = -1
    private var pinchAnchorSpan = 0f
    private var pinchLastArmedTarget: PlayerDisplayMode? = null
    private var pinchSettleAnimator: ViewPropertyAnimator? = null
    private var pinchCommitGeneration = 0
    /** Last pinch feedback write, used to skip redundant per-touch updates. */
    private var pinchFeedbackLabel: String? = null
    private var pinchFeedbackLevel: Int? = null
    /** Free-zoom track position where the current pinch began, for the slider's start dot. */
    private var pinchFeedbackStart: Float? = null
    private var pinchFillEdgeAnimator: ViewPropertyAnimator? = null

    // Stream volume popup state (ThystTV playback volume, independent of device volume)
    private val volumeOverlayState = PlayerVolumeOverlayState()

    // One player-owned popup host replaces the former mixed dialog/overlay ownership.
    private var activePlayerPopup: PlayerPopupType? = null
    private var activePopupTrigger: View? = null
    // First valid trigger rect of the open popup; frozen for its lifetime.
    private var popupAnchorRect: PlayerPopupPolicy.Rect? = null
    private var activeSpeedPopupBinder: PlayerSpeedPopupBinder? = null
    private var activeQualityPopupBinder: PlayerQualityPopupBinder? = null
    private var activeVolumePopupBinder: PlayerVolumePopupBinder? = null
    private var activeMorePopupBinder: PlayerMorePopupBinder? = null
    private var activeChannelSwitcherBinder: TvChannelSwitcherBinder? = null
    private var channelSwitcherJob: Job? = null
    private var activeVodResumeTvPopupBinder: VodResumeTvPopupBinder? = null
    private var vodResumeBannerHideRunnable: Runnable? = null
    private var pendingVodResumeSeconds: Long? = null
    private var lastVodResumePauseWriteMs: Long = 0L
    internal var suppressRemoteResumeOnClose: Boolean = false
    private var activePopupLayoutListener: View.OnLayoutChangeListener? = null
    private var activePopupTriggerLayoutListener: View.OnLayoutChangeListener? = null
    private var popupGeneration = 0
    private var popupBackgroundAccessibility = emptyList<Pair<View, Int>>()

    // Gesture education
    private var gestureGuideShownThisSession = false

    // Floating Chat Properties
    private var isFloatingChatEnabled = false
    private data class ChatModeSnapshot(
        val isOpen: Boolean,
        val isFloating: Boolean,
        val savedOpen: Boolean?,
        val foldDockedFloating: Boolean,
    )
    private var doubleTapChatSnapshot: ChatModeSnapshot? = null
    private var floatingChat: FloatingChatController? = null
    /** The floating chat is being moved, sized or styled; the controls stay up until it ends. */
    private var floatingChatHoldsControls = false
    private var activeFloatingChatPopupBinder: FloatingChatPopupBinder? = null
    /** Last insets, kept for a floating chat created after they arrived. */
    private var floatingChatInsets = FloatingChatInsets()

    private val backPressedCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            if (activePlayerPopup != null) {
                hidePlayerPopup()
            } else if (context?.isTelevision() == true && binding.playerControls.root.isVisible) {
                binding.playerControls.root.removeCallbacks(controllerHideAction)
                hideController(force = true, immediate = true)
            } else {
                minimize()
            }
        }
    }

    open fun startStream(url: String?) {}

    private var adProxyCheck: Job? = null
    protected var adProxyFailed = false
        private set

    protected fun watchDirectPlaylist(
        playlistUrl: () -> String,
        ownsSource: () -> Boolean,
        stopProxy: () -> Unit,
    ) {
        adProxyCheck?.cancel()
        val networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp")
        adProxyCheck = viewLifecycleOwner.lifecycleScope.launch {
            for (attempt in 0 until 10) {
                delay(10_000)
                if (!ownsSource() || !viewModel.usingProxy) return@launch
                if (!viewModel.checkPlaylist(networkLibrary, playlistUrl())) break
            }
            ensureActive()
            if (ownsSource() && viewModel.usingProxy) {
                viewModel.usingProxy = false
                stopProxy()
            }
        }
    }

    protected fun stopAdProxyCheck(failed: Boolean) {
        adProxyCheck?.cancel()
        adProxyCheck = null
        viewModel.usingProxy = false
        adProxyFailed = failed
    }

    protected fun resetAdProxyState() {
        stopAdProxyCheck(failed = false)
        viewModel.playingAds = false
    }
    open fun startVideo(url: String?, playbackPosition: Long?, multivariantPlaylist: Boolean) {}
    open fun startClip(url: String?) {}
    open fun startOfflineVideo(url: String?, position: Long) {}
    override fun getPlayerVideoType() = videoType
    override fun getCurrentPosition(): Long? = null
    override fun getDuration(): Long = 0L

    /** Playing the recording of a broadcast that is still going, so more of it and its chat will follow. */
    open fun isRecordingGrowing(): Boolean = liveRewindOrigin() != null && !isLocalReplay()
    override fun getCurrentSpeed(): Float? = null
    open fun getCurrentVolume(): Float? = null
    open fun playPause() {}
    open fun rewind() {}
    open fun fastForward() {}
    override fun seek(position: Long) {}
    open fun seekToLivePosition() {}
    override fun setPlaybackSpeed(speed: Float) {}
    open fun changeVolume(volume: Float) {}
    override fun updateProgress() {}
    open fun toggleAudioCompressor() {}
    open fun setSubtitlesButton() {}
    open fun toggleSubtitles(enabled: Boolean) {}
    open fun showPlaylistTags(mediaPlaylist: Boolean) {}
    open fun changeQuality(selectedQuality: VideoQuality?) {}
    open fun isRemotePlayback(): Boolean = false
    /** Returns false while the tap waits in PiP for this screen's start, so the task stays visible. */
    open fun startAudioOnly(): Boolean = true
    open fun downloadVideo() {}
    open fun close() {}
    open fun closeSession() { close() }

    /** Called when the activity finishes; [keepCasting] leaves active receiver playback running. */
    open fun closeOnExit(keepCasting: Boolean) { closeSession() }

    @Inject
    lateinit var liveDvr: LiveDvr

    private var liveRewindDiscovery: Job? = null
    private var liveRewindStartup: Job? = null
    private var liveRewindDialog: androidx.appcompat.app.AlertDialog? = null
    private var clipDialog: androidx.appcompat.app.AlertDialog? = null
    private var titleDialog: androidx.appcompat.app.AlertDialog? = null

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var twitchVodResumeSync: TwitchVodResumeSync

    internal fun liveRewindOrigin(): Stream? = arguments?.let {
        BundleCompat.getParcelable(it, LiveRewind.ORIGIN, Stream::class.java)
    }

    /** Twitch needs the broadcaster's id, and a stream opened by login alone may not have one. */
    internal fun canCreateClip(): Boolean =
        videoType == STREAM && !requireArguments().getString(KEY_CHANNEL_ID).isNullOrBlank()

    internal fun createClip() {
        val context = requireContext()
        val channelId = requireArguments().getString(KEY_CHANNEL_ID)
        if (videoType != STREAM || channelId.isNullOrBlank()) return
        if (viewModel.isCreatingClip) {
            Toast.makeText(context, R.string.clip_creating, Toast.LENGTH_SHORT).show()
            return
        }
        if (viewModel.clipCreation.value is ClipCreationResult.Created) {
            showClipResult()
            return
        }
        if (clipAccessToken(context).isNullOrBlank()) {
            showClipSignIn(clipSignInMessage(context), null)
            return
        }
        showClipOptions(channelId, viewModel.lastClipRequest)
    }

    /** The token a clip would use: a TV's separate grant first, then the sign-in's. */
    private fun clipAccessToken(context: Context): String? =
        ClipAuthorization.load(context.tokenPrefs())?.token ?: TwitchApiHelper.getHelixHeaders(context)[C.HEADER_TOKEN]

    private fun clipSignInMessage(context: Context): Int = when {
        context.isTelevision() -> R.string.clip_authorize_tv
        context.tokenPrefs().getString(C.USERNAME, null).isNullOrBlank() -> R.string.clip_sign_in
        else -> R.string.clip_sign_in_again
    }

    private fun showClipOptions(channelId: String, previous: ClipRequest?) {
        val context = requireContext()
        clipDialog?.dismiss()
        val options = DialogClipOptionsBinding.inflate(LayoutInflater.from(context))
        fun showLength(seconds: Float) {
            options.clipLength.text = getString(R.string.clip_length_seconds, seconds.roundToInt())
        }
        options.clipTitle.setText(previous?.title)
        options.clipDuration.addOnChangeListener { _, seconds, _ -> showLength(seconds) }
        options.clipDuration.value = previous?.durationSeconds?.roundToInt()?.toFloat() ?: ClipCreation.DEFAULT_DURATION_SECONDS
        showLength(options.clipDuration.value)
        clipDialog = context.getAlertDialogBuilder()
            .setTitle(R.string.clip_create)
            .setView(options.root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.clip_create_action) { _, _ ->
                startClip(channelId, ClipRequest.of(options.clipTitle.text, options.clipDuration.value))
            }
            .create().also { dialog ->
                dialog.setOnDismissListener { if (clipDialog === dialog) clipDialog = null }
                dialog.show()
                // A remote reaches the length and Create first; typing a title stays optional.
                if (context.isTelevision()) options.clipDuration.requestFocus()
            }
    }

    private fun startClip(channelId: String, request: ClipRequest) {
        val context = requireContext()
        val networkLibrary = context.prefs().getString(C.NETWORK_LIBRARY, "OkHttp")
        val tokenPrefs = context.tokenPrefs()
        val auth = authRepository
        Toast.makeText(context, R.string.clip_creating, Toast.LENGTH_SHORT).show()
        viewModel.createClip(
            networkLibrary,
            TwitchApiHelper.getHelixHeaders(context),
            channelId,
            request,
            grant = {
                ClipAuthorization.current(
                    tokenPrefs,
                    System::currentTimeMillis,
                    discard = { auth.revokeInBackground(networkLibrary, RevokeTarget(it.clientId, it.token).body) },
                ) {
                    auth.refreshToken(networkLibrary, it.clientId, it.refreshToken.orEmpty())
                }
            },
            grantRejected = { ClipAuthorization.clearIfCurrent(tokenPrefs, it) },
        )
    }

    /** Continue the clip the viewer left to authorize, unless they came back without doing so. */
    private fun resumePendingClip() {
        val pending = viewModel.pendingClip ?: return
        viewModel.pendingClip = null
        val context = requireContext()
        if (!isMaximized || videoType != STREAM || requireArguments().getString(KEY_CHANNEL_ID) != pending.channelId) return
        if (clipAccessToken(context) == pending.tokenAtLaunch || clipAccessToken(context).isNullOrBlank()) return
        pending.request?.let { startClip(pending.channelId, it) } ?: showClipOptions(pending.channelId, viewModel.lastClipRequest)
    }

    private fun watchClipCreation() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.clipCreation.collect { showClipResult() }
            }
        }
    }

    /** A result waits for the maximized player, so nothing opens over browsing or PiP. */
    private fun showClipResult() {
        if (!isResumed || !isMaximized || clipDialog != null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && requireActivity().isInPictureInPictureMode) return
        val result = viewModel.clipCreation.value ?: return
        if (result is ClipCreationResult.Created) {
            showClipCreated(result)
            return
        }
        viewModel.clipCreation.value = null
        val message = when (result) {
            is ClipCreationResult.Created -> return
            ClipCreationResult.SignInRequired -> return showClipSignIn(clipSignInMessage(requireContext()), viewModel.lastClipRequest)
            ClipCreationResult.TitleRejected -> {
                // Nothing was created, so let the viewer change the title without starting over.
                Toast.makeText(requireContext(), R.string.clip_title_rejected, Toast.LENGTH_LONG).show()
                requireArguments().getString(KEY_CHANNEL_ID)?.let { showClipOptions(it, viewModel.lastClipRequest) }
                return
            }
            ClipCreationResult.NotAllowed -> R.string.clip_not_allowed
            ClipCreationResult.NotClippable -> R.string.clip_not_clippable
            ClipCreationResult.NotLive -> R.string.clip_not_live
            ClipCreationResult.RateLimited -> R.string.clip_rate_limited
            ClipCreationResult.NotFinished -> R.string.clip_not_finished
            ClipCreationResult.Unavailable -> R.string.clip_unavailable
            ClipCreationResult.Failed -> R.string.clip_failed
        }
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
    }

    private fun showClipCreated(clip: ClipCreationResult.Created) {
        val context = requireContext()
        clipDialog?.dismiss()
        val builder = context.getAlertDialogBuilder()
        // The dialog's own themed context, so the rows match its surface.
        val actions = DialogClipCreatedBinding.inflate(LayoutInflater.from(builder.context))
        clipDialog = builder
            .setTitle(R.string.clip_created)
            .setView(actions.root)
            .setNegativeButton(R.string.close) { _, _ -> viewModel.clipCreation.compareAndSet(clip, null) }
            .create().also { dialog ->
                // Acknowledges the result and leaves the dialog, like Close.
                fun finish(action: () -> Unit) = View.OnClickListener {
                    viewModel.clipCreation.compareAndSet(clip, null)
                    dialog.dismiss()
                    action()
                }
                actions.clipWatch.setOnClickListener(finish { watchCreatedClip(clip.id, clip.title) })
                // Copying keeps the dialog open, so the viewer can still watch or share it.
                actions.clipCopyLink.setOnClickListener { copyClipLink(clip.id) }
                // A TV has nowhere to paste a link.
                actions.clipCopyLink.isVisible = !context.isTelevision()
                actions.clipShare.setOnClickListener(finish { shareClip(clip.id) })
                val editUrl = clip.editUrl
                actions.clipEdit.isVisible = editUrl != null
                if (editUrl != null) actions.clipEdit.setOnClickListener(finish { openClipEditor(editUrl) })
                // Lifecycle dismissals preserve the result; Back/outside and the actions acknowledge it.
                dialog.setOnCancelListener { viewModel.clipCreation.compareAndSet(clip, null) }
                dialog.setOnDismissListener { if (clipDialog === dialog) clipDialog = null }
                dialog.show()
            }
    }

    /** Plays the new clip here, the same way opening a clip link does. It replaces the live stream. */
    internal fun watchCreatedClip(id: String, title: String?) {
        (activity as? MainActivity)?.openClip(id, title)
    }

    private fun clipLink(id: String): String {
        val login = requireArguments().getString(KEY_CHANNEL_LOGIN)
        return if (login.isNullOrBlank()) "https://clips.twitch.tv/$id" else "https://twitch.tv/$login/clip/$id"
    }

    private fun copyClipLink(id: String) {
        val context = requireContext()
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.clip_created), clipLink(id)))
        // Android 13 and later confirm copies themselves.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(context, R.string.clip_link_copied, Toast.LENGTH_SHORT).show()
        }
    }

    private fun showClipSignIn(message: Int, request: ClipRequest?) {
        val activity = activity as? MainActivity ?: return
        val channelId = requireArguments().getString(KEY_CHANNEL_ID) ?: return
        clipDialog?.dismiss()
        clipDialog = activity.getAlertDialogBuilder()
            .setTitle(R.string.clip_create)
            .setMessage(message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.clip_sign_in_action) { _, _ ->
                viewModel.pendingClip = PendingClip(channelId, request, clipAccessToken(activity))
                val mode = if (activity.isTelevision()) LoginActivity.EXTRA_CLIP_DEVICE_AUTH else LoginActivity.EXTRA_REAUTHORIZE
                activity.reauthorizeResultLauncher?.launch(Intent(activity, LoginActivity::class.java).putExtra(mode, true))
            }
            .create().also { dialog ->
                dialog.setOnDismissListener { if (clipDialog === dialog) clipDialog = null }
                dialog.show()
            }
    }

    private fun shareClip(id: String) {
        startActivity(Intent.createChooser(Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, clipLink(id))
            type = "text/plain"
        }, null))
    }

    private fun openClipEditor(url: String) {
        val uri = url.toUri()
        if (uri.scheme != "https" && uri.scheme != "http") return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.no_browser_found, Toast.LENGTH_LONG).show()
        }
    }

    internal fun showLiveRewindOptions() {
        if (isRemotePlayback()) return
        if (videoType != STREAM || liveRewindDiscovery?.isActive == true || liveRewindDialog != null) return
        liveRewindDialog = requireContext().getAlertDialogBuilder()
            .setTitle(R.string.live_rewind)
            .setItems(arrayOf(
                getString(R.string.live_rewind_30_seconds), getString(R.string.live_rewind_1_minute),
                getString(R.string.live_rewind_3_minutes), getString(R.string.live_rewind_5_minutes),
                getString(R.string.live_rewind_beginning),
            )) { _, which -> requestLiveRewind(listOf(30_000L, 60_000L, 180_000L, 300_000L, null)[which]) }
            .setNegativeButton(android.R.string.cancel, null)
            .create().also { dialog ->
                dialog.setOnDismissListener { liveRewindDialog = null }
                dialog.show()
            }
    }

    private fun requestLiveRewind(rewindMs: Long?) {
        if (videoType != STREAM || liveRewindDiscovery?.isActive == true || !isResumed) return
        val source = Stream(
            id = viewModel.stream.value?.id ?: requireArguments().getString(KEY_STREAM_ID),
            channelId = requireArguments().getString(KEY_CHANNEL_ID),
            channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
            createdAt = viewModel.stream.value?.createdAt ?: requireArguments().getString(KEY_STARTED_AT),
        )
        val context = requireContext()
        val channel = source.channelId ?: source.channelLogin
        val preferLocal = LiveRewind.localBufferCovers(rewindMs, liveDvr.availableMs(channel))
        if (!preferLocal) Toast.makeText(context, R.string.live_rewind_searching, Toast.LENGTH_SHORT).show()
        liveRewindDiscovery = viewLifecycleOwner.lifecycleScope.launch {
            try {
                if (preferLocal) {
                    prepareLocalReplay(channel, rewindMs)?.let {
                        finishLiveRewindDiscovery(it)
                        return@launch
                    }
                    Toast.makeText(context, R.string.live_rewind_searching, Toast.LENGTH_SHORT).show()
                }
                val prepared = withTimeoutOrNull(20_000L) {
                    viewModel.prepareLiveRewind(
                        source, rewindMs, context.prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        TwitchApiHelper.getGQLHeaders(context),
                        TwitchApiHelper.getGQLHeaders(context, context.prefs().getBoolean(C.TOKEN_INCLUDE_TOKEN_VIDEO, true)),
                        context.prefs().getString(C.TOKEN_PLAYERTYPE_VIDEO, "channel_home_live"),
                        context.prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                        context.prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                    )
                }
                currentCoroutineContext().ensureActive()
                finishLiveRewindDiscovery(prepared ?: prepareLocalReplay(channel, rewindMs))
            } catch (error: CancellationException) {
                // This screen is still live, so nothing is playing a replay prepared just now.
                liveDvr.cancelReplay()
                throw error
            } catch (_: Exception) {
                finishLiveRewindDiscovery(prepareLocalReplay(channel, rewindMs))
            }
        }
    }

    /** The replay is pinned from here on, so this runs only when it will be used right away. */
    internal suspend fun prepareLocalReplay(channel: String?, rewindMs: Long?): PreparedLiveRewind? {
        if (!isResumed || !isMaximized) return null
        val replay = liveDvr.prepareReplay(channel, rewindMs) ?: return null
        val arguments = requireArguments()
        val stream = viewModel.stream.value
        val origin = Stream(
            id = stream?.id ?: arguments.getString(KEY_STREAM_ID),
            channelId = arguments.getString(KEY_CHANNEL_ID),
            channelLogin = arguments.getString(KEY_CHANNEL_LOGIN),
            channelName = arguments.getString(KEY_CHANNEL_NAME),
            channelImageURL = arguments.getString(KEY_CHANNEL_IMAGE),
            createdAt = stream?.createdAt ?: arguments.getString(KEY_STARTED_AT),
        )
        val video = Video(
            channelId = origin.channelId,
            channelLogin = origin.channelLogin,
            channelName = origin.channelName,
            channelImageURL = origin.channelImageURL,
            title = stream?.title ?: arguments.getString(KEY_TITLE),
            gameId = stream?.gameId ?: arguments.getString(KEY_GAME_ID),
            gameSlug = stream?.gameSlug ?: arguments.getString(KEY_GAME_SLUG),
            gameName = stream?.gameName ?: arguments.getString(KEY_GAME_NAME),
        )
        // Clearing a cache can shrink what looked like enough, so check what was really saved.
        if (rewindMs != null && !LiveRewind.localBufferCovers(rewindMs, replay.availableMs)) {
            Toast.makeText(requireContext(), getString(R.string.live_dvr_partial, DateUtils.formatElapsedTime(replay.availableMs / 1000)), Toast.LENGTH_LONG).show()
        }
        return PreparedLiveRewind(origin, video, replay.playlistUrl, replay.positionMs, local = true)
    }

    /** Never expand over browsing: a result that arrives while minimized or backgrounded is dropped. */
    internal fun finishLiveRewindDiscovery(prepared: PreparedLiveRewind?) {
        if (!isResumed || !isMaximized) {
            viewModel.liveRewindDropped = true
            // Nothing will play it, and a pinned buffer would keep growing behind the live player.
            if (prepared?.local == true) liveDvr.cancelReplay()
            return
        }
        if (prepared == null) {
            val message = if (requireContext().prefs().getBoolean(C.PLAYER_LIVE_DVR, false)) R.string.live_rewind_unavailable else R.string.live_dvr_turn_on_hint
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show()
        } else if ((activity as? MainActivity)?.startLiveRewind(this, prepared) != true && prepared.local) {
            liveDvr.cancelReplay()
        }
    }

    /** Tells the viewer once, on return, that a rewind they asked for did not happen. */
    private fun showDroppedLiveRewindNotice() {
        if (!viewModel.liveRewindDropped || !isResumed || !isMaximized) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) return
        viewModel.liveRewindDropped = false
        Toast.makeText(requireContext(), R.string.live_rewind_canceled_minimized, Toast.LENGTH_LONG).show()
    }

    internal fun returnToLiveFromRecording() {
        val origin = liveRewindOrigin() ?: return
        (activity as? MainActivity)?.returnFromLiveRewind(this, origin)
    }

    /**
     * A recording played faster than realtime drops back to 1x once it reaches
     * the edge, and says so. Speed changes during a rewind are never saved, so
     * the viewer's VoD speed survives the round trip.
     */
    internal fun resetLiveRewindSpeed() {
        if (liveRewindOrigin() == null) return
        setPlaybackSpeed(1f)
        updatePlaybackSpeedUi(1f)
        showLiveRewindCaughtUp()
    }

    private fun showLiveRewindCaughtUp() {
        if (!isMaximized || _binding == null) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) return
        val feedback = binding.playerLayout.findViewById<View>(R.id.gestureFeedback) ?: return
        val text = getString(R.string.live_rewind_caught_up)
        PlayerSurfacePolicy.presentFeedback(
            context = requireContext(),
            feedbackRoot = feedback,
            kind = PlayerGestureFeedbackKind.PLAYBACK_SPEED,
            surfaceWidthPx = binding.playerLayout.width,
            surfaceHeightPx = binding.playerLayout.height,
            presentation = PlayerGestureFeedbackState.presentation(
                kind = PlayerGestureFeedbackKind.PLAYBACK_SPEED,
                surfaceClass = PlayerSurfacePolicy.classify(binding.playerLayout.width, resources.displayMetrics.density),
                text = text,
            ),
            iconRes = R.drawable.baseline_speed_black_24,
            a11yText = text,
            hideRunnable = hideGestureRunnable,
            holdMs = LIVE_REWIND_CAUGHT_UP_HOLD_MS,
        )
    }

    /**
     * Checks the edge while a recording plays, including with the controls hidden.
     * The origin is fixed in the arguments, so one watch per view is enough.
     */
    private fun watchLiveRewindCatchUp() {
        if (liveRewindOrigin() == null) return
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(LiveRewind.LIVE_CATCH_UP_POLL_MS)
                    checkLiveRewindCatchUp()
                }
            }
        }
    }

    /** True while a live-rewind recording is close enough to live to drop catch-up speed. */
    internal fun checkLiveRewindCatchUp(): Boolean {
        if (liveRewindOrigin() == null) return false
        if (!LiveRewind.shouldResetSpeedAtLiveEdge(true, getCurrentSpeed(), getCurrentPosition(), getDuration())) {
            return false
        }
        resetLiveRewindSpeed()
        return true
    }

    private fun updateFullscreenLiveRewind() {
        val show = !isRemotePlayback() && LiveRewind.shouldShowFullscreenLiveRewind(videoType, liveRewindOrigin() != null, isMaximized)
        binding.playerControls.bindLiveRewindButton(show, isPortrait) { showLiveRewindOptions() }
        // Shares the rewind row, which is what keeps it clear of the uptime and viewer counts.
        binding.playerControls.createClipButton.isVisible = show && canCreateClip() && requireContext().prefs().getBoolean(C.PLAYER_CLIP_BUTTON, false)
        binding.playerControls.createClipButton.setOnClickListener { createClip() }
    }

    protected open fun isLiveRewindPlaybackReady(): Boolean = false

    protected fun markLiveRewindReady() {
        if (liveRewindOrigin() == null || !viewModel.liveRewindPending || !viewModel.started || !isLiveRewindPlaybackReady()) return
        viewModel.liveRewindPending = false
        liveRewindStartup?.cancel()
        liveRewindStartup = null
    }

    /**
     * Only the initial recording handoff falls back to live. Once the recording has played,
     * errors use ordinary VoD recovery so a network blip does not discard the viewer's position.
     */
    protected fun handleLiveRewindFailure(): Boolean {
        val origin = liveRewindOrigin() ?: return false
        // A local replay has nothing to reload from, so any failure ends it.
        if (!viewModel.liveRewindPending && !viewModel.liveRewindFailed && !isLocalReplay()) return false
        if (!viewModel.started) return true
        viewModel.liveRewindPending = false
        viewModel.liveRewindFailed = true
        liveRewindStartup?.cancel()
        if (isResumed && isMaximized && (activity as? MainActivity)?.returnFromLiveRewind(this, origin) == true) {
            Toast.makeText(requireContext(), if (isLocalReplay()) R.string.live_dvr_ended_returning else R.string.live_rewind_failed_returning, Toast.LENGTH_LONG).show()
        }
        return true
    }

    /** Playing the viewer's own saved video, which exists only for this playback session. */
    internal fun isLocalReplay(): Boolean = arguments?.getBoolean(LiveRewind.LOCAL) == true

    /** When the moment on screen was broadcast, once the replay is what the player shows. */
    internal fun getLocalReplayBroadcastTime(): Long? {
        if (!isLocalReplay() || !viewModel.started || viewModel.liveRewindPending) return null
        return getCurrentPosition()?.let(liveDvr::replayBroadcastTimeMs)
    }

    /** Its video is on disk, so starting one can't wait for a connection. */
    override val initializeWhileOffline: Boolean get() = isLocalReplay()

    /** Everything saved has played, or capture stopped: only live is left to watch. */
    protected fun handleLocalReplayEnded() {
        if (!isLocalReplay()) return
        viewModel.liveRewindFailed = true
        handleLiveRewindFailure()
    }

    private fun watchLiveRewindStartup() {
        if (liveRewindOrigin() == null || !viewModel.liveRewindPending || liveRewindStartup?.isActive == true) return
        liveRewindStartup = viewLifecycleOwner.lifecycleScope.launch {
            delay(30_000L)
            if (viewModel.liveRewindPending) handleLiveRewindFailure()
        }
    }

    /** Reveal on the first remote press; visible controls retain native key handling. */
    fun dispatchTvKeyEvent(event: KeyEvent): Boolean {
        val binding = _binding ?: return false
        if (context?.isTelevision() != true || !isMaximized || !useController || !binding.root.isShown) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) return false
        if (event.keyCode in TV_SHORTCUT_KEYS) return dispatchTvShortcutKey(binding, event)
        if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP ||
            event.keyCode == KeyEvent.KEYCODE_CHANNEL_DOWN ||
            event.keyCode == KeyEvent.KEYCODE_GUIDE
        ) {
            if (!isMaximized) return false
            if (event.action == KeyEvent.ACTION_DOWN && !event.isCanceled && event.repeatCount == 0) {
                if (activePlayerPopup == PlayerPopupType.CHANNEL_SWITCHER) {
                    if (event.keyCode == KeyEvent.KEYCODE_GUIDE) {
                        hidePlayerPopup()
                    } else {
                        val direction = if (event.keyCode == KeyEvent.KEYCODE_CHANNEL_UP) View.FOCUS_UP else View.FOCUS_DOWN
                        binding.playerPopupHost.playerPopupPanelContainer.findFocus()
                            ?.focusSearch(direction)
                            ?.requestFocus()
                    }
                } else {
                    val delta = when (event.keyCode) {
                        KeyEvent.KEYCODE_CHANNEL_UP -> -1
                        KeyEvent.KEYCODE_CHANNEL_DOWN -> 1
                        else -> 0
                    }
                    showTvChannelSwitcher(stepDelta = delta)
                }
            }
            return true
        }
        if (event.keyCode !in TV_NAVIGATION_KEYS) return false
        if (tvRevealKeyCode == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) {
                tvRevealKeyCode = null
                return true
            }
            if (event.repeatCount > 0) return true
            tvRevealKeyCode = null
        }
        if (event.action != KeyEvent.ACTION_DOWN || event.isCanceled) return false
        if (activePlayerPopup != null) {
            activeVolumePopupBinder?.onRemoteInteraction()
            activeVodResumeTvPopupBinder?.onRemoteInteraction()
            return false
        }
        if (binding.root.findFocus()?.onCheckIsTextEditor() == true) return false
        if (!binding.playerControls.root.isVisible) {
            tvRevealKeyCode = event.keyCode
            showTvController()
            return true
        }
        showController(force = true)
        if (!binding.playerControls.root.hasFocus()) {
            focusTvController()
            tvRevealKeyCode = event.keyCode
            return true
        }
        return false
    }

    private fun dispatchTvShortcutKey(binding: FragmentPlayerBinding, event: KeyEvent): Boolean {
        if (binding.root.findFocus()?.onCheckIsTextEditor() == true) return false
        if (tvRevealKeyCode == event.keyCode) {
            if (event.action == KeyEvent.ACTION_UP) {
                tvRevealKeyCode = null
                return true
            }
            if (event.repeatCount > 0) return true
            tvRevealKeyCode = null
        }
        return when (event.keyCode) {
            KeyEvent.KEYCODE_MENU -> {
                if (event.action != KeyEvent.ACTION_DOWN || event.isCanceled) return false
                if (event.repeatCount > 0) return true
                tvRevealKeyCode = KeyEvent.KEYCODE_MENU
                when (activePlayerPopup) {
                    PlayerPopupType.MORE -> hidePlayerPopup()
                    null -> {
                        if (!binding.playerControls.root.isVisible) showTvController() else showController(force = true)
                        if (binding.playerControls.menu.visibility == View.VISIBLE && binding.playerControls.menu.isEnabled) {
                            binding.playerControls.menu.performClick()
                        }
                    }
                    else -> hidePlayerPopup()
                }
                true
            }
            KeyEvent.KEYCODE_INFO -> {
                if (event.action != KeyEvent.ACTION_DOWN || event.isCanceled) return false
                if (event.repeatCount > 0) return true
                tvRevealKeyCode = KeyEvent.KEYCODE_INFO
                if (activePlayerPopup != null) {
                    if (activeVolumePopupBinder != null) {
                        activeVolumePopupBinder?.onRemoteInteraction()
                    } else {
                        hidePlayerPopup()
                    }
                } else if (binding.playerControls.root.isVisible) {
                    binding.playerControls.root.removeCallbacks(controllerHideAction)
                    hideController(force = true, immediate = true)
                } else {
                    showTvController()
                }
                true
            }
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                if (activePlayerPopup != null) return false
                val target = if (event.keyCode == KeyEvent.KEYCODE_MEDIA_REWIND) {
                    binding.playerControls.rewind
                } else {
                    binding.playerControls.fastForward
                }
                if (target.visibility != View.VISIBLE || !target.isEnabled) return false
                if (event.action == KeyEvent.ACTION_UP) return true
                if (event.action != KeyEvent.ACTION_DOWN || event.isCanceled) return false
                if (event.repeatCount > 0) return true
                target.performClick()
                showController(force = true)
                true
            }
            else -> false
        }
    }

    private fun showTvController() {
        controllerAnimation?.cancel()
        controllerIsAnimating = false
        binding.playerControls.root.alpha = 1f
        binding.playerControls.root.visibility = View.VISIBLE
        notifyFloatingChatControls(visible = true)
        updateChatButtonIcon()
        showController(force = true)
        focusTvController()
    }

    private fun focusTvController() {
        with(binding.playerControls) {
            // Live playback and user preferences can hide play/pause.
            val candidates = listOf(playPause, quality, menu, minimize, closePlayer) +
                root.getFocusables(View.FOCUS_FORWARD)
            candidates.firstOrNull { it.isShown && it.isEnabled && it.isFocusable && it.requestFocus() }
        }
    }

    private fun configureTvPlayerControls() {
        if (context?.isTelevision() != true) return
        binding.playerControls.closePlayer.apply {
            isVisible = true
            setOnClickListener { (activity as? MainActivity)?.closePlayer(this@PlayerFragment) }
        }
        binding.playerControls.root.prepareTvPlayerFocus()
    }

    private fun focusTvMiniPlayer() {
        if (context?.isTelevision() != true) return
        tvRevealKeyCode = null
        binding.playerControls.root.clearFocus()
        binding.slidingLayout.apply {
            isFocusable = true
            applyTvFocusOutline()
            setOnKeyListener { _, keyCode, event ->
                if (!isMaximized && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
                    if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) maximize()
                    true
                } else false
            }
            requestFocus()
        }
    }

    protected fun updateMorePopupSubtitles(subtitles: Tracks.Group?) {
        activeMorePopupBinder?.setSubtitles(subtitles)
    }

    protected fun formatPlaybackSpeed(speed: Float?): String? {
        if (speed == null) return null
        val rounded = (speed * 100).roundToInt() / 100f
        return if (rounded % 1f == 0f) {
            String.format(Locale.US, "%.0fx", rounded)
        } else if ((rounded * 10f) % 1f == 0f) {
            String.format(Locale.US, "%.1fx", rounded)
        } else {
            String.format(Locale.US, "%.2fx", rounded)
        }
    }

    protected fun updatePlaybackSpeedUi(playbackSpeed: Float? = getCurrentSpeed() ?: requireContext().prefs().getFloat(C.PLAYER_SPEED, 1f)) {
        val formattedSpeed = formatPlaybackSpeed(playbackSpeed) ?: return
        with(binding.playerControls) {
            speed.text = formattedSpeed
            speed.contentDescription = getString(R.string.playback_speed) + ": " + formattedSpeed
        }
        activeMorePopupBinder?.setSpeed(formattedSpeed)
    }

    private fun updateQuickPlayerControls() {
        with(binding.playerControls) {
            if (requireContext().prefs().getBoolean(C.PLAYER_SETTINGS, true)) {
                // The same gear owns Quality on every surface. Width/label updates
                // must not replace the clicked view or change the popup anchor.
                quality.visibility = View.VISIBLE
                quality.setOnClickListener { showQualityDialog() }
                setQualityText()
            } else {
                quality.visibility = View.GONE
            }

            if (videoType != STREAM && requireContext().prefs().getBoolean(C.PLAYER_SPEEDBUTTON, true)) {
                speed.visibility = View.VISIBLE
                updatePlaybackSpeedUi()
                speed.setOnClickListener { showSpeedDialog() }
            } else {
                speed.visibility = View.GONE
            }
        }
    }

    private fun currentQualityLabel(): String? {
        if (isRemotePlayback()) return getString(R.string.cast_auto_quality)
        return getQualityMap()?.entries?.find { it.value == viewModel.quality }?.key
    }

    private fun applyMinimizedPlayerVisualState() {
        cancelPinchSettle()
        clearMagnification()
        setSurfaceScale(binding.aspectRatioFrameLayout, 1f)
        binding.aspectRatioFrameLayout.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
        binding.playerLayout.setBackgroundColor(
            MaterialColors.getColor(binding.playerLayout, com.google.android.material.R.attr.colorSurface)
        )
    }

    private fun applyMaximizedPlayerVisualState() {
        cancelPinchSettle()
        binding.aspectRatioFrameLayout.resizeMode = if (isPortrait) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        } else {
            displayMode.resizeMode
        }
        applyCanonicalSurface(binding.aspectRatioFrameLayout)
        binding.playerLayout.setBackgroundColor(Color.BLACK)
    }

    /**
     * Canonical setter for the non-portrait maximized display mode. Portrait
     * maximized playback and the mini-player always render Fit and never
     * mutate this state.
     */
    fun selectDisplayMode(mode: PlayerDisplayMode) {
        displayMode = mode
        displayZoom = 1f
        clearMagnification()
        displayModeStore.saveDisplayMode(mode)
        finalizePinchSurface()
    }

    /**
     * Commits an armed preview without exposing the asynchronous resize-mode
     * layout. The old renderer plus its completed preview scale already has
     * the target geometry; [finalizePinchSurface] retains that scale until the
     * target renderer has laid out.
     */
    private fun commitPinchDisplayMode(mode: PlayerDisplayMode) {
        displayMode = mode
        displayZoom = 1f
        clearMagnification()
        displayModeStore.saveDisplayMode(mode)
        finalizePinchSurface()
    }

    fun getCurrentDisplayMode(): PlayerDisplayMode = displayMode

    /** Kept pinch zoom relative to Fit; only meaningful with Fit. */
    fun getDisplayZoom(): Float = displayZoom

    /** Fit-relative zoom of a magnified Fill as drawn now; 1 when Fill is not magnified. */
    fun getMagnifiedZoom(): Float {
        return if (displayMode == PlayerDisplayMode.FILL && canonicalSurfaceScale() > 1f) canonicalZoom() else 1f
    }

    open fun updateVideoAspectRatio(aspectRatio: Float) {
        videoAspectRatio = aspectRatio
        binding.aspectRatioFrameLayout.setAspectRatio(aspectRatio)
        refreshDisplayZoom()
    }

    private fun setSurfaceScale(frame: View, scale: Float, translationX: Float = 0f, translationY: Float = 0f) {
        frame.scaleX = scale
        frame.scaleY = scale
        frame.translationX = translationX
        frame.translationY = translationY
    }

    private fun applyCanonicalSurface(frame: View) {
        val (x, y) = canonicalTranslation()
        setSurfaceScale(frame, canonicalSurfaceScale(), x, y)
    }

    /** Extended zoom is enabled and the device can scale the surface (API 24+). */
    private fun extendedZoomEnabled(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && prefs.getBoolean(C.PLAYER_EXTENDED_ZOOM, false)
    }

    private fun clearMagnification() {
        magnification = 1f
        magnifyPanX = 0f
        magnifyPanY = 0f
    }

    private fun currentFillRatio(): Float {
        val layout = _binding?.playerLayout ?: return 1f
        return PlayerDisplayModePreviewer.fillToFitRatio(videoAspectRatio, layout.width, layout.height)
    }

    /**
     * Scale of the committed renderer. A kept zoom draws the Fit renderer
     * scaled about its center, clamped to this screen's Fill, so the same
     * value crops the same share of the picture on any screen shape. A
     * magnification draws the Fill renderer scaled by it, clamped to the
     * magnify cap, while extended zoom stays enabled. Other modes, PiP,
     * pre-N devices and screens too close to the video's shape (see
     * [PinchZoomController.supports]) draw a kept zoom at unit scale.
     */
    private fun canonicalSurfaceScale(): Float {
        if (isPortrait || !isMaximized) return 1f
        val kept = when (displayMode) {
            PlayerDisplayMode.FIT -> displayZoom
            PlayerDisplayMode.FILL -> magnification
            PlayerDisplayMode.STRETCH -> 1f
        }
        if (kept <= 1f) return 1f
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N || activity?.isInPictureInPictureMode == true) return 1f
        val ratio = currentFillRatio()
        return if (displayMode == PlayerDisplayMode.FILL) {
            if (extendedZoomEnabled()) kept.coerceAtMost(PinchZoomController.magnifyCap(ratio) / ratio) else 1f
        } else {
            if (PinchZoomController.supports(ratio)) kept.coerceAtMost(ratio) else 1f
        }
    }

    /** Fit-relative zoom the committed state draws. */
    private fun canonicalZoom(): Float {
        return if (displayMode == PlayerDisplayMode.FILL) currentFillRatio() * canonicalSurfaceScale() else canonicalSurfaceScale()
    }

    /** Pan of a magnified Fill in pixels, kept inside the picture; zero otherwise. */
    private fun canonicalTranslation(): Pair<Float, Float> {
        val layout = _binding?.playerLayout ?: return 0f to 0f
        if (displayMode != PlayerDisplayMode.FILL || canonicalSurfaceScale() <= 1f) return 0f to 0f
        val zoom = canonicalZoom()
        val (fitWidth, fitHeight) = PlayerMagnifyGeometry.fitSize(videoAspectRatio, layout.width, layout.height)
        return PlayerMagnifyGeometry.translation(magnifyPanX, fitWidth, layout.width.toFloat(), zoom) to
            PlayerMagnifyGeometry.translation(magnifyPanY, fitHeight, layout.height.toFloat(), zoom)
    }

    /**
     * Re-applies a kept zoom or magnification when the player area or video
     * shape changes (rotation, folding, side chat, PiP), since its clamps
     * depend on both. A running pinch or settle owns the surface until it
     * finalizes.
     */
    private fun refreshDisplayZoom() {
        val frame = _binding?.aspectRatioFrameLayout ?: return
        if (pinchInProgress || pinchSettleAnimator != null || isPortrait || !isMaximized) return
        if (frame.resizeMode != displayMode.resizeMode) return
        applyCanonicalSurface(frame)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        videoType = requireArguments().getString(KEY_TYPE)
        // Keep the original account across recreation; never re-label a late save after sign-out.
        if (videoType == VIDEO && requireContext().isTelevision() &&
            !requireArguments().containsKey(TvResumeStore.ARG_OWNER)
        ) {
            requireArguments().putString(TvResumeStore.ARG_OWNER, TvResumeStore(requireContext().tokenPrefs()).owner)
        }
        if (videoType == OFFLINE_VIDEO) {
            enableNetworkCheck = false
        }
        super.onCreate(savedInstanceState)
        isPortrait = resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT
        requireActivity().onBackPressedDispatcher.addCallback(this, backPressedCallback)
        WindowCompat.getInsetsController(
            requireActivity().window,
            requireActivity().window.decorView
        ).systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlayerBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        watchPlayerPresentation(view)
        watchLiveRewindCatchUp()
        watchClipCreation()
        watchFoldPosture()
        with(binding) {
            viewLifecycleOwner.lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.integrity.collectLatest {
                        if (it != null &&
                            it != "done" &&
                            requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false) &&
                            requireContext().prefs().getBoolean(C.USE_WEBVIEW_INTEGRITY, true)
                        ) {
                            IntegrityDialog.show(childFragmentManager, it)
                            viewModel.integrity.value = "done"
                        }
                    }
                }
            }
            val ignoreCutouts = requireContext().prefs().getBoolean(C.UI_DRAW_BEHIND_CUTOUTS, false)
            val cornerPadding = requireContext().prefs().getBoolean(C.PLAYER_ROUNDED_CORNER_PADDING, false)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = if (!isPortrait && ignoreCutouts) {
                    windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
                } else {
                    windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout())
                }
                if (isPortrait) {
                    slidingLayout.updatePadding(left = 0, top = insets.top, right = 0)
                } else {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cornerPadding) {
                        val rootWindowInsets = view.rootView.rootWindowInsets
                        val topLeft = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
                        val topRight = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)
                        val bottomLeft = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
                        val bottomRight = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)
                        val leftRadius = max(topLeft?.radius ?: 0, bottomLeft?.radius ?: 0)
                        val rightRadius = max(topRight?.radius ?: 0, bottomRight?.radius ?: 0)
                        if (ignoreCutouts) {
                            slidingLayout.updatePadding(left = leftRadius, top = 0, right = rightRadius)
                        } else {
                            val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                            slidingLayout.updatePadding(left = max(cutoutInsets.left, leftRadius), top = 0, right = max(cutoutInsets.right, rightRadius))
                        }
                    } else {
                        if (ignoreCutouts) {
                            slidingLayout.updatePadding(left = 0, top = 0, right = 0)
                        } else {
                            val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                            slidingLayout.updatePadding(left = cutoutInsets.left, top = 0, right = cutoutInsets.right)
                        }
                    }
                }
                val imeVisible = windowInsets.isVisible(WindowInsetsCompat.Type.ime())
                applyChatInsets(insets.bottom, imeVisible)
                // The floating chat host is not padded; it keeps clear of the same edges itself.
                // Video may draw behind a cutout, but chat text never hides behind one.
                val cutout = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                floatingChatInsets = FloatingChatInsets(
                    left = maxOf(slidingLayout.paddingLeft, insets.left, cutout.left),
                    right = maxOf(slidingLayout.paddingRight, insets.right, cutout.right),
                    top = max(insets.top, cutout.top),
                    bottom = insets.bottom,
                    ime = imeVisible,
                )
                floatingChat?.setInsets(floatingChatInsets)
                // Capture system gesture insets for edge detection
                gestureInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemGestures())
                WindowInsetsCompat.CONSUMED
            }
            if (requireContext().prefs().getBoolean(C.PLAYER_KEEP_SCREEN_ON_WHEN_PAUSED, false)) {
                view.keepScreenOn = true
            }
            if (isMaximized) {
                enableBackground()
            } else {
                disableBackground()
            }
            isChatOpen = requireContext().prefs().getBoolean(C.KEY_CHAT_OPENED, true) && !requireContext().prefs().getBoolean(C.CHAT_DISABLE, false)
            chatWidthLandscape = requireContext().prefs().getInt(C.LANDSCAPE_CHAT_WIDTH, 0)
            displayModeStore = PlayerDisplayModeStore(SharedPreferencesDisplayModeStorage(prefs))
            displayMode = displayModeStore.loadDisplayMode()
            displayZoom = if (displayMode == PlayerDisplayMode.FIT) displayModeStore.loadZoom() else 1f
            aspectRatioFrameLayout.setAspectRatio(16f / 9f)
            initLayout()
            playerLayout.doOnLayout { updateQuickPlayerControls() }
            playerLayout.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                    refreshDisplayZoom()
                }
            }
            slidingLayout.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) {
                    // Not during this layout pass: the split changes child layout params.
                    slidingLayout.post { updateFoldLayout() }
                }
            }
            playerLayout.post { maybeShowGestureGuide() }
            changePlayerMode()
            val viewConfiguration = ViewConfiguration.get(requireContext())
            val touchSlop = viewConfiguration.scaledTouchSlop
            val touchSlopRange = -touchSlop.toFloat()..touchSlop.toFloat()
            val longPressTimeout = ViewConfiguration.getLongPressTimeout()
            val moveFreely = prefs.getBoolean(C.PLAYER_MOVE_FREELY, false)
            val doubleTap = prefs.getBoolean(C.PLAYER_DOUBLETAP, true) && !prefs.getBoolean(C.CHAT_DISABLE, false)

            // Gesture Settings
            val gesturesEnabled = prefs.getBoolean(C.PLAYER_GESTURES_ENABLED, true)
            val hapticEnabled = prefs.getBoolean(C.PLAYER_GESTURES_HAPTIC, false)

            val sensitivityPref = prefs.getString(C.PLAYER_GESTURES_SENSITIVITY, "1")?.toIntOrNull() ?: 1
            val sensitivity = when (sensitivityPref) {
                0 -> 0.5f // Low
                2 -> 2.0f // High
                else -> 1.0f // Medium (default)
            }

            val zoneSplit = prefs.getString(C.PLAYER_GESTURES_ZONE_SPLIT, "0.5")?.toFloatOrNull() ?: 0.5f
            controllerTapDetector = GestureDetector(
                requireContext(),
                PlayerGestureListener(
                    requireContext(),
                    this@PlayerFragment,
                    doubleTap,
                    gesturesEnabled,
                    hapticEnabled,
                    sensitivity,
                    zoneSplit
                )
            )
            gestureArbiter = PlayerGestureArbiter(
                scaleClaimDeadzone = PINCH_SCALE_CLAIM_DEADZONE,
            )

            // Edge zone detection for system gesture areas (surface-local).
            fun updateEdgeSwipe(x: Float, y: Float) {
                if (isPortrait) {
                    isEdgeSwipe = false
                    isSideEdgeSwipe = false
                    return
                }
                val exclusion = edgeExclusion()
                isEdgeSwipe = exclusion.isTopOrBottomEdge(y, playerLayout.height)
                isSideEdgeSwipe = exclusion.isSideEdge(x, playerLayout.width)
            }

            fun downAction(event: MotionEvent) {
                moveAnimation?.cancel()
                isTap = true
                tapEventTime = event.eventTime
                // Capture controls visibility at gesture start - this determines routing for entire gesture
                controlsVisibleAtGestureStart = playerControls.root.isVisible
                // Reset swipe gesture flag for new gesture
                isSwipeGestureInProgress = false
                if (isMaximized) {
                    if (playerControls.root.isVisible) {
                        playerControls.root.dispatchTouchEvent(event)
                    } else {
                        controllerTapDetector?.onTouchEvent(event)
                    }
                } else {
                    miniPlayerPositionMoving = true
                    miniDragStartScreenY = event.rawY
                    singlePointerMiniDrag = event.actionMasked == MotionEvent.ACTION_DOWN
                    velocityTracker?.clear()
                    if (velocityTracker == null) {
                        velocityTracker = VelocityTracker.obtain()
                    }
                    velocityTracker?.addMovement(
                        MotionEvent.obtain(
                            event.downTime,
                            event.eventTime,
                            event.action,
                            slidingLayout.translationX,
                            event.rawY,
                            event.metaState
                        )
                    )
                    startTranslationX = slidingLayout.translationX
                    startTranslationY = slidingLayout.translationY
                }
            }

            fun upAction(event: MotionEvent) {
                if (isMaximized) {
                    if (playerControls.progressBar.isPressed) {
                        playerControls.root.dispatchTouchEvent(event)
                    } else {
                        if (slidingLayout.translationY in touchSlopRange) {
                            // Use controlsVisibleAtGestureStart for consistent routing
                            if (controlsVisibleAtGestureStart) {
                                playerControls.root.dispatchTouchEvent(event)
                            } else {
                                controllerTapDetector?.onTouchEvent(event)
                            }
                        }
                        // Only check minimize threshold if controls were visible and no swipe gesture claimed this touch
                        if (controlsVisibleAtGestureStart && !isSwipeGestureInProgress) {
                            val minimizeThreshold = slidingLayout.height / 5
                            if (slidingLayout.translationY < minimizeThreshold) {
                                moveAnimation = slidingLayout.animate().apply {
                                    translationX(0f)
                                    translationY(0f)
                                    setDuration(250L)
                                    setListener(
                                        object : AnimatorListenerAdapter() {
                                            override fun onAnimationEnd(animation: Animator) {
                                                setListener(null)
                                                if (this@PlayerFragment.view != null && slidingLayout.translationY < touchSlop) {
                                                    enableBackground()
                                                }
                                            }
                                        }
                                    )
                                    start()
                                }
                            } else {
                                minimize()
                            }
                        } else if (!controlsVisibleAtGestureStart) {
                            // Controls were hidden at start - reset any accidental translation
                            if (slidingLayout.translationY != 0f) {
                                moveAnimation = slidingLayout.animate().apply {
                                    translationY(0f)
                                    setDuration(150L)
                                    start()
                                }
                            }
                        }
                    }
                } else {
                    velocityTracker?.computeCurrentVelocity(1000)
                    val xVelocity = velocityTracker?.xVelocity ?: 0f
                    val yVelocity = velocityTracker?.yVelocity ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null
                    when {
                        event.actionMasked == MotionEvent.ACTION_UP && singlePointerMiniDrag && !moveFreely &&
                            miniPlayerSwipeDown(
                                event.rawY - miniDragStartScreenY, xVelocity, yVelocity, resources.displayMetrics.density,
                            ) -> {
                            isAnimating = true
                            slidingLayout.animate()
                                .translationY(slidingLayout.translationY + playerLayout.height * slidingLayout.scaleY)
                                .setDuration(250L)
                                .start()
                            (activity as? MainActivity)?.closePlayer(this@PlayerFragment)
                        }
                        xVelocity > 1500 -> {
                            isAnimating = true
                            slidingLayout.animate().apply {
                                translationX(slidingLayout.translationX + (slidingLayout.width * slidingLayout.scaleX))
                                setDuration(250L)
                                start()
                            }
                            (activity as? MainActivity)?.closePlayer(this@PlayerFragment)
                        }
                        xVelocity < -1500 -> {
                            isAnimating = true
                            slidingLayout.animate().apply {
                                translationX(slidingLayout.translationX - (slidingLayout.width * slidingLayout.scaleX))
                                setDuration(250L)
                                start()
                            }
                            (activity as? MainActivity)?.closePlayer(this@PlayerFragment)
                        }
                        else -> {
                            if (event.actionMasked == MotionEvent.ACTION_UP && singlePointerMiniDrag && isTap &&
                                (event.rawY - miniDragStartScreenY) in touchSlopRange &&
                                (event.eventTime - tapEventTime) < longPressTimeout
                            ) {
                                maximize()
                            } else {
                                settleMinimizedPlayerPosition(moveFreely)
                            }
                        }
                    }
                }
            }

            dragView.setOnTouchListener { _, event ->
                if (!isAnimating) {
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            if (activePlayerPopup == PlayerPopupType.VOLUME) {
                                hideVolumeOverlay()
                                return@setOnTouchListener true
                            }
                            gestureArbiter.onSequenceStarted()
                            resetPinchTracking()
                            activePointerId = event.getPointerId(0)
                            val x = event.x
                            val y = event.y
                            lastX = x * slidingLayout.scaleX
                            lastY = y * slidingLayout.scaleY
                            statusBarSwipe = !isPortrait && y <= 100
                            updateEdgeSwipe(x, y)
                            downAction(event)
                        }
                        MotionEvent.ACTION_POINTER_DOWN -> {
                            singlePointerMiniDrag = false
                            if (!isPortrait && isMaximized && gesturesEnabled && gestureArbiter.onPointerAdded(event.pointerCount)) {
                                pinchPointerId1 = event.getPointerId(0)
                                pinchPointerId2 = event.getPointerId(1)
                                pinchAnchorSpan = twoFingerSpan(event, pinchPointerId1, pinchPointerId2)
                            }
                            if (activePointerId == -1) {
                                val pointerIndex = event.actionIndex
                                val pointerId = event.getPointerId(pointerIndex)
                                val x = event.getX(pointerIndex)
                                val y = event.getY(pointerIndex)
                                if (x in 0f..playerLayout.width.toFloat() && y in 0f..playerLayout.height.toFloat()) {
                                    activePointerId = pointerId
                                    lastX = x * slidingLayout.scaleX
                                    lastY = y * slidingLayout.scaleY
                                    statusBarSwipe = !isPortrait && y <= 100
                                    updateEdgeSwipe(x, y)
                                    downAction(event)
                                }
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (gestureArbiter.owner == PlayerGestureArbiter.Owner.PINCH_DISPLAY_MODE) {
                                updatePinch(event)
                            } else {
                                if (gestureArbiter.isPinchCandidate && pinchPointerId1 != -1 && pinchPointerId2 != -1 && pinchAnchorSpan > 0f) {
                                    val span = twoFingerSpan(event, pinchPointerId1, pinchPointerId2)
                                    if (span > 0f) {
                                        val supersededDoubleTap = gestureArbiter.owner == PlayerGestureArbiter.Owner.DOUBLE_TAP_CHAT
                                        if (gestureArbiter.onScaleUpdate(span / pinchAnchorSpan)) {
                                            beginPinch(supersededDoubleTap, event)
                                            updatePinch(event)
                                        }
                                    }
                                }
                            }
                            if (gestureArbiter.owner != PlayerGestureArbiter.Owner.PINCH_DISPLAY_MODE) {
                            if (isMaximized) {
                                // Use controlsVisibleAtGestureStart for consistent routing throughout the gesture
                                if (controlsVisibleAtGestureStart) {
                                    // Controls were visible at gesture start: dispatch to controls and handle minimize gesture
                                    playerControls.root.dispatchTouchEvent(event)
                                    // Skip minimize gesture if a swipe gesture (seek/volume/brightness/speed) claimed this gesture
                                    if (!playerControls.progressBar.isPressed && !statusBarSwipe && activePointerId != -1 && !isSwipeGestureInProgress) {
                                        val pointerIndex = event.findPointerIndex(activePointerId)
                                        if (pointerIndex != -1) {
                                            val y = event.getY(pointerIndex)
                                            val translationY = y - lastY
                                            if (slidingLayout.translationY + translationY < 0) {
                                                slidingLayout.translationY = 0f
                                                lastY = y
                                            } else {
                                                slidingLayout.translationY += translationY
                                                lastY = y - translationY
                                            }
                                            if (slidingLayout.translationY < touchSlop) {
                                                if (!backgroundVisible) {
                                                    enableBackground()
                                                }
                                            } else {
                                                if (backgroundVisible) {
                                                    disableBackground()
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // Controls were hidden at gesture start: let gesture detector handle scroll gestures
                                    controllerTapDetector?.onTouchEvent(event)
                                }
                            } else {
                                if (activePointerId != -1) {
                                    val pointerIndex = event.findPointerIndex(activePointerId)
                                    if (pointerIndex != -1) {
                                        val x = event.getX(pointerIndex) * slidingLayout.scaleX
                                        val y = event.getY(pointerIndex) * slidingLayout.scaleY
                                        val translationX = x - lastX
                                        val translationY = y - lastY
                                        slidingLayout.translationX += translationX
                                        if (moveFreely) {
                                            slidingLayout.translationY += translationY
                                        }
                                        lastX = x - translationX
                                        lastY = y - translationY
                                        velocityTracker?.addMovement(
                                            MotionEvent.obtain(
                                                event.downTime,
                                                event.eventTime,
                                                event.action,
                                                slidingLayout.translationX,
                                                event.rawY,
                                                event.metaState
                                            )
                                        )
                                        val movedVertically = singlePointerMiniDrag &&
                                            (event.rawY - miniDragStartScreenY) !in touchSlopRange
                                        if (movedVertically ||
                                            (startTranslationX - slidingLayout.translationX) !in touchSlopRange ||
                                            (startTranslationY - slidingLayout.translationY) !in touchSlopRange
                                        ) {
                                            isTap = false
                                        }
                                    }
                                }
                            }
                            }
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            val liftedPointerId = event.getPointerId(event.actionIndex)
                            val pinchEnded = gestureArbiter.onPointerRemoved(
                                remainingPointerCount = event.pointerCount - 1,
                                liftedPinchPointer = liftedPointerId == pinchPointerId1 || liftedPointerId == pinchPointerId2,
                            )
                            if (pinchEnded && pinchAnchorSpan > 0f) {
                                // A pinch ends when either of its two fingers
                                // lifts, even while a third finger stays down.
                                // The remaining fingers stay suppressed by the
                                // arbiter until the sequence's final UP.
                                finishPinch(cancelled = false)
                                resetPinchTracking()
                            }
                            if (gestureArbiter.owner != PlayerGestureArbiter.Owner.PINCH_DISPLAY_MODE) {
                                val pointerIndex = event.actionIndex
                                val pointerId = event.getPointerId(pointerIndex)
                                if (pointerId == activePointerId) {
                                    var newId = -1
                                    for (i in 0 until event.pointerCount) {
                                        val id = event.getPointerId(i)
                                        if (id != activePointerId) {
                                            val x = event.getX(i)
                                            val y = event.getY(i)
                                            if (x in 0f..playerLayout.width.toFloat() && y in 0f..playerLayout.height.toFloat()) {
                                                newId = id
                                                lastX = x * slidingLayout.scaleX
                                                lastY = y * slidingLayout.scaleY
                                                break
                                            }
                                        }
                                    }
                                    if (newId == -1) {
                                        upAction(event)
                                    }
                                    activePointerId = newId
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (gestureArbiter.owner == PlayerGestureArbiter.Owner.PINCH_DISPLAY_MODE) {
                                if (pinchAnchorSpan > 0f) {
                                    finishPinch(cancelled = event.actionMasked == MotionEvent.ACTION_CANCEL)
                                }
                                gestureArbiter.onSequenceFinished()
                                resetPinchTracking()
                            } else {
                                gestureArbiter.onSequenceFinished()
                                resetPinchTracking()
                                upAction(event)
                            }
                            // A slider brings floating chat back as it fades out
                            // (hideGestureRunnable); a swipe that showed none does it here.
                            if (playerLayout.findViewById<View>(R.id.gestureFeedback)?.isVisible != true) {
                                floatingChat?.setDucked(false)
                            }
                        }
                    }
                }
                true
            }
            chatTouchView.setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        chatStatusBarSwipe = !isPortrait && event.y <= 100
                        chatLinearLayout.dispatchTouchEvent(event)
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (chatStatusBarSwipe) {
                            chatLinearLayout.dispatchTouchEvent(
                                MotionEvent.obtain(event).apply {
                                    action = MotionEvent.ACTION_CANCEL
                                }
                            )
                        } else {
                            chatLinearLayout.dispatchTouchEvent(event)
                        }
                    }
                    else -> chatLinearLayout.dispatchTouchEvent(event)
                }
                true
            }
            with(playerControls) {
                if (videoType == VIDEO && liveRewindOrigin() == null &&
                    !requireContext().prefs().getBoolean(C.PLAYER_SPOILER_FREE_VODS, false)
                ) {
                    seekPreview = SeekPreview(seekPreviewLayout, seekPreviewFrame, seekPreviewTime)
                    viewModel.loadVideoStoryboard(
                        requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        requireArguments().getString(KEY_VIDEO_ANIMATED_PREVIEW),
                    )
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.videoStoryboard.collectLatest { seekPreview?.storyboard = it }
                        }
                    }
                }
                root.setOnTouchListener { _, event ->
                    controllerTapDetector?.onTouchEvent(event) == true
                }
                playPause.setOnClickListener { playPause() }
                rewind.text = ((requireContext().prefs().getString(C.PLAYER_REWIND, "10000")?.toLongOrNull() ?: 10000) / 1000).toString()
                rewind.setOnClickListener { rewind() }
                fastForward.text = ((requireContext().prefs().getString(C.PLAYER_FORWARD, "10000")?.toLongOrNull() ?: 10000) / 1000).toString()
                fastForward.setOnClickListener { fastForward() }
                progressBar.addListener(
                    object : TimeBar.OnScrubListener {
                        override fun onScrubStart(timeBar: TimeBar, position: Long) {
                            binding.playerControls.position.text = DateUtils.formatElapsedTime(position / 1000)
                            binding.playerControls.root.removeCallbacks(controllerHideAction)
                            if (useController && isMaximized) seekPreview?.show(progressBar, position, getDuration())
                        }

                        override fun onScrubMove(timeBar: TimeBar, position: Long) {
                            binding.playerControls.position.text = DateUtils.formatElapsedTime(position / 1000)
                            if (useController && isMaximized) seekPreview?.show(progressBar, position, getDuration())
                        }

                        override fun onScrubStop(timeBar: TimeBar, position: Long, canceled: Boolean) {
                            seekPreview?.hide()
                            if (!canceled) {
                                seek(position)
                            } else {
                                if (controllerAutoHide && controllerHideOnTouch) {
                                    binding.playerControls.root.postDelayed(controllerHideAction, 3000)
                                }
                            }
                        }
                    }
                )
                position.text = DateUtils.formatElapsedTime(0)
                duration.text = DateUtils.formatElapsedTime(0)
                subtitleView.setUserDefaultStyle()
                subtitleView.setUserDefaultTextSize()
                val channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN)
                val channelName = requireArguments().getString(KEY_CHANNEL_NAME)
                val displayName = if (channelLogin != null && !channelLogin.equals(channelName, true)) {
                    when (requireContext().prefs().getString(C.UI_NAME_DISPLAY, "0")) {
                        "0" -> "${channelName}(${channelLogin})"
                        "1" -> channelName
                        else -> channelLogin
                    }
                } else {
                    channelName
                }
                if (requireContext().prefs().getBoolean(C.PLAYER_CHANNEL, true)) {
                    channel.visibility = View.VISIBLE
                    channel.text = displayName
                    channel.setOnClickListener {
                        findNavController().navigate(
                            ChannelPagerFragmentDirections.actionGlobalChannelPagerFragment(
                                channelId = requireArguments().getString(KEY_CHANNEL_ID),
                                channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                                channelName = requireArguments().getString(KEY_CHANNEL_NAME),
                            )
                        )
                        minimize()
                    }
                }
                title.keepPlayerTitleReadable()
                val titleText = requireArguments().getString(KEY_TITLE)
                if (!titleText.isNullOrBlank() && requireContext().prefs().getBoolean(C.PLAYER_TITLE, true)) {
                    title.visibility = View.VISIBLE
                    title.text = when {
                        isLocalReplay() -> getString(R.string.live_dvr_title, titleText)
                        liveRewindOrigin() != null -> getString(R.string.live_rewind_recording_title, titleText)
                        else -> titleText
                    }
                    val fullTitle = title.text.toString()
                    title.setOnClickListener { showFullTitle(fullTitle) }
                }
                protectPlayerTitle(requireArguments().getString(KEY_GAME_ID), requireArguments().getString(KEY_GAME_NAME))
                val gameName = requireArguments().getString(KEY_GAME_NAME)
                if (!gameName.isNullOrBlank() && requireContext().prefs().getBoolean(C.PLAYER_CATEGORY, true)) {
                    category.visibility = View.VISIBLE
                    category.text = gameName
                    category.setOnClickListener {
                        findNavController().navigate(
                            if (requireContext().prefs().getBoolean(C.UI_GAMEPAGER, true)) {
                                GamePagerFragmentDirections.actionGlobalGamePagerFragment(
                                    gameId = requireArguments().getString(KEY_GAME_ID),
                                    gameSlug = requireArguments().getString(KEY_GAME_SLUG),
                                    gameName = gameName
                                )
                            } else {
                                GameMediaFragmentDirections.actionGlobalGameMediaFragment(
                                    gameId = requireArguments().getString(KEY_GAME_ID),
                                    gameSlug = requireArguments().getString(KEY_GAME_SLUG),
                                    gameName = gameName
                                )
                            }
                        )
                        minimize()
                    }
                }
                if (requireContext().prefs().getBoolean(C.PLAYER_MINIMIZE, true)) {
                    minimize.visibility = View.VISIBLE
                    minimize.setOnClickListener { minimize() }
                }
                if (requireContext().prefs().getBoolean(C.PLAYER_VOLUMEBUTTON, true)) {
                    volume.visibility = View.VISIBLE
                    updateStreamVolumeUi(currentStreamVolume())
                    volume.setOnClickListener {
                        if (activePlayerPopup == PlayerPopupType.VOLUME) hideVolumeOverlay() else showVolumeOverlay()
                    }
                }
                if (requireContext().prefs().getBoolean(C.PLAYER_MODE, false)) {
                    audioOnly.visibility = View.VISIBLE
                    audioOnly.setOnClickListener {
                        if (viewModel.quality?.name == AUDIO_ONLY_QUALITY) {
                            changeQuality(viewModel.previousQuality)
                        } else {
                            changeQuality(viewModel.qualities?.find { it.name == AUDIO_ONLY_QUALITY })
                        }
                        viewModel.userHasChangedQuality = true
                        changePlayerMode()
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && requireContext().prefs().getBoolean(C.PLAYER_AUDIO_COMPRESSOR_BUTTON, true)) {
                    audioCompressor.visibility = View.VISIBLE
                    if (requireContext().prefs().getBoolean(C.PLAYER_AUDIO_COMPRESSOR, false)) {
                        audioCompressor.setImageResource(R.drawable.baseline_audio_compressor_on_24dp)
                    } else {
                        audioCompressor.setImageResource(R.drawable.baseline_audio_compressor_off_24dp)
                    }
                    audioCompressor.setOnClickListener {
                        toggleAudioCompressor()
                    }
                }
                if (requireContext().prefs().getBoolean(C.PLAYER_MENU, true)) {
                    menu.visibility = View.VISIBLE
                    menu.setOnClickListener { showMorePopup() }
                }
                if (videoType == STREAM) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.streamResult.collectLatest {
                                if (it != null) {
                                    if (streamEnded || viewModel.streamOffline.value) {
                                        streamEnded = false
                                        viewModel.markStreamLive()
                                        lastLiveStartMs?.let(::updateUptime)
                                    }
                                    startStream(it)
                                    viewModel.streamResult.value = null
                                }
                            }
                        }
                    }
                    if (!requireContext().tokenPrefs().getString(C.USERNAME, null).isNullOrBlank() &&
                        (!TwitchApiHelper.getGQLHeaders(requireContext(), true)[C.HEADER_TOKEN].isNullOrBlank() ||
                                !TwitchApiHelper.getHelixHeaders(requireContext())[C.HEADER_TOKEN].isNullOrBlank())
                    ) {
                        if (requireContext().prefs().getBoolean(C.PLAYER_CHATBARTOGGLE, false) && !requireContext().prefs().getBoolean(C.CHAT_DISABLE, false)) {
                            toggleChatInput.visibility = View.VISIBLE
                            toggleChatInput.setOnClickListener { toggleChatBar() }
                        }
                        slidingLayout.addWindowGlobalLayoutListener {
                            if (slidingLayout.isKeyboardShown) {
                                if (!isKeyboardShown) {
                                    isKeyboardShown = true
                                    if (!isPortrait) {
                                        if (foldLayout == null) {
                                            chatLayout.updateLayoutParams { width = (slidingLayout.width / 1.8f).toInt() }
                                        }
                                        showStatusBar()
                                    }
                                    updateFoldLayout()
                                }
                            } else {
                                if (isKeyboardShown) {
                                    isKeyboardShown = false
                                    chatLayout.clearFocus()
                                    // A floating chat's message box lives in the card, not the sidebar.
                                    floatingChatRoot.clearFocus()
                                    if (!isPortrait) {
                                        if (foldLayout == null) {
                                            chatLayout.updateLayoutParams { width = chatWidthLandscape }
                                        }
                                        if (isMaximized) {
                                            hideStatusBar()
                                        }
                                    }
                                    updateFoldLayout()
                                }
                            }
                        }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.stream.collectLatest { stream ->
                                if (stream != null) {
                                    stream.id?.let { chatFragment?.updateStreamId(it) }
                                    if (requireContext().prefs().getBoolean(C.CHAT_DISABLE, false) ||
                                        !requireContext().prefs().getBoolean(C.CHAT_PUBSUB_ENABLED, true) ||
                                        viewersText.text.isNullOrBlank()
                                    ) {
                                        updateViewerCount(stream.viewerCount)
                                    }
                                    if (requireContext().prefs().getBoolean(C.CHAT_DISABLE, false) ||
                                        !requireContext().prefs().getBoolean(C.CHAT_PUBSUB_ENABLED, true) ||
                                        title.text.isNullOrBlank() ||
                                        category.text.isNullOrBlank()
                                    ) {
                                        updateStreamInfo(stream.title, stream.gameId, stream.gameSlug, stream.gameName)
                                    }
                                    if (!PlayerUptimePolicy.shouldApplyLiveStream(viewModel.streamOffline.value, stream)) {
                                        onStreamEnded()
                                    } else {
                                        streamEnded = false
                                        if (requireContext().prefs().getBoolean(C.PLAYER_SHOW_UPTIME, true)) {
                                            stream.createdAt?.let { date ->
                                                TwitchApiHelper.parseIso8601DateUTC(date)?.let { startedAtMs ->
                                                    if (!uptimeLayout.isVisible || lastLiveStartMs != startedAtMs) {
                                                        updateUptime(startedAtMs)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.streamOffline.collectLatest { offline ->
                                if (offline) onStreamEnded()
                            }
                        }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_RESTART, true)) {
                        restart.visibility = View.VISIBLE
                        restart.setOnClickListener { restartPlayer() }
                    }
                    updateFullscreenLiveRewind()
                    if (requireContext().prefs().getBoolean(C.PLAYER_SEEKLIVE, false)) {
                        seekLive.visibility = View.VISIBLE
                        seekLive.setOnClickListener { seekToLivePosition() }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_VIEWERLIST, false)) {
                        viewersLayout.setOnClickListener { openViewerList() }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_SHOW_UPTIME, true)) {
                        requireArguments().getString(KEY_STARTED_AT)?.let {
                            TwitchApiHelper.parseIso8601DateUTC(it)?.let { startedAtMs ->
                                updateUptime(startedAtMs)
                            }
                        }
                    }
                    rewind.visibility = View.GONE
                    fastForward.visibility = View.GONE
                    position.visibility = View.GONE
                    progressBar.visibility = View.GONE
                    duration.visibility = View.GONE
                    updateStreamInfo(
                        requireArguments().getString(KEY_TITLE),
                        requireArguments().getString(KEY_GAME_ID),
                        requireArguments().getString(KEY_GAME_SLUG),
                        requireArguments().getString(KEY_GAME_NAME)
                    )
                    updateViewerCount(requireArguments().getInt(KEY_VIEWER_COUNT).takeIf { it != -1 })
                } else {
                    if (requireContext().prefs().getBoolean(C.PLAYER_SPEEDBUTTON, true)) {
                        speed.visibility = View.VISIBLE
                        updatePlaybackSpeedUi()
                        speed.setOnClickListener { showSpeedDialog() }
                    }
                }
                if (SpoilerFreeVideos.hidePlayerProgress(
                        requireContext().prefs().getBoolean(C.PLAYER_SPOILER_FREE_VODS, false),
                        videoType,
                    )
                ) {
                    position.visibility = View.GONE
                    progressBar.visibility = View.GONE
                    duration.visibility = View.GONE
                }
                if (videoType == VIDEO) {
                    if (liveRewindOrigin() != null) {
                        seekLive.visibility = View.VISIBLE
                        seekLive.contentDescription = getString(R.string.live_rewind_go_live)
                        seekLive.setOnClickListener { returnToLiveFromRecording() }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.videoResult.collectLatest {
                                if (it != null) {
                                    startVideo(it, viewModel.playbackPosition, true)
                                    viewModel.videoResult.value = null
                                }
                            }
                        }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.savedPosition.collectLatest {
                                if (it != null) {
                                    playVideo((requireContext().prefs().getString(C.TOKEN_SKIP_VIDEO_ACCESS_TOKEN, "2")?.toIntOrNull() ?: 2) <= 1, it)
                                    viewModel.savedPosition.value = null
                                }
                            }
                        }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.vodResumeReadState.collectLatest { state ->
                                if (state is PlayerViewModel.VodResumeReadState.Succeeded) {
                                    onVodResumeReadSucceeded(state.videoId, state.accountId, state.remoteSeconds)
                                }
                            }
                        }
                    }
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.mutedSegments.collectLatest { progressBar.setMutedSegments(it.orEmpty()) }
                        }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_MENU_BOOKMARK, true)) {
                        viewLifecycleOwner.lifecycleScope.launch {
                            repeatOnLifecycle(Lifecycle.State.STARTED) {
                                viewModel.isBookmarked.collectLatest {
                                    if (it != null) {
                                        activeMorePopupBinder?.setBookmarkText(it)
                                        viewModel.isBookmarked.value = null
                                    }
                                }
                            }
                        }
                    }
                    if (!requireArguments().getString(KEY_VIDEO_ID).isNullOrBlank() && (requireContext().prefs().getBoolean(C.PLAYER_GAMESBUTTON, true) || requireContext().prefs().getBoolean(C.PLAYER_MENU_GAMES, false))) {
                        viewLifecycleOwner.lifecycleScope.launch {
                            repeatOnLifecycle(Lifecycle.State.STARTED) {
                                viewModel.gamesList.collectLatest { list ->
                                    if (!list.isNullOrEmpty()) {
                                        if (requireContext().prefs().getBoolean(C.PLAYER_GAMESBUTTON, true)) {
                                            vodGames.visibility = View.VISIBLE
                                            vodGames.setOnClickListener { showVodGames() }
                                        }
                                        activeMorePopupBinder?.setVodGames()
                                    }
                                }
                            }
                        }
                    }
                }
                if (videoType == CLIP) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.clipUrls.collectLatest { list ->
                                if (list != null) {
                                    val supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264")?.split(',') ?: emptyList()
                                    val filtered = list.filterNot {
                                        it.codecs?.substringBefore('.').let { codec ->
                                            (codec == "av01" && !supportedCodecs.contains("av1")) || ((codec == "hev1" || codec == "hvc1") && !supportedCodecs.contains("h265"))
                                        }
                                    }
                                    viewModel.qualities = filtered
                                        .sortedByDescending {
                                            it.name?.substringAfter("p", "")?.takeWhile { it.isDigit() }?.toIntOrNull()
                                        }
                                        .sortedByDescending {
                                            it.name?.substringBefore("p", "")?.takeWhile { it.isDigit() }?.toIntOrNull()
                                        }
                                        .toMutableList().apply {
                                            add(VideoQuality(AUDIO_ONLY_QUALITY))
                                        }
                                    setDefaultQuality()
                                    changePlayerMode()
                                    val url = viewModel.quality?.url ?: viewModel.qualities?.firstOrNull()?.url
                                    if (url != null) {
                                        startClip(url)
                                    }
                                    viewModel.clipUrls.value = null
                                }
                            }
                        }
                    }
                    val videoId = requireArguments().getString(KEY_VIDEO_ID)
                    if (!videoId.isNullOrBlank()) {
                        binding.watchVideo.visibility = View.VISIBLE
                        binding.watchVideo.setOnClickListener {
                            viewLifecycleOwner.lifecycleScope.launch {
                                val offset = requireArguments().getInt(KEY_VIDEO_OFFSET_SECONDS).takeIf { it != -1 }?.let {
                                    (it * 1000) + (getCurrentPosition() ?: 0)
                                } ?: 0
                                if (requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) {
                                    videoId.toLongOrNull()?.let { id ->
                                        viewModel.savePosition(id, offset)
                                    }
                                }
                                (requireActivity() as MainActivity).startVideo(
                                    Video(
                                        id = videoId,
                                        channelId = requireArguments().getString(KEY_CHANNEL_ID),
                                        channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                                        channelName = requireArguments().getString(KEY_CHANNEL_NAME),
                                        channelImageURL = requireArguments().getString(KEY_PROFILE_IMAGE_URL),
                                        animatedPreviewURL = requireArguments().getString(KEY_VIDEO_ANIMATED_PREVIEW),
                                    ),
                                    offset,
                                )
                            }
                        }
                    }
                } else {
                    if (requireContext().prefs().getBoolean(C.PLAYER_SLEEP, false)) {
                        sleepTimer.visibility = View.VISIBLE
                        sleepTimer.setOnClickListener { showSleepTimerDialog() }
                    }
                }
                if (videoType == OFFLINE_VIDEO) {
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.savedOfflineVideoPosition.collectLatest {
                                if (it != null) {
                                    val url = requireArguments().getString(KEY_URL)
                                    viewModel.qualities = listOf(
                                        VideoQuality("source", null, url),
                                        VideoQuality(AUDIO_ONLY_QUALITY),
                                    )
                                    setDefaultQuality()
                                    changePlayerMode()
                                    startOfflineVideo(url, it)
                                    viewModel.savedOfflineVideoPosition.value = null
                                }
                            }
                        }
                    }
                } else {
                    quality.isEnabled = false
                    quality.setColorFilter(Color.GRAY)
                    download.isEnabled = false
                    download.setColorFilter(Color.GRAY)
                    audioOnly.isEnabled = false
                    audioOnly.setColorFilter(Color.GRAY)
                    viewLifecycleOwner.lifecycleScope.launch {
                        repeatOnLifecycle(Lifecycle.State.STARTED) {
                            viewModel.loaded.collectLatest {
                                if (it) {
                                    quality.isEnabled = true
                                    quality.setColorFilter(Color.WHITE)
                                    download.isEnabled = true
                                    download.setColorFilter(Color.WHITE)
                                    audioOnly.isEnabled = true
                                    audioOnly.setColorFilter(Color.WHITE)
                                    setQualityText()
                                    tryShowPendingVodResumePrompt()
                                }
                            }
                        }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_DOWNLOAD, false) && !isLocalReplay()) {
                        download.visibility = View.VISIBLE
                        download.setOnClickListener { showDownloadDialog() }
                    }
                    val setting = requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0
                    if (requireContext().prefs().getBoolean(C.PLAYER_FOLLOW, false) && (setting == 0 || setting == 1)) {
                        follow.visibility = View.VISIBLE
                        follow.setOnClickListener {
                            viewModel.isFollowing.value?.let {
                                if (it) {
                                    requireContext().getAlertDialogBuilder()
                                        .setMessage(getString(R.string.unfollow_channel, displayName))
                                        .setNegativeButton(getString(R.string.no), null)
                                        .setPositiveButton(getString(R.string.yes)) { _, _ ->
                                            viewModel.deleteFollowChannel(
                                                requireContext().tokenPrefs().getString(C.USER_ID, null),
                                                requireArguments().getString(KEY_CHANNEL_ID),
                                                setting,
                                                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                                TwitchApiHelper.getGQLHeaders(requireContext(), true),
                                                requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                                            )
                                        }
                                        .show()
                                } else {
                                    viewModel.saveFollowChannel(
                                        requireContext().tokenPrefs().getString(C.USER_ID, null),
                                        requireArguments().getString(KEY_CHANNEL_ID),
                                        requireArguments().getString(KEY_CHANNEL_LOGIN),
                                        requireArguments().getString(KEY_CHANNEL_NAME),
                                        setting,
                                        requireContext().prefs().getBoolean(C.LIVE_NOTIFICATIONS_ENABLED, false),
                                        !requireContext().prefs().getBoolean(C.UI_ACTIVATE_NOTIFICATIONS_WHEN_FOLLOWING, true),
                                        requireArguments().getString(KEY_STARTED_AT),
                                        requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                        TwitchApiHelper.getGQLHeaders(requireContext(), true),
                                        requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                                    )
                                }
                            }
                        }
                        viewLifecycleOwner.lifecycleScope.launch {
                            repeatOnLifecycle(Lifecycle.State.STARTED) {
                                viewModel.isFollowing.collectLatest {
                                    if (it != null) {
                                        if (it) {
                                            follow.setImageResource(R.drawable.baseline_favorite_black_24)
                                        } else {
                                            follow.setImageResource(R.drawable.baseline_favorite_border_black_24)
                                        }
                                    }
                                }
                            }
                        }
                        viewLifecycleOwner.lifecycleScope.launch {
                            repeatOnLifecycle(Lifecycle.State.STARTED) {
                                viewModel.follow.collectLatest { pair ->
                                    if (pair != null) {
                                        val following = pair.first
                                        val errorMessage = pair.second
                                        if (!errorMessage.isNullOrBlank()) {
                                            Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show()
                                        } else {
                                            if (following) {
                                                Toast.makeText(requireContext(), getString(R.string.now_following, displayName), Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(requireContext(), getString(R.string.unfollowed, displayName), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                        viewModel.follow.value = null
                                    }
                                }
                            }
                        }
                    }
                }
            }
            configureTvPlayerControls()
            val currentChatFragment = (childFragmentManager.findFragmentById(R.id.chatFragmentContainer) as? ChatFragment)
            if (currentChatFragment != null) {
                chatFragment = currentChatFragment
            } else {
                val fragment = createChatFragment()
                if (isLocalReplay() && fragment?.followsRewind() == false && !requireContext().prefs().getBoolean(C.CHAT_DISABLE, false)) {
                    Toast.makeText(requireContext(), R.string.live_dvr_chat_stays_live, Toast.LENGTH_LONG).show()
                }
                if (fragment != null) {
                    childFragmentManager.beginTransaction().replace(R.id.chatFragmentContainer, fragment).commit()
                }
                chatFragment = fragment
            }
            setupFloatingChat()
        }
    }

    private fun initLayout() {
        with(binding) {
            if (isPortrait) {
                // Hide floating chat in portrait mode
                if (isFloatingChatEnabled) {
                    isFloatingChatEnabled = false
                    floatingChat?.hide(animate = false)
                    // Reparent chat view back to sidebar (don't recreate fragment)
                    reparentChatView(toFloating = false)
                } else {
                    finishFloatingChatHide()
                }
                systemUiListener.detach()
                showStatusBar()
                playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    height = ViewGroup.LayoutParams.MATCH_PARENT
                    marginEnd = 0
                }
                chatLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    height = ViewGroup.LayoutParams.MATCH_PARENT
                    gravity = Gravity.BOTTOM
                }
                if (isMaximized) {
                    chatLayout.visibility = View.VISIBLE
                } else {
                    chatLayout.visibility = View.GONE
                    val (minimizedScaleX, minimizedScaleY) = getScaleValues()
                    slidingLayout.scaleX = minimizedScaleX
                    slidingLayout.scaleY = minimizedScaleY
                    slidingLayout.doOnPreDraw {
                        val (minimizedScaleX, minimizedScaleY) = getScaleValues()
                        val windowInsets = ViewCompat.getRootWindowInsets(requireView())
                        val insets = windowInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                        val keyboardInsets = windowInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?.let { if (it > 0) it - (insets?.bottom ?: 0) else it } ?: 0
                        val playerHeight = playerLayout.height
                        val scaledXDiff = (slidingLayout.width * (1f - minimizedScaleX)) / 2
                        val scaledYDiff = (slidingLayout.height * (1f - minimizedScaleY)) / 2
                        val navBarHeight = requireView().rootView.findViewById<LinearLayout>(R.id.navBarContainer)?.height?.takeIf { it > 0 }?.let { it - keyboardInsets } ?: (insets?.bottom ?: 0)
                        val newX = slidingLayout.width - (insets?.right ?: 0) - (playerLayout.width * minimizedScaleX) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20F, resources.displayMetrics) * minimizedScaleX)
                        val newY = slidingLayout.height - navBarHeight - (playerHeight * minimizedScaleY) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 30F, resources.displayMetrics) * minimizedScaleY)
                        slidingLayout.translationX = 0f - scaledXDiff - (playerLayout.left * minimizedScaleX) + newX
                        slidingLayout.translationY = 0f - scaledYDiff - (playerLayout.top * minimizedScaleY) + newY
                    }
                }
                if (isMaximized) {
                    applyMaximizedPlayerVisualState()
                } else {
                    applyMinimizedPlayerVisualState()
                }
                aspectRatioFrameLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                    gravity = Gravity.NO_GRAVITY
                }
                playerLayout.isPortrait = true
                chatLayout.isPortrait = true
                with(playerControls) {
                    if (requireContext().prefs().getBoolean(C.PLAYER_FULLSCREEN, true)) {
                        fullscreen.visibility = View.VISIBLE
                        fullscreen.setImageResource(R.drawable.baseline_fullscreen_black_24)
                        fullscreen.setOnClickListener {
                            requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }
                    toggleChat.visibility = View.GONE
                    updateFullscreenLiveRewind()
                }            } else {
                systemUiListener.attach(requireActivity().window.decorView, viewLifecycleOwner) {
                    if (!isKeyboardShown && isMaximized && activity != null) {
                        hideStatusBar()
                    }
                }
                if (isMaximized) {
                    hideStatusBar()
                    // Leaving picture-in-picture: the floating chat comes back where it was.
                    if (isFloatingChatEnabled && floatingChat?.isShown == false && !isInPipMode()) {
                        floatingChat?.show(animate = false)
                    }
                    val showSidebarChat = PlayerChatModeHelper.shouldShowSidebarChat(isChatOpen, isFloatingChatEnabled)
                    val chatWidth = if (showSidebarChat) chatWidthLandscape else 0
                    playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                        width = ViewGroup.LayoutParams.MATCH_PARENT
                        height = ViewGroup.LayoutParams.MATCH_PARENT
                        marginEnd = chatWidth
                    }
                    chatLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                        width = chatWidthLandscape
                        height = ViewGroup.LayoutParams.MATCH_PARENT
                        gravity = Gravity.END
                    }
                    if (showSidebarChat) {
                        chatLayout.visibility = View.VISIBLE
                        if (requireView().findViewById<Button>(R.id.btnDown)?.isVisible == false) {
                            requireView().findViewById<RecyclerView>(R.id.recyclerView)?.let { recyclerView ->
                                recyclerView.adapter?.itemCount?.let { recyclerView.scrollToPosition(it - 1) }
                            }
                        }
                    } else {
                        chatLayout.visibility = View.GONE
                    }
                } else {
                    showStatusBar()
                    playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                        width = ViewGroup.LayoutParams.MATCH_PARENT
                        height = ViewGroup.LayoutParams.MATCH_PARENT
                        marginEnd = 0
                    }
                    chatLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                        width = chatWidthLandscape
                        height = ViewGroup.LayoutParams.MATCH_PARENT
                        gravity = Gravity.END
                    }
                    chatLayout.visibility = View.GONE
                    val (minimizedScaleX, minimizedScaleY) = getScaleValues()
                    slidingLayout.scaleX = minimizedScaleX
                    slidingLayout.scaleY = minimizedScaleY
                    slidingLayout.doOnPreDraw {
                        val (minimizedScaleX, minimizedScaleY) = getScaleValues()
                        val windowInsets = ViewCompat.getRootWindowInsets(requireView())
                        val insets = windowInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                        val keyboardInsets = windowInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?.let { if (it > 0) it - (insets?.bottom ?: 0) else it } ?: 0
                        val playerWidth = playerLayout.width
                        val scaledXDiff = (slidingLayout.width * (1f - minimizedScaleX)) / 2
                        val scaledYDiff = (slidingLayout.height * (1f - minimizedScaleY)) / 2
                        val navBarHeight = requireView().rootView.findViewById<LinearLayout>(R.id.navBarContainer)?.height?.takeIf { it > 0 }?.let { it - keyboardInsets } ?: (insets?.bottom ?: 0)
                        val newX = slidingLayout.width - (insets?.right ?: 0) - (playerWidth * minimizedScaleX) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20F, resources.displayMetrics) * minimizedScaleX)
                        val newY = slidingLayout.height - navBarHeight - (playerLayout.height * minimizedScaleY) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 30F, resources.displayMetrics) * minimizedScaleY)
                        slidingLayout.translationX = 0f - scaledXDiff - (playerLayout.left * minimizedScaleX) + newX
                        slidingLayout.translationY = 0f - scaledYDiff - (playerLayout.top * minimizedScaleY) + newY
                    }
                }
                if (isMaximized) {
                    applyMaximizedPlayerVisualState()
                } else {
                    applyMinimizedPlayerVisualState()
                }
                aspectRatioFrameLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                    gravity = Gravity.CENTER
                }
                playerLayout.isPortrait = false
                chatLayout.isPortrait = false
                with(playerControls) {
                    if (requireContext().prefs().getBoolean(C.PLAYER_FULLSCREEN, true)) {
                        fullscreen.visibility = View.VISIBLE
                        fullscreen.setImageResource(R.drawable.baseline_fullscreen_exit_black_24)
                        fullscreen.setOnClickListener {
                            requireActivity().requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            requireActivity().requestedOrientation = requireContext().restingOrientation()
                        }
                    }
                    if (requireContext().prefs().getBoolean(C.PLAYER_CHATTOGGLE, true) && !requireContext().prefs().getBoolean(C.CHAT_DISABLE, false)) {
                        toggleChat.visibility = View.VISIBLE
                        updateChatButtonIcon()
                        
                        toggleChat.setOnClickListener { 
                            cycleChatMode()
                            updateChatButtonIcon()
                        }
                        }
                        // Separate floating chat button is now hidden as functionality is merged
                        toggleFloatingChat.visibility = View.GONE
                    updateFullscreenLiveRewind()
                }
            }
            updateQuickPlayerControls()
            updateFoldLayout()
        }
    }

    fun showSleepTimerDialog() {
        if (requireContext().prefs().getBoolean(C.SLEEP_TIMER_USE_TIME_PICKER, false)) {
            if (((activity as? MainActivity)?.getSleepTimerTimeLeft() ?: 0) > 0L) {
                requireContext().getAlertDialogBuilder()
                    .setMessage(getString(R.string.stop_sleep_timer_message))
                    .setPositiveButton(getString(R.string.yes)) { _, _ ->
                        onSleepTimerChanged(-1L, 0, 0, requireContext().prefs().getBoolean(C.SLEEP_TIMER_LOCK, false))
                    }
                    .setNegativeButton(getString(R.string.no), null)
                    .show()
            } else {
                val savedValue = requireContext().prefs().getInt(C.SLEEP_TIMER_TIME, 15)
                val picker = MaterialTimePicker.Builder()
                    .setTimeFormat(if (DateFormat.is24HourFormat(requireContext())) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H)
                    .setInputMode(MaterialTimePicker.INPUT_MODE_CLOCK)
                    .setHour(savedValue / 60)
                    .setMinute(savedValue % 60)
                    .build()
                picker.addOnPositiveButtonClickListener {
                    val minutes = TwitchApiHelper.getMinutesLeft(picker.hour, picker.minute)
                    onSleepTimerChanged(minutes * 60_000L, minutes / 60, minutes % 60, requireContext().prefs().getBoolean(C.SLEEP_TIMER_LOCK, false))
                    requireContext().prefs().edit {
                        putInt(C.SLEEP_TIMER_TIME, picker.hour * 60 + picker.minute)
                    }
                }
                picker.show(childFragmentManager, null)
            }
        } else {
            SleepTimerDialog.newInstance((activity as? MainActivity)?.getSleepTimerTimeLeft() ?: 0).show(childFragmentManager, null)
        }
    }

    fun getQualityMap(): Map<String, VideoQuality>? {
        val qualities = viewModel.qualities?.takeIf { it.isNotEmpty() } ?: return null
        return PlayerQualityPopupModel.build(
            qualities,
            PlayerQualityPopupLabels(getString(R.string.auto), getString(R.string.source), getString(R.string.audio_only), getString(R.string.chat_only)),
        ).associate { option ->
            listOfNotNull(option.primaryLabel, option.codecLabel).joinToString(" ") to option.quality
        }
    }

    fun showQualityDialog() {
        if (isRemotePlayback()) {
            Toast.makeText(requireContext(), R.string.cast_quality_managed, Toast.LENGTH_LONG).show()
            return
        }
        if (!isMaximized) return
        val qualities = viewModel.qualities?.takeIf { it.isNotEmpty() }
        if (qualities == null) {
            Toast.makeText(requireContext(), R.string.quality_options_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        if (panelWidth <= 0) return
        val popupBinding = LayoutPlayerQualityPopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val trigger = binding.playerControls.let {
            if (activePlayerPopup == PlayerPopupType.MORE) it.menu else it.quality
        }
        // Bind before showing: the host measures the finished grid to place
        // the panel before its first frame is drawn.
        val binder = PlayerQualityPopupBinder(
            context = requireContext(),
            binding = popupBinding,
            qualities = qualities,
            selectedQuality = viewModel.quality,
            panelWidthPx = panelWidth,
            onQualitySelected = ::selectQualityOption,
            onDismissRequested = { hidePlayerPopup() },
        ).also { it.bind() }
        showPlayerPopup(
            type = PlayerPopupType.QUALITY,
            trigger = trigger,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeQualityPopupBinder = binder
    }

    fun selectQuality(qualityName: String?) {
        val normalizedQualityName = normalizeQualityName(qualityName)
        selectQualityOption(
            getQualityMap()?.get(qualityName)
                ?: viewModel.qualities?.find { it.name == qualityName }
                ?: viewModel.qualities?.find { normalizeQualityName(it.name) == normalizedQualityName }
        )
    }

    private fun selectQualityOption(quality: VideoQuality?) {
        if (quality == null) return
        viewModel.userHasChangedQuality = true
        changeQuality(quality)
        changePlayerMode()
        setQualityText()
    }

    private fun normalizeQualityName(name: String?): String {
        return name
            ?.trim()
            ?.lowercase(Locale.US)
            ?.replace(' ', '_')
            ?.replace('-', '_')
            .orEmpty()
    }

    fun showSpeedDialog() {
        if (!isMaximized) return
        val speed = PlayerSpeedPopupState.initialSpeed(
            currentSpeed = getCurrentSpeed(),
            savedSpeed = requireContext().prefs().getFloat(C.PLAYER_SPEED, 1f)
        )
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        if (panelWidth <= 0) return
        val popupBinding = LayoutPlayerSpeedPopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val binder = PlayerSpeedPopupBinder(
            context = requireContext(),
            binding = popupBinding,
            initialSpeed = speed,
            panelWidthPx = panelWidth,
            onSpeedChanged = ::setPlaybackSpeed,
            onDismissRequested = { hidePlayerPopup() },
            persistSpeed = liveRewindOrigin() == null,
        ).also { it.bind() }
        showPlayerPopup(
            type = PlayerPopupType.SPEED,
            trigger = binding.playerControls.speed,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeSpeedPopupBinder = binder
    }

    private fun showMorePopup() {
        if (!isMaximized) return
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        if (panelWidth <= 0) return
        val popupBinding = LayoutPlayerMorePopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val currentQuality = currentQualityLabel()
        val currentSpeed = getCurrentSpeed()?.let { speed ->
            requireContext().prefs()
                .getString(C.PLAYER_SPEED_LIST, "0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n3.0\n4.0\n8.0")
                ?.split("\n")
                ?.find { it == speed.toString() }
        }
        val binder = PlayerMorePopupBinder(
            fragment = this,
            popupBinding = popupBinding,
            videoType = videoType,
            speedText = currentSpeed,
            qualityText = currentQuality,
            vodGamesAvailable = !viewModel.gamesList.value.isNullOrEmpty(),
            onDismissRequested = { hidePlayerPopup() },
        ).also { it.bind() }
        showPlayerPopup(
            type = PlayerPopupType.MORE,
            trigger = binding.playerControls.menu,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeMorePopupBinder = binder
    }

    internal fun showTvChannelSwitcher(stepDelta: Int = 0) {
        if (!isAdded || _binding == null || !isMaximized || isInPipMode()) return
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        val popupBinding = LayoutPlayerTvChannelSwitcherPopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val currentChannelId = requireArguments().getString(KEY_CHANNEL_ID)
        val currentChannelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN)
        lateinit var binder: TvChannelSwitcherBinder
        fun loadChannels() {
            channelSwitcherJob?.cancel()
            binder.bindLoading()
            channelSwitcherJob = viewLifecycleOwner.lifecycleScope.launch {
                val result = viewModel.loadLiveFollowedChannels(requireContext().applicationContext)
                if (!isAdded || _binding == null || activeChannelSwitcherBinder !== binder) return@launch
                result.onSuccess { streams ->
                    binder.bindChannels(streams)
                }.onFailure {
                    binder.bindError()
                }
            }
        }
        binder = TvChannelSwitcherBinder(
            popupBinding = popupBinding,
            currentChannelId = currentChannelId,
            currentChannelLogin = currentChannelLogin,
            stepDelta = stepDelta,
            onChannelSelected = { stream ->
                hidePlayerPopup(restoreFocus = false, animate = false)
                (activity as? MainActivity)?.switchLiveChannel(this, stream)
            },
            onRetryRequested = ::loadChannels,
            onDismissRequested = { hidePlayerPopup() },
            onContentChanged = {
                val panelContainer = _binding?.playerPopupHost?.playerPopupPanelContainer ?: return@TvChannelSwitcherBinder
                panelContainer.post {
                    if (isAdded && _binding != null && activePlayerPopup == PlayerPopupType.CHANNEL_SWITCHER) {
                        positionPlayerPopup(panelContainer, binding.playerControls.menu)
                    }
                }
            },
        )
        showPlayerPopup(
            type = PlayerPopupType.CHANNEL_SWITCHER,
            trigger = binding.playerControls.menu,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeChannelSwitcherBinder = binder
        loadChannels()
    }

    /** The floating chat's Aa panel: background, text size and behavior, applied live. */
    private fun showFloatingChatPopup(trigger: View) {
        if (!isMaximized || !isFloatingChatEnabled) return
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        if (panelWidth <= 0) return
        val popupBinding = LayoutFloatingChatPopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val binder = FloatingChatPopupBinder(
            context = requireContext(),
            binding = popupBinding,
            prefs = prefs,
            canCompose = chatFragment?.canCompose() == true,
            onChanged = ::applyFloatingChatAppearance,
            onDismissRequested = { hidePlayerPopup() },
        ).also { it.bind() }
        showPlayerPopup(
            type = PlayerPopupType.FLOATING_CHAT,
            trigger = trigger,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeFloatingChatPopupBinder = binder
    }

    private fun showPlayerPopup(
        type: PlayerPopupType,
        trigger: View,
        content: View,
        panelWidth: Int,
    ) {
        hidePlayerPopup(restoreFocus = false, animate = false)
        popupAnchorRect = null
        val generation = ++popupGeneration
        val host = binding.playerPopupHost
        val container = host.playerPopupPanelContainer
        // GONE overlays have no first-open geometry. Resolve the full fragment
        // bounds before measuring/placing content, while the host is invisible.
        host.root.visibility = View.INVISIBLE
        host.root.measure(
            View.MeasureSpec.makeMeasureSpec(binding.root.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(binding.root.height, View.MeasureSpec.EXACTLY),
        )
        host.root.layout(0, 0, binding.root.width, binding.root.height)
        activePlayerPopup = type
        activePopupTrigger = trigger
        // TalkBack should traverse the popup, not the obscured video/chat.
        popupBackgroundAccessibility = listOf(binding.slidingLayout, binding.floatingChatHost).map { background ->
            val previousMode = background.importantForAccessibility
            background.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            background to previousMode
        }
        container.removeAllViews()
        // Reset every geometry field so a new popup never inherits margins or
        // size from the previously dismissed one; exact values follow in
        // positionPlayerPopup once content is measurable.
        container.layoutParams = (container.layoutParams as? FrameLayout.LayoutParams)?.apply {
            width = panelWidth
            height = ViewGroup.LayoutParams.WRAP_CONTENT
            marginStart = 0
            topMargin = 0
            gravity = Gravity.TOP or Gravity.START
        } ?: container.layoutParams
        if (content is com.google.android.material.card.MaterialCardView && type != PlayerPopupType.VOLUME) {
            PlayerPopupContent.prepare(content)
        }
        container.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        host.root.setOnClickListener { hidePlayerPopup() }
        container.setOnClickListener { /* Consume panel taps; children own their actions. */ }
        content.prepareTvPlayerFocus()
        container.animate().cancel()
        container.alpha = 0f
        container.scaleX = PLAYER_POPUP_START_SCALE
        container.scaleY = PLAYER_POPUP_START_SCALE
        // Place the panel before it is ever drawn: measuring uses explicit
        // specs and does not need a layout pass, so the reveal animation's
        // first frame already sits at the anchored geometry instead of the
        // reset top-left slot that only corrects on the next traversal.
        positionPlayerPopup(container, trigger)
        host.root.visibility = View.VISIBLE
        showController(force = true)
        binding.playerControls.root.removeCallbacks(controllerHideAction)

        container.doOnLayout {
            if (popupGeneration != generation || activePlayerPopup != type) return@doOnLayout
            // Safety net for surfaces that resize between show and layout;
            // idempotent once the pre-reveal pass above has placed the panel.
            positionPlayerPopup(container, trigger)
            val layoutListener = View.OnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                // Reposition on any geometry delta, not just size changes:
                // margin-driven moves must also re-clamp against the surface.
                val changed = right - left != oldRight - oldLeft ||
                    bottom - top != oldBottom - oldTop ||
                    left != oldLeft ||
                    top != oldTop
                if (changed && popupGeneration == generation && activePlayerPopup == type) {
                    positionPlayerPopup(container, trigger)
                }
            }
            activePopupLayoutListener = layoutListener
            host.root.addOnLayoutChangeListener(layoutListener)
            val triggerListener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (popupGeneration == generation && activePlayerPopup == type) {
                    positionPlayerPopup(container, trigger)
                }
            }
            activePopupTriggerLayoutListener = triggerListener
            // The trigger can gain its real bounds after this popup positioned
            // from a fallback (controls still GONE at open time). Once a valid
            // anchor rect is cached the popup stops tracking the trigger, so
            // late control-bar reflows (quality label or viewer count text
            // changes) never drag a visible popup around.
            trigger.addOnLayoutChangeListener(triggerListener)
            // Touch opening must not scroll the body to a focused row. Keyboard
            // navigation still starts from the persistent close/header controls.
            if (!container.isInTouchMode) {
                val focusableChildren = arrayListOf<View>()
                content.addFocusables(focusableChildren, View.FOCUS_FORWARD)
                focusableChildren.firstOrNull()?.requestFocus()
            }
            val anchor = popupAnchorRect
            container.pivotX = anchor?.let {
                (it.centerX - container.left).toFloat().coerceIn(0f, container.width.toFloat())
            } ?: (container.width / 2f)
            container.pivotY = anchor?.let {
                ((it.top + it.bottom) / 2f - container.top).coerceIn(0f, container.height.toFloat())
            } ?: (container.height / 2f)
            container.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setInterpolator(android.view.animation.PathInterpolator(0.2f, 0f, 0f, 1f))
                .setDuration(PLAYER_POPUP_OPEN_MS)
                .withLayer()
                .start()
        }
    }

    /** Visible content bounds in overlay coordinates; portrait includes the area over chat. */
    private fun popupSurfaceInsets(): PlayerPopupPolicy.Insets {
        val root = binding.playerPopupHost.root
        val location = IntArray(2)
        root.getLocationOnScreen(location)
        val visible = android.graphics.Rect()
        root.getWindowVisibleDisplayFrame(visible)
        // Keep all three rectangles in screen coordinates. GlobalVisibleRect
        // is root-relative and can disagree with window/screen offsets.
        val playerLocation = IntArray(2)
        binding.playerLayout.getLocationOnScreen(playerLocation)
        val player = android.graphics.Rect(
            playerLocation[0], playerLocation[1],
            playerLocation[0] + binding.playerLayout.width,
            playerLocation[1] + binding.playerLayout.height,
        )
        val left = max(player.left, visible.left) - location[0]
        val top = max(player.top, visible.top) - location[1]
        val right = min(player.right, visible.right) - location[0]
        val bottom = (if (binding.playerLayout.isPortrait) visible.bottom else min(player.bottom, visible.bottom)) - location[1]
        return PlayerPopupPolicy.Insets(
            left = left.coerceIn(0, root.width),
            top = top.coerceIn(0, root.height),
            right = (root.width - right).coerceIn(0, root.width),
            bottom = (root.height - bottom).coerceIn(0, root.height),
        )
    }

    private fun positionPlayerPopup(container: FrameLayout, trigger: View): PlayerPopupPolicy.Placement {
        val surface = binding.playerPopupHost.root
        val insets = popupSurfaceInsets()
        val isRtl = surface.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val anchor = popupAnchorRect ?: popupTriggerRect(trigger)?.also { popupAnchorRect = it }
        val card = if (activePlayerPopup == PlayerPopupType.FLOATING_CHAT) floatingChatCardRect() else null
        // Measure the card at the final width, never the constrained viewport.
        fun place(height: Int) = if (card != null) {
            PlayerPopupPolicy.placeBeside(
                surfaceWidthPx = surface.width,
                surfaceHeightPx = surface.height,
                measuredPanelHeightPx = height,
                density = resources.displayMetrics.density,
                card = card,
                insets = insets,
                trigger = anchor,
                isRtl = isRtl,
            )
        } else {
            PlayerPopupPolicy.place(
                surfaceWidthPx = surface.width,
                surfaceHeightPx = surface.height,
                measuredPanelHeightPx = height,
                density = resources.displayMetrics.density,
                insets = insets,
                trigger = anchor,
                isRtl = isRtl,
            )
        }
        val content = container.getChildAt(0)
        content.measure(
            View.MeasureSpec.makeMeasureSpec(place(0).width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val placement = place(content.measuredHeight)
        applyPopupGeometry(
            container = container,
            width = placement.width,
            height = min(content.measuredHeight, placement.maxHeight),
            marginStart = PlayerPopupPolicy.startMarginPx(
                surfaceWidthPx = surface.width,
                placementLeftPx = placement.left,
                placementWidthPx = placement.width,
                isRtl = isRtl,
            ),
            topMargin = placement.top,
        )
        val scrim = binding.playerPopupHost.playerPopupScrim
        if (binding.playerLayout.isPortrait && !scrim.isVisible) {
            scrim.alpha = 0f
            scrim.isVisible = true
            scrim.animate().alpha(1f).setDuration(PLAYER_POPUP_OPEN_MS).start()
        }
        return placement
    }

    /** Writes popup geometry only when something actually changed to avoid relayout loops. */
    private fun applyPopupGeometry(
        container: FrameLayout,
        width: Int,
        height: Int,
        marginStart: Int,
        topMargin: Int,
    ) {
        val params = container.layoutParams as? FrameLayout.LayoutParams ?: return
        val unchanged = params.width == width &&
            params.height == height &&
            params.marginStart == marginStart &&
            params.topMargin == topMargin &&
            params.gravity == (Gravity.TOP or Gravity.START)
        if (unchanged) return
        params.width = width
        params.height = height
        params.marginStart = marginStart
        params.topMargin = topMargin
        params.gravity = Gravity.TOP or Gravity.START
        container.layoutParams = params
    }

    /** Where the floating chat card rests, in popup-surface pixels, so its Aa popover can sit beside it. */
    private fun floatingChatCardRect(): PlayerPopupPolicy.Rect? {
        val bounds = floatingChat?.restingBounds() ?: return null
        val surfaceLocation = IntArray(2)
        val hostLocation = IntArray(2)
        binding.playerPopupHost.root.getLocationInWindow(surfaceLocation)
        binding.floatingChatHost.getLocationInWindow(hostLocation)
        val dx = hostLocation[0] - surfaceLocation[0]
        val dy = hostLocation[1] - surfaceLocation[1]
        return PlayerPopupPolicy.Rect(
            bounds.left.roundToInt() + dx,
            bounds.top.roundToInt() + dy,
            bounds.right.roundToInt() + dx,
            bounds.bottom.roundToInt() + dy,
        )
    }

    private fun popupTriggerRect(trigger: View): PlayerPopupPolicy.Rect? {
        if (!trigger.isAttachedToWindow || trigger.width <= 0 || trigger.height <= 0) return null
        val playerLocation = IntArray(2)
        val triggerLocation = IntArray(2)
        binding.playerPopupHost.root.getLocationInWindow(playerLocation)
        trigger.getLocationInWindow(triggerLocation)
        val left = triggerLocation[0] - playerLocation[0]
        val top = triggerLocation[1] - playerLocation[1]
        return PlayerPopupPolicy.Rect(left, top, left + trigger.width, top + trigger.height)
    }

    private fun hidePlayerPopup(
        restoreFocus: Boolean = true,
        animate: Boolean = true,
    ) {
        val binding = _binding ?: return
        if (activePlayerPopup == null && !binding.playerPopupHost.root.isVisible) return
        val generation = ++popupGeneration
        val trigger = activePopupTrigger
        val host = binding.playerPopupHost
        val container = host.playerPopupPanelContainer
        val content = container.getChildAt(0)

        fun finish() {
            if (popupGeneration != generation) return
            if (activePlayerPopup == PlayerPopupType.VOD_RESUME) {
                arguments?.let(VodResumePolicy::markPromptHandled)
                pendingVodResumeSeconds = null
            }
            activeSpeedPopupBinder?.dispose()
            activeSpeedPopupBinder = null
            activeQualityPopupBinder?.dispose()
            activeQualityPopupBinder = null
            activeVolumePopupBinder?.dispose()
            activeVolumePopupBinder = null
            activeMorePopupBinder?.dispose()
            activeMorePopupBinder = null
            channelSwitcherJob?.cancel()
            channelSwitcherJob = null
            activeChannelSwitcherBinder?.dispose()
            activeChannelSwitcherBinder = null
            activeVodResumeTvPopupBinder?.dispose()
            activeVodResumeTvPopupBinder = null
            activeFloatingChatPopupBinder?.dispose()
            activeFloatingChatPopupBinder = null
            activePopupLayoutListener?.let(host.root::removeOnLayoutChangeListener)
            activePopupLayoutListener = null
            activePopupTriggerLayoutListener?.let { listener ->
                trigger?.removeOnLayoutChangeListener(listener)
            }
            activePopupTriggerLayoutListener = null
            activePlayerPopup = null
            activePopupTrigger = null
            popupAnchorRect = null
            container.animate().cancel()
            content?.animate()?.cancel()
            container.removeAllViews()
            host.root.setOnClickListener(null)
            host.playerPopupScrim.animate().cancel()
            host.playerPopupScrim.isVisible = false
            host.root.visibility = View.GONE
            popupBackgroundAccessibility.forEach { (view, mode) -> view.importantForAccessibility = mode }
            popupBackgroundAccessibility = emptyList()
            if (restoreFocus) {
                if (context?.isTelevision() == true) {
                    val restored = trigger?.takeIf { it.isShown && it.isEnabled && it.isFocusable }?.requestFocus() == true
                    if (!restored) focusTvController()
                    // Replacement and teardown skip focus restoration. Only a genuine close
                    // may release a deferred prompt, and never over a newer popup.
                    if (pendingVodResumeSeconds != null) {
                        binding.root.post {
                            if (_binding === binding && popupGeneration == generation && binding.root.hasWindowFocus()) {
                                tryShowPendingVodResumePrompt()
                            }
                        }
                    }
                } else {
                    trigger?.requestFocus()
                }
                if (controllerAutoHide && controllerHideOnTouch && !binding.playerControls.progressBar.isPressed) {
                    binding.playerControls.root.removeCallbacks(controllerHideAction)
                    binding.playerControls.root.postDelayed(controllerHideAction, PLAYER_POPUP_CONTROLLER_HIDE_DELAY_MS)
                }
            }
        }

        if (animate && content != null && host.root.isVisible) {
            host.playerPopupScrim.animate().cancel()
            host.playerPopupScrim.animate()
                .alpha(0f)
                .setDuration(PLAYER_POPUP_CLOSE_MS)
                .start()
            container.animate().cancel()
            container.animate()
                .alpha(0f)
                .scaleX(PLAYER_POPUP_START_SCALE)
                .scaleY(PLAYER_POPUP_START_SCALE)
                .setInterpolator(android.view.animation.PathInterpolator(0.4f, 0f, 1f, 1f))
                .setDuration(PLAYER_POPUP_CLOSE_MS)
                .withLayer()
                .withEndAction(::finish)
                .start()
        } else {
            finish()
        }
    }

    private fun currentStreamVolume(): Float =
        getCurrentVolume() ?: (prefs.getInt(C.PLAYER_VOLUME, 100) / 100f)

    // The trigger opens a slider, not a mute toggle. Its label stays stable while
    // the icon and accessibility state follow playback, not Android device volume.
    protected fun updateStreamVolumeUi(volume: Float) {
        val button = _binding?.playerControls?.volume ?: return
        val percent = PlayerVolumeOverlayState.percent(volume)
        button.setImageResource(PlayerGestureFeedbackState.volumeIcon(percent))
        val state = if (percent == 0) button.context.getString(R.string.gesture_feedback_muted) else "$percent%"
        ViewCompat.setStateDescription(button, state)
        activeVolumePopupBinder?.setPlaybackPercent(percent)
    }

    fun showVolumeOverlay() {
        if (!isMaximized) return
        val current = currentStreamVolume()
        updateStreamVolumeUi(current)
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        if (panelWidth <= 0) return
        val popupBinding = LayoutPlayerVolumeOverlayBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val binder = PlayerVolumePopupBinder(
            context = requireContext(),
            binding = popupBinding,
            state = volumeOverlayState,
            initialValue = current,
            dismissDelayMs = VOLUME_OVERLAY_DISMISS_MS,
            onVolumeChanged = { volume ->
                updateStreamVolumeUi(volume)
                changeVolume(volume)
            },
            onDismissRequested = { hidePlayerPopup() },
        ).also { it.bind() }
        val trigger = binding.playerControls.let {
            if (activePlayerPopup == PlayerPopupType.MORE || !it.volume.isVisible) it.menu else it.volume
        }
        showPlayerPopup(
            type = PlayerPopupType.VOLUME,
            trigger = trigger,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeVolumePopupBinder = binder
    }

    fun hideVolumeOverlay() {
        if (activePlayerPopup == PlayerPopupType.VOLUME) {
            hidePlayerPopup()
        }
    }

    fun getTranslateAllMessages(): Boolean? {
        return if (!requireArguments().getString(KEY_CHANNEL_ID).isNullOrBlank()) {
            chatFragment?.getTranslateAllMessages()
        } else null
    }

    fun saveTranslateAllMessagesUser() {
        requireArguments().getString(KEY_CHANNEL_ID)?.let {
            chatFragment?.toggleTranslateAllMessages(true)
            viewModel.saveTranslateAllMessagesUser(it)
        }
    }

    fun deleteTranslateAllMessagesUser() {
        requireArguments().getString(KEY_CHANNEL_ID)?.let {
            chatFragment?.toggleTranslateAllMessages(false)
            viewModel.deleteTranslateAllMessagesUser(it)
        }
    }

    fun toggleChatBar() {
        if (isFloatingChatEnabled) {
            // Floating chat keeps its own message box option.
            val enabled = !prefs.getBoolean(C.FLOATING_CHAT_REPLY_BAR, false)
            prefs.edit { putBoolean(C.FLOATING_CHAT_REPLY_BAR, enabled) }
            applyFloatingChatAppearance()
            return
        }
        with(binding) {
            requireView().findViewById<LinearLayout>(R.id.messageView)?.let {
                if (it.isVisible) {
                    (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(chatLayout.windowToken, 0)
                    chatLayout.clearFocus()
                    if (videoType == STREAM && chatFragment?.emoteMenuIsVisible() == true) {
                        chatFragment?.toggleEmoteMenu(false)
                    }
                    it.visibility = View.GONE
                    requireContext().prefs().edit { putBoolean(C.KEY_CHAT_BAR_VISIBLE, false) }
                } else {
                    it.visibility = View.VISIBLE
                    requireContext().prefs().edit { putBoolean(C.KEY_CHAT_BAR_VISIBLE, true) }
                }
            }
        }
    }

    fun hideChat() {
        if (isFloatingChatEnabled) {
            // The viewer picked a chat mode, so unfolding should not restore floating chat.
            foldDockedFloatingChat = false
            hideFloatingChat()
        } else {
            isChatOpen = false
            hideChatLayout()
        }
        if (requireContext().prefs().getBoolean(C.PLAYER_CHATTOGGLE, true)) {
            binding.playerControls.toggleChat.apply {
                visibility = View.VISIBLE
                updateChatButtonIcon()
            }
        }
        requireContext().prefs().edit { putBoolean(C.KEY_CHAT_OPENED, false) }
    }

    fun showChat() {
        isChatOpen = true
        showChatLayout()
        if (requireContext().prefs().getBoolean(C.PLAYER_CHATTOGGLE, true)) {
            binding.playerControls.toggleChat.apply {
                visibility = View.VISIBLE
                updateChatButtonIcon()
            }
        }
        requireContext().prefs().edit { putBoolean(C.KEY_CHAT_OPENED, true) }
        if (requireView().findViewById<Button>(R.id.btnDown)?.isVisible == false) {
            requireView().findViewById<RecyclerView>(R.id.recyclerView)?.let { recyclerView ->
                recyclerView.adapter?.itemCount?.let { recyclerView.scrollToPosition(it - 1) }
            }
        }
    }

    private fun hideChatLayout() {
        with(binding) {
            playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                width = ViewGroup.LayoutParams.MATCH_PARENT
                height = ViewGroup.LayoutParams.MATCH_PARENT
                marginEnd = 0
            }
            (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(chatLayout.windowToken, 0)
            chatLayout.clearFocus()
            chatLayout.visibility = View.GONE
        }
        updateFoldLayout()
    }

    /** The message bar the More menu toggles: the floating chat's Reply bar while it floats. */
    fun isChatBarShown() = if (isFloatingChatEnabled) {
        prefs.getBoolean(C.FLOATING_CHAT_REPLY_BAR, false)
    } else {
        prefs.getBoolean(C.KEY_CHAT_BAR_VISIBLE, true)
    }

    private fun showChatLayout() {
        // A floating chat still fading out hands its view to the sidebar now, not after the fade.
        finishFloatingChatHide()
        with(binding) {
            playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                width = ViewGroup.LayoutParams.MATCH_PARENT
                height = ViewGroup.LayoutParams.MATCH_PARENT
                marginEnd = chatWidthLandscape
            }
            chatLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                width = chatWidthLandscape
                height = ViewGroup.LayoutParams.MATCH_PARENT
                gravity = Gravity.END
            }
            chatLayout.visibility = View.VISIBLE
        }
        updateFoldLayout()
    }

    /**
     * Follows the hinge while the player view is started. Half-opening a foldable
     * does not change the configuration, so this is the only posture signal.
     */
    private fun watchFoldPosture() {
        val activity = requireActivity()
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
                    val fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull {
                        it.state == FoldingFeature.State.HALF_OPENED
                    }
                    val hinge = fold?.let {
                        FoldHinge(
                            horizontal = it.orientation == FoldingFeature.Orientation.HORIZONTAL,
                            bounds = FoldBounds(it.bounds.left, it.bounds.top, it.bounds.right, it.bounds.bottom),
                        )
                    }
                    if (hinge != foldHinge) {
                        foldHinge = hinge
                        hidePlayerPopup(restoreFocus = false, animate = false)
                        dismissVodResumeTouchBanner(markHandled = false)
                        updateFoldLayout()
                    }
                }
            }
        }
    }

    private fun applyChatInsets(bottomInset: Int, imeVisible: Boolean) {
        val binding = _binding ?: return
        binding.chatLayout.updatePadding(bottom = bottomInset)
        foldImeVisible = imeVisible
        // IME height can change without resizing the container or changing keyboard visibility.
        updateFoldLayout()
    }

    /**
     * Splits the maximized player at a half-open hinge: video above and chat below in
     * tabletop posture, side by side in book posture when chat is showing. Every other
     * state gets the normal layout back. Safe to call often; params change only when needed.
     */
    private fun updateFoldLayout() {
        val binding = _binding ?: return
        binding.playerLayout.isMinimized = !isMaximized
        val hinge = foldHinge
        val container = foldContainerBounds(binding)
        val enabled = prefs.getBoolean(C.PLAYER_FOLD_LAYOUT, true)
        var layout = if (hinge != null && container != null && isMaximized && !isInPipMode() && enabled) {
            val minPane = (PlayerFoldLayoutPolicy.MIN_PANE_DP * resources.displayMetrics.density).toInt()
            PlayerFoldLayoutPolicy.resolve(hinge, container, minPane, minChatPanePx = if (foldImeVisible) 0 else minPane)
        } else {
            null
        }
        if (layout is PlayerFoldLayout.Book && !binding.chatLayout.isVisible) {
            // Hidden or floating chat: the video keeps the whole screen.
            layout = null
        }
        if (layout is PlayerFoldLayout.Tabletop && isFloatingChatEnabled) {
            // Floating chat would cover the video pane; dock it below the hinge instead.
            isFloatingChatEnabled = false
            floatingChat?.hide(animate = false)
            reparentChatView(toFloating = false)
            isChatOpen = true
            binding.chatLayout.visibility = View.VISIBLE
            updateChatButtonIcon()
            foldDockedFloatingChat = true
        }
        with(binding) {
            when (layout) {
                null -> if (foldLayout != null) restoreDefaultPlayerGeometry()
                is PlayerFoldLayout.Tabletop -> {
                    // Keep the chat input usable above the keyboard, even if that
                    // means covering the bottom of the video while typing.
                    val minChat = (PlayerFoldLayoutPolicy.MIN_CHAT_DP * resources.displayMetrics.density).toInt()
                    val chatHeight = max(layout.chatHeight, chatLayout.paddingBottom + minChat)
                        .coerceAtMost(slidingLayout.height - slidingLayout.paddingTop - slidingLayout.paddingBottom)
                    playerLayout.setFrameGeometry(ViewGroup.LayoutParams.MATCH_PARENT, layout.videoHeight, Gravity.TOP or Gravity.START, 0)
                    chatLayout.setFrameGeometry(ViewGroup.LayoutParams.MATCH_PARENT, chatHeight, Gravity.BOTTOM)
                    setPortraitMeasure(false)
                    aspectRatioFrameLayout.setFrameGravity(Gravity.CENTER)
                }
                is PlayerFoldLayout.Book -> {
                    val rtl = slidingLayout.layoutDirection == View.LAYOUT_DIRECTION_RTL
                    val videoWidth = if (rtl) layout.rightWidth else layout.leftWidth
                    val chatWidth = if (rtl) layout.leftWidth else layout.rightWidth
                    playerLayout.setFrameGeometry(videoWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP or Gravity.START, 0)
                    chatLayout.setFrameGeometry(chatWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END)
                    setPortraitMeasure(false)
                    aspectRatioFrameLayout.setFrameGravity(Gravity.CENTER)
                }
            }
        }
        foldLayout = layout
        // Only once the hinge is gone: a rotation briefly reports the old hinge in the new orientation.
        if (foldDockedFloatingChat && (hinge == null || !enabled) && isMaximized && !isPortrait && !isInPipMode()) {
            foldDockedFloatingChat = false
            if (isChatOpen && !isFloatingChatEnabled) toggleFloatingChat()
        }
        tryShowPendingVodResumePrompt()
    }

    /** The geometry [initLayout] gives the current orientation; chat visibility is kept. */
    private fun restoreDefaultPlayerGeometry() {
        with(binding) {
            if (isPortrait) {
                playerLayout.setFrameGeometry(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP or Gravity.START, 0)
                chatLayout.setFrameGeometry(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.BOTTOM)
                setPortraitMeasure(true)
                aspectRatioFrameLayout.setFrameGravity(Gravity.NO_GRAVITY)
            } else {
                val sidebar = isMaximized && chatLayout.isVisible
                val chatWidth = if (isKeyboardShown) (slidingLayout.width / 1.8f).toInt() else chatWidthLandscape
                playerLayout.setFrameGeometry(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP or Gravity.START, if (sidebar) chatWidthLandscape else 0)
                chatLayout.setFrameGeometry(chatWidth, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END)
                setPortraitMeasure(false)
                aspectRatioFrameLayout.setFrameGravity(Gravity.CENTER)
            }
        }
        foldLayout = null
    }

    /** The sliding container's content area in window pixels, or null before layout. */
    private fun foldContainerBounds(binding: FragmentPlayerBinding): FoldBounds? {
        val sliding = binding.slidingLayout
        if (sliding.width == 0 || sliding.height == 0) return null
        // The root is never translated or scaled, unlike the sliding layout while minimizing.
        val location = IntArray(2)
        binding.root.getLocationInWindow(location)
        return FoldBounds(
            left = location[0] + sliding.left + sliding.paddingLeft,
            top = location[1] + sliding.top + sliding.paddingTop,
            right = location[0] + sliding.right - sliding.paddingRight,
            bottom = location[1] + sliding.bottom - sliding.paddingBottom,
        )
    }

    /** Portrait measuring forces a 16:9 video with chat below; a fold split sets sizes itself. */
    private fun setPortraitMeasure(portrait: Boolean) {
        with(binding) {
            if (playerLayout.isPortrait != portrait) {
                playerLayout.isPortrait = portrait
                playerLayout.requestLayout()
            }
            if (chatLayout.isPortrait != portrait) {
                chatLayout.isPortrait = portrait
                chatLayout.requestLayout()
            }
        }
    }

    private fun View.setFrameGeometry(width: Int, height: Int, gravity: Int, marginEnd: Int? = null) {
        val params = layoutParams as FrameLayout.LayoutParams
        if (params.width == width && params.height == height && params.gravity == gravity &&
            (marginEnd == null || params.marginEnd == marginEnd)
        ) return
        params.width = width
        params.height = height
        params.gravity = gravity
        if (marginEnd != null) params.marginEnd = marginEnd
        layoutParams = params
    }

    private fun View.setFrameGravity(gravity: Int) {
        val params = layoutParams as FrameLayout.LayoutParams
        if (params.gravity == gravity) return
        params.gravity = gravity
        layoutParams = params
    }

    protected fun isInPipMode(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true
    }

    fun setQualityText() {
        val label = currentQualityLabel()
        activeMorePopupBinder?.setQuality(label)
        binding.playerControls.quality.contentDescription = if (label.isNullOrBlank()) {
            getString(R.string.quality)
        } else {
            "${getString(R.string.quality)}: $label"
        }
    }

    protected fun updatePlaybackRouteUi() {
        val remote = isRemotePlayback()
        with(binding.playerControls) {
            audioOnly.isVisible = !remote && prefs.getBoolean(C.PLAYER_MODE, false)
            audioCompressor.isVisible = !remote && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                prefs.getBoolean(C.PLAYER_AUDIO_COMPRESSOR_BUTTON, true)
            subtitles.isVisible = !remote && subtitles.isVisible
        }
        setQualityText()
        updateFullscreenLiveRewind()
        changePlayerMode()
    }

    fun updateViewerCount(viewerCount: Int?) {
        with(binding.playerControls) {
            if (viewerCount != null) {
                viewersText.text = TwitchApiHelper.formatCount(viewerCount, requireContext().prefs().getBoolean(C.UI_TRUNCATEVIEWCOUNT, true))
                if (requireContext().prefs().getBoolean(C.PLAYER_VIEWERICON, true)) {
                    viewersIcon.visibility = View.VISIBLE
                }
            } else {
                viewersText.text = null
                viewersIcon.visibility = View.GONE
            }
        }
    }

    fun updateLiveStatus(live: Boolean, serverTime: Long?, channelLogin: String?) {
        if (channelLogin == requireArguments().getString(KEY_CHANNEL_LOGIN)) {
            if (live) {
                streamEnded = false
                viewModel.markStreamLive()
                restartPlayer()
                updateUptime(serverTime?.times(1000))
            } else {
                onStreamEnded()
            }
        }
    }

    protected fun onStreamEnded() {
        streamEnded = true
        viewModel.markStreamOffline()
        updateUptime(null)
    }

    private fun updateUptime(uptimeMs: Long?) {
        if (uptimeMs != null) lastLiveStartMs = uptimeMs
        val controls = _binding?.playerControls ?: return
        with(controls) {
            uptimeTimer.stop()
            if (uptimeMs != null && requireContext().prefs().getBoolean(C.PLAYER_SHOW_UPTIME, true)) {
                uptimeLayout.visibility = View.VISIBLE
                uptimeTimer.base = SystemClock.elapsedRealtime() + uptimeMs - System.currentTimeMillis()
                uptimeTimer.start()
                if (requireContext().prefs().getBoolean(C.PLAYER_VIEWERICON, true)) {
                    uptimeIcon.visibility = View.VISIBLE
                } else {
                    uptimeIcon.visibility = View.GONE
                }
            } else {
                uptimeLayout.visibility = View.GONE
            }
        }
    }

    /** The controls have room for one line, and Android cuts a toast to two lines. */
    private fun showFullTitle(title: String) {
        titleDialog?.dismiss()
        titleDialog = requireContext().getAlertDialogBuilder()
            .setMessage(title)
            .setPositiveButton(R.string.close, null)
            .create().also { dialog ->
                dialog.setOnDismissListener { if (titleDialog === dialog) titleDialog = null }
                dialog.show()
            }
    }

    /**
     * Replace a Spoiler Shield protected title with a tap-to-reveal label. It runs after the
     * title is bound, so callers keep deciding what the title says and whether it shows.
     */
    private fun protectPlayerTitle(gameId: String?, gameName: String?) {
        val view = binding.playerControls.title
        val visibleTitle = view.text?.toString()
        boundTitle = visibleTitle
        boundGameId = gameId
        boundGameName = gameName
        if (!view.isVisible || visibleTitle.isNullOrBlank() || viewModel.spoilerRevealedTitle == visibleTitle) return
        if (!SpoilerShield.hidesTitle(requireContext().prefs(), playerSpoilerSubject(gameId, gameName))) return
        // The title may be open in full from before it was protected.
        titleDialog?.dismiss()
        view.text = getString(R.string.spoiler_shield_title_hidden)
        view.setOnClickListener {
            viewModel.spoilerRevealedTitle = visibleTitle
            view.text = visibleTitle
            view.setOnClickListener { showFullTitle(visibleTitle) }
        }
    }

    /** A rule can change while this player stays open, such as from a list while it is minimized. */
    internal fun refreshPlayerTitleProtection() {
        if (_binding == null) return
        val title = boundTitle?.takeIf { it.isNotBlank() } ?: return
        val view = binding.playerControls.title
        viewModel.spoilerRevealedTitle = null
        view.text = title
        view.setOnClickListener { showFullTitle(title) }
        protectPlayerTitle(boundGameId, boundGameName)
    }

    private fun playerSpoilerSubject(gameId: String?, gameName: String?) = SpoilerSubject(
        key = "player",
        channelId = requireArguments().getString(KEY_CHANNEL_ID),
        channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
        channelName = requireArguments().getString(KEY_CHANNEL_NAME),
        gameId = gameId,
        gameName = gameName,
    )

    /**
     * The media notification and Cast receiver have no reveal control, so they stay hidden. A title
     * is judged with the category it came with, so an old title can't get out under a newer category.
     */
    protected fun playbackTitle(): String? = SpoilerShield.titleOrHiddenLabel(
        requireContext(),
        playerSpoilerSubject(
            boundGameId ?: requireArguments().getString(KEY_GAME_ID),
            boundGameName ?: requireArguments().getString(KEY_GAME_NAME),
        ),
        if (streamInfoReported) reportedTitle else requireArguments().getString(KEY_TITLE),
    )

    fun updateStreamInfo(title: String?, gameId: String?, gameSlug: String?, gameName: String?) {
        reportedTitle = title?.trim()
        streamInfoReported = true
        binding.playerControls.title.apply {
            if (!title.isNullOrBlank() && requireContext().prefs().getBoolean(C.PLAYER_TITLE, true)) {
                text = title.trim()
                visibility = View.VISIBLE
                setOnClickListener {
                    showFullTitle(title.trim())
                }
            } else {
                text = null
                visibility = View.GONE
            }
        }
        protectPlayerTitle(gameId, gameName)
        binding.playerControls.category.apply {
            if (!gameName.isNullOrBlank() && requireContext().prefs().getBoolean(C.PLAYER_CATEGORY, true)) {
                text = gameName
                visibility = View.VISIBLE
                setOnClickListener {
                    findNavController().navigate(
                        if (requireContext().prefs().getBoolean(C.UI_GAMEPAGER, true)) {
                            GamePagerFragmentDirections.actionGlobalGamePagerFragment(
                                gameId = gameId,
                                gameSlug = gameSlug,
                                gameName = gameName
                            )
                        } else {
                            GameMediaFragmentDirections.actionGlobalGameMediaFragment(
                                gameId = gameId,
                                gameSlug = gameSlug,
                                gameName = gameName
                            )
                        }
                    )
                    minimize()
                }
            } else {
                text = null
                visibility = View.GONE
            }
        }
    }

    fun restartPlayer() {
        if (viewModel.quality?.name != CHAT_ONLY_QUALITY) {
            loadStream()
            if (videoType == STREAM) {
                viewModel.refreshStreamInfoIfStale(
                    channelId = requireArguments().getString(KEY_CHANNEL_ID),
                    channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext()),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                )
            }
        }
    }

    fun openViewerList() {
        requireArguments().getString(KEY_CHANNEL_LOGIN)?.let { login ->
            PlayerViewerListDialog.newInstance(login).show(childFragmentManager, "closeOnPip")
        }
    }

    fun showVodGames() {
        viewModel.gamesList.value?.let {
            PlayerGamesDialog.newInstance(it).show(childFragmentManager, "closeOnPip")
        }
    }

    fun checkBookmark() {
        requireArguments().getString(KEY_VIDEO_ID)?.let { viewModel.checkBookmark(it) }
    }

    fun saveBookmark() {
        viewModel.saveBookmark(
            filesDir = requireContext().filesDir.path,
            networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
            helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext()),
            gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
            videoId = requireArguments().getString(KEY_VIDEO_ID),
            title = requireArguments().getString(KEY_TITLE),
            uploadDate = requireArguments().getString(KEY_CREATED_AT),
            durationSeconds = requireArguments().getInt(KEY_DURATION_SECONDS),
            type = requireArguments().getString(KEY_VIDEO_TYPE),
            animatedPreviewUrl = requireArguments().getString(KEY_VIDEO_ANIMATED_PREVIEW),
            channelId = requireArguments().getString(KEY_CHANNEL_ID),
            channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
            channelName = requireArguments().getString(KEY_CHANNEL_NAME),
            channelImage = requireArguments().getString(KEY_CHANNEL_IMAGE),
            thumbnail = requireArguments().getString(KEY_THUMBNAIL),
            gameId = requireArguments().getString(KEY_GAME_ID),
            gameSlug = requireArguments().getString(KEY_GAME_SLUG),
            gameName = requireArguments().getString(KEY_GAME_NAME),
        )
    }

    protected fun updateAvailableQualities(qualities: List<VideoQuality>?): Boolean {
        val selectableQualities = qualities?.toSelectableQualities(includeChatOnly = videoType == STREAM) ?: return false
        if (!selectableQualities.shouldReplaceCurrentQualities(viewModel.qualities)) {
            return false
        }
        viewModel.qualities = selectableQualities
        setDefaultQuality()
        changePlayerMode()
        if (viewModel.quality?.name == AUDIO_ONLY_QUALITY) {
            changeQuality(viewModel.quality)
        }
        return true
    }

    protected fun setDefaultQuality() {
        val connectivityManager = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
        val profile = PlayerQualityNetworkProfile.from(networkCapabilities)
        val qualities = viewModel.qualities.orEmpty()
        viewModel.previousQuality = viewModel.previousQuality?.let { selectDownloadQuality(qualities, it) }
        viewModel.quality = preserveRefreshedQuality(qualities, viewModel.quality, viewModel.userHasChangedQuality)
            ?: resolveDefaultQuality(profile)
    }

    private fun resolveDefaultQuality(profile: PlayerQualityNetworkProfile): VideoQuality? =
        resolveNetworkDefaultQuality(profile, requireContext().prefs(), viewModel.qualities.orEmpty())

    private var applyingNetworkQuality = false

    internal fun shouldPersistQualitySelection(profile: PlayerQualityNetworkProfile): Boolean =
        !applyingNetworkQuality && profile.qualityPreference(requireContext().prefs())?.substringBefore(" ") == "saved"

    internal fun reapplyNetworkDefaultQuality(profile: PlayerQualityNetworkProfile) {
        if (!isAdded || _binding == null || isRemotePlayback() || viewModel.qualities.isNullOrEmpty()) return
        val autoSwitchEnabled = requireContext().prefs().getBoolean(C.PLAYER_AUTO_SWITCH_NETWORK_QUALITY, true)
        if (!shouldReapplyNetworkQuality(videoType, viewModel.userHasChangedQuality, autoSwitchEnabled, isLocalReplay())) return
        val target = resolveDefaultQuality(profile) ?: return
        if (viewModel.restoreQuality) {
            // Background audio keeps playing; foreground restore uses the new network's default.
            viewModel.previousQuality = target
            return
        }
        if (!shouldAllowNetworkQualityTarget(target, isInPipMode())) return
        if (target == viewModel.quality) return
        applyingNetworkQuality = true
        try {
            changeQuality(target)
            changePlayerMode()
            setQualityText()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && !isInPipMode()) {
                val qualityLabel = currentQualityLabel() ?: target.name
                if (!qualityLabel.isNullOrBlank()) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.network_quality_switched, qualityLabel, getString(profile.displayNameRes())),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        } finally {
            applyingNetworkQuality = false
        }
    }

    fun changePlayerMode() {
        with(binding) {
            if (canEnterPictureInPicture()) {
                if (!controllerHideOnTouch && !controllerIsAnimating && controllerAutoHide && !binding.playerControls.progressBar.isPressed) {
                    playerControls.root.postDelayed(controllerHideAction, 3000)
                }
                controllerHideOnTouch = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    requireActivity().packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
                    requireContext().prefs().getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true)
                ) {
                    requireActivity().setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(true).build())
                }
            } else {
                controllerHideOnTouch = false
                showController(true)
                updateProgress()
                requireView().keepScreenOn = !isRemotePlayback()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    requireActivity().packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                ) {
                    requireActivity().setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build())
                }
            }
        }
        refreshPipPresentation()
    }

    protected fun showController(force: Boolean = false) {
        // Don't show controls while a swipe gesture (seek/volume/brightness/speed) is in progress
        if (!force && isSwipeGestureInProgress) return
        if (!controllerIsAnimating) {
            if (!binding.playerControls.root.isVisible) {
                binding.playerControls.root.removeCallbacks(controllerHideAction)
                controllerAnimation = binding.playerControls.root.animate().apply {
                    alpha(1f)
                    setDuration(250L)
                    setListener(
                        object : AnimatorListenerAdapter() {
                            override fun onAnimationStart(animation: Animator) {
                                controllerIsAnimating = true
                                if (view != null) {
                                    binding.playerControls.root.visibility = View.VISIBLE
                                    updateChatButtonIcon()
                                }
                            }

                            override fun onAnimationEnd(animation: Animator) {
                                controllerIsAnimating = false
                                setListener(null)
                                if (view != null && controllerAutoHide && controllerHideOnTouch && !binding.playerControls.progressBar.isPressed) {
                                    binding.playerControls.root.postDelayed(controllerHideAction, 3000)
                                }
                            }
                        }
                    )
                    start()
                }
                notifyFloatingChatControls(visible = true)
            } else {
                binding.playerControls.root.removeCallbacks(controllerHideAction)
                if (controllerAutoHide && controllerHideOnTouch && !binding.playerControls.progressBar.isPressed) {
                    binding.playerControls.root.postDelayed(controllerHideAction, 3000)
                }
            }
        } else {
            if (force) {
                controllerAnimation?.cancel()
                binding.playerControls.root.removeCallbacks(controllerHideAction)
                binding.playerControls.root.alpha = 1f
                binding.playerControls.root.visibility = View.VISIBLE
                updateChatButtonIcon()
                notifyFloatingChatControls(visible = true)
                if (controllerAutoHide && controllerHideOnTouch && !binding.playerControls.progressBar.isPressed) {
                    binding.playerControls.root.postDelayed(controllerHideAction, 3000)
                }
            }
        }
    }

    private fun hideController(force: Boolean = false, immediate: Boolean = false, pinchHint: Boolean = !force) {
        seekPreview?.hide()
        if (pinchHint) {
            maybeShowPinchHint()
        }
        if (!immediate && !controllerIsAnimating && binding.playerControls.root.isVisible) {
            controllerAnimation = binding.playerControls.root.animate().apply {
                alpha(0f)
                setDuration(250L)
                setListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationStart(animation: Animator) {
                            controllerIsAnimating = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            controllerIsAnimating = false
                            setListener(null)
                            if (view != null) {
                                binding.playerControls.root.visibility = View.GONE
                            }
                        }
                    }
                )
                start()
            }
            notifyFloatingChatControls(visible = false)
        } else {
            if (force) {
                controllerAnimation?.cancel()
                binding.playerControls.root.alpha = 0f
                binding.playerControls.root.visibility = View.GONE
                notifyFloatingChatControls(visible = false)
            }
        }
    }

    private fun showStatusBar() {
        if (isAdded) {
            WindowCompat.getInsetsController(
                requireActivity().window,
                requireActivity().window.decorView
            ).show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun hideStatusBar() {
        if (isAdded) {
            WindowCompat.getInsetsController(
                requireActivity().window,
                requireActivity().window.decorView
            ).hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun enableBackground() {
        backgroundVisible = true
        binding.playerBackground.setBackgroundColor(
            if (isPortrait) {
                backgroundColor ?: MaterialColors.getColor(binding.playerBackground, com.google.android.material.R.attr.colorSurface).also { backgroundColor = it }
            } else {
                Color.BLACK
            }
        )
        binding.playerBackground.isClickable = true
    }

    private fun disableBackground() {
        backgroundVisible = false
        binding.playerBackground.setBackgroundColor(Color.TRANSPARENT)
        binding.playerBackground.isClickable = false
    }

    private fun getHorizontalInsets(windowInsets: WindowInsetsCompat?): Int {
        return if (windowInsets != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && requireContext().prefs().getBoolean(C.PLAYER_ROUNDED_CORNER_PADDING, false)) {
                val rootWindowInsets = requireView().rootWindowInsets
                val topLeft = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
                val topRight = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)
                val bottomLeft = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
                val bottomRight = rootWindowInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)
                val leftRadius = max(topLeft?.radius ?: 0, bottomLeft?.radius ?: 0)
                val rightRadius = max(topRight?.radius ?: 0, bottomRight?.radius ?: 0)
                if (requireContext().prefs().getBoolean(C.UI_DRAW_BEHIND_CUTOUTS, false)) {
                    leftRadius + rightRadius
                } else {
                    val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                    max(cutoutInsets.left, leftRadius) + max(cutoutInsets.right, rightRadius)
                }
            } else {
                if (requireContext().prefs().getBoolean(C.UI_DRAW_BEHIND_CUTOUTS, false)) {
                    0
                } else {
                    val cutoutInsets = windowInsets.getInsets(WindowInsetsCompat.Type.displayCutout())
                    cutoutInsets.left + cutoutInsets.right
                }
            }
        } else 0
    }

    private fun settleMinimizedPlayerPosition(moveFreely: Boolean) {
        with(binding) {
            if (moveFreely) {
                val windowInsets = ViewCompat.getRootWindowInsets(requireView())
                val insets = windowInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                val scaledXDiff = (slidingLayout.width * (1f - slidingLayout.scaleX)) / 2
                val scaledYDiff = (slidingLayout.height * (1f - slidingLayout.scaleY)) / 2
                val minX = 0f - scaledXDiff - (playerLayout.left * slidingLayout.scaleX) + (insets?.left ?: 0)
                val minY = 0f - scaledYDiff - (playerLayout.top * slidingLayout.scaleY) + (insets?.top ?: 0)
                val maxX = 0f - scaledXDiff - (playerLayout.left * slidingLayout.scaleX) + slidingLayout.width - (playerLayout.width * slidingLayout.scaleX) - (insets?.right ?: 0)
                val maxY = 0f - scaledYDiff - (playerLayout.top * slidingLayout.scaleY) + slidingLayout.height - (playerLayout.height * slidingLayout.scaleY) - (insets?.bottom ?: 0)
                val newX = when {
                    slidingLayout.translationX < minX -> minX
                    slidingLayout.translationX > maxX -> maxX
                    else -> null
                }
                val newY = when {
                    slidingLayout.translationY < minY -> minY
                    slidingLayout.translationY > maxY -> maxY
                    else -> null
                }
                if (newX != null || newY != null) {
                    moveAnimation = slidingLayout.animate().apply {
                        newX?.let { translationX(it) }
                        newY?.let { translationY(it) }
                        setDuration(250L)
                        withEndAction { miniPlayerPositionMoving = false }
                        start()
                    }
                } else {
                    miniPlayerPositionMoving = false
                }
            } else {
                val windowInsets = ViewCompat.getRootWindowInsets(requireView())
                val insets = windowInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                val keyboardInsets = windowInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?.let { if (it > 0) it - (insets?.bottom ?: 0) else it } ?: 0
                val scaledXDiff = (slidingLayout.width * (1f - slidingLayout.scaleX)) / 2
                val scaledYDiff = (slidingLayout.height * (1f - slidingLayout.scaleY)) / 2
                val navBarHeight = requireView().rootView.findViewById<LinearLayout>(R.id.navBarContainer)?.height?.takeIf { it > 0 }?.let { it - keyboardInsets } ?: (insets?.bottom ?: 0)
                val newX = slidingLayout.width - (insets?.right ?: 0) - (playerLayout.width * slidingLayout.scaleX) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20F, resources.displayMetrics) * slidingLayout.scaleX)
                val newY = slidingLayout.height - navBarHeight - (playerLayout.height * slidingLayout.scaleY) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 30F, resources.displayMetrics) * slidingLayout.scaleY)
                moveAnimation = slidingLayout.animate().apply {
                    translationX(0f - scaledXDiff - (playerLayout.left * slidingLayout.scaleX) + newX)
                    translationY(0f - scaledYDiff - (playerLayout.top * slidingLayout.scaleY) + newY)
                    setDuration(250L)
                    withEndAction { miniPlayerPositionMoving = false }
                    start()
                }
            }
        }
    }

    private fun getScaleValues(): Pair<Float, Float> {
        return if (isPortrait) {
            0.5f to 0.5f
        } else {
            0.3f to 0.3f
        }
    }

    fun getIsPortrait() = isPortrait

    private var miniPlayerPositionMoving = false
    private var miniDragStartScreenY = 0f
    private var singlePointerMiniDrag = false

    internal fun hasMiniPlayerPositionTransition(): Boolean =
        _binding != null && !isMaximized && miniPlayerPositionMoving

    internal fun getSettledMiniPlayerBounds(out: Rect): Boolean {
        val player = _binding ?: return false
        return !isMaximized && !isAnimating && !miniPlayerPositionMoving &&
            kotlin.math.abs(player.slidingLayout.scaleY - getScaleValues().second) < 0.01f &&
            player.playerLayout.getGlobalVisibleRect(out)
    }

    fun reloadEmotes() = chatFragment?.reloadEmotes()

    fun isActive() = chatFragment?.isActive()

    fun disconnect() = chatFragment?.disconnect()

    fun reconnect() = chatFragment?.reconnect()

    fun secondViewIsHidden() = !binding.chatLayout.isVisible && isMaximized

    fun canEnterPictureInPicture(): Boolean {
        if (isRemotePlayback()) return false
        val quality = if (viewModel.restoreQuality) {
            viewModel.previousQuality
        } else {
            viewModel.quality
        }
        return quality?.name != AUDIO_ONLY_QUALITY && quality?.name != CHAT_ONLY_QUALITY
    }

    private fun watchPlayerPresentation(view: View) {
        presentationPreferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if ((key == C.PLAYER_EXTENDED_ZOOM || key == null) && !extendedZoomEnabled()) {
                if (pinchInProgress) {
                    // Keep the arbiter's ownership until UP, but discard this
                    // controller's cached extended cap and eventual commit.
                    pinchInProgress = false
                    pinchZooming = false
                    isSwipeGestureInProgress = false
                    resetPinchTracking()
                    hidePinchFeedback()
                }
                clearMagnification()
                finalizePinchSurface()
            }
            if (key == C.PLAYER_PIP_CHAT || key == C.PLAYER_PICTURE_IN_PICTURE || key == C.CHAT_DISABLE) {
                refreshPipPresentation()
            }
            if (key == C.SPOILER_SHIELD_RULES || key == C.SPOILER_SHIELD_HIDE_TITLES || key == null) {
                refreshPlayerTitleProtection()
            }
            if (key in FLOATING_CHAT_APPEARANCE_KEYS || key == null) {
                applyFloatingChatAppearance()
            }
        }.also { prefs.registerOnSharedPreferenceChangeListener(it) }
        // Zoom is available from API 24 and must also update on devices without PiP.
        pipSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            requireActivity().packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        if (!pipSupported) return
        view.addWindowGlobalLayoutListener(pipLayoutListener)
    }

    /** Cache requests before auto-enter, then retain that shape until the window exits PiP. */
    private fun refreshPipPresentation() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !pipSupported || !isAdded || _binding == null) return
        if (!isInPipMode()) {
            pipChatRequested = PlayerPipPolicy.ChatEligibility(
                enabled = prefs.getBoolean(C.PLAYER_PIP_CHAT, false) && prefs.getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true),
                live = videoType == STREAM,
                portrait = isPortrait,
                maximized = isMaximized,
                chatShown = isChatOpen && binding.chatLayout.isVisible && !prefs.getBoolean(C.CHAT_DISABLE, false),
                chatReady = chatFragment?.supportsPipMode() == true,
                local = !isRemotePlayback() && canEnterPictureInPicture(),
                television = requireContext().isTelevision(),
                floating = isFloatingChatEnabled,
                splitAtHinge = foldLayout != null,
            ).canShow()
        }
        val video = Rect()
        val content = Rect()
        binding.aspectRatioFrameLayout.getGlobalVisibleRect(video)
        binding.slidingLayout.getGlobalVisibleRect(content)
        val presentation = PlayerPipPolicy.presentation(video, content, pipChatRequested) ?: return
        if (pipPresentation == presentation) return
        pipPresentation = presentation
        requireActivity().setPictureInPictureParams(PictureInPictureParams.Builder().apply {
            setAspectRatio(presentation.aspectRatio)
            setSourceRectHint(presentation.source)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setSeamlessResizeEnabled(!presentation.chat)
        }.build())
    }

    private fun applyPictureInPictureChat() {
        chatFragment?.setPipMode(pipChatRequested)
        if (pipChatRequested) {
            binding.chatLayout.visibility = View.VISIBLE
        } else if (isPortrait) {
            binding.chatLayout.visibility = View.GONE
        } else {
            hideChatLayout()
        }
    }

    protected fun setPipActions(playing: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            requireActivity().packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            requireContext().prefs().getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true)
        ) {
            requireActivity().setPictureInPictureParams(
                PictureInPictureParams.Builder().apply {
                    setActions(listOf(
                        RemoteAction(
                            Icon.createWithResource(requireContext(), R.drawable.baseline_audiotrack_black_24),
                            getString(R.string.audio_only),
                            getString(R.string.audio_only),
                            PendingIntent.getBroadcast(
                                requireContext(),
                                REQUEST_CODE_AUDIO_ONLY,
                                Intent(MainActivity.INTENT_START_AUDIO_ONLY).setPackage(requireContext().packageName),
                                PendingIntent.FLAG_IMMUTABLE
                            )
                        ),
                        if (playing) {
                            RemoteAction(
                                Icon.createWithResource(requireContext(), R.drawable.baseline_pause_black_48),
                                getString(R.string.pause),
                                getString(R.string.pause),
                                PendingIntent.getBroadcast(
                                    requireContext(),
                                    REQUEST_CODE_PLAY_PAUSE,
                                    Intent(MainActivity.INTENT_PLAY_PAUSE_PLAYER).setPackage(requireContext().packageName),
                                    PendingIntent.FLAG_IMMUTABLE
                                )
                            )
                        } else {
                            RemoteAction(
                                Icon.createWithResource(requireContext(), R.drawable.baseline_play_arrow_black_48),
                                getString(R.string.resume),
                                getString(R.string.resume),
                                PendingIntent.getBroadcast(
                                    requireContext(),
                                    REQUEST_CODE_PLAY_PAUSE,
                                    Intent(MainActivity.INTENT_PLAY_PAUSE_PLAYER).setPackage(requireContext().packageName),
                                    PendingIntent.FLAG_IMMUTABLE
                                )
                            )
                        }
                    ))
                }.build()
            )
            refreshPipPresentation()
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.liveRewindFailed && isMaximized && handleLiveRewindFailure()) return
        resumePendingClip()
        markLiveRewindReady()
        watchLiveRewindStartup()
        showDroppedLiveRewindNotice()
        val isInPIPMode = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> requireActivity().isInPictureInPictureMode
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> !useController && isMaximized
            else -> false
        }
        if (isInPIPMode) {
            applyPictureInPictureChat()
            useController = false
            updateFoldLayout()
        } else {
            refreshPipPresentation()
        }
    }

    override fun initialize() {
        if (requireArguments().getString(KEY_TYPE) != OFFLINE_VIDEO) {
            viewModel.isFollowingChannel(
                requireContext().tokenPrefs().getString(C.USER_ID, null),
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                TwitchApiHelper.getGQLHeaders(requireContext(), true),
                TwitchApiHelper.getHelixHeaders(requireContext()),
            )
            if (videoType == VIDEO) {
                val videoId = requireArguments().getString(KEY_VIDEO_ID)
                if (!videoId.isNullOrBlank()) {
                    viewModel.loadMutedSegments(
                        videoId,
                        requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        TwitchApiHelper.getGQLHeaders(requireContext()),
                    )
                }
                if (!videoId.isNullOrBlank() && (requireContext().prefs().getBoolean(C.PLAYER_GAMESBUTTON, true) || requireContext().prefs().getBoolean(C.PLAYER_MENU_GAMES, false))) {
                    viewModel.loadGamesList(
                        videoId,
                        requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        TwitchApiHelper.getGQLHeaders(requireContext()),
                        requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                    )
                }
            }
        }
    }

    private fun tvContinueWatchingPosition(): Long? {
        val ctx = requireContext()
        if (!TvResumeStore.supportsPlayer(ctx.prefs()) ||
            !ctx.prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)
        ) return null
        val args = requireArguments()
        return TvResumeStore(ctx.tokenPrefs()).automaticPosition(
            args.getString(TvResumeStore.ARG_OWNER), args.getString(KEY_VIDEO_ID), args.getInt(KEY_DURATION_SECONDS),
        )
    }

    protected fun startPlayer() {
        viewModel.started = true
        if (videoType == VIDEO && liveRewindOrigin() != null) {
            requireArguments().getString(LiveRewind.PLAYLIST)?.let { preparedUrl ->
                viewModel.liveRewindPending = true
                watchLiveRewindStartup()
                requireArguments().remove(LiveRewind.PLAYLIST)
                requireArguments().putBoolean(KEY_IGNORE_SAVED_POSITION, false)
                requireArguments().putLong(KEY_OFFSET, -1L)
                viewModel.playbackPosition = LiveRewind.startPosition(requireArguments().getLong(LiveRewind.POSITION))
                try {
                    startVideo(preparedUrl, viewModel.playbackPosition, true)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    if (!handleLiveRewindFailure()) throw error
                }
                return
            }
        }
        when (videoType) {
            STREAM -> {
                viewModel.useCustomProxy = requireContext().prefs().getBoolean(C.PLAYER_STREAM_PROXY, false)
                loadStream()
                viewModel.loadStreamInfo(
                    channelId = requireArguments().getString(KEY_CHANNEL_ID),
                    channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                    viewerCount = requireArguments().getInt(KEY_VIEWER_COUNT).takeIf { it != -1 },
                    loop = requireContext().prefs().getBoolean(C.CHAT_DISABLE, false) ||
                            !requireContext().prefs().getBoolean(C.CHAT_PUBSUB_ENABLED, true) ||
                            (requireContext().prefs().getBoolean(C.CHAT_POINTS_COLLECT, true) &&
                                    !requireContext().tokenPrefs().getString(C.USER_ID, null).isNullOrBlank() &&
                                    !TwitchApiHelper.getGQLHeaders(requireContext(), true)[C.HEADER_TOKEN].isNullOrBlank()),
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext()),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                )
            }
            VIDEO -> {
                val videoIdStr = requireArguments().getString(KEY_VIDEO_ID)
                val usePositions = requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)
                val ignoreSavedPosition = requireArguments().getBoolean(KEY_IGNORE_SAVED_POSITION)
                val explicitOffset = requireArguments().getLong(KEY_OFFSET, -1L)
                val args = requireArguments()
                val usesTvCheckpoint = args.getBoolean(TvResumeStore.ARG_USE_CHECKPOINT)
                val tvPosition = if (usesTvCheckpoint) {
                    tvContinueWatchingPosition() ?: run {
                        // Do not reopen an old shortcut that no longer belongs to this account.
                        (activity as? MainActivity)?.discardRejectedPlayer(this)
                        return
                    }
                } else null
                val vodResumeEligible = VodResumePolicy.resolveAndPersistEligibility(
                    arguments = requireArguments(),
                    isOnlineVod = true,
                    isLiveRewind = liveRewindOrigin() != null,
                    useVideoPositions = usePositions,
                    ignoreSavedPosition = ignoreSavedPosition,
                    explicitOffsetMs = explicitOffset,
                    videoId = videoIdStr,
                )
                val currentAccountId = twitchVodResumeSync.snapshotAccount()?.id
                // The ViewModel deduplicates reads across rotation. After process death its
                // accepted/uncertain write history is gone, so refresh before allowing uploads.
                if (vodResumeEligible && usePositions &&
                    videoIdStr != null &&
                    currentAccountId != null &&
                    TwitchVodResumeConsent(requireContext().tokenPrefs()).canRead(currentAccountId)
                ) {
                    viewModel.startTwitchVodResumeRead(twitchVodResumeSync, videoIdStr)
                }
                if (tvPosition != null) {
                    // Treat this as automatic resume for Twitch consent, not an explicit
                    // timestamp. The legacy shared row can be changed by an outgoing session.
                    val skipAccessToken = (requireContext().prefs().getString(C.TOKEN_SKIP_VIDEO_ACCESS_TOKEN, "2")?.toIntOrNull() ?: 2) <= 1
                    playVideo(skipAccessToken, tvPosition)
                } else if (usePositions) {
                    val id = videoIdStr?.toLongOrNull()
                    if (id != null) {
                        val explicitPosition = if (ignoreSavedPosition) {
                            explicitOffset.takeIf { it != -1L } ?: 0L
                        } else null
                        viewModel.getVideoPosition(
                            id, requireArguments().getInt(KEY_DURATION_SECONDS),
                            requireArguments().getString(KEY_THUMBNAIL), explicitPosition,
                        )
                        requireArguments().putBoolean(KEY_IGNORE_SAVED_POSITION, false)
                        requireArguments().putLong(KEY_OFFSET, -1L)
                    } else {
                        playVideo((requireContext().prefs().getString(C.TOKEN_SKIP_VIDEO_ACCESS_TOKEN, "2")?.toIntOrNull() ?: 2) <= 1, 0)
                    }
                } else {
                    if (ignoreSavedPosition) {
                        playVideo((requireContext().prefs().getString(C.TOKEN_SKIP_VIDEO_ACCESS_TOKEN, "2")?.toIntOrNull() ?: 2) <= 1, explicitOffset.takeIf { it != -1L } ?: 0)
                        requireArguments().putBoolean(KEY_IGNORE_SAVED_POSITION, false)
                        requireArguments().putLong(KEY_OFFSET, -1)
                    } else {
                        playVideo((requireContext().prefs().getString(C.TOKEN_SKIP_VIDEO_ACCESS_TOKEN, "2")?.toIntOrNull() ?: 2) <= 1, 0)
                    }
                }
            }
            CLIP -> {
                viewModel.loadClip(
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
                    id = requireArguments().getString(KEY_CLIP_ID),
                    supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                )
            }
            OFFLINE_VIDEO -> {
                if (requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) {
                    viewModel.getOfflineVideoPosition(requireArguments().getInt(KEY_OFFLINE_VIDEO_ID))
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        viewModel.savedOfflineVideoPosition.value = 0
                    }
                }
            }
        }
    }

    private fun loadStream() {
        requireArguments().getString(KEY_CHANNEL_LOGIN)?.let { channelLogin ->
            val proxyUrl = requireContext().prefs().getString(C.PLAYER_PROXY_URL, "")
            if (viewModel.useCustomProxy && !proxyUrl.isNullOrBlank()) {
                startStream(proxyUrl.replace("\$channel", channelLogin))
            } else {
                if (viewModel.useCustomProxy) {
                    viewModel.useCustomProxy = false
                }
                viewModel.loadStreamResult(
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), requireContext().prefs().getBoolean(C.TOKEN_INCLUDE_TOKEN_STREAM, true)),
                    channelLogin = channelLogin,
                    randomDeviceId = requireContext().prefs().getBoolean(C.TOKEN_RANDOM_DEVICEID, true),
                    xDeviceId = requireContext().prefs().getString(C.TOKEN_XDEVICEID, "twitch-web-wall-mason"),
                    playerType = requireContext().prefs().getString(C.TOKEN_PLAYERTYPE, "site"),
                    supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                    proxyPlaybackAccessToken = requireContext().prefs().getBoolean(C.PROXY_PLAYBACK_ACCESS_TOKEN, false),
                    proxyHost = requireContext().prefs().getString(C.PROXY_HOST, null),
                    proxyPort = requireContext().prefs().getString(C.PROXY_PORT, null)?.toIntOrNull(),
                    proxyUser = requireContext().prefs().getString(C.PROXY_USER, null),
                    proxyPassword = requireContext().prefs().getString(C.PROXY_PASSWORD, null),
                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false)
                )
            }
        }
    }

    protected fun playVideo(skipAccessToken: Boolean, playbackPosition: Long?) {
        // Its files are gone after process death, and it has no id to load again.
        if (isLocalReplay()) {
            handleLocalReplayEnded()
            return
        }
        // A rewind restarted after process death or a lost source comes back here, not through
        // the handoff, and may still be asked for 0 (no saved position).
        val startPosition = if (liveRewindOrigin() != null) playbackPosition?.let(LiveRewind::startPosition) else playbackPosition
        if (skipAccessToken && !requireArguments().getString(KEY_VIDEO_ANIMATED_PREVIEW).isNullOrBlank()) {
            requireArguments().getString(KEY_VIDEO_ANIMATED_PREVIEW)?.let { preview ->
                val urls = TwitchApiHelper.getVideoUrlsFromPreview(preview, requireArguments().getString(KEY_VIDEO_TYPE), viewModel.backupQualities)
                val list = urls.map {
                    VideoQuality(it.key, null, it.value)
                }
                viewModel.qualities = list
                    .sortedByDescending {
                        it.name?.substringAfter("p", "")?.takeWhile { it.isDigit() }?.toIntOrNull()
                    }
                    .sortedByDescending {
                        it.name?.substringBefore("p", "")?.takeWhile { it.isDigit() }?.toIntOrNull()
                    }
                    .sortedByDescending {
                        it.name == "source"
                    }
                viewModel.quality = viewModel.qualities?.firstOrNull()
                viewModel.quality?.url
            }?.let { url ->
                startVideo(url, startPosition, false)
            }
        } else {
            viewModel.playbackPosition = startPosition
            viewModel.loadVideo(
                networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), requireContext().prefs().getBoolean(C.TOKEN_INCLUDE_TOKEN_VIDEO, true)),
                videoId = requireArguments().getString(KEY_VIDEO_ID),
                playerType = requireContext().prefs().getString(C.TOKEN_PLAYERTYPE_VIDEO, "channel_home_live"),
                supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
            )
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        with(binding) {
            val wasPortrait = isPortrait
            isPortrait = newConfig.orientation == Configuration.ORIENTATION_PORTRAIT
            // Restore brightness when switching to portrait
            if (isPortrait && !wasPortrait) {
                restoreBrightness()
                clearMagnification()
            }
            hidePlayerPopup(restoreFocus = false, animate = false)
        dismissVodResumeTouchBanner(markHandled = false)
            if (isMaximized) {
                enableBackground()
            } else {
                disableBackground()
            }
            val isInPIPMode = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> requireActivity().isInPictureInPictureMode
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> !useController && isMaximized
                else -> false
            }
            if (!isInPIPMode) {
                (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(chatLayout.windowToken, 0)
                chatLayout.clearFocus()
                initLayout()
            }
            if (!isPortrait && isMaximized) {
                maybeShowGestureGuide()
            }
            refreshPipPresentation()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        with(binding) {
            if (isInPictureInPictureMode) {
                seekPreview?.hide()
                liveRewindDiscovery?.cancel()
                liveRewindDialog?.dismiss()
                clipDialog?.dismiss()
                titleDialog?.dismiss()
                restoreBrightness()
                hidePlayerPopup(restoreFocus = false, animate = false)
        dismissVodResumeTouchBanner(markHandled = false)
                // PiP draws plain Fill and leaving full screen recenters.
                clearMagnification()
                refreshDisplayZoom()
                if (!isMaximized) {
                    isMaximized = true
                    requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)
                    if (videoType == STREAM && chatFragment?.emoteMenuIsVisible() == true) {
                        chatFragment?.toggleBackPressedCallback(true)
                    }
                    slidingLayout.translationX = 0f
                    slidingLayout.translationY = 0f
                    slidingLayout.scaleX = 1f
                    slidingLayout.scaleY = 1f
                }
                (requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(chatLayout.windowToken, 0)
                applyPictureInPictureChat()
                useController = false
                controllerAnimation?.cancel()
                binding.playerControls.root.alpha = 0f
                binding.playerControls.root.visibility = View.GONE
                notifyFloatingChatControls(visible = false)
                // The window is too small for a card over the video; it returns on exit.
                // A card still fading out from an earlier hide finishes now.
                floatingChat?.hide(animate = false)
                // player dialog, including the gesture guide (only its button marks it seen)
                (childFragmentManager.findFragmentByTag("closeOnPip") as? DialogFragment)?.dismiss()
                // player chat message dialog
                (chatFragment?.childFragmentManager?.findFragmentByTag("messageDialog") as? BottomSheetDialogFragment)?.dismiss()
                (chatFragment?.childFragmentManager?.findFragmentByTag("replyDialog") as? BottomSheetDialogFragment)?.dismiss()
                (chatFragment?.childFragmentManager?.findFragmentByTag("imageDialog") as? BottomSheetDialogFragment)?.dismiss()
                // Otherwise the sheet fills the PiP window instead of the video. A prediction already
                // on its way keeps going; its answer still reaches the card.
                (chatFragment?.childFragmentManager?.findFragmentByTag(PredictionSheet.TAG) as? DialogFragment)?.dismiss()
                (chatFragment?.childFragmentManager?.findFragmentByTag(ChannelPointsDialog.TAG) as? DialogFragment)?.dismiss()
            } else {
                chatFragment?.setPipMode(false)
                useController = true
                initLayout()
            }
        }
        updateFoldLayout()
        refreshDisplayZoom()
        refreshPipPresentation()
        if (!isInPictureInPictureMode) {
            showClipResult()
            tryShowPendingVodResumePrompt()
        }
    }

    override fun onStart() {
        super.onStart()
        if (videoType == STREAM && _binding != null) {
            if (streamEnded || viewModel.streamOffline.value) {
                updateUptime(null)
            } else if (lastLiveStartMs != null) {
                updateUptime(lastLiveStartMs)
            }
            if (stoppedWhileLive) {
                stoppedWhileLive = false
                viewModel.refreshStreamInfoIfStale(
                    channelId = requireArguments().getString(KEY_CHANNEL_ID),
                    channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext()),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                )
            }
        }
    }

    override fun onStop() {
        if (videoType == STREAM && _binding != null) {
            stoppedWhileLive = true
            binding.playerControls.uptimeTimer.stop()
        }
        seekPreview?.hide()
        liveRewindDiscovery?.cancel()
        liveRewindStartup?.cancel()
        liveRewindStartup = null
        liveRewindDialog?.dismiss()
        clipDialog?.dismiss()
        titleDialog?.dismiss()
        restoreBrightness()
        super.onStop()
        binding.playerControls.root.removeCallbacks(controllerHideAction)
    }

    protected fun onUserPausedVoD() {
        if (!isAdded || videoType != VIDEO || suppressRemoteResumeOnClose) return
        val position = getCurrentPosition() ?: return
        maybeWriteTwitchVodResume(position, VodResumeWriteTrigger.USER_PAUSE)
    }

    protected fun savePosition() {
        when (videoType) {
            VIDEO -> {
                val args = requireArguments()
                if (args.getBoolean(TvResumeStore.ARG_USE_CHECKPOINT) &&
                    args.getString(TvResumeStore.ARG_OWNER) != TvResumeStore(requireContext().tokenPrefs()).owner
                ) return
                if (requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) {
                    args.getString(KEY_VIDEO_ID)?.toLongOrNull()?.let { id ->
                        getCurrentPosition()?.let { position ->
                            viewModel.saveVideoPosition(id, position)
                            if (viewModel.loaded.value && requireContext().isTelevision() &&
                                TvResumeStore.supportsPlayer(requireContext().prefs())
                            ) {
                                val durationSeconds = maxOf(
                                    args.getInt(KEY_DURATION_SECONDS),
                                    (getDuration() / 1000L).toInt().coerceAtLeast(0),
                                )
                                TvResumeStore(requireContext().tokenPrefs()).save(
                                    args.getString(TvResumeStore.ARG_OWNER), id,
                                    durationSeconds, position, VodResumePolicy.isEligible(args),
                                )
                            }
                            if (!suppressRemoteResumeOnClose) {
                                maybeWriteTwitchVodResume(position, VodResumeWriteTrigger.CLOSE_OR_STOP)
                            }
                        }
                    }
                }
            }
            OFFLINE_VIDEO -> {
                if (requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) {
                    getCurrentPosition()?.let { position ->
                        viewModel.saveOfflineVideoPosition(requireArguments().getInt(KEY_OFFLINE_VIDEO_ID), position)
                    }
                }
            }
        }
    }

    private fun isVodSpoilerHidden(): Boolean {
        val prefs = requireContext().prefs()
        val subject = playerSpoilerSubject(
            boundGameId ?: requireArguments().getString(KEY_GAME_ID),
            boundGameName ?: requireArguments().getString(KEY_GAME_NAME),
        )
        return SpoilerFreeVideos.hidePlayerProgress(prefs.getBoolean(C.PLAYER_SPOILER_FREE_VODS, false), videoType) ||
            SpoilerShield.hidesTitle(prefs, subject)
    }

    private fun onVodResumeReadSucceeded(videoId: String, accountId: String, remoteSeconds: Long?) {
        val args = arguments ?: return
        if (args.getString(KEY_VIDEO_ID) != videoId) return
        val previousAccountId = VodResumePolicy.readSucceededAccountId(args)
        if (previousAccountId != null && previousAccountId != accountId) {
            VodResumePolicy.setRemoteBaselineSeconds(args, null)
        }
        VodResumePolicy.markReadSucceeded(args, accountId)
        if (remoteSeconds != null) {
            val existing = VodResumePolicy.getRemoteBaselineSeconds(args)
            if (existing == null || remoteSeconds > existing) {
                VodResumePolicy.setRemoteBaselineSeconds(args, remoteSeconds)
            }
        }
        if (remoteSeconds == null || VodResumePolicy.isPromptHandled(args)) return
        if (isVodSpoilerHidden()) {
            VodResumePolicy.markPromptHandled(args)
            return
        }
        pendingVodResumeSeconds = remoteSeconds
        tryShowPendingVodResumePrompt()
    }

    internal fun onHostWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus && pendingVodResumeSeconds != null) {
            tryShowPendingVodResumePrompt()
        }
    }

    private fun vodDurationMs(args: Bundle): Long {
        val playerDurationMs = getDuration().takeIf { it > 0L } ?: 0L
        val metadataDurationMs = args.getInt(KEY_DURATION_SECONDS, 0).coerceAtLeast(0).toLong() * 1000L
        return maxOf(playerDurationMs, metadataDurationMs)
    }

    private fun tryShowPendingVodResumePrompt() {
        val remoteSeconds = pendingVodResumeSeconds ?: return
        val args = arguments ?: return
        if (!isAdded || _binding == null || videoType != VIDEO) return
        if (!viewModel.loaded.value) return
        if (!isMaximized || isInPipMode() || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (viewModel.quality?.name == CHAT_ONLY_QUALITY) return
        val accountId = VodResumePolicy.readSucceededAccountId(args) ?: return
        if (!TwitchVodResumeConsent(requireContext().tokenPrefs()).canRead(accountId) ||
            !requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)
        ) {
            dismissVodResumeTouchBanner(markHandled = true)
            return
        }
        if (VodResumePolicy.isPromptHandled(args)) {
            pendingVodResumeSeconds = null
            return
        }
        val spoilerHidden = isVodSpoilerHidden()
        if (spoilerHidden) {
            VodResumePolicy.markPromptHandled(args)
            pendingVodResumeSeconds = null
            return
        }
        // A slow Twitch read must not replace the menu or dialog a viewer is using on TV.
        if (requireContext().isTelevision() && (activePlayerPopup != null || !binding.root.hasWindowFocus())) return
        val currentMs = getCurrentPosition() ?: 0L
        val durationMs = vodDurationMs(args)
        val isProcessing = VodResumePolicy.isProcessingVoD(args.getString(KEY_THUMBNAIL))
        val targetMs = VodResumePolicy.promptTargetMs(
            remoteSeconds = remoteSeconds,
            currentPositionMs = currentMs,
            durationMs = durationMs,
            isProcessing = isProcessing,
            spoilerHidden = false,
            promptAlreadyHandled = false,
        )
        if (targetMs == null) {
            VodResumePolicy.markPromptHandled(args)
            pendingVodResumeSeconds = null
            return
        }
        if (requireContext().isTelevision()) {
            pendingVodResumeSeconds = null
            showVodResumeTvPopup(remoteSeconds, targetMs)
        } else {
            showVodResumeTouchBanner(remoteSeconds, targetMs)
        }
    }

    private fun acceptVodResume(targetMs: Long) {
        val args = arguments ?: return
        VodResumePolicy.markPromptHandled(args)
        pendingVodResumeSeconds = null
        // The TV prompt can outlive the 15 s lead. A seek or fast playback can also
        // overtake either prompt. Never jump backwards or use revoked account data.
        val accountId = VodResumePolicy.readSucceededAccountId(args) ?: return
        if (!TwitchVodResumeConsent(requireContext().tokenPrefs()).canRead(accountId) ||
            !requireContext().prefs().getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true) ||
            isVodSpoilerHidden() ||
            !VodResumePolicy.isStillAhead(targetMs, getCurrentPosition())
        ) return
        seek(targetMs)
        args.getString(KEY_VIDEO_ID)?.toLongOrNull()?.let { id ->
            viewModel.saveVideoPosition(id, targetMs)
        }
    }

    private fun showVodResumeTvPopup(remoteSeconds: Long, targetMs: Long) {
        val panelWidth = PlayerPopupPolicy.panelWidthPx(
            binding.playerLayout.width,
            resources.displayMetrics.density,
        )
        val popupBinding = LayoutPlayerVodResumePopupBinding.inflate(
            layoutInflater,
            binding.playerPopupHost.playerPopupPanelContainer,
            false,
        )
        val binder = VodResumeTvPopupBinder(
            popupBinding = popupBinding,
            targetSeconds = remoteSeconds,
            onAccept = {
                hidePlayerPopup(restoreFocus = true, animate = true)
                acceptVodResume(targetMs)
            },
            onDismiss = {
                arguments?.let(VodResumePolicy::markPromptHandled)
                hidePlayerPopup(restoreFocus = true, animate = true)
            },
        )
        showPlayerPopup(
            type = PlayerPopupType.VOD_RESUME,
            trigger = binding.playerControls.playPause,
            content = popupBinding.root,
            panelWidth = panelWidth,
        )
        activeVodResumeTvPopupBinder = binder
        binder.bind()
    }

    private fun showVodResumeTouchBanner(remoteSeconds: Long, targetMs: Long) {
        dismissVodResumeTouchBanner(markHandled = false)
        val host = binding.vodResumeBannerHost
        val bannerBinding = LayoutPlayerVodResumeBannerBinding.inflate(layoutInflater, host, false)
        bannerBinding.vodResumeBannerMessage.text = getString(
            R.string.vod_resume_prompt_message,
            android.text.format.DateUtils.formatElapsedTime(remoteSeconds),
        )
        bannerBinding.vodResumeBannerAccept.setOnClickListener {
            dismissVodResumeTouchBanner(markHandled = true)
            acceptVodResume(targetMs)
        }
        bannerBinding.vodResumeBannerDismiss.setOnClickListener {
            dismissVodResumeTouchBanner(markHandled = true)
        }
        host.removeAllViews()
        host.addView(bannerBinding.root)
        host.visibility = View.VISIBLE
        val hideTask = Runnable { dismissVodResumeTouchBanner(markHandled = true) }
        vodResumeBannerHideRunnable = hideTask
        host.postDelayed(hideTask, VodResumePolicy.TOUCH_BANNER_TIMEOUT_MS)
    }

    private fun dismissVodResumeTouchBanner(markHandled: Boolean) {
        val host = _binding?.vodResumeBannerHost
        vodResumeBannerHideRunnable?.let { host?.removeCallbacks(it) }
        vodResumeBannerHideRunnable = null
        host?.removeAllViews()
        host?.visibility = View.GONE
        if (markHandled) {
            arguments?.let(VodResumePolicy::markPromptHandled)
            pendingVodResumeSeconds = null
        }
    }

    private fun maybeWriteTwitchVodResume(positionMs: Long, trigger: VodResumeWriteTrigger) {
        val args = arguments ?: return
        if (!isAdded || videoType != VIDEO) return
        val prefs = requireContext().prefs()
        if (!prefs.getBoolean(C.PLAYER_USE_VIDEOPOSITIONS, true)) return
        if (!VodResumePolicy.isEligible(args)) return
        val videoId = args.getString(KEY_VIDEO_ID) ?: return
        val account = twitchVodResumeSync.snapshotAccount() ?: return
        if (args.getBoolean(TvResumeStore.ARG_USE_CHECKPOINT) &&
            args.getString(TvResumeStore.ARG_OWNER) != account.id
        ) return
        if (!TwitchVodResumeConsent(requireContext().tokenPrefs()).canWrite(account.id)) return
        val succeededRead = (viewModel.vodResumeReadState.value as? PlayerViewModel.VodResumeReadState.Succeeded)
            ?.takeIf { it.videoId == videoId && it.accountId == account.id }
        val durationMs = vodDurationMs(args)
        val isProcessing = VodResumePolicy.isProcessingVoD(args.getString(KEY_THUMBNAIL))
        val targetSeconds = VodResumePolicy.normalizeWriteSeconds(positionMs, durationMs, isProcessing)
        val storedBaseline = VodResumePolicy.getRemoteBaselineSeconds(args)
            .takeIf { VodResumePolicy.isReadSucceededFor(args, account.id) }
        val readBaseline = succeededRead?.remoteSeconds
        val syncBaseline = twitchVodResumeSync.acceptedBaselineSeconds(account.id, videoId)
        val baseline = listOfNotNull(storedBaseline, readBaseline, syncBaseline).maxOrNull()
        val nowMs = System.currentTimeMillis()
        if (!VodResumePolicy.shouldDispatchWrite(
                readSettled = succeededRead != null,
                targetSeconds = targetSeconds,
                remoteBaselineSeconds = baseline,
                trigger = trigger,
                lastPauseWriteMs = lastVodResumePauseWriteMs,
                nowMs = nowMs,
            )
        ) return
        val dispatched = twitchVodResumeSync.enqueueWrite(
            TwitchVodResumeSync.WriteRequest(
                account = account,
                videoId = videoId,
                seconds = targetSeconds!!,
            )
        )
        if (dispatched && trigger == VodResumeWriteTrigger.USER_PAUSE) {
            lastVodResumePauseWriteMs = nowMs
        }
    }

    fun minimize() {
        liveRewindDiscovery?.cancel()
        liveRewindDialog?.dismiss()
        clipDialog?.dismiss()
        titleDialog?.dismiss()
        with(binding) {
            isMaximized = false
            miniPlayerPositionMoving = false
            // Restore original brightness when minimizing
            restoreBrightness()
            hidePlayerPopup(restoreFocus = false, animate = false)
            dismissVodResumeTouchBanner(markHandled = false)
            // Hide floating chat at once when minimizing — it only appears in full-screen.
            floatingChat?.hide(animate = false)
            if (videoType == STREAM && chatFragment?.emoteMenuIsVisible() == true) {
                chatFragment?.toggleBackPressedCallback(false)
            }
            backPressedCallback.remove()
            useController = false
            hideController(true)
            focusTvMiniPlayer()
            applyMinimizedPlayerVisualState()
            updateFoldLayout()
            fun animate() {
                val (minimizedScaleX, minimizedScaleY) = getScaleValues()
                val windowInsets = ViewCompat.getRootWindowInsets(requireView())
                val insets = windowInsets?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                val keyboardInsets = windowInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom?.let { if (it > 0) it - (insets?.bottom ?: 0) else it } ?: 0
                val scaledXDiff = (slidingLayout.width * (1f - minimizedScaleX)) / 2
                val scaledYDiff = (slidingLayout.height * (1f - minimizedScaleY)) / 2
                val navBarHeight = requireView().rootView.findViewById<LinearLayout>(R.id.navBarContainer)?.height?.takeIf { it > 0 }?.let { it - keyboardInsets } ?: (insets?.bottom ?: 0)
                val playerWidth = playerLayout.width
                val newX = slidingLayout.width - (insets?.right ?: 0) - (playerWidth * minimizedScaleX) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20F, resources.displayMetrics) * minimizedScaleX)
                val newY = slidingLayout.height - navBarHeight - (playerLayout.height * minimizedScaleY) - (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 30F, resources.displayMetrics) * minimizedScaleY)
                slidingLayout.animate().apply {
                    translationX(0f - scaledXDiff - (playerLayout.left * minimizedScaleX) + newX)
                    translationY(0f - scaledYDiff - (playerLayout.top * minimizedScaleY) + newY)
                    scaleX(minimizedScaleX)
                    scaleY(minimizedScaleY)
                    setDuration(250L)
                    setListener(
                        object : AnimatorListenerAdapter() {
                            override fun onAnimationStart(animation: Animator) {
                                isAnimating = true
                                if (view != null) {
                                    disableBackground()
                                }
                            }

                            override fun onAnimationEnd(animation: Animator) {
                                isAnimating = false
                                setListener(null)
                                activePointerId = -1
                            }
                        }
                    )
                    start()
                }
            }
            if (isPortrait) {
                chatLayout.visibility = View.GONE
                slidingLayout.doOnLayout {
                    animate()
                }
            } else {
                showStatusBar()
                hideChatLayout()
                slidingLayout.doOnPreDraw {
                    animate()
                }
                val activity = requireActivity()
                activity.lifecycleScope.launch {
                    delay(500L)
                    val shown = (activity as? MainActivity)?.playerFragment
                    if (shown == null || shown === this@PlayerFragment && !isMaximized) {
                        activity.requestedOrientation = activity.restingOrientation()
                    }
                }
            }
        }
    }

    fun maximize() {
        with(binding) {
            isMaximized = true
            miniPlayerPositionMoving = false
            if (viewModel.liveRewindFailed && handleLiveRewindFailure()) return
            showDroppedLiveRewindNotice()
            showClipResult()
            tryShowPendingVodResumePrompt()
            requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)
            if (videoType == STREAM && chatFragment?.emoteMenuIsVisible() == true) {
                chatFragment?.toggleBackPressedCallback(true)
            }
            useController = true
            if (requireContext().isTelevision()) {
                slidingLayout.isFocusable = false
                slidingLayout.setOnKeyListener(null)
                showTvController()
            }
            applyMaximizedPlayerVisualState()
            updateFullscreenLiveRewind()
            if (!controllerHideOnTouch) {
                showController(true)
                updateProgress()
            }
            if (isPortrait) {
                chatLayout.visibility = View.VISIBLE
            } else {
                hideStatusBar()
                // Show floating chat again if it was enabled
                if (isFloatingChatEnabled) {
                    // Already showing (a repeated maximize) keeps its place instead of fading in again.
                    if (floatingChat?.isShown == false) {
                        floatingChat?.show(animate = true)
                    }
                    chatLayout.visibility = View.GONE
                    playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                        marginEnd = 0
                    }
                } else if (PlayerChatModeHelper.shouldShowSidebarChat(isChatOpen, isFloatingChatEnabled)) {
                    showChatLayout()
                }
            }
            updateFoldLayout()
            slidingLayout.animate().apply {
                translationX(0f)
                translationY(0f)
                scaleX(1f)
                scaleY(1f)
                setDuration(250L)
                setListener(
                    object : AnimatorListenerAdapter() {
                        override fun onAnimationStart(animation: Animator) {
                            isAnimating = true
                        }

                        override fun onAnimationEnd(animation: Animator) {
                            isAnimating = false
                            setListener(null)
                            if (view != null) {
                                enableBackground()
                            }
                            activePointerId = -1
                        }
                    }
                )
                start()
            }
        }
    }

    fun showDownloadDialog() {
        if (viewModel.loaded.value) {
            when (videoType) {
                STREAM -> {
                    val qualities = viewModel.qualities?.filter { !it.url.isNullOrBlank() }
                    DownloadDialog.newStreamInstance(
                        id = requireArguments().getString(KEY_STREAM_ID),
                        channelId = requireArguments().getString(KEY_CHANNEL_ID),
                        channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                        channelName = requireArguments().getString(KEY_CHANNEL_NAME),
                        channelImage = requireArguments().getString(KEY_CHANNEL_IMAGE),
                        gameId = requireArguments().getString(KEY_GAME_ID),
                        gameSlug = requireArguments().getString(KEY_GAME_SLUG),
                        gameName = requireArguments().getString(KEY_GAME_NAME),
                        title = requireArguments().getString(KEY_TITLE),
                        thumbnail = requireArguments().getString(KEY_THUMBNAIL),
                        createdAt = requireArguments().getString(KEY_STARTED_AT),
                        qualityNames = qualities?.map { it.name.toString() }?.toTypedArray(),
                        qualityCodecs = qualities?.map { it.codecs.toString() }?.toTypedArray(),
                        qualityUrls = qualities?.map { it.url.toString() }?.toTypedArray(),
                        qualityBitrates = qualities?.map { it.bitrate ?: -1 }?.toIntArray(),
                    ).show(childFragmentManager, null)
                }
                VIDEO -> {
                    downloadVideo()
                }
                CLIP -> {
                    val qualities = viewModel.qualities?.filter { !it.url.isNullOrBlank() }
                    DownloadDialog.newClipInstance(
                        id = requireArguments().getString(KEY_CLIP_ID),
                        channelId = requireArguments().getString(KEY_CHANNEL_ID),
                        channelLogin = requireArguments().getString(KEY_CHANNEL_LOGIN),
                        channelName = requireArguments().getString(KEY_CHANNEL_NAME),
                        channelImage = requireArguments().getString(KEY_CHANNEL_IMAGE),
                        gameId = requireArguments().getString(KEY_GAME_ID),
                        gameSlug = requireArguments().getString(KEY_GAME_SLUG),
                        gameName = requireArguments().getString(KEY_GAME_NAME),
                        title = requireArguments().getString(KEY_TITLE),
                        thumbnail = requireArguments().getString(KEY_THUMBNAIL),
                        createdAt = requireArguments().getString(KEY_CREATED_AT),
                        videoId = requireArguments().getString(KEY_VIDEO_ID),
                        videoOffsetSeconds = requireArguments().getInt(KEY_VIDEO_OFFSET_SECONDS),
                        durationSeconds = getDuration().takeIf { it > 0 }?.div(1000L)?.toInt()
                            ?: requireArguments().getInt(KEY_DURATION_SECONDS, -1).takeIf { it > 0 },
                        qualityNames = qualities?.map { it.name.toString() }?.toTypedArray(),
                        qualityCodecs = qualities?.map { it.codecs.toString() }?.toTypedArray(),
                        qualityUrls = qualities?.map { it.url.toString() }?.toTypedArray(),
                        qualityBitrates = qualities?.map { it.bitrate ?: -1 }?.toIntArray(),
                    ).show(childFragmentManager, null)
                }
            }
        }
    }

    fun onSleepTimerChanged(durationMs: Long, hours: Int, minutes: Int, lockScreen: Boolean) {
        if (durationMs > 0L) {
            Toast.makeText(
                requireContext(),
                when {
                    hours == 0 -> getString(
                        R.string.playback_will_stop,
                        resources.getQuantityString(R.plurals.minutes, minutes, minutes)
                    )
                    minutes == 0 -> getString(
                        R.string.playback_will_stop,
                        resources.getQuantityString(R.plurals.hours, hours, hours)
                    )
                    else -> getString(
                        R.string.playback_will_stop_hours_minutes,
                        resources.getQuantityString(R.plurals.hours, hours, hours),
                        resources.getQuantityString(R.plurals.minutes, minutes, minutes)
                    )
                },
                Toast.LENGTH_LONG
            ).show()
        } else if (((activity as? MainActivity)?.getSleepTimerTimeLeft() ?: 0) > 0L) {
            Toast.makeText(requireContext(), R.string.timer_canceled, Toast.LENGTH_LONG).show()
        }
        if (lockScreen != requireContext().prefs().getBoolean(C.SLEEP_TIMER_LOCK, false)) {
            requireContext().prefs().edit { putBoolean(C.SLEEP_TIMER_LOCK, lockScreen) }
        }
        (activity as? MainActivity)?.setSleepTimer(durationMs)
    }

    override fun onChange(requestCode: Int, index: Int, text: CharSequence, tag: String?) {
        when (requestCode) {
            REQUEST_CODE_QUALITY -> {
                selectQuality(tag)
            }
            REQUEST_CODE_SPEED -> {
                requireContext().prefs().getString(C.PLAYER_SPEED_LIST, "0.25\n0.5\n0.75\n1.0\n1.25\n1.5\n1.75\n2.0\n3.0\n4.0\n8.0")?.split("\n")?.let { speeds ->
                    speeds.getOrNull(index)?.toFloatOrNull()?.let { speed ->
                        setPlaybackSpeed(speed)
                        if (liveRewindOrigin() == null) {
                            requireContext().prefs().edit { putFloat(C.PLAYER_SPEED, speed) }
                        }
                        updatePlaybackSpeedUi(speed)
                    }
                }
            }
        }
    }

    override fun onIntegrityDialogCallback(callback: String?) {
        if (callback != null) {
            viewLifecycleOwner.lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    when (callback) {
                        "refreshStream" -> {
                            requireArguments().getString(KEY_CHANNEL_LOGIN)?.let { channelLogin ->
                                viewModel.loadStreamResult(
                                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), requireContext().prefs().getBoolean(C.TOKEN_INCLUDE_TOKEN_STREAM, true)),
                                    channelLogin = channelLogin,
                                    randomDeviceId = requireContext().prefs().getBoolean(C.TOKEN_RANDOM_DEVICEID, true),
                                    xDeviceId = requireContext().prefs().getString(C.TOKEN_XDEVICEID, "twitch-web-wall-mason"),
                                    playerType = requireContext().prefs().getString(C.TOKEN_PLAYERTYPE, "site"),
                                    supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                                    proxyPlaybackAccessToken = requireContext().prefs().getBoolean(C.PROXY_PLAYBACK_ACCESS_TOKEN, false),
                                    proxyHost = requireContext().prefs().getString(C.PROXY_HOST, null),
                                    proxyPort = requireContext().prefs().getString(C.PROXY_PORT, null)?.toIntOrNull(),
                                    proxyUser = requireContext().prefs().getString(C.PROXY_USER, null),
                                    proxyPassword = requireContext().prefs().getString(C.PROXY_PASSWORD, null),
                                    enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false)
                                )
                            }
                            viewModel.isFollowingChannel(
                                requireContext().tokenPrefs().getString(C.USER_ID, null),
                                requireArguments().getString(KEY_CHANNEL_ID),
                                requireArguments().getString(KEY_CHANNEL_LOGIN),
                                requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                TwitchApiHelper.getGQLHeaders(requireContext(), true),
                                TwitchApiHelper.getHelixHeaders(requireContext()),
                            )
                        }
                        "refreshVideo" -> {
                            val videoId = requireArguments().getString(KEY_VIDEO_ID)
                            viewModel.loadVideo(
                                networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), requireContext().prefs().getBoolean(C.TOKEN_INCLUDE_TOKEN_VIDEO, true)),
                                videoId = videoId,
                                playerType = requireContext().prefs().getString(C.TOKEN_PLAYERTYPE_VIDEO, "channel_home_live"),
                                supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                                enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                            )
                            viewModel.isFollowingChannel(
                                requireContext().tokenPrefs().getString(C.USER_ID, null),
                                requireArguments().getString(KEY_CHANNEL_ID),
                                requireArguments().getString(KEY_CHANNEL_LOGIN),
                                requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                TwitchApiHelper.getGQLHeaders(requireContext(), true),
                                TwitchApiHelper.getHelixHeaders(requireContext()),
                            )
                            if (!videoId.isNullOrBlank()) {
                                viewModel.loadMutedSegments(
                                    videoId,
                                    requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    TwitchApiHelper.getGQLHeaders(requireContext()),
                                )
                            }
                            if (!videoId.isNullOrBlank() && (requireContext().prefs().getBoolean(C.PLAYER_GAMESBUTTON, true) || requireContext().prefs().getBoolean(C.PLAYER_MENU_GAMES, false))) {
                                viewModel.loadGamesList(
                                    videoId,
                                    requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    TwitchApiHelper.getGQLHeaders(requireContext()),
                                    requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        "refreshClip" -> {
                            viewModel.loadClip(
                                networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext()),
                                id = requireArguments().getString(KEY_CLIP_ID),
                                supportedCodecs = requireContext().prefs().getString(C.TOKEN_SUPPORTED_CODECS, "av1,h265,h264"),
                                enableIntegrity = requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                            )
                            viewModel.isFollowingChannel(
                                requireContext().tokenPrefs().getString(C.USER_ID, null),
                                requireArguments().getString(KEY_CHANNEL_ID),
                                requireArguments().getString(KEY_CHANNEL_LOGIN),
                                requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                TwitchApiHelper.getGQLHeaders(requireContext(), true),
                                TwitchApiHelper.getHelixHeaders(requireContext()),
                            )
                        }
                        "follow" -> viewModel.saveFollowChannel(
                            requireContext().tokenPrefs().getString(C.USER_ID, null),
                            requireArguments().getString(KEY_CHANNEL_ID),
                            requireArguments().getString(KEY_CHANNEL_LOGIN),
                            requireArguments().getString(KEY_CHANNEL_NAME),
                            requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                            requireContext().prefs().getBoolean(C.LIVE_NOTIFICATIONS_ENABLED, false),
                            !requireContext().prefs().getBoolean(C.UI_ACTIVATE_NOTIFICATIONS_WHEN_FOLLOWING, true),
                            requireArguments().getString(KEY_STARTED_AT),
                            requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                            TwitchApiHelper.getGQLHeaders(requireContext(), true),
                            requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                        )
                        "unfollow" -> viewModel.deleteFollowChannel(
                            requireContext().tokenPrefs().getString(C.USER_ID, null),
                            requireArguments().getString(KEY_CHANNEL_ID),
                            requireContext().prefs().getString(C.UI_FOLLOW_BUTTON, "0")?.toIntOrNull() ?: 0,
                            requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                            TwitchApiHelper.getGQLHeaders(requireContext(), true),
                            requireContext().prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                        )
                    }
                }
            }
        }
    }

    protected fun getStreamArguments(item: Stream): Bundle {
        return Bundle().apply {
            putString(KEY_TYPE, STREAM)
            putString(KEY_STREAM_ID, item.id)
            putString(KEY_CHANNEL_ID, item.channelId)
            putString(KEY_CHANNEL_LOGIN, item.channelLogin)
            putString(KEY_CHANNEL_NAME, item.channelName)
            putString(KEY_CHANNEL_IMAGE, item.channelImage)
            putString(KEY_GAME_ID, item.gameId)
            putString(KEY_GAME_SLUG, item.gameSlug)
            putString(KEY_GAME_NAME, item.gameName)
            putString(KEY_TITLE, item.title)
            putString(KEY_THUMBNAIL, item.thumbnail)
            putString(KEY_STARTED_AT, item.createdAt)
            putInt(KEY_VIEWER_COUNT, item.viewerCount ?: -1)
        }
    }

    protected fun getVideoArguments(item: Video, offset: Long?, ignoreSavedPosition: Boolean): Bundle {
        return Bundle().apply {
            putString(KEY_TYPE, VIDEO)
            putString(KEY_VIDEO_ID, item.id)
            putString(KEY_CHANNEL_ID, item.channelId)
            putString(KEY_CHANNEL_LOGIN, item.channelLogin)
            putString(KEY_CHANNEL_NAME, item.channelName)
            putString(KEY_CHANNEL_IMAGE, item.channelImage)
            putString(KEY_GAME_ID, item.gameId)
            putString(KEY_GAME_SLUG, item.gameSlug)
            putString(KEY_GAME_NAME, item.gameName)
            putString(KEY_TITLE, item.title)
            putString(KEY_THUMBNAIL, item.thumbnail)
            putString(KEY_CREATED_AT, item.createdAt)
            putInt(KEY_DURATION_SECONDS, item.durationSeconds ?: 0)
            putString(KEY_VIDEO_TYPE, item.type)
            putString(KEY_VIDEO_ANIMATED_PREVIEW, item.animatedPreviewURL)
            putLong(KEY_OFFSET, offset ?: -1L)
            putBoolean(KEY_IGNORE_SAVED_POSITION, ignoreSavedPosition)
        }
    }

    protected fun getClipArguments(item: Clip): Bundle {
        return Bundle().apply {
            putString(KEY_TYPE, CLIP)
            putString(KEY_CLIP_ID, item.id)
            putString(KEY_CHANNEL_ID, item.channelId)
            putString(KEY_CHANNEL_LOGIN, item.channelLogin)
            putString(KEY_CHANNEL_NAME, item.channelName)
            putString(KEY_PROFILE_IMAGE_URL, item.channelImageURL)
            putString(KEY_CHANNEL_IMAGE, item.channelImage)
            putString(KEY_GAME_ID, item.gameId)
            putString(KEY_GAME_SLUG, item.gameSlug)
            putString(KEY_GAME_NAME, item.gameName)
            putString(KEY_TITLE, item.title)
            putString(KEY_THUMBNAIL, item.thumbnail)
            putString(KEY_CREATED_AT, item.createdAt)
            putInt(KEY_DURATION_SECONDS, item.durationSeconds ?: 0)
            putString(KEY_VIDEO_ID, item.videoId)
            putInt(KEY_VIDEO_OFFSET_SECONDS, item.videoOffsetSeconds ?: -1)
            putString(KEY_VIDEO_ANIMATED_PREVIEW, item.videoAnimatedPreviewURL)
        }
    }

    protected fun getOfflineVideoArguments(item: OfflineVideo): Bundle {
        return Bundle().apply {
            putString(KEY_TYPE, OFFLINE_VIDEO)
            putInt(KEY_OFFLINE_VIDEO_ID, item.id)
            putString(KEY_URL, item.url)
            putString(KEY_CHAT_URL, item.chatUrl)
            putString(KEY_CHANNEL_ID, item.channelId)
            putString(KEY_CHANNEL_LOGIN, item.channelLogin)
            putString(KEY_CHANNEL_NAME, item.channelName)
            putString(KEY_CHANNEL_IMAGE, item.channelLogo)
            putString(KEY_GAME_ID, item.gameId)
            putString(KEY_GAME_SLUG, item.gameSlug)
            putString(KEY_GAME_NAME, item.gameName)
            putString(KEY_TITLE, item.name)
        }
    }

    override fun onDestroyView() {
        presentationPreferenceListener?.let { context?.prefs()?.unregisterOnSharedPreferenceChangeListener(it) }
        presentationPreferenceListener = null
        // The attached-window listener removes itself before Fragment destroys the view.
        pipSupported = false
        chatFragment?.setPipMode(false)
        pipPresentation = null
        pipChatRequested = false
        seekPreview?.release()
        seekPreview = null
        foldImeVisible = false
        liveRewindDiscovery?.cancel()
        liveRewindStartup?.cancel()
        liveRewindDialog?.dismiss()
        clipDialog?.dismiss()
        titleDialog?.dismiss()
        doubleTapChatSnapshot = null
        // A new view starts with sidebar chat; the chat fragment's view is already gone.
        // Clear the mode first, so hiding the card does not leave the surviving chat paused.
        isFloatingChatEnabled = false
        floatingChat?.hide(animate = false)
        floatingChat = null
        floatingChatHoldsControls = false
        chatFragment?.onComposerHeightChanged = null
        // The chat's next view starts as ordinary sidebar chat.
        chatFragment?.setOverlayStyle(null)
        chatFragment?.setFloatingReplyBar(false)
        systemUiListener.detach()
        finalizePinchSurface()
        hidePlayerPopup(restoreFocus = false, animate = false)
        dismissVodResumeTouchBanner(markHandled = false)
        pinchFillEdgeAnimator?.cancel()
        pinchFillEdgeAnimator = null
        pinchFeedbackLabel = null
        pinchFeedbackLevel = null
        pinchFeedbackStart = null
        _binding?.playerLayout?.findViewById<View>(R.id.gestureFeedback)?.let { feedback ->
            feedback.animate().cancel()
            feedback.removeCallbacks(hideGestureRunnable)
        }
        _binding?.playerLayout?.findViewById<View>(R.id.pinchFillEdge)?.let { edge ->
            edge.animate().cancel()
            edge.visibility = View.GONE
            edge.alpha = 0f
        }
        // Restore original brightness when fragment is destroyed
        restoreBrightness()
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /** Swipes whose slider floating chat fades back for. */
        private val FLOATING_CHAT_DUCKING_OWNERS = setOf(
            PlayerGestureArbiter.Owner.BRIGHTNESS,
            PlayerGestureArbiter.Owner.DEVICE_VOLUME,
            PlayerGestureArbiter.Owner.SEEK,
            PlayerGestureArbiter.Owner.PLAYBACK_SPEED,
        )
        private val FLOATING_CHAT_APPEARANCE_KEYS = setOf(
            C.FLOATING_CHAT_TRANSPARENCY,
            C.FLOATING_CHAT_TEXT_SIZE,
            C.FLOATING_CHAT_BOLD_TEXT,
            C.FLOATING_CHAT_FADE_OLD,
            C.FLOATING_CHAT_REPLY_BAR,
        )
        private val TV_NAVIGATION_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        )
        private val TV_SHORTCUT_KEYS = setOf(
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO,
            KeyEvent.KEYCODE_MEDIA_REWIND, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
        )
        protected const val AUTO_QUALITY = "auto"
        protected const val AUDIO_ONLY_QUALITY = "audio_only"
        protected const val CHAT_ONLY_QUALITY = "chat_only"

        private const val REQUEST_CODE_QUALITY = 0
        private const val REQUEST_CODE_SPEED = 1
        private const val REQUEST_CODE_AUDIO_ONLY = 2
        private const val REQUEST_CODE_PLAY_PAUSE = 3

        private const val PINCH_SCALE_CLAIM_DEADZONE = 0.02f
        /** Edge exclusion where the system reports no gesture inset (three-button navigation). */
        private const val EDGE_ZONE_FALLBACK_DP = 30f
        private const val PINCH_FEEDBACK_LINGER_MS = 400L
        private const val PINCH_SETTLE_MS = 240L
        private const val PINCH_SETTLE_EPSILON = 0.001f
        private const val PINCH_FILL_EDGE_MS = 220L
        private const val PINCH_FILL_EDGE_ALPHA = 0.55f
        private const val VOLUME_OVERLAY_DISMISS_MS = 1500L
        private const val LIVE_REWIND_CAUGHT_UP_HOLD_MS = 2500L
        private const val PINCH_HINT_LINGER_MS = 3000L
        private const val PLAYER_POPUP_OPEN_MS = 220L
        private const val PLAYER_POPUP_CLOSE_MS = 140L
        private const val PLAYER_POPUP_CONTROLLER_HIDE_DELAY_MS = 3000L
        private const val PLAYER_POPUP_START_SCALE = 0.97f

        internal const val STREAM = "stream"
        internal const val VIDEO = "video"
        internal const val CLIP = "clip"
        internal const val OFFLINE_VIDEO = "offlineVideo"

        protected const val KEY_TYPE = "type"
        protected const val KEY_STREAM_ID = "streamId"
        protected const val KEY_VIDEO_ID = "videoId"
        protected const val KEY_CLIP_ID = "clipId"
        protected const val KEY_OFFLINE_VIDEO_ID = "offlineVideoId"
        protected const val KEY_URL = "url"
        protected const val KEY_CHAT_URL = "chatUrl"
        protected const val KEY_CHANNEL_ID = "channelId"
        protected const val KEY_CHANNEL_LOGIN = "channelLogin"
        protected const val KEY_CHANNEL_NAME = "channelName"
        protected const val KEY_PROFILE_IMAGE_URL = "profileImageUrl"
        protected const val KEY_CHANNEL_IMAGE = "channelImage"
        protected const val KEY_GAME_ID = "gameId"
        protected const val KEY_GAME_SLUG = "gameSlug"
        protected const val KEY_GAME_NAME = "gameName"
        protected const val KEY_TITLE = "title"
        protected const val KEY_THUMBNAIL = "thumbnail"
        protected const val KEY_STARTED_AT = "startedAt"
        protected const val KEY_CREATED_AT = "createdAt"
        protected const val KEY_VIEWER_COUNT = "viewerCount"
        protected const val KEY_DURATION_SECONDS = "durationSeconds"
        protected const val KEY_VIDEO_TYPE = "videoType"
        protected const val KEY_VIDEO_OFFSET_SECONDS = "videoOffsetSeconds"
        protected const val KEY_VIDEO_ANIMATED_PREVIEW = "videoAnimatedPreview"
        protected const val KEY_OFFSET = "offset"
        protected const val KEY_IGNORE_SAVED_POSITION = "ignoreSavedPosition"
    }

    private fun createChatFragment(): ChatFragment? {
        val fragment = when (videoType) {
            STREAM -> ChatFragment.newInstance(
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireArguments().getString(KEY_CHANNEL_NAME),
                requireArguments().getString(KEY_STREAM_ID)
            )
            // A local replay shows the chat saved with its video. Without broadcast times chat stays live.
            VIDEO -> if (isLocalReplay()) ChatFragment.newInstance(
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireArguments().getString(KEY_CHANNEL_NAME),
                liveRewindOrigin()?.id,
                followsRewind = liveDvr.replayHasBroadcastTimes()
            ) else ChatFragment.newInstance(
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireArguments().getString(KEY_VIDEO_ID),
                0
            )
            CLIP -> ChatFragment.newInstance(
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireArguments().getString(KEY_VIDEO_ID),
                requireArguments().getInt(KEY_VIDEO_OFFSET_SECONDS).takeIf { it != -1 }
            )
            OFFLINE_VIDEO -> ChatFragment.newLocalInstance(
                requireArguments().getString(KEY_CHANNEL_ID),
                requireArguments().getString(KEY_CHANNEL_LOGIN),
                requireArguments().getString(KEY_CHAT_URL)
            )
            else -> null
        }
        return fragment
    }

    private fun setupFloatingChat() {
        val binding = binding
        val controller = FloatingChatController(
            host = binding.floatingChatHost,
            card = binding.floatingChatRoot,
            header = binding.floatingChatHeader,
            pill = binding.floatingChatPill,
            grip = binding.floatingChatGrip,
            composeButton = binding.floatingChatCompose,
            appearanceButton = binding.floatingChatAppearance,
            closeButton = binding.floatingChatClose,
            prefs = prefs,
            callbacks = object : FloatingChatController.Callbacks {
                override fun channelId() = arguments?.getString(KEY_CHANNEL_ID)
                override fun holdControls(hold: Boolean) = holdControlsForFloatingChat(hold)
                override fun canCompose() = chatFragment?.canCompose() == true
                override fun onAppearanceRequested(trigger: View) = showFloatingChatPopup(trigger)
                override fun onComposeRequested() {
                    chatFragment?.openFloatingComposer()
                }
                override fun onCloseRequested() {
                    // The viewer picked a chat mode, so unfolding should not restore floating chat.
                    foldDockedFloatingChat = false
                    hideFloatingChat()
                    updateChatButtonIcon()
                }
                override fun onCardOnScreenChanged(onScreen: Boolean) {
                    // While hidden, animated emotes and the message glide pause; sidebar chat never does.
                    chatFragment?.setRowAnimationsPaused(isFloatingChatEnabled && !onScreen)
                }
            },
        )
        floatingChat = controller
        controller.setInsets(floatingChatInsets)
        controller.onControlsVisibilityChanged(binding.playerControls.root.isVisible)
        chatFragment?.onComposerHeightChanged = { height -> floatingChat?.setComposerHeight(height) }
    }

    /** Ends a floating chat fade-out at once, so its chat view is back in the sidebar. */
    private fun finishFloatingChatHide() {
        if (!isFloatingChatEnabled) floatingChat?.hide(animate = false)
    }

    /** The floating chat shows its header buttons and brings faded lines back with the player controls. */
    private fun notifyFloatingChatControls(visible: Boolean) {
        floatingChat?.onControlsVisibilityChanged(visible)
        chatFragment?.setFloatingReveal(visible)
    }

    private fun holdControlsForFloatingChat(hold: Boolean) {
        val binding = _binding ?: return
        floatingChatHoldsControls = hold
        val controls = binding.playerControls.root
        controls.removeCallbacks(controllerHideAction)
        if (!hold && controls.isVisible && activePlayerPopup == null && controllerAutoHide && controllerHideOnTouch) {
            controls.postDelayed(controllerHideAction, 3000)
        }
    }

    /** Applies Aa or Settings changes to the card and the chat rows without reconnecting. */
    private fun applyFloatingChatAppearance() {
        if (_binding == null) return
        val controller = floatingChat ?: return
        controller.applyAppearance()
        if (isFloatingChatEnabled) {
            val appearance = controller.currentAppearance()
            chatFragment?.setOverlayStyle(appearance.overlayStyle())
            chatFragment?.setFloatingReplyBar(appearance.replyBar)
        }
    }

    private fun updateChatButtonIcon() {
        if (prefs.getBoolean(C.PLAYER_CHATTOGGLE, true)) {
            binding.playerControls.toggleChat.apply {
                if (isFloatingChatEnabled) {
                    setImageResource(R.drawable.baseline_chat_bubble_outline_black_24)
                } else if (isChatOpen) {
                    setImageResource(R.drawable.baseline_speaker_notes_off_black_24)
                } else {
                    setImageResource(R.drawable.baseline_speaker_notes_black_24)
                }
            }
        }
    }

    override fun cycleChatMode() {
        // The viewer picked a chat mode, so unfolding should not restore floating chat.
        foldDockedFloatingChat = false
        // Check if floating chat is enabled in settings
        val floatingChatAllowed = prefs.getBoolean(C.FLOATING_CHAT_ENABLED, true) &&
            foldLayout !is PlayerFoldLayout.Tabletop

        if (!isChatOpen && !isFloatingChatEnabled) {
            // Hidden -> Show sidebar chat
            showChat()
        } else if (isChatOpen && !isFloatingChatEnabled) {
            // Sidebar -> Enable floating chat (if allowed) or hide chat
            if (floatingChatAllowed) {
                toggleFloatingChat()
            } else {
                // Skip floating mode, go directly to hidden
                hideChat()
            }
        } else {
            // Floating -> Hide chat completely
            hideFloatingChat()
        }
    }

    private fun hideFloatingChat() {
        isFloatingChatEnabled = false
        // The lines fade out with the card, then the view moves back to the
        // hidden sidebar (reparent, don't recreate). Whatever mode is current
        // when the fade ends decides where the view goes.
        val controller = floatingChat
        if (controller != null && controller.isShown) {
            controller.hide(animate = true) {
                if (_binding != null) reparentChatView(toFloating = isFloatingChatEnabled)
            }
        } else {
            controller?.hide(animate = false)
            reparentChatView(toFloating = false)
        }
        isChatOpen = false
        hideChatLayout()
        prefs.edit { putBoolean(C.KEY_CHAT_OPENED, false) }
    }

    private fun restoreDoubleTapChat() {
        val snapshot = doubleTapChatSnapshot ?: return
        doubleTapChatSnapshot = null
        isChatOpen = snapshot.isOpen
        isFloatingChatEnabled = snapshot.isFloating
        foldDockedFloatingChat = snapshot.foldDockedFloating
        if (isFloatingChatEnabled) floatingChat?.show(animate = false) else floatingChat?.hide(animate = false)
        reparentChatView(toFloating = isFloatingChatEnabled)
        if (isChatOpen && !isFloatingChatEnabled) showChatLayout() else hideChatLayout()
        prefs.edit {
            if (snapshot.savedOpen != null) putBoolean(C.KEY_CHAT_OPENED, snapshot.savedOpen)
            else remove(C.KEY_CHAT_OPENED)
        }
        updateChatButtonIcon()
    }

    private fun toggleFloatingChat() {
        if (isPortrait || foldLayout is PlayerFoldLayout.Tabletop) return

        isFloatingChatEnabled = !isFloatingChatEnabled

        // Reparent the chat view instead of recreating the fragment
        reparentChatView(toFloating = isFloatingChatEnabled)

        if (isFloatingChatEnabled) {
            // Hide sidebar chat and reset player margin
            binding.chatLayout.visibility = View.GONE
            binding.playerLayout.updateLayoutParams<FrameLayout.LayoutParams> {
                marginEnd = 0
            }
            floatingChat?.show(animate = true)
            // A book split sized the video for sidebar chat; floating chat gives it the whole screen.
            updateFoldLayout()
        } else {
            // The chat already moved to the sidebar; fading the empty card would only flash.
            floatingChat?.hide(animate = false)
            // Restore sidebar chat with proper layout
            isChatOpen = true
            showChatLayout()
        }
        updateChatButtonIcon()
    }

    /**
     * Reparent the chat fragment's view between sidebar and floating containers.
     * This preserves the chat connection and message history (no reconnection).
     */
    private fun reparentChatView(toFloating: Boolean) {
        val chatView = chatFragment?.view ?: return
        val currentParent = chatView.parent as? ViewGroup ?: return
        
        val targetContainer = if (toFloating) {
            binding.floatingChatContainer
        } else {
            binding.chatFragmentContainer
        }
        
        // Only reparent if not already in target container
        if (currentParent != targetContainer) {
            currentParent.removeView(chatView)
            targetContainer.addView(chatView)
        }
        // Over video the chat takes the floating look; in the sidebar it is ordinary app chat.
        val appearance = floatingChat?.currentAppearance()
        chatFragment?.setOverlayStyle(if (toFloating) appearance?.overlayStyle() else null)
        chatFragment?.setFloatingReplyBar(toFloating && appearance?.replyBar == true)
        chatFragment?.setFloatingReveal(binding.playerControls.root.isVisible)
        // A hidden card paused its rows; the sidebar never pauses them.
        if (!toFloating) chatFragment?.setRowAnimationsPaused(false)
    }

    // PlayerGestureCallback implementation
    override val isControlsVisible get() = binding.playerControls.root.isVisible
    override val playerWidth get() = binding.playerLayout.width
    override val playerHeight get() = binding.playerLayout.height
    override val windowAttributes: android.view.WindowManager.LayoutParams
        get() = android.view.WindowManager.LayoutParams().apply {
            copyFrom(requireActivity().window.attributes)
        }
    override fun setWindowAttributes(params: android.view.WindowManager.LayoutParams) { 
        if (params.screenBrightness != requireActivity().window.attributes.screenBrightness) {
            brightnessState.captureOriginal(requireActivity().window.attributes.screenBrightness)
        }
        requireActivity().window.attributes = params 
    }
    override fun getGestureFeedbackView() = binding.playerLayout.findViewById<View>(R.id.gestureFeedback)
    override fun getHideGestureRunnable() = hideGestureRunnable
    override fun isControllerHideOnTouch() = controllerHideOnTouch
    override fun showController() = showController(false)
    override fun hideController() = hideController(false)
    
    override fun onSwipeGestureStarted() {
        isSwipeGestureInProgress = true
    }

    override fun onSwipeGestureEnded() {
        isSwipeGestureInProgress = false
    }

    override fun claimSingleFingerGesture(owner: PlayerGestureArbiter.Owner): Boolean {
        val claimed = gestureArbiter.tryClaimSingleFinger(owner)
        // Floating chat fades back while a slider shows, so a card on that edge never hides it.
        if (claimed && owner in FLOATING_CHAT_DUCKING_OWNERS) floatingChat?.setDucked(true)
        return claimed
    }

    private fun edgeExclusion(): PlayerEdgeExclusion {
        val fallback = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, EDGE_ZONE_FALLBACK_DP, resources.displayMetrics
        ).toInt()
        return PlayerEdgeZonePolicy.measure(binding.playerLayout, gestureInsets, fallback)
    }

    override fun startsChatSwipe(startX: Float): Boolean {
        if (!prefs.getBoolean(C.PLAYER_GESTURES_SWIPE_CHAT, true) || prefs.getBoolean(C.CHAT_DISABLE, false)) return false
        val layout = binding.playerLayout
        val rtl = layout.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val density = resources.displayMetrics.density
        // Matches the side-edge exclusion on the chat side, so the strip starts
        // where Android's back-gesture zone ends inside the player surface.
        val exclusion = edgeExclusion().chatSideExclusionPx(rtl)
        return PlayerChatSwipePolicy.startsChatSwipe(
            isLive = videoType == STREAM,
            startX = startX,
            surfaceWidthPx = layout.width.toFloat(),
            chatSideExclusionPx = exclusion,
            stripWidthPx = PlayerChatSwipePolicy.SEEKABLE_STRIP_DP * density,
            isRtl = rtl,
        )
    }

    override fun chatSwipeTriggerPx(startX: Float): Float {
        val layout = binding.playerLayout
        return PlayerChatSwipePolicy.triggerDistancePx(
            isLive = videoType == STREAM,
            startX = startX,
            surfaceWidthPx = layout.width.toFloat(),
            density = resources.displayMetrics.density,
            isRtl = layout.layoutDirection == View.LAYOUT_DIRECTION_RTL,
        )
    }

    override fun swipeChat(dx: Float): Boolean {
        val action = PlayerChatSwipePolicy.action(
            dxPx = dx,
            isRtl = binding.playerLayout.layoutDirection == View.LAYOUT_DIRECTION_RTL,
            chatVisible = isChatOpen || isFloatingChatEnabled,
        ) ?: return false
        // The viewer picked a chat mode, so unfolding should not restore floating chat.
        foldDockedFloatingChat = false
        when (action) {
            PlayerChatSwipeAction.SHOW -> showChat()
            PlayerChatSwipeAction.HIDE -> if (isFloatingChatEnabled) hideFloatingChat() else hideChat()
        }
        updateChatButtonIcon()
        return true
    }

    override fun canPanMagnified(): Boolean = !pinchInProgress && getMagnifiedZoom() > 1f

    override fun panMagnified(dx: Float, dy: Float) {
        val layout = _binding?.playerLayout ?: return
        if (!canPanMagnified()) return
        // Land a running settle first so the drag moves the final framing.
        if (pinchSettleAnimator != null) finalizePinchSurface()
        val zoom = canonicalZoom()
        val (fitWidth, fitHeight) = PlayerMagnifyGeometry.fitSize(videoAspectRatio, layout.width, layout.height)
        magnifyPanX = PlayerMagnifyGeometry.pan(magnifyPanX, dx, fitWidth, layout.width.toFloat(), zoom)
        magnifyPanY = PlayerMagnifyGeometry.pan(magnifyPanY, dy, fitHeight, layout.height.toFloat(), zoom)
        // A renderer swap still laying out applies the new pan when it lands.
        refreshDisplayZoom()
    }

    override fun claimDoubleTapChat(): Boolean {
        if (!gestureArbiter.onDoubleTapClaimed()) return false
        // The listener cycles chat immediately after this claim. Keep its exact
        // prior state until this pointer sequence ends or a pinch takes over.
        doubleTapChatSnapshot = ChatModeSnapshot(
            isOpen = isChatOpen,
            isFloating = isFloatingChatEnabled,
            savedOpen = if (prefs.contains(C.KEY_CHAT_OPENED)) prefs.getBoolean(C.KEY_CHAT_OPENED, true) else null,
            foldDockedFloating = foldDockedFloatingChat,
        )
        return true
    }

    private fun twoFingerSpan(event: MotionEvent, pointerId1: Int, pointerId2: Int): Float {
        val index1 = event.findPointerIndex(pointerId1)
        val index2 = event.findPointerIndex(pointerId2)
        if (index1 == -1 || index2 == -1) {
            return -1f
        }
        val dx = event.getX(index1) - event.getX(index2)
        val dy = event.getY(index1) - event.getY(index2)
        return sqrt(dx * dx + dy * dy)
    }

    /** Midpoint of the pinch's two pointers relative to the player's center. */
    private fun pinchFocus(event: MotionEvent): Pair<Float, Float>? {
        val index1 = event.findPointerIndex(pinchPointerId1)
        val index2 = event.findPointerIndex(pinchPointerId2)
        if (index1 == -1 || index2 == -1) return null
        val layout = binding.playerLayout
        return (event.getX(index1) + event.getX(index2)) / 2f - layout.width / 2f to
            (event.getY(index1) + event.getY(index2)) / 2f - layout.height / 2f
    }

    private fun resetPinchTracking() {
        doubleTapChatSnapshot = null
        pinchPointerId1 = -1
        pinchPointerId2 = -1
        pinchAnchorSpan = 0f
    }

    /**
     * Display mode used to begin a pinch: the canonical persisted mode.
     */
    internal open fun effectivePinchDisplayMode(): PlayerDisplayMode {
        return displayMode
    }

    private fun beginPinch(supersededDoubleTap: Boolean, event: MotionEvent) {
        if (supersededDoubleTap) {
            // The pinch's first-finger down was consumed as the second tap of a
            // double tap. Restore the snapshot: cycling again is not an inverse
            // when floating chat adds a third mode.
            restoreDoubleTapChat()
        }
        finalizePinchSurface()
        pinchInProgress = true
        val ratio = currentFillRatio()
        val extended = extendedZoomEnabled()
        // Free zoom scales the surface, which is unreliable before API 24; Stretch
        // and near-matching shapes keep the Fit/Fill toggle unless extended zoom
        // needs the zoom controller to magnify past Fill.
        pinchZooming = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
            displayMode != PlayerDisplayMode.STRETCH &&
            (PinchZoomController.supports(ratio) || extended)
        if (pinchZooming) {
            pinchZoomBase = if (displayMode == PlayerDisplayMode.FILL) ratio else 1f
            val startMagnification = if (displayMode == PlayerDisplayMode.FILL) canonicalSurfaceScale() else 1f
            pinchZoomController.begin(
                mode = displayMode,
                zoom = displayZoom,
                maxZoom = ratio,
                magnifyCap = if (extended) PinchZoomController.magnifyCap(ratio) else ratio,
                magnification = startMagnification,
            )
            // finalizePinchSurface drew the canonical state this pinch starts from.
            pinchDrawnZoom = canonicalZoom()
            canonicalTranslation().let { (x, y) ->
                pinchTranslationX = x
                pinchTranslationY = y
            }
            pinchAnchoring = startMagnification > 1f
            pinchFocus(event)?.let { (x, y) ->
                pinchFocusX = x
                pinchFocusY = y
            }
        } else {
            pinchController.begin(effectivePinchDisplayMode())
        }
        pinchLastArmedTarget = null
        pinchFeedbackLabel = null
        pinchFeedbackLevel = null
        pinchFeedbackStart = null
        isSwipeGestureInProgress = true
        val cancelEvent = MotionEvent.obtain(event).apply { action = MotionEvent.ACTION_CANCEL }
        if (controlsVisibleAtGestureStart) {
            binding.playerControls.root.dispatchTouchEvent(cancelEvent)
        }
        controllerTapDetector?.onTouchEvent(cancelEvent)
        cancelEvent.recycle()
        // The pinch slider sits under the controls and their scrim, like the
        // seek and speed sliders, which only start while the controls are
        // hidden. Fade the controls out so the pinch reads clearly (#121).
        if (binding.playerControls.root.isVisible) {
            binding.playerControls.root.removeCallbacks(controllerHideAction)
            hideController(pinchHint = false)
        }
    }

    private fun updatePinch(event: MotionEvent) {
        if (pinchPointerId1 == -1 || pinchPointerId2 == -1 || pinchAnchorSpan <= 0f) {
            return
        }
        val span = twoFingerSpan(event, pinchPointerId1, pinchPointerId2)
        if (span <= 0f) {
            return
        }
        if (pinchZooming) {
            val (focusX, focusY) = pinchFocus(event) ?: (pinchFocusX to pinchFocusY)
            applyPinchZoom(pinchZoomController.update(span / pinchAnchorSpan), focusX, focusY)
        } else {
            pinchController.update(span / pinchAnchorSpan).forEach(::applyPinchEvent)
        }
    }

    private fun applyPinchEvent(pinchEvent: PinchDisplayModeController.Event) {
        when (pinchEvent) {
            is PinchDisplayModeController.Event.Preview -> {
                showPinchFeedback(pinchEvent.toward, pinchEvent.progress)
                applyPinchPreview(pinchEvent.from, pinchEvent.toward, pinchEvent.progress)
            }
            is PinchDisplayModeController.Event.NoPreview -> {
                showPinchFeedback(pinchEvent.from, 0f)
                // NoPreview arrives only before the gesture establishes a
                // direction, so the surface is still canonical and finalizing
                // here is harmless.
                finalizePinchSurface()
            }
            is PinchDisplayModeController.Event.Elastic -> {
                showPinchFeedback(pinchEvent.from, pinchEvent.deformation)
                applyPinchElastic(pinchEvent.from, pinchEvent.deformation)
            }
            is PinchDisplayModeController.Event.Armed -> {
                if (pinchEvent.target != pinchController.committedMode && pinchEvent.target != pinchLastArmedTarget) {
                    pinchLastArmedTarget = pinchEvent.target
                    performPinchHaptic()
                }
            }
            is PinchDisplayModeController.Event.Disarmed -> Unit
            is PinchDisplayModeController.Event.Commit -> {
                commitPinchDisplayMode(pinchEvent.mode)
                onSuccessfulPinch()
                // Show the completed bar briefly before the linger hide.
                showPinchFeedback(pinchEvent.mode, 1f)
                hidePinchFeedback()
            }
            is PinchDisplayModeController.Event.Restore -> {
                settlePinchPreview(pinchEvent.mode)
                hidePinchFeedback()
            }
            is PinchDisplayModeController.Event.Cancelled -> {
                settlePinchPreview(pinchEvent.mode)
                hidePinchFeedback()
            }
        }
    }

    /** Arming Fit or Fill and snapping free zoom to an end are detents, like a scrub's start. */
    private fun performPinchHaptic() {
        if (prefs.getBoolean(C.PLAYER_GESTURES_HAPTIC, false)) {
            try {
                PlayerGestureHaptics.perform(
                    binding.playerLayout.findViewById(R.id.gestureFeedback),
                    PlayerGestureHaptic.DETENT,
                )
            } catch (e: Exception) {
                // Haptic failure must not block gesture completion.
            }
        }
    }

    /**
     * Free zoom: the pinch's renderer stays in place and its view scale follows
     * the fingers about the center, so no resize-mode layout runs while fingers
     * are down. Once magnified past Fill, the picture point under the fingers
     * stays under them, within the picture's edges, until the pinch drops
     * below Fill.
     */
    private fun applyPinchZoom(step: PinchZoomController.Frame, focusX: Float, focusY: Float) {
        showPinchZoomFeedback(step.target, step.zoom, step.fraction, step.reachedEnd)
        if (step.reachedEnd) {
            performPinchHaptic()
            if (PlayerGestureFeedbackState.shouldFlashFillEdge(step.target, step.reachedEnd)) {
                flashPinchFillEdge()
            }
        }
        val fromZoom = pinchDrawnZoom
        val fromFocusX = pinchFocusX
        val fromFocusY = pinchFocusY
        pinchDrawnZoom = step.displayZoom
        pinchFocusX = focusX
        pinchFocusY = focusY
        when (step.target) {
            PinchZoomController.Target.MAGNIFIED -> pinchAnchoring = true
            PinchZoomController.Target.FILL -> Unit
            else -> pinchAnchoring = false
        }
        if (isPortrait || !isMaximized) {
            return
        }
        if (pinchAnchoring) {
            val layout = binding.playerLayout
            val (fitWidth, fitHeight) = PlayerMagnifyGeometry.fitSize(videoAspectRatio, layout.width, layout.height)
            val limitX = PlayerMagnifyGeometry.panLimit(fitWidth, layout.width.toFloat(), step.displayZoom)
            val limitY = PlayerMagnifyGeometry.panLimit(fitHeight, layout.height.toFloat(), step.displayZoom)
            pinchTranslationX = PlayerMagnifyGeometry.anchoredTranslation(
                pinchTranslationX, fromFocusX, focusX, fromZoom, step.displayZoom,
            ).coerceIn(-limitX, limitX)
            pinchTranslationY = PlayerMagnifyGeometry.anchoredTranslation(
                pinchTranslationY, fromFocusY, focusY, fromZoom, step.displayZoom,
            ).coerceIn(-limitY, limitY)
        } else {
            pinchTranslationX = 0f
            pinchTranslationY = 0f
        }
        cancelPinchSettle()
        binding.aspectRatioFrameLayout.resizeMode = displayMode.resizeMode
        setSurfaceScale(
            binding.aspectRatioFrameLayout,
            step.displayZoom / pinchZoomBase,
            pinchTranslationX,
            pinchTranslationY,
        )
    }

    /**
     * Keeps the released zoom: the surface settles to it in the pinch's
     * renderer, then [finalizePinchSurface] swaps to the kept mode's renderer
     * behind an equivalent scale if Fit and Fill traded places. A magnified
     * release keeps the picture point at the player's center while it
     * settles; every other release recenters.
     */
    private fun finishPinchZoom(cancelled: Boolean) {
        val result = if (cancelled) pinchZoomController.cancel() else pinchZoomController.release()
        displayMode = result.mode
        displayZoom = result.zoom
        // PiP may start mid-pinch; like leaving full screen, it ends the magnification.
        if (result.magnification > 1f && extendedZoomEnabled() && !isPortrait && isMaximized && !isInPipMode()) {
            if (!cancelled) {
                val layout = binding.playerLayout
                val (fitWidth, fitHeight) = PlayerMagnifyGeometry.fitSize(videoAspectRatio, layout.width, layout.height)
                magnifyPanX = PlayerMagnifyGeometry.panFraction(pinchTranslationX, fitWidth, pinchDrawnZoom)
                magnifyPanY = PlayerMagnifyGeometry.panFraction(pinchTranslationY, fitHeight, pinchDrawnZoom)
            }
            magnification = result.magnification
        } else {
            clearMagnification()
        }
        pinchAnchoring = false
        if (result.changed) {
            displayModeStore.saveDisplayMode(result.mode, result.zoom)
            onSuccessfulPinch()
            val zoom = if (result.target == PinchZoomController.Target.MAGNIFIED) {
                pinchZoomController.maxZoom * result.magnification
            } else {
                result.zoom
            }
            showPinchZoomFeedback(result.target, zoom, result.fraction)
        }
        hidePinchFeedback()
        if (isPortrait || !isMaximized) {
            finalizePinchSurface()
        } else {
            val (x, y) = canonicalTranslation()
            animatePinchSurface(canonicalZoom() / pinchZoomBase, x, y)
        }
    }

    /**
     * Continuous preview toward the target geometry. On API 24+ the committed
     * renderer remains unchanged while a uniform view scale interpolates to
     * the other geometry (Fit → ratio, Fill → inverse ratio). This avoids an
     * asynchronous resize-mode relayout while fingers are down. Stretch and
     * older devices step to the target renderer only once armed.
     */
    private fun applyPinchPreview(from: PlayerDisplayMode, toward: PlayerDisplayMode, progress: Float) {
        if (isPortrait || !isMaximized) {
            return
        }
        cancelPinchSettle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && from != PlayerDisplayMode.STRETCH) {
            val ratio = PlayerDisplayModePreviewer.fillToFitRatio(videoAspectRatio, binding.playerLayout.width, binding.playerLayout.height)
            val scale = PlayerDisplayModePreviewer.previewScale(from, toward, progress, ratio)
            binding.aspectRatioFrameLayout.resizeMode = from.resizeMode
            binding.aspectRatioFrameLayout.scaleX = scale
            binding.aspectRatioFrameLayout.scaleY = scale
        } else if (progress >= 1f) {
            binding.aspectRatioFrameLayout.resizeMode = toward.resizeMode
        }
    }

    /**
     * Elastic endpoint deformation for dead-direction pinches: the renderer
     * stays in the committed renderer and the view scales a restrained few
     * percent past its unit anchor, releasing through [settlePinchPreview]. Portrait,
     * non-maximized, and pre-N surfaces keep pill-only feedback (SurfaceView
     * transforms are unreliable before API 24).
     */
    private fun applyPinchElastic(from: PlayerDisplayMode, deformation: Float) {
        if (isPortrait || !isMaximized) {
            return
        }
        cancelPinchSettle()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val scale = PlayerDisplayModePreviewer.elasticScale(from, deformation)
            binding.aspectRatioFrameLayout.resizeMode = from.resizeMode
            binding.aspectRatioFrameLayout.scaleX = scale
            binding.aspectRatioFrameLayout.scaleY = scale
        }
    }

    private fun cancelPinchSettle() {
        pinchSettleAnimator?.cancel()
        pinchSettleAnimator = null
    }

    /**
     * Single owner of canonical surface geometry: cancels any running settle
     * and applies the committed display mode's canonical resize mode, scale
     * and pan (unit and centered, a kept zoom with Fit, or a magnified Fill
     * with its pan). Every path that interrupts pinch
     * state (new pinch, mode selection, minimize/restore, orientation or PiP
     * mode changes, view destruction) must run through here so a partially transformed surface
     * can never survive; a cancelled settle finalizes through the animator's
     * end action, which simply re-enters this function.
     */
    private fun finalizePinchSurface() {
        val generation = ++pinchCommitGeneration
        cancelPinchSettle()
        val frame = _binding?.aspectRatioFrameLayout ?: return
        if (isPortrait || !isMaximized) {
            setSurfaceScale(frame, 1f)
            return
        }
        if (frame.resizeMode == displayMode.resizeMode) {
            applyCanonicalSurface(frame)
            return
        }
        // The current scale already shows the target geometry in the old
        // renderer (an armed commit or a settled zoom); keep it until the new
        // renderer has laid out, then normalize before draw. A pan is the same
        // in either renderer.
        frame.resizeMode = displayMode.resizeMode
        frame.doOnLayout {
            if (_binding?.aspectRatioFrameLayout === frame && pinchCommitGeneration == generation) {
                applyCanonicalSurface(frame)
            }
        }
    }

    /**
     * Neutral release: animate back toward the committed geometry instead of
     * snapping. Fit and Fill previews remain in their committed renderer, so
     * both settle to unit scale without a resize-mode handoff. Surfaces already
     * at unit scale finalize immediately. Stretch is not on the uniform
     * Fit/Fill continuum and pre-N previews step rather than scale, so both
     * fall back to an immediate canonical finalize.
     */
    private fun settlePinchPreview(committed: PlayerDisplayMode) {
        val frame = _binding?.aspectRatioFrameLayout ?: return
        if (isPortrait || !isMaximized ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.N ||
            committed == PlayerDisplayMode.STRETCH
        ) {
            finalizePinchSurface()
            return
        }
        frame.resizeMode = committed.resizeMode
        animatePinchSurface(1f)
    }

    /** Animates the surface to [targetScale] and pan in its current renderer, then finalizes. */
    private fun animatePinchSurface(targetScale: Float, targetTranslationX: Float = 0f, targetTranslationY: Float = 0f) {
        val frame = _binding?.aspectRatioFrameLayout ?: return
        if (frame.scaleX <= 0f || (
                abs(frame.scaleX - targetScale) < PINCH_SETTLE_EPSILON &&
                    abs(frame.translationX - targetTranslationX) < 1f &&
                    abs(frame.translationY - targetTranslationY) < 1f
                )
        ) {
            finalizePinchSurface()
            return
        }
        cancelPinchSettle()
        pinchSettleAnimator = frame.animate()
            .scaleX(targetScale)
            .scaleY(targetScale)
            .translationX(targetTranslationX)
            .translationY(targetTranslationY)
            .setDuration(PINCH_SETTLE_MS)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .withEndAction {
                pinchSettleAnimator = null
                finalizePinchSurface()
            }
            .also { it.start() }
    }

    private fun showPinchFeedback(target: PlayerDisplayMode, progress: Float) {
        val targetLabel = getString(
            when (target) {
                PlayerDisplayMode.FIT -> R.string.display_mode_fit
                PlayerDisplayMode.FILL -> R.string.display_mode_fill
                PlayerDisplayMode.STRETCH -> R.string.display_mode_stretch
            }
        )
        presentPinchFeedback(targetLabel) { surfaceClass, style ->
            PlayerGestureFeedbackState.pinchPresentation(
                surfaceClass = surfaceClass,
                progress = progress,
                toward = target,
                targetLabel = targetLabel,
                style = style,
            )
        }
    }

    private fun showPinchZoomFeedback(target: PinchZoomController.Target, zoom: Float, fraction: Float, reachedEnd: Boolean = false) {
        // The slider or number shows just the percent between Fit and Fill;
        // the description keeps the "Zoom" name.
        val (label, description) = when (target) {
            PinchZoomController.Target.FIT -> getString(R.string.display_mode_fit).let { it to it }
            PinchZoomController.Target.FILL -> getString(R.string.display_mode_fill).let { it to it }
            PinchZoomController.Target.ZOOM, PinchZoomController.Target.MAGNIFIED -> {
                val percent = PlayerGestureFeedbackState.zoomPercent(zoom)
                "%d%%".format(percent) to getString(R.string.display_mode_zoom, percent)
            }
        }
        val start = pinchFeedbackStart ?: fraction.also { pinchFeedbackStart = it }
        val level = (fraction.coerceIn(0f, 1f) * 100).roundToInt()
        val shouldWrite = reachedEnd || PlayerGestureFeedbackState.shouldUpdatePinchFeedback(
            lastLabel = pinchFeedbackLabel,
            lastLevel = pinchFeedbackLevel,
            label = label,
            level = level,
            reachedEnd = false,
        )
        if (!shouldWrite) {
            // Skip the view write, but keep the shared hide timer alive so the
            // pill cannot fade mid-pinch while throttled.
            binding.playerLayout.findViewById<View>(R.id.gestureFeedback)?.let { feedback ->
                feedback.removeCallbacks(hideGestureRunnable)
                feedback.postDelayed(hideGestureRunnable, PINCH_FEEDBACK_LINGER_MS + PlayerSurfacePolicy.FEEDBACK_HOLD_MS)
            }
            return
        }
        pinchFeedbackLabel = label
        pinchFeedbackLevel = level
        presentPinchFeedback(description) { surfaceClass, style ->
            PlayerGestureFeedbackState.pinchZoomPresentation(surfaceClass, fraction, label, start, style)
        }
    }

    /**
     * Subtle YouTube-style white edge rectangle when free zoom sticks to Fill.
     * Fades smoothly; reduced motion shows only a brief static frame so the
     * overlay never lingers or intercepts touches.
     */
    private fun flashPinchFillEdge() {
        val edge = _binding?.playerLayout?.findViewById<View>(R.id.pinchFillEdge) ?: return
        pinchFillEdgeAnimator?.cancel()
        pinchFillEdgeAnimator = null
        edge.animate().cancel()
        val reducedMotion = Settings.Global.getFloat(
            requireContext().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
        edge.visibility = View.VISIBLE
        edge.alpha = PINCH_FILL_EDGE_ALPHA
        if (reducedMotion) {
            edge.post {
                if (_binding?.playerLayout?.findViewById<View>(R.id.pinchFillEdge) === edge) {
                    edge.visibility = View.GONE
                    edge.alpha = 0f
                }
            }
            return
        }
        pinchFillEdgeAnimator = edge.animate()
            .alpha(0f)
            .setDuration(PINCH_FILL_EDGE_MS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                pinchFillEdgeAnimator = null
                if (_binding?.playerLayout?.findViewById<View>(R.id.pinchFillEdge) === edge) {
                    edge.visibility = View.GONE
                    edge.alpha = 0f
                }
            }
            .also { it.start() }
    }

    private fun presentPinchFeedback(
        label: String,
        presentation: (PlayerSurfaceClass, PlayerGestureFeedbackStyle) -> PlayerGestureFeedbackPresentation,
    ) {
        val feedback = binding.playerLayout.findViewById<View>(R.id.gestureFeedback) ?: return
        PlayerSurfacePolicy.presentFeedback(
            context = requireContext(),
            feedbackRoot = feedback,
            kind = PlayerGestureFeedbackKind.PINCH,
            surfaceWidthPx = binding.playerLayout.width,
            surfaceHeightPx = binding.playerLayout.height,
            presentation = presentation(
                PlayerSurfacePolicy.classify(binding.playerLayout.width, resources.displayMetrics.density),
                PlayerGestureFeedbackStyle.fromPref(prefs.getString(C.PLAYER_GESTURE_FEEDBACK_STYLE, null)),
            ),
            iconRes = R.drawable.baseline_aspect_ratio_black_24,
            a11yText = getString(R.string.gesture_feedback_pinch) + " \u00B7 " + label,
            hideRunnable = hideGestureRunnable,
        )
    }

    private fun hidePinchFeedback() {
        // Reset the skip state so the next pinch starts with a fresh write.
        pinchFeedbackLabel = null
        pinchFeedbackLevel = null
        pinchFeedbackStart = null
        binding.playerLayout.findViewById<View>(R.id.gestureFeedback)?.let { feedback ->
            feedback.removeCallbacks(hideGestureRunnable)
            feedback.postDelayed(hideGestureRunnable, PINCH_FEEDBACK_LINGER_MS)
        }
    }

    /**
     * One-time gesture guide on the first eligible non-portrait maximized
     * playback; a versioned preference records dismissal.
     */
    fun maybeShowGestureGuide() {
        if (context?.isTelevision() == true) return
        if (isPortrait || !isMaximized || gestureGuideShownThisSession) return
        // PiP reports a landscape configuration, but the guide would cover the small window.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) return
        if (activePlayerPopup != null) return
        if (childFragmentManager.findFragmentByTag("closeOnPip") != null) return
        if (PlayerGestureEducationState.shouldShowGuide(prefs.getInt(C.PLAYER_GESTURE_GUIDE_VERSION, 0))) {
            showGestureGuide()
        }
    }

    fun showGestureGuide(contextOverride: PlayerGestureGuideContext? = null) {
        val guideContext = contextOverride ?: if (videoType == STREAM) {
            PlayerGestureGuideContext.LIVE
        } else {
            PlayerGestureGuideContext.SEEKABLE
        }
        gestureGuideShownThisSession = true
        PlayerGestureGuideDialog.newInstance(guideContext).show(childFragmentManager, "closeOnPip")
    }

    fun onGestureGuideDismissed() {
        // The pinch hint becomes eligible in a later playback session; state
        // lives in preferences, nothing else to do here.
    }

    /**
     * Contextual pinch hint: shown at most once, only after the guide was
     * dismissed in an earlier session, and suppressed forever once a pinch
     * successfully changed the display mode. Never appears above a modal
     * player surface.
     */
    private fun maybeShowPinchHint() {
        if (context?.isTelevision() == true) return
        if (isPortrait || !isMaximized) return
        if (activePlayerPopup != null) return
        if (childFragmentManager.findFragmentByTag("closeOnPip") != null) return
        if (!PlayerGestureEducationState.shouldShowPinchHint(
                guideStoredVersion = prefs.getInt(C.PLAYER_GESTURE_GUIDE_VERSION, 0),
                pinchHintShown = prefs.getBoolean(C.PLAYER_PINCH_HINT_SHOWN, false),
                pinchUsed = prefs.getBoolean(C.PLAYER_PINCH_USED, false),
                guideShownThisSession = gestureGuideShownThisSession,
            )
        ) {
            return
        }
        prefs.edit { putBoolean(C.PLAYER_PINCH_HINT_SHOWN, true) }
        val feedback = binding.playerLayout.findViewById<View>(R.id.gestureFeedback) ?: return
        PlayerSurfacePolicy.presentFeedback(
            context = requireContext(),
            feedbackRoot = feedback,
            kind = PlayerGestureFeedbackKind.PINCH,
            surfaceWidthPx = binding.playerLayout.width,
            surfaceHeightPx = binding.playerLayout.height,
            presentation = PlayerGestureFeedbackState.presentation(
                kind = PlayerGestureFeedbackKind.PINCH,
                surfaceClass = PlayerSurfacePolicy.classify(binding.playerLayout.width, resources.displayMetrics.density),
                text = getString(R.string.pinch_hint),
            ),
            iconRes = R.drawable.baseline_aspect_ratio_black_24,
            a11yText = getString(R.string.pinch_hint),
            hideRunnable = hideGestureRunnable,
            holdMs = PINCH_HINT_LINGER_MS,
        )
    }

    private fun onSuccessfulPinch() {
        if (!prefs.getBoolean(C.PLAYER_PINCH_USED, false)) {
            prefs.edit { putBoolean(C.PLAYER_PINCH_USED, true) }
        }
    }

    private fun finishPinch(cancelled: Boolean) {
        if (!pinchInProgress) return
        pinchInProgress = false
        if (pinchZooming) {
            pinchZooming = false
            finishPinchZoom(cancelled)
        } else {
            val terminal = if (cancelled) pinchController.cancel() else pinchController.release()
            applyPinchEvent(terminal)
        }
        pinchLastArmedTarget = null
        isSwipeGestureInProgress = false
    }
    
    private fun restoreBrightness() {
        brightnessState.consumeRestoreBrightness()?.let { originalBrightness ->
            val lp = requireActivity().window.attributes
            lp.screenBrightness = originalBrightness
            requireActivity().window.attributes = lp
        }
    }
}
