package com.github.andreyasadchy.xtra.ui.main

import android.app.ActivityOptions
import android.app.PictureInPictureParams
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Rect
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.Menu
import android.view.KeyEvent
import android.view.View
import android.view.ViewStub
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.content.res.use
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.FragmentTransaction
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withStarted
import androidx.lifecycle.withResumed
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.ActivityMainBinding
import com.github.andreyasadchy.xtra.model.ui.Clip
import com.github.andreyasadchy.xtra.model.ui.OfflineVideo
import com.github.andreyasadchy.xtra.model.ui.Stream
import com.github.andreyasadchy.xtra.model.ui.UpdateInfo
import com.github.andreyasadchy.xtra.model.ui.Video
import com.github.andreyasadchy.xtra.ui.channel.ChannelPagerFragmentDirections
import com.github.andreyasadchy.xtra.ui.common.IntegrityDialog
import com.github.andreyasadchy.xtra.ui.common.FragmentHost
import com.github.andreyasadchy.xtra.ui.common.Scrollable
import com.github.andreyasadchy.xtra.ui.common.UpdateAvailableDialog
import com.github.andreyasadchy.xtra.ui.common.UpdateDialogController
import com.github.andreyasadchy.xtra.ui.game.GameMediaFragmentDirections
import com.github.andreyasadchy.xtra.ui.game.GamePagerFragmentDirections
import com.github.andreyasadchy.xtra.ui.games.GamesFragmentDirections
import com.github.andreyasadchy.xtra.ui.login.LoginActivity
import com.github.andreyasadchy.xtra.ui.player.LiveRewind
import com.github.andreyasadchy.xtra.ui.player.PreparedLiveRewind
import com.github.andreyasadchy.xtra.ui.player.ExoPlayerFragment
import com.github.andreyasadchy.xtra.ui.player.Media3Fragment
import com.github.andreyasadchy.xtra.ui.player.MediaPlayerFragment
import com.github.andreyasadchy.xtra.ui.player.PlayerQualityNetworkProfile
import com.github.andreyasadchy.xtra.ui.player.PlayerFragment
import com.github.andreyasadchy.xtra.ui.player.PlaybackSessionOwner
import com.github.andreyasadchy.xtra.ui.player.CastSdk
import com.github.andreyasadchy.xtra.ui.player.CastStrip
import com.github.andreyasadchy.xtra.ui.team.TeamFragmentDirections
import com.github.andreyasadchy.xtra.ui.top.TopStreamsFragmentDirections
import com.github.andreyasadchy.xtra.util.BuildFeatures
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.UpdateUtils
import com.github.andreyasadchy.xtra.util.applyRestingOrientation
import com.github.andreyasadchy.xtra.util.applyTheme
import com.github.andreyasadchy.xtra.util.applyTvFocusOutline
import com.github.andreyasadchy.xtra.util.isTelevision
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.restingOrientation
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.github.andreyasadchy.xtra.util.update.UpdateHost
import com.google.android.material.color.MaterialColors
import com.google.android.material.navigation.NavigationBarView
import dagger.hilt.android.AndroidEntryPoint
import java.util.Timer
import java.util.concurrent.TimeUnit
import kotlin.concurrent.schedule
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    companion object {
        const val KEY_VIDEO = "video"

        const val INTENT_LIVE_NOTIFICATION = "com.github.andreyasadchy.xtra.LIVE_NOTIFICATION"
        const val INTENT_OPEN_DOWNLOADS_TAB = "com.github.andreyasadchy.xtra.OPEN_DOWNLOADS_TAB"
        const val INTENT_OPEN_DOWNLOADED_VIDEO = "com.github.andreyasadchy.xtra.OPEN_DOWNLOADED_VIDEO"
        const val INTENT_OPEN_PLAYER = "com.github.andreyasadchy.xtra.OPEN_PLAYER"
        const val INTENT_START_AUDIO_ONLY = "com.github.andreyasadchy.xtra.START_AUDIO_ONLY"
        const val INTENT_PLAY_PAUSE_PLAYER = "com.github.andreyasadchy.xtra.PLAY_PAUSE_PLAYER"
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var castStrip: CastStrip
    private val viewModel: MainViewModel by viewModels()
    private lateinit var navController: NavController
    private var tvNavigation: TvNavigationFocus? = null
    private var tvContinueWatching: TvContinueWatching? = null
    private val tvNavigationBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            tvNavigation?.focusNavigation()
            updateTvNavigationBack()
        }
    }
    var playerFragment: PlayerFragment? = null
        private set
    private val navigationBounds = Rect()
    private val miniPlayerBounds = Rect()
    private val miniPlayerListSpace by lazy { MiniPlayerListSpace(binding.navHostFragment) }
    private val miniPlayerClearanceListener = ViewTreeObserver.OnPreDrawListener {
        val player = playerFragment
        if (player?.hasMiniPlayerPositionTransition() == true) return@OnPreDrawListener true
        val host = binding.navHostFragment
        val clearance = if (player?.getSettledMiniPlayerBounds(miniPlayerBounds) == true &&
            host.getGlobalVisibleRect(navigationBounds)
        ) {
            if (!binding.navBarContainer.isVisible) {
                navigationBounds.bottom -= ViewCompat.getRootWindowInsets(host)
                    ?.getInsets(WindowInsetsCompat.Type.systemBars())?.bottom ?: 0
            }
            miniPlayerBottomClearance(navigationBounds, miniPlayerBounds, (30 * resources.displayMetrics.density).toInt())
        } else 0
        miniPlayerListSpace.update(clearance)
        true
    }
    private var lastPlaybackNetworkProfile: PlayerQualityNetworkProfile? = null
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            lifecycleScope.launch {
                viewModel.checkNetworkStatus.value = true
                updatePlaybackNetworkProfile()
            }
        }

        override fun onLost(network: Network) {
            lifecycleScope.launch {
                viewModel.checkNetworkStatus.value = true
                updatePlaybackNetworkProfile()
            }
        }
        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            lifecycleScope.launch {
                // onAvailable can precede validation; chat and other fragments need the later result.
                viewModel.checkNetworkStatus.value = true
                updatePlaybackNetworkProfile()
            }
        }
    }
    private fun updatePlaybackNetworkProfile() {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return
        val profile = PlayerQualityNetworkProfile.from(capabilities)
        val previous = lastPlaybackNetworkProfile
        lastPlaybackNetworkProfile = profile
        if (previous != null && previous != profile) playerFragment?.reapplyNetworkDefaultQuality(profile)
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                INTENT_START_AUDIO_ONLY -> {
                    if (playerFragment?.startAudioOnly() != false) moveTaskToBack(false)
                }
                INTENT_PLAY_PAUSE_PLAYER -> {
                    playerFragment?.playPause()
                }
            }
        }
    }
    private lateinit var prefs: SharedPreferences
    var settingsResultLauncher: ActivityResultLauncher<Intent>? = null
    var loginResultLauncher: ActivityResultLauncher<Intent>? = null
    var logoutResultLauncher: ActivityResultLauncher<Intent>? = null
    var reauthorizeResultLauncher: ActivityResultLauncher<Intent>? = null

    //Lifecycle methods

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = prefs()
        migrateSettings()
        if (tokenPrefs().getLong(C.UPDATE_LAST_CHECKED, 0) <= 0L) {
            tokenPrefs().edit {
                putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.integrity.collectLatest {
                    if (it != null &&
                        it != "done" &&
                        prefs.getBoolean(C.ENABLE_INTEGRITY, false) &&
                        prefs.getBoolean(C.USE_WEBVIEW_INTEGRITY, true)
                    ) {
                        IntegrityDialog.show(supportFragmentManager, it)
                        viewModel.integrity.value = "done"
                    }
                }
            }
        }
        applyTheme()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.viewTreeObserver.addOnPreDrawListener(miniPlayerClearanceListener)
        castStrip = CastSdk.createStrip(this, binding.castStrip)
        UpdateDialogController(this, viewModel.updater, UpdateHost.MAIN)
        setNavBarColor(resources.configuration.orientation == Configuration.ORIENTATION_PORTRAIT)
        val ignoreCutouts = prefs.getBoolean(C.UI_DRAW_BEHIND_CUTOUTS, false)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = if (ignoreCutouts) {
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            } else {
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime() or WindowInsetsCompat.Type.displayCutout())
            }
            binding.navHostFragment.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = insets.left
                rightMargin = insets.right
            }
            binding.navBarContainer.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = insets.left
                rightMargin = insets.right
            }
            // The Cast strip (or its stub until it inflates) sits on the navigation bar, or on
            // the screen's bottom edge when every tab is hidden.
            binding.root.findViewById<View>(R.id.castStrip)?.let { strip ->
                strip.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    leftMargin = insets.left
                    rightMargin = insets.right
                }
                // System bars only: like the navigation bar, the strip stays behind the keyboard.
                if (strip !is ViewStub) strip.updatePadding(bottom = if (binding.navBarContainer.isVisible) 0 else
                    windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            }
            windowInsets
        }
        settingsResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                recreate()
            }
        }
        loginResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                restartActivity()
            }
        }
        logoutResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            restartActivity()
        }
        reauthorizeResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            // Reauthorizing the same account swaps its token in place, so playback and the UI carry on.
            if (result.resultCode == RESULT_OK && result.data?.getBooleanExtra(LoginActivity.EXTRA_ACCOUNT_CHANGED, false) == true) {
                restartActivity()
            }
        }

        var initialized = savedInstanceState != null
        initNavigation()
        if (isTelevision()) initTvNavigation()
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        if (!initialized) {
            val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
            val isNetworkAvailable = networkCapabilities != null
                    && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (!isNetworkAvailable) {
                initialized = true
                Toast.makeText(this, R.string.no_connection, Toast.LENGTH_SHORT).show()
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.checkNetworkStatus.collectLatest {
                    if (it) {
                        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                        val networkCapabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
                        val isNetworkAvailable = networkCapabilities != null
                                && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                                && networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        if (viewModel.isNetworkAvailable.value != isNetworkAvailable) {
                            viewModel.isNetworkAvailable.value = isNetworkAvailable
                            if (initialized) {
                                Toast.makeText(this@MainActivity, if (isNetworkAvailable) R.string.connection_restored else R.string.no_connection, Toast.LENGTH_SHORT).show()
                            } else {
                                initialized = true
                            }
                            if (isNetworkAvailable) {
                                viewModel.revokePendingTokens(prefs.getString(C.NETWORK_LIBRARY, "OkHttp"), tokenPrefs())
                                if (!TwitchApiHelper.checkedValidation && prefs.getBoolean(C.VALIDATE_TOKENS, true)) {
                                    viewModel.validate(
                                        prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                        TwitchApiHelper.getGQLHeaders(this@MainActivity, true),
                                        prefs.getString(C.GQL_CLIENT_ID_WEB, "kimne78kx3ncx6brgo4mv6wki5h1ko"),
                                        tokenPrefs().getString(C.GQL_TOKEN_WEB, null)?.takeIf { it.isNotBlank() }?.let { TwitchApiHelper.addTokenPrefixGQL(it) },
                                        TwitchApiHelper.getHelixHeaders(this@MainActivity),
                                        this@MainActivity.tokenPrefs().getString(C.USER_ID, null),
                                        this@MainActivity.tokenPrefs().getString(C.USERNAME, null),
                                        this@MainActivity
                                    )
                                }
                                if (!TwitchApiHelper.checkedUpdates && BuildFeatures.selfUpdater &&
                                    prefs.getBoolean(C.UPDATE_CHECK_ENABLED, false) &&
                                    (prefs.getString(C.UPDATE_CHECK_FREQUENCY, "7")?.toIntOrNull() ?: 7) * 86400000 + tokenPrefs().getLong(C.UPDATE_LAST_CHECKED, 0) < System.currentTimeMillis()
                                ) {
                                    viewModel.checkUpdates(
                                        prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                        UpdateUtils.resolveReleaseApiUrl(prefs.getString(C.UPDATE_URL, null))
                                    )
                                }
                            }
                        }
                        viewModel.checkNetworkStatus.value = false
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.updateChecks.state.collectLatest { result ->
                    if (result != null && viewModel.updateChecks.consume(result)) {
                        result.value?.let(::showUpdateDialog)
                    }
                }
            }
        }
        connectivityManager.registerNetworkCallback(
            NetworkRequest.Builder().apply {
                addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            }.build(), networkCallback
        )
        ContextCompat.registerReceiver(
            this,
            pipActionReceiver,
            IntentFilter().apply {
                addAction(INTENT_START_AUDIO_ONLY)
                addAction(INTENT_PLAY_PAUSE_PLAYER)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        restorePlayerFragment()
        handleIntent(intent)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.video.collectLatest { pair ->
                    if (pair != null) {
                        val video = pair.first
                        val offset = pair.second
                        if (video != null && !video.id.isNullOrBlank()) {
                            playerFragment?.let {
                                it.minimize()
                                closePlayer(it)
                            }
                            startVideo(video, offset)
                        }
                        viewModel.video.value = null
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.clip.collectLatest { clip ->
                    if (clip != null) {
                        if (!clip.id.isNullOrBlank()) {
                            startClip(clip)
                        }
                        viewModel.clip.value = null
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.watchClip.collectLatest { result ->
                    if (result != null) {
                        viewModel.takeWatchClip(result)?.let { startClip(it) }
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.user.collectLatest { user ->
                    if (user != null) {
                        if (!user.id.isNullOrBlank() || !user.login.isNullOrBlank()) {
                            playerFragment?.minimize()
                            navController.navigate(
                                ChannelPagerFragmentDirections.actionGlobalChannelPagerFragment(
                                    channelId = user.id,
                                    channelLogin = user.login,
                                    channelName = user.name,
                                    channelImage = user.profileImage,
                                )
                            )
                        }
                        viewModel.user.value = null
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.game.collectLatest { pair ->
                    if (pair != null) {
                        val game = pair.first
                        val tag = pair.second
                        if (game != null) {
                            playerFragment?.minimize()
                            navController.navigate(
                                if (prefs.getBoolean(C.UI_GAMEPAGER, true)) {
                                    GamePagerFragmentDirections.actionGlobalGamePagerFragment(
                                        gameId = game.id,
                                        gameSlug = game.slug,
                                        gameName = game.name,
                                        boxArt = game.boxArt,
                                        tags = tag?.let { arrayOf(it) },
                                    )
                                } else {
                                    GameMediaFragmentDirections.actionGlobalGameMediaFragment(
                                        gameId = game.id,
                                        gameSlug = game.slug,
                                        gameName = game.name,
                                        boxArt = game.boxArt,
                                        tags = tag?.let { arrayOf(it) },
                                    )
                                }
                            )
                        }
                        viewModel.game.value = null
                    }
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.tag.collectLatest { tag ->
                    if (tag != null) {
                        playerFragment?.minimize()
                        navController.navigate(
                            GamesFragmentDirections.actionGlobalGamesFragment(
                                tags = arrayOf(tag)
                            )
                        )
                        viewModel.tag.value = null
                    }
                }
            }
        }
        if (prefs.getBoolean(C.LIVE_NOTIFICATIONS_ENABLED, false)) {
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "live_notifications",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<LiveNotificationWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(
                        Constraints.Builder()
                            .setRequiredNetworkType(NetworkType.CONNECTED)
                            .build()
                    )
                    .build()
            )
        }
    }

    private fun setNavBarColor(isPortrait: Boolean) {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                window.isNavigationBarContrastEnforced = !isPortrait || !binding.navBarContainer.isVisible
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                @Suppress("DEPRECATION")
                window.navigationBarColor = if (isPortrait && binding.navBarContainer.isVisible) {
                    Color.TRANSPARENT
                } else {
                    val isLightTheme = obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.isLightTheme)).use {
                        it.getBoolean(0, false)
                    }
                    ContextCompat.getColor(this, if (!isLightTheme) R.color.darkScrim else R.color.lightScrim)
                }
            }
            else -> {
                val isLightTheme = obtainStyledAttributes(intArrayOf(androidx.appcompat.R.attr.isLightTheme)).use {
                    it.getBoolean(0, false)
                }
                @Suppress("DEPRECATION")
                if (!isLightTheme) {
                    window.navigationBarColor = if (isPortrait && binding.navBarContainer.isVisible) {
                        Color.TRANSPARENT
                    } else {
                        ContextCompat.getColor(this, R.color.darkScrim)
                    }
                }
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        setNavBarColor(newConfig.orientation == Configuration.ORIENTATION_PORTRAIT)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isTelevision()) {
            if (playerFragment?.dispatchTvKeyEvent(event) == true) return true
            updateTvNavigationBack()
        }
        return super.dispatchKeyEvent(event)
    }

    private fun activeNavigationView(): NavigationBarView =
        if (isTelevision()) binding.navRail else binding.navBar

    private fun initTvNavigation() {
        val navView = activeNavigationView()
        val host = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        fun screen() = host.childFragmentManager.primaryNavigationFragment
        tvNavigation = TvNavigationFocus(
            navView,
            contentRoot = {
                val fragment = screen()?.takeIf { it.view != null }
                (fragment as? FragmentHost)?.currentFragment?.view ?: fragment?.view
            },
            fallbackRoot = { screen()?.view?.findViewById<View>(R.id.appBar) },
        ).also { navigation ->
            if (binding.tvNavRailContainer.isVisible) {
                tvContinueWatching = TvContinueWatching(
                    navigation, lifecycleScope, tokenPrefs(), prefs,
                    canOpen = { playerFragment == null && !supportFragmentManager.isStateSaved && !isFinishing },
                    fetch = viewModel::fetchTvVideo,
                    open = ::startTvResume,
                ).also { lifecycle.addObserver(it) }
            }
            navView.post {
                navigation.prepareContent()
                navigation.install()
                if (playerFragment?.isMaximized != true) navigation.focusNavigation()
            }
        }
        onBackPressedDispatcher.addCallback(this, tvNavigationBack)
        binding.root.viewTreeObserver.addOnGlobalFocusChangeListener { _, focused ->
            focused?.applyTvFocusOutline()
            tvNavigation?.rememberContentFocus(focused)
            updateTvNavigationBack()
        }
        navController.addOnDestinationChangedListener { _, _, _ ->
            binding.root.post {
                tvNavigation?.prepareContent()
                updateTvNavigationBack()
            }
        }
    }

    private fun updateTvNavigationBack() {
        val navigation = tvNavigation ?: return
        val navView = activeNavigationView()
        val atRoot = navController.currentDestination?.id?.let {
            navView.menu.findItem(it)?.isVisible == true
        } == true
        val keyboardVisible = ViewCompat.getRootWindowInsets(binding.root)
            ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        tvNavigationBack.isEnabled = (atRoot || navigation.isResumeFocused()) && navView.isVisible &&
            !navigation.isNavigationFocused() && playerFragment?.isMaximized != true && !keyboardVisible
    }

    override fun onResume() {
        super.onResume()
        applyRestingOrientation()
        restorePlayerFragment()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) playerFragment?.onHostWindowFocusChanged(true)
    }

    override fun onDestroy() {
        binding.root.viewTreeObserver.removeOnPreDrawListener(miniPlayerClearanceListener)
        val connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager.unregisterNetworkCallback(networkCallback)
        unregisterReceiver(pipActionReceiver)
        if (isFinishing) {
            playerFragment?.closeOnExit(prefs().getBoolean(C.PLAYER_CAST_KEEP_ON_EXIT, false))
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun restartActivity() {
        finish()
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            },
            ActivityOptions.makeCustomAnimation(this, 0, 0).toBundle()
        )
    }

    private fun showUpdateDialog(updateInfo: UpdateInfo) {
        UpdateAvailableDialog.show(
            context = this,
            inflater = layoutInflater,
            updateInfo = updateInfo,
            onDownload = {
                if (prefs.getBoolean(C.UPDATE_USE_BROWSER, false)) {
                    openUpdateUrl(updateInfo.downloadUrl, markChecked = true)
                } else {
                    tokenPrefs().edit {
                        putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                    }
                    showUpdateDownloadDialog(updateInfo.downloadUrl)
                }
            },
            onLater = {
                tokenPrefs().edit {
                    putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                }
            },
            onGithub = { url -> openUpdateUrl(url, markChecked = false) }
        )
    }

    private fun showUpdateDownloadDialog(downloadUrl: String) {
        viewModel.downloadUpdate(prefs.getString(C.NETWORK_LIBRARY, "OkHttp"), downloadUrl)
    }

    private fun openUpdateUrl(url: String, markChecked: Boolean) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
            }
            startActivity(intent)
            if (markChecked) {
                tokenPrefs().edit {
                    putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                }
            }
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_browser_found, Toast.LENGTH_LONG).show()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            prefs.getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true) &&
            playerFragment?.canEnterPictureInPicture() == true
        ) {
            try {
                enterPictureInPictureMode(PictureInPictureParams.Builder().build())
            } catch (e: IllegalStateException) {
                //device doesn't support PIP
            }
        }
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val url = intent.data?.toString()
                if (url != null) {
                    when {
                        url.contains("twitch.tv/videos/") -> {
                            parseVideoLink(url)?.let { link ->
                                viewModel.loadVideo(
                                    link.id,
                                    link.offsetMs,
                                    prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    TwitchApiHelper.getGQLHeaders(this),
                                    TwitchApiHelper.getHelixHeaders(this),
                                    prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        url.contains("/clip/") || url.contains("clips.twitch.tv/") -> {
                            // One call for both link shapes: the clips.twitch.tv branch once passed the headers swapped.
                            val id = clipLinkId(url)
                            if (!id.isNullOrBlank()) {
                                viewModel.loadClip(
                                    clipId = id,
                                    networkLibrary = prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    gqlHeaders = TwitchApiHelper.getGQLHeaders(this),
                                    helixHeaders = TwitchApiHelper.getHelixHeaders(this),
                                    enableIntegrity = prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        url.contains("twitch.tv/directory/category/") -> {
                            val slug = url.substringAfter("twitch.tv/directory/category/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            val tag = url.substringAfter("?tl=", "").takeIf { it.isNotBlank() }?.substringBefore("&")
                            if (!slug.isNullOrBlank()) {
                                viewModel.loadGame(
                                    gameSlug = slug,
                                    tag = tag?.let { Uri.decode(it) },
                                    networkLibrary = prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    gqlHeaders = TwitchApiHelper.getGQLHeaders(this),
                                    helixHeaders = TwitchApiHelper.getHelixHeaders(this),
                                    enableIntegrity = prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        url.contains("twitch.tv/directory/game/") -> {
                            val name = url.substringAfter("twitch.tv/directory/game/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            val tag = url.substringAfter("?tl=", "").takeIf { it.isNotBlank() }?.substringBefore("&")
                            if (!name.isNullOrBlank()) {
                                viewModel.loadGame(
                                    gameName = Uri.decode(name),
                                    tag = tag?.let { Uri.decode(it) },
                                    networkLibrary = prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    gqlHeaders = TwitchApiHelper.getGQLHeaders(this),
                                    helixHeaders = TwitchApiHelper.getHelixHeaders(this),
                                    enableIntegrity = prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        url.contains("twitch.tv/directory/all/tags/") -> {
                            val tag = url.substringAfter("twitch.tv/directory/all/tags/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            if (!tag.isNullOrBlank()) {
                                playerFragment?.minimize()
                                navController.navigate(
                                    TopStreamsFragmentDirections.actionGlobalTopFragment(
                                        tags = arrayOf(Uri.decode(tag))
                                    )
                                )
                            }
                        }
                        url.contains("twitch.tv/directory/all") -> {
                            playerFragment?.minimize()
                            navController.navigate(
                                TopStreamsFragmentDirections.actionGlobalTopFragment()
                            )
                        }
                        url.contains("twitch.tv/directory/tags/") -> {
                            val tagId = url.substringAfter("twitch.tv/directory/tags/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            if (!tagId.isNullOrBlank()) {
                                viewModel.loadTag(
                                    tagId,
                                    prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    TwitchApiHelper.getGQLHeaders(this),
                                    prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                        url.contains("twitch.tv/directory") -> {
                            playerFragment?.minimize()
                            navController.navigate(
                                GamesFragmentDirections.actionGlobalGamesFragment()
                            )
                        }
                        url.contains("twitch.tv/team/") -> {
                            val teamName = url.substringAfter("twitch.tv/team/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            if (!teamName.isNullOrBlank()) {
                                playerFragment?.minimize()
                                navController.navigate(
                                    TeamFragmentDirections.actionGlobalTeamFragment(
                                        teamName = Uri.decode(teamName)
                                    )
                                )
                            }
                        }
                        else -> {
                            val login = url.substringAfter("twitch.tv/").takeIf { it.isNotBlank() }?.let { it.substringBefore("?", it.substringBefore("/")) }
                            if (!login.isNullOrBlank()) {
                                viewModel.loadUser(
                                    login,
                                    prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
                                    TwitchApiHelper.getGQLHeaders(this),
                                    TwitchApiHelper.getHelixHeaders(this),
                                    prefs.getBoolean(C.ENABLE_INTEGRITY, false),
                                )
                            }
                        }
                    }
                }
            }
            INTENT_LIVE_NOTIFICATION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(KEY_VIDEO, Stream::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(KEY_VIDEO)
                }?.let {
                    startStream(it)
                }
            }
            INTENT_OPEN_DOWNLOADS_TAB -> {
                activeNavigationView().selectedItemId = if (prefs.getBoolean(C.UI_SAVEDPAGER, true)) {
                    R.id.savedPagerFragment
                } else {
                    R.id.savedMediaFragment
                }
            }
            INTENT_OPEN_DOWNLOADED_VIDEO -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(KEY_VIDEO, OfflineVideo::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(KEY_VIDEO)
                }?.let {
                    startOfflineVideo(it)
                }
            }
            INTENT_OPEN_PLAYER -> playerFragment?.maximize() //TODO if was closed need to reopen
        }
    }

//Navigation listeners

    /** False when it was refused and the current player carries on. */
    fun startStream(stream: Stream): Boolean {
        val fragment = when (prefs.getString(C.PLAYER, "ExoPlayer")) {
            "MediaPlayer" -> MediaPlayerFragment.newInstance(stream)
            else -> {
                if (prefs.getBoolean(C.DEBUG_USE_CUSTOM_PLAYBACK_SERVICE, false)) {
                    ExoPlayerFragment.newInstance(stream)
                } else {
                    Media3Fragment.newInstance(stream)
                }
            }
        }
        return startPlayer(fragment)
    }

    /** Only explicit timestamps bypass saved progress. The player reads local history itself. */
    fun startVideo(video: Video, offset: Long? = null) {
        startPlayer(createVideoPlayer(video, offset, ignoreSavedPosition = offset != null))
    }

    private fun startTvResume(video: Video, checkpoint: TvResumeMarker) {
        if (playerFragment != null || supportFragmentManager.isStateSaved ||
            !TvResumeStore.supportsPlayer(prefs) || TvResumeStore(tokenPrefs()).current() != checkpoint
        ) return
        val player = Media3Fragment.newInstance(video, null, false)
        player.requireArguments().apply {
            putString(TvResumeStore.ARG_OWNER, checkpoint.owner)
            putBoolean(TvResumeStore.ARG_USE_CHECKPOINT, true)
        }
        startPlayer(player)
    }

    private fun createVideoPlayer(video: Video, offset: Long?, ignoreSavedPosition: Boolean): PlayerFragment =
        when (prefs.getString(C.PLAYER, "ExoPlayer")) {
            "MediaPlayer" -> MediaPlayerFragment.newInstance(video, offset, ignoreSavedPosition)
            else -> {
                if (prefs.getBoolean(C.DEBUG_USE_CUSTOM_PLAYBACK_SERVICE, false)) {
                    ExoPlayerFragment.newInstance(video, offset, ignoreSavedPosition)
                } else {
                    Media3Fragment.newInstance(video, offset, ignoreSavedPosition)
                }
            }
        }

    internal fun startLiveRewind(source: PlayerFragment, prepared: PreparedLiveRewind): Boolean {
        if (!canReplacePlayer(source)) return false
        val fragment = createVideoPlayer(prepared.video, prepared.positionMs, true)
        fragment.arguments?.apply {
            putParcelable(LiveRewind.ORIGIN, prepared.origin)
            putString(LiveRewind.PLAYLIST, prepared.playlistUrl)
            putLong(LiveRewind.POSITION, prepared.positionMs)
            putBoolean(LiveRewind.LOCAL, prepared.local)
        }
        return startPlayer(fragment)
    }

    internal fun returnFromLiveRewind(source: PlayerFragment, origin: Stream): Boolean {
        if (!canReplacePlayer(source)) return false
        // The broadcaster may have restarted while the recording was playing.
        // Keep channel identity, but force fresh live-session metadata lookup.
        return startStream(Stream(
            channelId = origin.channelId, channelLogin = origin.channelLogin,
            channelName = origin.channelName, channelImageURL = origin.channelImageURL,
        ))
    }

    internal fun switchLiveChannel(source: PlayerFragment, stream: Stream): Boolean {
        if (!canReplacePlayer(source)) return false
        return startStream(stream)
    }

    /** Reject late discovery/error callbacks after navigation, close or state save. */
    private fun canReplacePlayer(source: PlayerFragment): Boolean =
        !supportFragmentManager.isStateSaved && playerFragment === source &&
            supportFragmentManager.findFragmentById(R.id.playerContainer) === source

    /**
     * Looks up a clip and plays it in place of the open player. The lookup can outlast that
     * player: if it has closed or another one has started by then, the clip is dropped.
     */
    fun openClip(clipId: String, title: String?) {
        viewModel.loadWatchClip(
            clipId,
            title,
            prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
            TwitchApiHelper.getGQLHeaders(this),
            TwitchApiHelper.getHelixHeaders(this),
            prefs.getBoolean(C.ENABLE_INTEGRITY, false),
        )
    }

    fun startClip(clip: Clip) {
        val fragment = when (prefs.getString(C.PLAYER, "ExoPlayer")) {
            "MediaPlayer" -> MediaPlayerFragment.newInstance(clip)
            else -> {
                if (prefs.getBoolean(C.DEBUG_USE_CUSTOM_PLAYBACK_SERVICE, false)) {
                    ExoPlayerFragment.newInstance(clip)
                } else {
                    Media3Fragment.newInstance(clip)
                }
            }
        }
        startPlayer(fragment)
    }

    /** While casting, Media3 offers "Stop casting and play here"; the other players refuse in [startPlayer]. */
    fun startOfflineVideo(video: OfflineVideo) {
        val fragment = when (prefs.getString(C.PLAYER, "ExoPlayer")) {
            "MediaPlayer" -> MediaPlayerFragment.newInstance(video)
            else -> {
                if (prefs.getBoolean(C.DEBUG_USE_CUSTOM_PLAYBACK_SERVICE, false)) {
                    ExoPlayerFragment.newInstance(video)
                } else {
                    Media3Fragment.newInstance(video)
                }
            }
        }
        startPlayer(fragment)
    }

//Player methods

    /** False when it was refused and the current player carries on. */
    private fun startPlayer(fragment: PlayerFragment): Boolean {
        val previous = supportFragmentManager.findFragmentById(R.id.playerContainer) as? PlayerFragment
        // Closing a visible Media3 fragment sends asynchronous service commands.
        // Do not start another backend until the service has actually released its media.
        if (fragment !is Media3Fragment && PlaybackSessionOwner.hasMedia()) {
            Toast.makeText(this, R.string.player_session_in_use, Toast.LENGTH_LONG).show()
            return false
        }
        previous?.close()
        playerFragment = fragment
        updateCastStrip()
        supportFragmentManager.beginTransaction()
            .replace(R.id.playerContainer, fragment).commit()
        viewModel.isPlayerOpened = true
        viewModel.onPlayerChanged()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) &&
            prefs.getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true)
        ) {
            setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(true).build())
        }
        return true
    }

    fun closePlayer(sourceFragment: PlayerFragment? = null) {
        removePlayer(sourceFragment, closeSession = true)
    }

    /**
     * Removes a player without closing service media: a rejected start's, which belongs to
     * something else, or one the user stopped casting outside the player, which is already closed.
     */
    internal fun discardRejectedPlayer(sourceFragment: PlayerFragment) {
        lifecycleScope.launch {
            withResumed { removePlayer(sourceFragment, closeSession = false) }
        }
    }

    private fun removePlayer(sourceFragment: PlayerFragment?, closeSession: Boolean) {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.playerContainer) as? PlayerFragment
        if (sourceFragment != null && sourceFragment !== currentFragment) {
            return
        }
        currentFragment?.let {
            if (closeSession) it.closeSession()
            supportFragmentManager.beginTransaction()
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .remove(it)
                .commit()
        }
        playerFragment = null
        if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
            requestedOrientation = restingOrientation()
        }
        updateCastStrip()
        viewModel.isPlayerOpened = false
        viewModel.onPlayerChanged()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build())
        }
        viewModel.sleepTimer?.cancel()
        viewModel.sleepTimerEndTime = 0L
    }

    private fun restorePlayerFragment() {
        val existing = playerFragment
        val player = existing ?: supportFragmentManager.findFragmentById(R.id.playerContainer) as? PlayerFragment
        playerFragment = player
        val args = player?.arguments
        if (player != null && args?.getBoolean(TvResumeStore.ARG_USE_CHECKPOINT) == true &&
            args.getString(TvResumeStore.ARG_OWNER) != TvResumeStore(tokenPrefs()).owner
        ) {
            player.view?.visibility = View.GONE
            lifecycleScope.launch {
                withResumed { removePlayer(player, closeSession = true) }
            }
        } else if (existing != null && viewModel.isPlayerOpened && existing.secondViewIsHidden() == true &&
            prefs.getBoolean(C.PLAYER_PICTURE_IN_PICTURE, true)
        ) {
            existing.maximize()
        }
        updateCastStrip()
    }

    /** The minimized player already shows a Cast session; the strip is for when none is open. */
    private fun updateCastStrip() {
        if (::castStrip.isInitialized) castStrip.setAllowed(playerFragment == null)
        tvContinueWatching?.refresh()
    }

    fun setSleepTimer(duration: Long) {
        viewModel.sleepTimer?.cancel()
        viewModel.sleepTimerEndTime = 0L
        if (duration > 0L) {
            viewModel.sleepTimer = Timer().apply {
                schedule(duration) {
                    lifecycleScope.launch {
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            playerFragment?.let {
                                it.suppressRemoteResumeOnClose = true
                                it.minimize()
                                closePlayer(it)
                            }
                            if (prefs.getBoolean(C.SLEEP_TIMER_LOCK, false)) {
                                if ((getSystemService(POWER_SERVICE) as PowerManager).isInteractive) {
                                    try {
                                        (getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager).lockNow()
                                    } catch (e: SecurityException) {

                                    }
                                }
                            }
                        } else {
                            withStarted {
                                playerFragment?.let {
                                    it.suppressRemoteResumeOnClose = true
                                    it.minimize()
                                    closePlayer(it)
                                }
                            }
                        }
                    }
                }
            }
            viewModel.sleepTimerEndTime = System.currentTimeMillis() + duration
        }
    }

    fun getSleepTimerTimeLeft(): Long {
        return viewModel.sleepTimerEndTime - System.currentTimeMillis()
    }

    fun downloadStream(filesDir: String, id: String?, title: String?, createdAt: String?, channelId: String?, channelLogin: String?, channelName: String?, channelImage: String?, thumbnail: String?, gameId: String?, gameSlug: String?, gameName: String?, downloadPath: String, quality: String, downloadChat: Boolean, downloadChatEmotes: Boolean, wifiOnly: Boolean, qualityCodecs: String? = null, qualityBitrate: Int? = null) {
        viewModel.downloadStream(prefs.getString(C.NETWORK_LIBRARY, "OkHttp"), filesDir, id, title, createdAt, channelId, channelLogin, channelName, channelImage, thumbnail, gameId, gameSlug, gameName, downloadPath, quality, downloadChat, downloadChatEmotes, wifiOnly, qualityCodecs, qualityBitrate)
    }

    fun downloadVideo(filesDir: String, id: String?, title: String?, createdAt: String?, type: String?, channelId: String?, channelLogin: String?, channelName: String?, channelImage: String?, thumbnail: String?, gameId: String?, gameSlug: String?, gameName: String?, url: String, downloadPath: String, quality: String, from: Long, to: Long, downloadChat: Boolean, downloadChatEmotes: Boolean, playlistToFile: Boolean, wifiOnly: Boolean) {
        viewModel.downloadVideo(prefs.getString(C.NETWORK_LIBRARY, "OkHttp"), filesDir, id, title, createdAt, type, channelId, channelLogin, channelName, channelImage, thumbnail, gameId, gameSlug, gameName, url, downloadPath, quality, from, to, downloadChat, downloadChatEmotes, playlistToFile, wifiOnly)
    }

    fun downloadClip(filesDir: String, clipId: String?, title: String?, createdAt: String?, durationSeconds: Int?, videoId: String?, videoOffsetSeconds: Int?, channelId: String?, channelLogin: String?, channelName: String?, channelImage: String?, thumbnail: String?, gameId: String?, gameSlug: String?, gameName: String?, url: String, downloadPath: String, quality: String, downloadChat: Boolean, downloadChatEmotes: Boolean, wifiOnly: Boolean) {
        viewModel.downloadClip(prefs.getString(C.NETWORK_LIBRARY, "OkHttp"), filesDir, clipId, title, createdAt, durationSeconds, videoId, videoOffsetSeconds, channelId, channelLogin, channelName, channelImage, thumbnail, gameId, gameSlug, gameName, url, downloadPath, quality, downloadChat, downloadChatEmotes, wifiOnly)
    }

    fun popFragment() {
        navController.navigateUp()
    }

    private fun initNavigation() {
        navController = (supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment).navController
        val tabList = prefs.getString(C.UI_NAVIGATION_TAB_LIST, null).let { tabPref ->
            val defaultTabs = C.DEFAULT_NAVIGATION_TAB_LIST.split(',')
            if (tabPref != null) {
                val list = tabPref.split(',').filter { item ->
                    defaultTabs.find { it.first() == item.first() } != null
                }.toMutableList()
                defaultTabs.forEachIndexed { index, item ->
                    if (list.find { it.first() == item.first() } == null) {
                        list.add(index, item)
                    }
                }
                list
            } else defaultTabs
        }
        navController.setGraph(navController.navInflater.inflate(R.navigation.nav_graph).also {
            val startOnFollowed = prefs.getString(C.UI_STARTONFOLLOWED, "1")?.toIntOrNull() ?: 1
            val isLoggedIn = !TwitchApiHelper.getGQLHeaders(this, true)[C.HEADER_TOKEN].isNullOrBlank() ||
                    !TwitchApiHelper.getHelixHeaders(this)[C.HEADER_TOKEN].isNullOrBlank()
            val defaultItem = tabList.find { it.split(':')[1] != "0" }?.split(':')[0] ?: "1"
            when {
                (isLoggedIn && startOnFollowed < 2) || (!isLoggedIn && startOnFollowed == 0) || defaultItem == "2" -> {
                    if (prefs.getBoolean(C.UI_FOLLOWPAGER, true)) {
                        it.setStartDestination(R.id.followPagerFragment)
                    } else {
                        it.setStartDestination(R.id.followMediaFragment)
                    }
                }
                defaultItem == "0" -> it.setStartDestination(R.id.rootGamesFragment)
                defaultItem == "3" -> {
                    if (prefs.getBoolean(C.UI_SAVEDPAGER, true)) {
                        it.setStartDestination(R.id.savedPagerFragment)
                    } else {
                        it.setStartDestination(R.id.savedMediaFragment)
                    }
                }
            }
        }, null)
        val useTvRail = isTelevision()
        val hasEnabledTabs = tabList.any { it.split(':')[2] != "0" }
        binding.navBarContainer.visibility = if (!useTvRail && hasEnabledTabs) View.VISIBLE else View.GONE
        binding.tvNavRailContainer.visibility = if (useTvRail && hasEnabledTabs) View.VISIBLE else View.GONE
        activeNavigationView().apply {
            if (useTvRail) {
                val verticalPad = (16 * resources.displayMetrics.density).toInt()
                val horizontalPad = (8 * resources.displayMetrics.density).toInt()
                setPaddingRelative(horizontalPad, verticalPad, horizontalPad, verticalPad)
            }
            if (!prefs.getBoolean(C.UI_THEME_BOTTOM_NAV_COLOR, true) && prefs.getBoolean(C.UI_THEME_MATERIAL3, true)) {
                setBackgroundColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface))
            }
            if (hasEnabledTabs) {
                tabList.forEach {
                    val split = it.split(':')
                    val key = split[0]
                    val enabled = split[2] != "0"
                    if (enabled) {
                        when (key) {
                            "0" -> menu.add(Menu.NONE, R.id.rootGamesFragment, Menu.NONE, R.string.games).setIcon(R.drawable.ic_games_black_24dp)
                            "1" -> menu.add(Menu.NONE, R.id.rootTopFragment, Menu.NONE, R.string.popular).setIcon(R.drawable.ic_trending_up_black_24dp)
                            "2" -> {
                                if (prefs.getBoolean(C.UI_FOLLOWPAGER, true)) {
                                    menu.add(Menu.NONE, R.id.followPagerFragment, Menu.NONE, R.string.following).setIcon(R.drawable.ic_favorite_black_24dp)
                                } else {
                                    menu.add(Menu.NONE, R.id.followMediaFragment, Menu.NONE, R.string.following).setIcon(R.drawable.ic_favorite_black_24dp)
                                }
                            }
                            "3" -> {
                                if (prefs.getBoolean(C.UI_SAVEDPAGER, true)) {
                                    menu.add(Menu.NONE, R.id.savedPagerFragment, Menu.NONE, R.string.saved).setIcon(R.drawable.ic_file_download_black_24dp)
                                } else {
                                    menu.add(Menu.NONE, R.id.savedMediaFragment, Menu.NONE, R.string.saved).setIcon(R.drawable.ic_file_download_black_24dp)
                                }
                            }
                            "4" -> menu.add(Menu.NONE, R.id.statsFragment, Menu.NONE, R.string.stats).setIcon(R.drawable.ic_assessment_black_24dp)
                        }
                    }
                }
            }
            setupWithNavController(navController)
            setOnItemSelectedListener {
                NavigationUI.onNavDestinationSelected(it, navController)
                return@setOnItemSelectedListener true
            }
            setOnItemReselectedListener {
                if (!navController.popBackStack(it.itemId, false)) {
                    val currentFragment = supportFragmentManager.findFragmentById(R.id.navHostFragment)?.childFragmentManager?.fragments?.getOrNull(0)
                    if (currentFragment is Scrollable) {
                        currentFragment.scrollToTop()
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun migrateSettings() {
        val version = prefs.getInt(C.SETTINGS_VERSION, 0).let {
            if (it == 0 && !prefs.getBoolean(C.FIRST_LAUNCH2, true)) {
                when {
                    !prefs.getBoolean(C.FIRST_LAUNCH9, true) -> 8
                    !prefs.getBoolean(C.FIRST_LAUNCH8, true) -> 7
                    !prefs.getBoolean(C.FIRST_LAUNCH7, true) -> 6
                    !prefs.getBoolean(C.FIRST_LAUNCH6, true) -> 5
                    !prefs.getBoolean(C.FIRST_LAUNCH5, true) -> 4
                    !prefs.getBoolean(C.FIRST_LAUNCH3, true) -> 3
                    !prefs.getBoolean(C.FIRST_LAUNCH1, true) -> 2
                    else -> 1
                }
            } else {
                it
            }
        }
        if (version < 1) {
            prefs.edit {
                val width = resources.displayMetrics.widthPixels
                val height = resources.displayMetrics.heightPixels
                val chatWidth = ((if (height > width) height else width) * (30 / 100f)).toInt()
                putInt(C.LANDSCAPE_CHAT_WIDTH, chatWidth)
                if (resources.getBoolean(R.bool.isTablet)) {
                    putString(C.PORTRAIT_COLUMN_COUNT, "2")
                    putString(C.LANDSCAPE_COLUMN_COUNT, "3")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    putString(C.THEME, "4")
                }
            }
        }
        if (version < 3) {
            val langPref = prefs.getString(C.UI_LANGUAGE, "")
            if (!langPref.isNullOrBlank() && langPref != "auto") {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langPref))
            }
        }
        if (version < 4) {
            prefs.edit {
                if (prefs().getString(C.GQL_CLIENT_ID2, "kd1unb4b3q4t58fwlpcbzcbnm76a8fp") == "kd1unb4b3q4t58fwlpcbzcbnm76a8fp" && prefs().getString(C.GQL_TOKEN2, null).isNullOrBlank()) {
                    putString(C.GQL_CLIENT_ID2, "ue6666qo983tsx6so1t0vnawi233wa")
                    putString(C.GQL_REDIRECT2, "https://www.twitch.tv/settings/connections")
                }
            }
        }
        if (version < 5) {
            prefs.edit {
                if (prefs.getString(C.PLAYER_PROXY, "1")?.toIntOrNull() == 0) {
                    putBoolean(C.PLAYER_STREAM_PROXY, true)
                }
            }
        }
        if (version < 6) {
            prefs.edit {
                when {
                    MediaCodecSelector.DEFAULT.getDecoderInfos(MimeTypes.VIDEO_H265, false, false).none { it.hardwareAccelerated } -> {
                        putString(C.TOKEN_SUPPORTED_CODECS, "h264")
                    }
                    MediaCodecSelector.DEFAULT.getDecoderInfos(MimeTypes.VIDEO_AV1, false, false).none { it.hardwareAccelerated } -> {
                        putString(C.TOKEN_SUPPORTED_CODECS, "h265,h264")
                    }
                }
            }
        }
        if (version < 7) {
            prefs.edit {
                if (prefs.getString(C.UI_CUTOUTMODE, "0") == "1") {
                    putBoolean(C.UI_DRAW_BEHIND_CUTOUTS, true)
                }
            }
        }
        if (version < 8) {
            tokenPrefs().edit {
                putString(C.USER_ID, prefs.getString(C.USER_ID, null))
                putString(C.USERNAME, prefs.getString(C.USERNAME, null))
                putString(C.TOKEN, prefs.getString(C.TOKEN, null))
                putString(C.GQL_TOKEN2, prefs.getString(C.GQL_TOKEN2, null))
                putString(C.GQL_HEADERS, prefs.getString(C.GQL_HEADERS, null))
                putLong(C.INTEGRITY_EXPIRATION, prefs.getLong(C.INTEGRITY_EXPIRATION, 0))
            }
            prefs.edit {
                remove(C.USER_ID)
                remove(C.USERNAME)
                remove(C.TOKEN)
                remove(C.GQL_TOKEN)
                remove(C.GQL_TOKEN2)
                remove(C.GQL_HEADERS)
                remove(C.INTEGRITY_EXPIRATION)
            }
        }
        if (version < 9) {
            prefs.edit {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                    putBoolean(C.CHAT_USE_WEBP, false)
                }
            }
        }
        if (version < 10) {
            viewModel.deleteOldImages()
            prefs.edit {
                prefs.getString(C.PLAYER_BACKGROUND_PLAYBACK, "0")?.let {
                    if (it == "1") {
                        putBoolean(C.PLAYER_PICTURE_IN_PICTURE, false)
                    } else if (it == "2") {
                        putBoolean(C.PLAYER_PICTURE_IN_PICTURE, false)
                        putBoolean(C.PLAYER_BACKGROUND_AUDIO, false)
                    }
                }
            }
        }
        if (version < 11) {
            prefs.edit {
                val tabs = prefs.getStringSet(C.UI_NAVIGATION_TABS, null)?.toSortedSet()
                val defaultPage = prefs.getString(C.UI_DEFAULT_PAGE, null)
                if (tabs != null || defaultPage != null) {
                    val set = tabs ?: setOf("0", "1", "2", "3")
                    val default = defaultPage ?: "1"
                    val list = "0:${if (default == "0") "1" else "0"}:${if (set.contains("0")) "1" else "0"}," +
                            "1:${if (default == "1") "1" else "0"}:${if (set.contains("1")) "1" else "0"}," +
                            "2:${if (default == "2") "1" else "0"}:${if (set.contains("2")) "1" else "0"}," +
                            "3:${if (default == "3") "1" else "0"}:${if (set.contains("3")) "1" else "0"}"
                    putString(C.UI_NAVIGATION_TAB_LIST, list)
                }
                val defaultFollowPage = prefs.getString(C.UI_FOLLOW_DEFAULT_PAGE, null)
                if (defaultFollowPage != null) {
                    val list = "0:${if (defaultFollowPage == "3") "1" else "0"}:1," +
                            "1:${if (defaultFollowPage == "0") "1" else "0"}:1," +
                            "2:${if (defaultFollowPage == "1") "1" else "0"}:1," +
                            "3:${if (defaultFollowPage == "2") "1" else "0"}:1"
                    putString(C.UI_FOLLOWING_TABS, list)
                }
                val defaultSavedPage = prefs.getString(C.UI_SAVED_DEFAULT_PAGE, null)
                if (defaultSavedPage != null) {
                    val list = "0:${if (defaultSavedPage == "0") "1" else "0"}:1," +
                            "1:${if (defaultSavedPage == "1") "1" else "0"}:1"
                    putString(C.UI_SAVED_TABS, list)
                }
            }
        }
        if (version < 12) {
            prefs.edit {
                if (!prefs.getBoolean("ui_theme_rounded_corners", true)) {
                    putString(C.UI_THEME_ROUNDED_CORNERS, "2")
                }
                putInt(C.SETTINGS_VERSION, 12)
            }
        }
    }
}
