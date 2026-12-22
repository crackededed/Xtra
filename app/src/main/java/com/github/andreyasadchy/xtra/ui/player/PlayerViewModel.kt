package com.github.andreyasadchy.xtra.ui.player

import android.content.Context
import android.net.Uri
import android.net.http.HttpEngine
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import com.github.andreyasadchy.xtra.model.MutedSegment
import com.github.andreyasadchy.xtra.model.NotificationUser
import com.github.andreyasadchy.xtra.model.ShownNotification
import com.github.andreyasadchy.xtra.model.VideoPosition
import com.github.andreyasadchy.xtra.model.VideoQuality
import com.github.andreyasadchy.xtra.model.VideoStoryboard
import com.github.andreyasadchy.xtra.model.ui.Bookmark
import com.github.andreyasadchy.xtra.model.ui.Game
import com.github.andreyasadchy.xtra.model.ui.LocalFollowChannel
import androidx.paging.PagingSource
import com.github.andreyasadchy.xtra.repository.datasource.FollowedStreamsDataSource
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.github.andreyasadchy.xtra.model.ui.Stream
import com.github.andreyasadchy.xtra.model.ui.TranslateAllMessagesUser
import com.github.andreyasadchy.xtra.model.ui.User
import com.github.andreyasadchy.xtra.model.ui.Video
import com.github.andreyasadchy.xtra.graphql.type.BroadcastType
import com.github.andreyasadchy.xtra.graphql.type.VideoSort
import com.github.andreyasadchy.xtra.player.lowlatency.CronetDataSource
import com.github.andreyasadchy.xtra.player.lowlatency.HttpEngineDataSource
import com.github.andreyasadchy.xtra.player.lowlatency.OkHttpDataSource
import com.github.andreyasadchy.xtra.repository.BookmarksRepository
import com.github.andreyasadchy.xtra.repository.GraphQLRepository
import com.github.andreyasadchy.xtra.repository.HelixRepository
import com.github.andreyasadchy.xtra.repository.LocalFollowChannelRepository
import com.github.andreyasadchy.xtra.repository.NotificationUsersRepository
import com.github.andreyasadchy.xtra.repository.OfflineRepository
import com.github.andreyasadchy.xtra.repository.PlayerRepository
import com.github.andreyasadchy.xtra.repository.liveNotificationStartedAt
import com.github.andreyasadchy.xtra.repository.ShownNotificationsRepository
import com.github.andreyasadchy.xtra.repository.TranslateAllMessagesUsersRepository
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeSync
import com.github.andreyasadchy.xtra.ui.login.ClipCredentials
import com.github.andreyasadchy.xtra.ui.player.PlaybackService.Companion.MEDIA_PLAYLIST_REGEX
import com.github.andreyasadchy.xtra.ui.player.PlaybackService.Companion.MULTIVARIANT_PLAYLIST_REGEX
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.HttpEngineUtils
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.parsePlaylistQualities
import com.github.andreyasadchy.xtra.util.getByteArrayCronetCallback
import com.github.andreyasadchy.xtra.util.m3u8.PlaylistUtils
import dagger.Lazy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import org.chromium.net.CronetEngine
import org.chromium.net.apihelpers.RedirectHandlers
import org.chromium.net.apihelpers.UrlRequestCallbacks
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.ExecutorService
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val graphQLRepository: GraphQLRepository,
    private val helixRepository: HelixRepository,
    private val localFollowsChannel: LocalFollowChannelRepository,
    private val shownNotificationsRepository: ShownNotificationsRepository,
    private val notificationUsersRepository: NotificationUsersRepository,
    private val translateAllMessagesUsersRepository: TranslateAllMessagesUsersRepository,
    private val httpEngine: Lazy<HttpEngine>?,
    private val cronetEngine: Lazy<CronetEngine>?,
    private val cronetExecutor: ExecutorService,
    private val okHttpClient: OkHttpClient,
    private val playerRepository: PlayerRepository,
    private val bookmarksRepository: BookmarksRepository,
    private val offlineRepository: OfflineRepository,
) : ViewModel() {

    val integrity = MutableStateFlow<String?>(null)

    val streamResult = MutableStateFlow<String?>(null)
    private var streamResultJob: Job? = null
    val stream = MutableStateFlow<Stream?>(null)
    val streamOffline = MutableStateFlow(false)
    private var streamJob: Job? = null
    private var streamRefreshJob: Job? = null
    private var lastStreamInfoFetchElapsedMs = 0L
    private var streamInfoRequestId = 0L
    var useCustomProxy = false
    var playingAds = false
    var usingProxy = false
    var stopProxy = false

    val videoResult = MutableStateFlow<String?>(null)
    private var videoResultJob: Job? = null
    var backupQualities: List<String>? = null
    var playbackPosition: Long? = null
    val savedPosition = MutableStateFlow<Long?>(null)
    private var savedPositionJob: Job? = null
    val isBookmarked = MutableStateFlow<Boolean?>(null)
    val gamesList = MutableStateFlow<List<Game>?>(null)
    val videoStoryboard = MutableStateFlow<VideoStoryboard?>(null)
    private var videoStoryboardJob: Job? = null
    val mutedSegments = MutableStateFlow<List<MutedSegment>?>(null)
    private var mutedSegmentsJob: Job? = null
    var shouldRetry = true
    /** True only while the initial recording handoff is starting; not restored after process death. */
    internal var liveRewindPending = false
    /** The protected title the viewer chose to see. A new live title stays hidden until revealed too. */
    internal var spoilerRevealedTitle: String? = null
    internal var liveRewindFailed = false
    /** A rewind result arrived while minimized or backgrounded and was not applied. */
    internal var liveRewindDropped = false

    val clipUrls = MutableStateFlow<List<VideoQuality>?>(null)
    private var clipUrlsJob: Job? = null

    /** A saved position, playlist or clip this screen started resolving has not reached its start yet. */
    val sourceLoading: Boolean
        get() = listOf(savedPositionJob, savedOfflineVideoPositionJob, streamResultJob, videoResultJob, clipUrlsJob).any { it?.isActive == true } ||
                listOf(savedPosition, savedOfflineVideoPosition, streamResult, videoResult, clipUrls).any { it.value != null }

    val savedOfflineVideoPosition = MutableStateFlow<Long?>(null)
    private var savedOfflineVideoPositionJob: Job? = null

    var qualities: List<VideoQuality>? = null
    var quality: VideoQuality? = null
    var previousQuality: VideoQuality? = null
    var userHasChangedQuality = false
    var playlistUrl: Uri? = null
    var updateQualities = false
    var started = false
    var restoreQuality = false
    var resume = false
    var hidden = false
    val loaded = MutableStateFlow(false)
    private val _isFollowing = MutableStateFlow<Boolean?>(null)
    val isFollowing: StateFlow<Boolean?> = _isFollowing
    val follow = MutableStateFlow<Pair<Boolean, String?>?>(null)

    internal val clipCreation = MutableStateFlow<ClipCreationResult?>(null)
    private var clipCreationJob: Job? = null
    internal val isCreatingClip get() = clipCreationJob?.isActive == true
    internal var lastClipRequest: ClipRequest? = null
    internal var pendingClip: PendingClip? = null

    /**
     * [grant] is the separate clip permission a TV can hold; without one this uses the sign-in's
     * Helix token. A grant Twitch refuses is dropped through [grantRejected] so the viewer can
     * approve again; refusing the sign-in's token never touches the sign-in.
     */
    internal fun createClip(
        networkLibrary: String?,
        helixHeaders: Map<String, String>,
        channelId: String,
        request: ClipRequest,
        grant: suspend () -> ClipCredentials?,
        grantRejected: (ClipCredentials) -> Unit,
    ) {
        if (isCreatingClip) return
        lastClipRequest = request
        clipCreationJob = viewModelScope.launch {
            val result = try {
                val granted = grant()
                val headers = granted?.let {
                    mapOf(C.HEADER_CLIENT_ID to it.clientId, C.HEADER_TOKEN to TwitchApiHelper.addTokenPrefixHelix(it.token))
                } ?: helixHeaders
                if (headers[C.HEADER_TOKEN].isNullOrBlank()) {
                    ClipCreationResult.SignInRequired
                } else {
                    val (status, body) = helixRepository.createClip(networkLibrary, headers, channelId, request.title, request.durationSeconds)
                    val created = ClipCreation.parseResponse(status, body)
                    if (created == ClipCreationResult.SignInRequired && granted != null) {
                        grantRejected(granted)
                    }
                    when {
                        created !is ClipCreationResult.Created -> created
                        !ClipCreation.awaitConfirmation { helixRepository.clipExists(networkLibrary, headers, created.id) } ->
                            ClipCreationResult.NotFinished
                        else -> created.copy(title = request.title)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ClipCreationResult.Failed
            }
            clipCreation.value = result
        }
    }

    /** Resolve and preflight without disturbing the currently playing live source. */
    internal suspend fun prepareLiveRewind(
        expected: Stream,
        rewindMs: Long?,
        networkLibrary: String?,
        gqlHeaders: Map<String, String>,
        videoHeaders: Map<String, String>,
        playerType: String?,
        supportedCodecs: String?,
        enableIntegrity: Boolean,
    ): PreparedLiveRewind? {
        if (expected.channelId.isNullOrBlank() && expected.channelLogin.isNullOrBlank()) return null
        suspend fun currentStream(): Stream? {
            val response = graphQLRepository.loadQueryUsersStream(
                networkLibrary, gqlHeaders,
                expected.channelId?.takeIf { it.isNotBlank() }?.let(::listOf),
                expected.channelLogin?.takeIf { expected.channelId.isNullOrBlank() }?.let(::listOf),
            )
            currentCoroutineContext().ensureActive()
            if (!response.errors.isNullOrEmpty()) return null
            val user = response.data?.users?.firstOrNull() ?: return null
            val live = user.stream ?: return null
            return Stream(
                id = live.id, channelId = user.id, channelLogin = user.login,
                channelName = user.displayName, channelImageURL = user.profileImageURL,
                gameId = live.game?.id, gameSlug = live.game?.slug, gameName = live.game?.displayName,
                title = live.broadcaster?.broadcastSettings?.title, thumbnailURL = live.previewImageURL,
                createdAt = live.createdAt?.toString(), viewerCount = live.viewersCount,
            )
        }
        val live = currentStream() ?: return null
        if (!LiveRewind.sameSession(expected.id, expected.createdAt, live.id, live.createdAt)) return null
        val start = live.createdAt?.let(TwitchApiHelper::parseIso8601DateUTC) ?: return null
        val response = graphQLRepository.loadQueryUserVideos(
            networkLibrary, gqlHeaders, live.channelId, live.channelLogin.takeIf { live.channelId.isNullOrBlank() },
            VideoSort.TIME, listOf(BroadcastType.ARCHIVE), 5, null,
        )
        currentCoroutineContext().ensureActive()
        if (!response.errors.isNullOrEmpty()) return null
        val candidates = response.data?.user?.videos?.edges.orEmpty().mapNotNull { edge ->
            val node = edge?.node ?: return@mapNotNull null
            val createdAt = node.createdAt?.toString() ?: return@mapNotNull null
            val createdAtMs = TwitchApiHelper.parseIso8601DateUTC(createdAt) ?: return@mapNotNull null
            val duration = node.lengthSeconds?.toLong()?.times(1000L) ?: return@mapNotNull null
            LiveRewindCandidate(
                Video(
                    id = node.id, channelId = live.channelId, channelLogin = live.channelLogin,
                    channelName = live.channelName, channelImageURL = live.channelImageURL,
                    title = node.title, thumbnailURL = node.previewThumbnailURL, createdAt = createdAt,
                    durationSeconds = node.lengthSeconds, type = "ARCHIVE", animatedPreviewURL = node.animatedPreviewURL,
                    gameId = node.game?.id, gameSlug = node.game?.slug, gameName = node.game?.displayName,
                ), createdAtMs, duration,
            )
        }
        val candidate = LiveRewind.selectRecording(candidates, start, System.currentTimeMillis()) ?: return null
        val url = playerRepository.loadVideoPlaylistUrl(
            networkLibrary, videoHeaders, candidate.video.id, playerType, supportedCodecs, enableIntegrity,
        ).first
        currentCoroutineContext().ensureActive()
        val playlist = loadPlaylist(url, networkLibrary)
        currentCoroutineContext().ensureActive()
        if (!LiveRewind.isPlayablePlaylist(playlist?.first, playlist?.second)) return null
        // GQL lengthSeconds can trail the archive, so measure the recording itself when possible.
        val durationMs = playlist?.first?.let { loadRecordingDurationMs(it, url, networkLibrary) } ?: candidate.durationMs
        // Token/playlist discovery may take time. Never hand off into an old broadcast.
        val latest = currentStream() ?: return null
        if (!LiveRewind.sameSession(live.id, live.createdAt, latest.id, latest.createdAt)) return null
        return PreparedLiveRewind(live, candidate.video, url, LiveRewind.targetPosition(durationMs, rewindMs))
    }

    private suspend fun loadRecordingDurationMs(multivariantPlaylist: String, url: String, networkLibrary: String?): Long? {
        val variant = parsePlaylistQualities(multivariantPlaylist, url).firstOrNull { it.name != "audio_only" }?.url ?: return null
        val media = loadPlaylist(variant, networkLibrary)
        currentCoroutineContext().ensureActive()
        return LiveRewind.mediaPlaylistDurationMs(media?.first?.takeIf { media.second == null })
    }

    @OptIn(UnstableApi::class)
    fun getDataSourceFactory(networkLibrary: String?, proxyMultivariantPlaylist: Boolean = false, proxyMediaPlaylist: Boolean = false, proxyHost: String? = null, proxyPort: Int? = null, proxyUser: String? = null, proxyPassword: String? = null, useProxy: (() -> Boolean)? = { false }): HttpDataSource.Factory {
        val multivariantPlaylistProxyClient = if (proxyMultivariantPlaylist && !proxyHost.isNullOrBlank() && proxyPort != null) {
            okHttpClient.newBuilder().apply {
                proxySelector(
                    object : ProxySelector() {
                        override fun select(u: URI): List<Proxy> {
                            return if (Regex(MULTIVARIANT_PLAYLIST_REGEX).matches(u.host)) {
                                listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)), Proxy.NO_PROXY)
                            } else {
                                listOf(Proxy.NO_PROXY)
                            }
                        }

                        override fun connectFailed(u: URI, sa: SocketAddress, e: IOException) {}
                    }
                )
                if (!proxyUser.isNullOrBlank() && !proxyPassword.isNullOrBlank()) {
                    proxyAuthenticator { _, response ->
                        response.request.newBuilder().header(
                            "Proxy-Authorization", Credentials.basic(proxyUser, proxyPassword)
                        ).build()
                    }
                }
            }.build()
        } else null
        val mediaPlaylistProxyClient = if (proxyMediaPlaylist && !proxyHost.isNullOrBlank() && proxyPort != null) {
            okHttpClient.newBuilder().apply {
                proxySelector(
                    object : ProxySelector() {
                        override fun select(u: URI): List<Proxy> {
                            return if (Regex(MEDIA_PLAYLIST_REGEX).matches(u.host)) {
                                listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)), Proxy.NO_PROXY)
                            } else {
                                listOf(Proxy.NO_PROXY)
                            }
                        }

                        override fun connectFailed(u: URI, sa: SocketAddress, e: IOException) {}
                    }
                )
                if (!proxyUser.isNullOrBlank() && !proxyPassword.isNullOrBlank()) {
                    proxyAuthenticator { _, response ->
                        response.request.newBuilder().header(
                            "Proxy-Authorization", Credentials.basic(proxyUser, proxyPassword)
                        ).build()
                    }
                }
            }.build()
        } else null
        return when {
            networkLibrary == "HttpEngine" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7 && httpEngine != null -> {
                HttpEngineDataSource.Factory(httpEngine.get(), cronetExecutor, multivariantPlaylistProxyClient, mediaPlaylistProxyClient, useProxy)
            }
            networkLibrary == "Cronet" && cronetEngine != null -> {
                CronetDataSource.Factory(cronetEngine.get(), cronetExecutor, multivariantPlaylistProxyClient, mediaPlaylistProxyClient, useProxy)
            }
            else -> {
                OkHttpDataSource.Factory(multivariantPlaylistProxyClient ?: okHttpClient, mediaPlaylistProxyClient, useProxy)
            }
        }
    }

    suspend fun checkPlaylist(networkLibrary: String?, url: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val playlist = when {
                networkLibrary == "HttpEngine" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7 && httpEngine != null -> {
                    val response = suspendCancellableCoroutine { continuation ->
                        httpEngine.get().newUrlRequestBuilder(url, cronetExecutor, HttpEngineUtils.byteArrayUrlCallback(continuation)).build().start()
                    }
                    response.second.inputStream().use {
                        PlaylistUtils.parseMediaPlaylist(it)
                    }
                }
                networkLibrary == "Cronet" && cronetEngine != null -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        val request = UrlRequestCallbacks.forByteArrayBody(RedirectHandlers.alwaysFollow())
                        cronetEngine.get().newUrlRequestBuilder(url, request.callback, cronetExecutor).build().start()
                        val response = request.future.get().responseBody as ByteArray
                        response.inputStream().use {
                            PlaylistUtils.parseMediaPlaylist(it)
                        }
                    } else {
                        val response = suspendCancellableCoroutine { continuation ->
                            cronetEngine.get().newUrlRequestBuilder(url, getByteArrayCronetCallback(continuation), cronetExecutor).build().start()
                        }
                        response.second.inputStream().use {
                            PlaylistUtils.parseMediaPlaylist(it)
                        }
                    }
                }
                else -> {
                    okHttpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                        response.body.byteStream().use {
                            PlaylistUtils.parseMediaPlaylist(it)
                        }
                    }
                }
            }
            playlist.segments.lastOrNull()?.let { segment ->
                segment.title?.let { it.contains("Amazon") || it.contains("Adform") || it.contains("DCM") } == true ||
                        segment.programDateTime?.let { TwitchApiHelper.parseIso8601DateUTC(it) }?.let { segmentStartTime ->
                            playlist.dateRanges.find { dateRange ->
                                (dateRange.id.startsWith("stitched-ad-") || dateRange.rangeClass == "twitch-stitched-ad" || dateRange.ad) &&
                                        dateRange.endDate?.let { TwitchApiHelper.parseIso8601DateUTC(it) }?.let { endTime ->
                                            segmentStartTime < endTime
                                        } == true ||
                                        dateRange.startDate.let { TwitchApiHelper.parseIso8601DateUTC(it) }?.let { startTime ->
                                            (dateRange.duration ?: dateRange.plannedDuration)?.let { (it * 1000f).toLong() }?.let { duration ->
                                                segmentStartTime < (startTime + duration)
                                            } == true
                                        } == true
                            } != null
                        } == true
            } == true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun loadPlaylist(url: String, networkLibrary: String?, proxyMultivariantPlaylist: Boolean = false, proxyHost: String? = null, proxyPort: Int? = null, proxyUser: String? = null, proxyPassword: String? = null): Pair<String?, Int?>? = withContext(Dispatchers.IO) {
        try {
            val useProxy = !useCustomProxy && proxyMultivariantPlaylist && !proxyHost.isNullOrBlank() && proxyPort != null
            when {
                networkLibrary == "HttpEngine" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7 && httpEngine != null && !useProxy -> {
                    val response = suspendCancellableCoroutine { continuation ->
                        httpEngine.get().newUrlRequestBuilder(url, cronetExecutor, HttpEngineUtils.byteArrayUrlCallback(continuation)).build().start()
                    }
                    if (response.first.httpStatusCode in 200..299) {
                        String(response.second) to null
                    } else {
                        null to response.first.httpStatusCode
                    }
                }
                networkLibrary == "Cronet" && cronetEngine != null && !useProxy -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        val request = UrlRequestCallbacks.forStringBody(RedirectHandlers.alwaysFollow())
                        cronetEngine.get().newUrlRequestBuilder(url, request.callback, cronetExecutor).build().start()
                        val response = request.future.get()
                        if (response.urlResponseInfo.httpStatusCode in 200..299) {
                            (response.responseBody as String) to null
                        } else {
                            null to response.urlResponseInfo.httpStatusCode
                        }
                    } else {
                        val response = suspendCancellableCoroutine { continuation ->
                            cronetEngine.get().newUrlRequestBuilder(url, getByteArrayCronetCallback(continuation), cronetExecutor).build().start()
                        }
                        if (response.first.httpStatusCode in 200..299) {
                            String(response.second) to null
                        } else {
                            null to response.first.httpStatusCode
                        }
                    }
                }
                else -> {
                    okHttpClient.newBuilder().apply {
                        if (useProxy) {
                            proxy(Proxy(Proxy.Type.HTTP, InetSocketAddress(proxyHost, proxyPort)))
                            if (!proxyUser.isNullOrBlank() && !proxyPassword.isNullOrBlank()) {
                                proxyAuthenticator { _, response ->
                                    response.request.newBuilder().header("Proxy-Authorization", Credentials.basic(proxyUser, proxyPassword)).build()
                                }
                            }
                        }
                    }.build().newCall(Request.Builder().url(url).build()).execute().use { response ->
                        if (response.isSuccessful) {
                            response.body.string() to null
                        } else {
                            null to response.code
                        }
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun loadStreamResult(networkLibrary: String?, gqlHeaders: Map<String, String>, channelLogin: String, randomDeviceId: Boolean?, xDeviceId: String?, playerType: String?, supportedCodecs: String?, proxyPlaybackAccessToken: Boolean, proxyHost: String?, proxyPort: Int?, proxyUser: String?, proxyPassword: String?, enableIntegrity: Boolean) {
        if (streamResult.value == null) {
            streamResultJob = viewModelScope.launch {
                try {
                    streamResult.value = playerRepository.loadStreamPlaylistUrl(networkLibrary, gqlHeaders, channelLogin, randomDeviceId, xDeviceId, playerType, supportedCodecs, proxyPlaybackAccessToken, proxyHost, proxyPort, proxyUser, proxyPassword, enableIntegrity)
                } catch (e: Exception) {
                    if (e.message == "failed integrity check" && integrity.value == null) {
                        integrity.value = "refreshStream"
                    }
                }
            }
        }
    }

    fun loadStreamInfo(channelId: String?, channelLogin: String?, viewerCount: Int?, loop: Boolean, networkLibrary: String?, helixHeaders: Map<String, String>, gqlHeaders: Map<String, String>, enableIntegrity: Boolean) {
        if (loop) {
            streamJob?.cancel()
            streamJob = viewModelScope.launch {
                while (isActive) {
                    try {
                        updateStreamInfo(channelId, channelLogin, networkLibrary, helixHeaders, gqlHeaders, enableIntegrity)
                        delay(300000L)
                    } catch (e: Exception) {
                        if (e.message == "failed integrity check" && integrity.value == null) {
                            integrity.value = "stream"
                        }
                        delay(60000L)
                    }
                }
            }
        } else {
            if (viewerCount == null) {
                viewModelScope.launch {
                    try {
                        updateStreamInfo(channelId, channelLogin, networkLibrary, helixHeaders, gqlHeaders, enableIntegrity)
                    } catch (e: Exception) {
                        if (e.message == "failed integrity check" && integrity.value == null) {
                            integrity.value = "stream"
                        }
                    }
                }
            }
        }
    }

    fun markStreamOffline() {
        streamInfoRequestId++
        streamOffline.value = true
    }

    fun markStreamLive() {
        streamOffline.value = false
    }

    fun refreshStreamInfoIfStale(
        channelId: String?,
        channelLogin: String?,
        networkLibrary: String?,
        helixHeaders: Map<String, String>,
        gqlHeaders: Map<String, String>,
        enableIntegrity: Boolean,
        nowElapsedMs: Long = android.os.SystemClock.elapsedRealtime(),
    ) {
        if (!PlayerUptimePolicy.shouldRefreshOnReturn(lastStreamInfoFetchElapsedMs, nowElapsedMs)) return
        if (streamRefreshJob?.isActive == true) return
        streamRefreshJob = viewModelScope.launch {
            try {
                updateStreamInfo(channelId, channelLogin, networkLibrary, helixHeaders, gqlHeaders, enableIntegrity)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Transient return-from-background check: keep existing state on network errors.
            }
        }
    }

    private suspend fun updateStreamInfo(channelId: String?, channelLogin: String?, networkLibrary: String?, helixHeaders: Map<String, String>, gqlHeaders: Map<String, String>, enableIntegrity: Boolean) {
        val requestId = ++streamInfoRequestId
        val loaded = try {
            val response = graphQLRepository.loadQueryUsersStream(
                networkLibrary = networkLibrary,
                headers = gqlHeaders,
                ids = channelId?.let { listOf(it) },
                logins = if (channelId.isNullOrBlank()) channelLogin?.let { listOf(it) } else null,
            )
            if (enableIntegrity) {
                response.errors?.find { it.message == "failed integrity check" }?.let { throw Exception(it.message) }
            }
            response.data!!.users?.firstOrNull()?.let {
                Stream(
                    id = it.stream?.id,
                    channelId = channelId,
                    channelLogin = it.login,
                    channelName = it.displayName,
                    channelImageURL = it.profileImageURL,
                    gameId = it.stream?.game?.id,
                    gameSlug = it.stream?.game?.slug,
                    gameName = it.stream?.game?.displayName,
                    title = it.stream?.broadcaster?.broadcastSettings?.title,
                    thumbnailURL = it.stream?.previewImageURL,
                    createdAt = it.stream?.createdAt?.toString(),
                    viewerCount = it.stream?.viewersCount,
                    tags = it.stream?.freeformTags?.mapNotNull { tag -> tag.name },
                )
            }
        } catch (e: Exception) {
            if (e.message == "failed integrity check") throw e
            if (helixHeaders[C.HEADER_TOKEN].isNullOrBlank()) throw Exception()
            try {
                helixRepository.getStreams(
                    networkLibrary = networkLibrary,
                    headers = helixHeaders,
                    ids = channelId?.let { listOf(it) },
                    logins = if (channelId.isNullOrBlank()) channelLogin?.let { listOf(it) } else null
                ).data.firstOrNull()?.let {
                    Stream(
                        id = it.id,
                        channelId = it.channelId,
                        channelLogin = it.channelLogin,
                        channelName = it.channelName,
                        gameId = it.gameId,
                        gameName = it.gameName,
                        title = it.title,
                        thumbnailURL = it.thumbnailURL,
                        createdAt = it.startedAt,
                        viewerCount = it.viewerCount,
                        tags = it.tags,
                    )
                }
            } catch (e: Exception) {
                val response = graphQLRepository.loadViewerCount(networkLibrary, gqlHeaders, channelLogin)
                if (enableIntegrity) {
                    response.errors?.find { it.message == "failed integrity check" }?.let { throw Exception(it.message) }
                }
                response.data!!.user.stream?.let {
                    Stream(
                        id = it.id,
                        viewerCount = it.viewersCount,
                    )
                }
            }
        }
        if (!PlayerUptimePolicy.isLatestRequest(requestId, streamInfoRequestId)) return
        lastStreamInfoFetchElapsedMs = android.os.SystemClock.elapsedRealtime()
        stream.value = loaded
        streamOffline.value = PlayerUptimePolicy.isStreamOffline(loaded)
    }

    fun loadVideo(networkLibrary: String?, gqlHeaders: Map<String, String>, videoId: String?, playerType: String?, supportedCodecs: String?, enableIntegrity: Boolean) {
        if (videoResult.value == null) {
            videoResultJob = viewModelScope.launch {
                try {
                    val result = playerRepository.loadVideoPlaylistUrl(networkLibrary, gqlHeaders, videoId, playerType, supportedCodecs, enableIntegrity)
                    videoResult.value = result.first
                    backupQualities = result.second
                } catch (e: Exception) {
                    if (e.message == "failed integrity check" && integrity.value == null) {
                        integrity.value = "refreshVideo"
                    }
                }
            }
        }
    }

    fun getVideoPosition(id: Long, durationSeconds: Int, thumbnailUrl: String?, explicitPosition: Long? = null) {
        savedPositionJob = viewModelScope.launch {
            savedPosition.value = explicitPosition ?: networkVideoResumePosition(
                playerRepository.getVideoPosition(id)?.position,
                durationSeconds.toLong() * 1000L,
                thumbnailUrl,
            )
        }
    }

    fun saveVideoPosition(id: Long, position: Long) {
        if (loaded.value) {
            viewModelScope.launch {
                playerRepository.saveVideoPosition(VideoPosition(id, position))
            }
        }
    }

    suspend fun savePosition(id: Long, position: Long) {
        playerRepository.saveVideoPosition(VideoPosition(id, position))
    }

    fun loadVideoStoryboard(networkLibrary: String?, animatedPreviewUrl: String?) {
        if (videoStoryboard.value != null || videoStoryboardJob?.isActive == true) return
        val url = VideoStoryboard.infoUrl(animatedPreviewUrl) ?: return
        videoStoryboardJob = viewModelScope.launch {
            try {
                videoStoryboard.value = playerRepository.loadVideoStoryboard(networkLibrary, url)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Storyboards are optional and unavailable for some processing/private VoDs.
            }
        }
    }

    fun loadMutedSegments(videoId: String, networkLibrary: String?, gqlHeaders: Map<String, String>) {
        if (mutedSegments.value != null || mutedSegmentsJob?.isActive == true) return
        mutedSegmentsJob = viewModelScope.launch {
            try {
                val video = graphQLRepository.loadQueryVideoMutedSegments(networkLibrary, gqlHeaders, videoId).data?.video ?: return@launch
                mutedSegments.value = MutedSegment.fromSeconds(
                    video.muteInfo?.mutedSegmentConnection?.nodes.orEmpty().map { it?.offset to it?.duration }
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // The marks are optional; playback and seeking work without them.
            }
        }
    }

    fun loadGamesList(videoId: String?, networkLibrary: String?, gqlHeaders: Map<String, String>, enableIntegrity: Boolean) {
        if (gamesList.value == null) {
            viewModelScope.launch {
                try {
                    val response = graphQLRepository.loadQueryVideoMoments(networkLibrary, gqlHeaders, videoId)
                    if (enableIntegrity && integrity.value == null) {
                        response.errors?.find { it.message == "failed integrity check" }?.let {
                            integrity.value = "refreshVideo"
                            return@launch
                        }
                    }
                    gamesList.value = response.data!!.video!!.moments!!.edges!!.map { item ->
                        item.node!!.let {
                            Game(
                                id = it.details?.onGameChangeMomentDetails?.game?.id,
                                name = it.details?.onGameChangeMomentDetails?.game?.displayName,
                                boxArtURL = it.details?.onGameChangeMomentDetails?.game?.boxArtURL,
                                vodPosition = it.positionMilliseconds,
                                vodDuration = it.durationMilliseconds,
                            )
                        }
                    }
                } catch (e: Exception) {
                    try {
                        val response = graphQLRepository.loadVideoGames(networkLibrary, gqlHeaders, videoId)
                        if (enableIntegrity && integrity.value == null) {
                            response.errors?.find { it.message == "failed integrity check" }?.let {
                                integrity.value = "refreshVideo"
                                return@launch
                            }
                        }
                        gamesList.value = response.data!!.video.moments.edges.map { item ->
                            item.node.let {
                                Game(
                                    id = it.details?.game?.id,
                                    name = it.details?.game?.displayName,
                                    boxArtURL = it.details?.game?.boxArtURL,
                                    vodPosition = it.positionMilliseconds,
                                    vodDuration = it.durationMilliseconds,
                                )
                            }
                        }
                    } catch (e: Exception) {

                    }
                }
            }
        }
    }

    fun checkBookmark(id: String) {
        viewModelScope.launch {
            isBookmarked.value = bookmarksRepository.getBookmarkByVideoId(id) != null
        }
    }

    fun saveBookmark(filesDir: String, networkLibrary: String?, helixHeaders: Map<String, String>, gqlHeaders: Map<String, String>, videoId: String?, title: String?, uploadDate: String?, durationSeconds: Int?, type: String?, animatedPreviewUrl: String?, channelId: String?, channelLogin: String?, channelName: String?, channelImage: String?, thumbnail: String?, gameId: String?, gameSlug: String?, gameName: String?) {
        viewModelScope.launch {
            val item = videoId?.let { bookmarksRepository.getBookmarkByVideoId(it) }
            if (item != null) {
                bookmarksRepository.deleteBookmark(item)
            } else {
                val downloadedThumbnail = videoId.takeIf { !it.isNullOrBlank() }?.let { id ->
                    thumbnail.takeIf { !it.isNullOrBlank() }?.let {
                        File(filesDir, "thumbnails").mkdir()
                        val path = filesDir + File.separator + "thumbnails" + File.separator + id
                        viewModelScope.launch(Dispatchers.IO) {
                            try {
                                when {
                                    networkLibrary == "HttpEngine" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7 && httpEngine != null -> {
                                        val response = suspendCancellableCoroutine { continuation ->
                                            httpEngine.get().newUrlRequestBuilder(it, cronetExecutor, HttpEngineUtils.byteArrayUrlCallback(continuation)).build().start()
                                        }
                                        if (response.first.httpStatusCode in 200..299) {
                                            FileOutputStream(path).use {
                                                it.write(response.second)
                                            }
                                        }
                                    }
                                    networkLibrary == "Cronet" && cronetEngine != null -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                            val request = UrlRequestCallbacks.forByteArrayBody(RedirectHandlers.alwaysFollow())
                                            cronetEngine.get().newUrlRequestBuilder(it, request.callback, cronetExecutor).build().start()
                                            val response = request.future.get()
                                            if (response.urlResponseInfo.httpStatusCode in 200..299) {
                                                FileOutputStream(path).use {
                                                    it.write(response.responseBody as ByteArray)
                                                }
                                            }
                                        } else {
                                            val response = suspendCancellableCoroutine { continuation ->
                                                cronetEngine.get().newUrlRequestBuilder(it, getByteArrayCronetCallback(continuation), cronetExecutor).build().start()
                                            }
                                            if (response.first.httpStatusCode in 200..299) {
                                                FileOutputStream(path).use {
                                                    it.write(response.second)
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        okHttpClient.newCall(Request.Builder().url(it).build()).execute().use { response ->
                                            if (response.isSuccessful) {
                                                FileOutputStream(path).use { outputStream ->
                                                    response.body.byteStream().use { inputStream ->
                                                        inputStream.copyTo(outputStream)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: Exception) {

                            }
                        }
                        path
                    }
                }
                val downloadedLogo = channelId.takeIf { !it.isNullOrBlank() }?.let { id ->
                    channelImage.takeIf { !it.isNullOrBlank() }?.let {
                        File(filesDir, "profile_pics").mkdir()
                        val path = filesDir + File.separator + "profile_pics" + File.separator + id
                        viewModelScope.launch(Dispatchers.IO) {
                            try {
                                when {
                                    networkLibrary == "HttpEngine" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7 && httpEngine != null -> {
                                        val response = suspendCancellableCoroutine { continuation ->
                                            httpEngine.get().newUrlRequestBuilder(it, cronetExecutor, HttpEngineUtils.byteArrayUrlCallback(continuation)).build().start()
                                        }
                                        if (response.first.httpStatusCode in 200..299) {
                                            FileOutputStream(path).use {
                                                it.write(response.second)
                                            }
                                        }
                                    }
                                    networkLibrary == "Cronet" && cronetEngine != null -> {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                            val request = UrlRequestCallbacks.forByteArrayBody(RedirectHandlers.alwaysFollow())
                                            cronetEngine.get().newUrlRequestBuilder(it, request.callback, cronetExecutor).build().start()
                                            val response = request.future.get()
                                            if (response.urlResponseInfo.httpStatusCode in 200..299) {
                                                FileOutputStream(path).use {
                                                    it.write(response.responseBody as ByteArray)
                                                }
                                            }
                                        } else {
                                            val response = suspendCancellableCoroutine { continuation ->
                                                cronetEngine.get().newUrlRequestBuilder(it, getByteArrayCronetCallback(continuation), cronetExecutor).build().start()
                                            }
                                            if (response.first.httpStatusCode in 200..299) {
                                                FileOutputStream(path).use {
                                                    it.write(response.second)
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        okHttpClient.newCall(Request.Builder().url(it).build()).execute().use { response ->
                                            if (response.isSuccessful) {
                                                FileOutputStream(path).use { outputStream ->
                                                    response.body.byteStream().use { inputStream ->
                                                        inputStream.copyTo(outputStream)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: Exception) {

                            }
                        }
                        path
                    }
                }
                val userTypes = channelId?.let {
                    try {
                        val response = graphQLRepository.loadQueryUsersType(networkLibrary, gqlHeaders, listOf(channelId))
                        response.data!!.users?.firstOrNull()?.let {
                            User(
                                id = it.id,
                                broadcasterType = when {
                                    it.roles?.isPartner == true -> "partner"
                                    it.roles?.isAffiliate == true -> "affiliate"
                                    else -> null
                                },
                                type = when {
                                    it.roles?.isStaff == true -> "staff"
                                    else -> null
                                },
                            )
                        }
                    } catch (e: Exception) {
                        if (!helixHeaders[C.HEADER_TOKEN].isNullOrBlank()) {
                            try {
                                helixRepository.getUsers(
                                    networkLibrary = networkLibrary,
                                    headers = helixHeaders,
                                    ids = listOf(channelId)
                                ).data.firstOrNull()?.let {
                                    User(
                                        id = it.id,
                                        login = it.login,
                                        name = it.displayName,
                                        profileImageURL = it.profileImageURL,
                                        type = it.type,
                                        broadcasterType = it.broadcasterType,
                                        createdAt = it.createdAt,
                                    )
                                }
                            } catch (e: Exception) {
                                null
                            }
                        } else null
                    }
                }
                bookmarksRepository.saveBookmark(
                    Bookmark(
                        videoId = videoId,
                        userId = channelId,
                        userLogin = channelLogin,
                        userName = channelName,
                        userType = userTypes?.type,
                        userBroadcasterType = userTypes?.broadcasterType,
                        userLogo = downloadedLogo,
                        gameId = gameId,
                        gameSlug = gameSlug,
                        gameName = gameName,
                        title = title,
                        createdAt = uploadDate,
                        thumbnail = downloadedThumbnail,
                        type = type,
                        duration = durationSeconds.toString(),
                        animatedPreviewURL = animatedPreviewUrl
                    )
                )
            }
        }
    }

    fun loadClip(networkLibrary: String?, gqlHeaders: Map<String, String>, id: String?, supportedCodecs: String?, enableIntegrity: Boolean) {
        if (clipUrls.value == null) {
            clipUrlsJob = viewModelScope.launch {
                try {
                    clipUrls.value = playerRepository.loadClipQualities(networkLibrary, gqlHeaders, id, supportedCodecs, enableIntegrity) ?: emptyList()
                } catch (e: Exception) {
                    if (e.message == "failed integrity check" && integrity.value == null) {
                        integrity.value = "refreshClip"
                    } else {
                        clipUrls.value = emptyList()
                    }
                }
            }
        }
    }

    fun getOfflineVideoPosition(id: Int) {
        savedOfflineVideoPositionJob = viewModelScope.launch {
            val video = offlineRepository.getVideoById(id)
            savedOfflineVideoPosition.value = videoResumePosition(video?.lastWatchPosition, video?.duration)
        }
    }

    fun saveOfflineVideoPosition(id: Int, position: Long) {
        if (loaded.value) {
            viewModelScope.launch {
                offlineRepository.updateVideoPosition(id, position)
            }
        }
    }

    fun isFollowingChannel(userId: String?, channelId: String?, channelLogin: String?, setting: Int, networkLibrary: String?, gqlHeaders: Map<String, String>, helixHeaders: Map<String, String>) {
        if (_isFollowing.value == null) {
            viewModelScope.launch {
                try {
                    if (!channelId.isNullOrBlank()) {
                        if (setting == 0 && !userId.isNullOrBlank() && userId != channelId &&
                            (!gqlHeaders[C.HEADER_TOKEN].isNullOrBlank() || !helixHeaders[C.HEADER_TOKEN].isNullOrBlank())
                        ) {
                            try {
                                if (gqlHeaders[C.HEADER_TOKEN].isNullOrBlank()) throw Exception()
                                val follower = graphQLRepository.loadQueryFollowingUser(
                                    networkLibrary = networkLibrary,
                                    headers = gqlHeaders,
                                    id = channelId,
                                    login = channelLogin.takeIf { channelId.isBlank() },
                                ).data?.user?.self?.follower
                                _isFollowing.value = follower?.followedAt != null
                            } catch (e: Exception) {
                                val following = helixRepository.getUserFollows(
                                    networkLibrary = networkLibrary,
                                    headers = helixHeaders,
                                    userId = userId,
                                    targetId = channelId,
                                ).data.firstOrNull()?.id == channelId
                                _isFollowing.value = following
                            }
                        } else {
                            _isFollowing.value = localFollowsChannel.getFollowByUserId(channelId) != null
                        }
                    }
                } catch (e: Exception) {

                }
            }
        }
    }

    fun saveFollowChannel(userId: String?, channelId: String?, channelLogin: String?, channelName: String?, setting: Int, liveNotificationsEnabled: Boolean, disableNotifications: Boolean, startedAt: String?, networkLibrary: String?, gqlHeaders: Map<String, String>, enableIntegrity: Boolean) {
        viewModelScope.launch {
            try {
                if (!channelId.isNullOrBlank()) {
                    if (setting == 0 && !gqlHeaders[C.HEADER_TOKEN].isNullOrBlank() && userId != channelId) {
                        val errorMessage = graphQLRepository.loadFollowUser(networkLibrary, gqlHeaders, channelId, disableNotifications).also { response ->
                            if (enableIntegrity && integrity.value == null) {
                                response.errors?.find { it.message == "failed integrity check" }?.let {
                                    integrity.value = "follow"
                                    return@launch
                                }
                            }
                        }.errors?.firstOrNull()?.message
                        if (!errorMessage.isNullOrBlank()) {
                            follow.value = Pair(true, errorMessage)
                        } else {
                            shownNotificationsRepository.accountNotificationChanged(userId, channelId, !disableNotifications)
                            _isFollowing.value = true
                            follow.value = Pair(true, null)
                            if (liveNotificationsEnabled) {
                                startedAt.takeUnless { it.isNullOrBlank() }?.let { liveNotificationStartedAt(it) }?.let {
                                    shownNotificationsRepository.saveList(listOf(ShownNotification(channelId, it)))
                                }
                            }
                        }
                    } else {
                        localFollowsChannel.saveFollow(LocalFollowChannel(channelId, channelLogin, channelName))
                        _isFollowing.value = true
                        follow.value = Pair(true, null)
                        if (!disableNotifications) {
                            notificationUsersRepository.saveUser(NotificationUser(channelId))
                        }
                        if (liveNotificationsEnabled) {
                            startedAt.takeUnless { it.isNullOrBlank() }?.let { liveNotificationStartedAt(it) }?.let {
                                shownNotificationsRepository.saveList(listOf(ShownNotification(channelId, it)))
                            }
                        }
                    }
                }
            } catch (e: Exception) {

            }
        }
    }

    fun deleteFollowChannel(userId: String?, channelId: String?, setting: Int, networkLibrary: String?, gqlHeaders: Map<String, String>, enableIntegrity: Boolean) {
        viewModelScope.launch {
            try {
                if (!channelId.isNullOrBlank()) {
                    if (setting == 0 && !gqlHeaders[C.HEADER_TOKEN].isNullOrBlank() && userId != channelId) {
                        val errorMessage = graphQLRepository.loadUnfollowUser(networkLibrary, gqlHeaders, channelId).also { response ->
                            if (enableIntegrity && integrity.value == null) {
                                response.errors?.find { it.message == "failed integrity check" }?.let {
                                    integrity.value = "unfollow"
                                    return@launch
                                }
                            }
                        }.errors?.firstOrNull()?.message
                        if (!errorMessage.isNullOrBlank()) {
                            follow.value = Pair(false, errorMessage)
                        } else {
                            shownNotificationsRepository.accountNotificationChanged(userId, channelId, false)
                            _isFollowing.value = false
                            follow.value = Pair(false, null)
                        }
                    } else {
                        localFollowsChannel.getFollowByUserId(channelId)?.let { localFollowsChannel.deleteFollow(it) }
                        _isFollowing.value = false
                        follow.value = Pair(false, null)
                        notificationUsersRepository.deleteUser(NotificationUser(channelId))
                    }
                }
            } catch (e: Exception) {

            }
        }
    }

    fun saveTranslateAllMessagesUser(channelId: String) {
        viewModelScope.launch {
            translateAllMessagesUsersRepository.saveUser(TranslateAllMessagesUser(channelId))
        }
    }

    sealed interface VodResumeReadState {
        data object Idle : VodResumeReadState
        data object Loading : VodResumeReadState
        data class Succeeded(val videoId: String, val accountId: String, val remoteSeconds: Long?) : VodResumeReadState
        data class Failed(val videoId: String) : VodResumeReadState
    }

    private val _vodResumeReadState = MutableStateFlow<VodResumeReadState>(VodResumeReadState.Idle)
    val vodResumeReadState: StateFlow<VodResumeReadState> = _vodResumeReadState

    fun startTwitchVodResumeRead(sync: TwitchVodResumeSync, videoId: String) {
        if (_vodResumeReadState.value !is VodResumeReadState.Idle) return
        val account = sync.snapshotAccount()
        if (account == null) {
            _vodResumeReadState.value = VodResumeReadState.Failed(videoId)
            return
        }
        _vodResumeReadState.value = VodResumeReadState.Loading
        viewModelScope.launch {
            val result = sync.readPosition(videoId, account)
            _vodResumeReadState.value = result.fold(
                onSuccess = { VodResumeReadState.Succeeded(videoId, account.id, it.seconds) },
                onFailure = { VodResumeReadState.Failed(videoId) },
            )
        }
    }

    fun deleteTranslateAllMessagesUser(channelId: String) {
        viewModelScope.launch {
            translateAllMessagesUsersRepository.deleteUser(TranslateAllMessagesUser(channelId))
        }
    }

    suspend fun loadLiveFollowedChannels(context: Context): Result<List<Stream>> {
        val prefs = context.prefs()
        val apiPref = (prefs.getString(C.API_PREFS_FOLLOWED_STREAMS, null) ?: C.DEFAULT_API_PREFS_FOLLOWED_STREAMS)
            .split(',')
            .mapNotNull { entry ->
                val split = entry.split(':')
                val key = split.getOrNull(0)
                val enabled = split.getOrNull(1) != "0"
                if (enabled && !key.isNullOrBlank()) key else null
            }
        val dataSource = FollowedStreamsDataSource(
            userId = context.tokenPrefs().getString(C.USER_ID, null),
            localFollowsChannel = localFollowsChannel,
            gqlHeaders = TwitchApiHelper.getGQLHeaders(context, true),
            graphQLRepository = graphQLRepository,
            helixHeaders = TwitchApiHelper.getHelixHeaders(context),
            helixRepository = helixRepository,
            enableIntegrity = prefs.getBoolean(C.ENABLE_INTEGRITY, false),
            apiPref = apiPref,
            networkLibrary = prefs.getString(C.NETWORK_LIBRARY, "OkHttp"),
            failOnAllApiErrors = true,
        )
        return try {
            val allStreams = mutableListOf<Stream>()
            var nextKey: Int? = null
            var pagesLoaded = 0
            do {
                val params: PagingSource.LoadParams<Int> = if (nextKey == null) {
                    PagingSource.LoadParams.Refresh(key = null, loadSize = 100, placeholdersEnabled = false)
                } else {
                    PagingSource.LoadParams.Append(key = nextKey, loadSize = 100, placeholdersEnabled = false)
                }
                when (val result = dataSource.load(params)) {
                    is PagingSource.LoadResult.Page -> {
                        allStreams.addAll(result.data)
                        nextKey = result.nextKey
                    }
                    is PagingSource.LoadResult.Error -> {
                        if (allStreams.isEmpty()) return Result.failure(result.throwable)
                        break
                    }
                    is PagingSource.LoadResult.Invalid -> break
                }
                pagesLoaded++
            } while (nextKey != null && pagesLoaded < 5)
            Result.success(allStreams)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
