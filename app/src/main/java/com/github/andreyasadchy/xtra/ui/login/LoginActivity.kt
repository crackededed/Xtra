package com.github.andreyasadchy.xtra.ui.login

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.content.res.use
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebResourceErrorCompat
import androidx.webkit.WebViewClientCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.ActivityLoginBinding
import com.github.andreyasadchy.xtra.repository.AuthRepository
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.applyRestingOrientation
import com.github.andreyasadchy.xtra.util.applyTheme
import com.github.andreyasadchy.xtra.util.getAlertDialogBuilder
import com.github.andreyasadchy.xtra.util.getSafeBoolean
import com.github.andreyasadchy.xtra.util.isLightTheme
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.github.andreyasadchy.xtra.util.isTelevision
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.regex.Pattern
import java.net.URLEncoder
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class LoginActivity : AppCompatActivity() {

    @Inject
    lateinit var authRepository: AuthRepository

    private val tokenPattern = Pattern.compile("token=(.+?)(?=&)")
    private var helixToken: String? = null
    private var gqlClientId: String? = null
    private var gqlToken: String? = null
    private var gqlWebClientId: String? = null
    private var gqlWebToken: String? = null
    private var userId: String? = null
    private var userLogin: String? = null
    private var readHeaders = false
    private var readHeaders2 = false
    private var checkUrl = false
    private var deviceCodeController: DeviceCodeLoginController? = null
    private var renderedDeviceCode: String? = null
    private var clipCredentials: ClipCredentials? = null

    private val reauthorize get() = intent?.getBooleanExtra(EXTRA_REAUTHORIZE, false) == true
    private val clipDeviceAuth get() = intent?.getBooleanExtra(EXTRA_CLIP_DEVICE_AUTH, false) == true

    /** These modes add permissions, so the sign-in stays in place unless they finish successfully. */
    private val preservesSignIn get() = reauthorize || clipDeviceAuth

    private lateinit var binding: ActivityLoginBinding

    /** The night-mode bits of the configuration the screen is colored for. */
    private var nightMode = Configuration.UI_MODE_NIGHT_UNDEFINED

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        applyRestingOrientation()
        nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            binding.root.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = insets.top
                leftMargin = insets.left
                rightMargin = insets.right
                bottomMargin = insets.bottom
            }
            windowInsets
        }
        with(binding) {
            val networkLibrary = prefs().getString(C.NETWORK_LIBRARY, "OkHttp")
            val helixHeaders = TwitchApiHelper.getHelixHeaders(this@LoginActivity)
            val helixClientId = helixHeaders[C.HEADER_CLIENT_ID]
            val oldHelixToken = helixHeaders[C.HEADER_TOKEN]?.removePrefix("Bearer ")
            val gqlHeaders = TwitchApiHelper.getGQLHeaders(this@LoginActivity, true)
            val oldGQLToken = gqlHeaders[C.HEADER_TOKEN]?.removePrefix("OAuth ")
            val oldGQLWebToken = tokenPrefs().getString(C.GQL_TOKEN_WEB, null)
            if (!preservesSignIn) {
                Reauthorization.revokePending(tokenPrefs()) { body, answered -> authRepository.revokeInBackground(networkLibrary, body, answered) }
                ClipAuthorization.load(tokenPrefs())?.let { clip ->
                    ClipAuthorization.clear(tokenPrefs())
                    authRepository.revokeInBackground(networkLibrary, RevokeTarget(clip.clientId, clip.token).body)
                }
                if (!oldGQLToken.isNullOrBlank() || !oldHelixToken.isNullOrBlank()) {
                    TwitchApiHelper.checkedValidation = false
                    tokenPrefs().edit {
                        putString(C.TOKEN, null)
                        putString(C.GQL_HEADERS, null)
                        putLong(C.INTEGRITY_EXPIRATION, 0)
                        putString(C.GQL_TOKEN2, null)
                        putString(C.GQL_TOKEN_WEB, null)
                        putString(C.USER_ID, null)
                        putString(C.USERNAME, null)
                    }
                    if (!helixClientId.isNullOrBlank() && !oldHelixToken.isNullOrBlank()) {
                        authRepository.revokeInBackground(networkLibrary, RevokeTarget(helixClientId, oldHelixToken).body)
                    }
                    val gqlClientId = gqlHeaders[C.HEADER_CLIENT_ID]
                    if (!gqlClientId.isNullOrBlank() && !oldGQLToken.isNullOrBlank() && oldGQLToken != oldGQLWebToken) {
                        authRepository.revokeInBackground(networkLibrary, RevokeTarget(gqlClientId, oldGQLToken).body)
                    }
                    val gqlWebClientId = prefs().getString(C.GQL_CLIENT_ID_WEB, "kimne78kx3ncx6brgo4mv6wki5h1ko")
                    if (!gqlWebClientId.isNullOrBlank() && !oldGQLWebToken.isNullOrBlank()) {
                        authRepository.revokeInBackground(networkLibrary, RevokeTarget(gqlWebClientId, oldGQLWebToken).body)
                    }
                }
            }
            if (prefs().getString(C.GQL_CLIENT_ID2, "kd1unb4b3q4t58fwlpcbzcbnm76a8fp") == "kd1unb4b3q4t58fwlpcbzcbnm76a8fp") {
                prefs().edit {
                    putString(C.GQL_CLIENT_ID2, "ue6666qo983tsx6so1t0vnawi233wa")
                    putString(C.GQL_REDIRECT2, "https://www.twitch.tv/settings/connections")
                }
            }
            val apiSetting = if (reauthorize) API_HELIX_ONLY else prefs().getString(C.API_LOGIN, "0")?.toInt() ?: 0
            val helixRedirect = prefs().getString(C.HELIX_REDIRECT, "https://localhost")
            val helixScopes = listOf(
                "channel:edit:commercial", // channels/commercial
                "channel:manage:broadcast", // streams/markers
                "channel:manage:moderators", // moderation/moderators
                "channel:manage:raids", // raids
                "channel:manage:vips", // channels/vips
                "channel:moderate",
                "chat:edit", // irc
                "chat:read", // irc
                "clips:edit", // clips
                "moderator:manage:announcements", // chat/announcements
                "moderator:manage:banned_users", // moderation/bans
                "moderator:manage:chat_messages", // moderation/chat
                "moderator:manage:chat_settings", // chat/settings
                "moderator:read:chatters", // chat/chatters
                "moderator:read:followers", // channels/followers
                "user:manage:chat_color", // chat/color
                "user:manage:whispers", // whispers
                "user:read:chat",
                "user:read:emotes", // chat/emotes/user
                "user:read:follows", // streams/followed, channels/followed
                "user:write:chat", // chat/messages
            )
            val helixAuthUrl = "https://id.twitch.tv/oauth2/authorize".toUri().buildUpon().apply {
                appendQueryParameter("response_type", "token")
                appendQueryParameter("client_id", helixClientId)
                appendQueryParameter("redirect_uri", helixRedirect)
                appendQueryParameter("scope", helixScopes.joinToString(" "))
            }.build().toString()
            webView.visibility = View.VISIBLE
            textZoom.visibility = View.VISIBLE
            havingTrouble.visibility = View.VISIBLE
            setupButtons(networkLibrary, helixClientId, helixAuthUrl)
            if (isTelevision() && !preservesSignIn) {
                deviceCodeLogin.visibility = View.VISIBLE
                deviceCodeLogin.setOnClickListener {
                    getAlertDialogBuilder()
                        .setMessage(R.string.device_code_limitations)
                        .setPositiveButton(android.R.string.ok) { _, _ ->
                            setupExternalCodeLogin(networkLibrary, helixClientId, helixAuthUrl)
                        }
                        .setNegativeButton(android.R.string.cancel, null)
                        .show()
                }
                havingTrouble.isFocusable = true
                havingTrouble.isClickable = true
                deviceCodeLogin.requestFocus()
            }
            // A rebuilt screen, as after Android closed the app in the background, keeps the
            // cookies of the sign-in begun here, so a Twitch session already open continues it.
            if (!preservesSignIn && savedInstanceState == null) {
                CookieManager.getInstance().removeAllCookies(null)
            }
            LoginThemeRefresh.applyDarkMode(webView, this@LoginActivity.isLightTheme)
            webView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                builtInZoomControls = true
                displayZoomControls = false
            }
            webView.webChromeClient = WebChromeClient()
            webView.webViewClient = object : WebViewClientCompat() {

                override fun shouldInterceptRequest(view: WebView, webViewRequest: WebResourceRequest): WebResourceResponse? {
                    if (readHeaders) {
                        val token = webViewRequest.requestHeaders.entries.firstOrNull {
                            it.key.equals(C.HEADER_TOKEN, true) && !it.value.equals("undefined", true)
                        }?.value?.removePrefix("OAuth ")
                        if (!token.isNullOrBlank()) {
                            val clientId = webViewRequest.requestHeaders.entries.firstOrNull { it.key.equals(C.HEADER_CLIENT_ID, true) }?.value
                            readHeaders = false
                            lifecycleScope.launch {
                                val valid = validateGQLToken(networkLibrary, clientId, token)
                                if (prefs().getBoolean(C.ENABLE_INTEGRITY, false)) {
                                    if (valid) {
                                        TwitchApiHelper.checkedValidation = true
                                        tokenPrefs().edit {
                                            putLong(C.INTEGRITY_EXPIRATION, 0)
                                            putString(C.GQL_HEADERS, JSONObject(mapOf(
                                                C.HEADER_CLIENT_ID to clientId,
                                                C.HEADER_TOKEN to "OAuth $token"
                                            )).toString())
                                            if (!helixToken.isNullOrBlank()) {
                                                putString(C.TOKEN, helixToken)
                                            }
                                            putString(C.USER_ID, userId)
                                            putString(C.USERNAME, userLogin)
                                        }
                                        setResult(RESULT_OK)
                                        finish()
                                    } else {
                                        if (!helixToken.isNullOrBlank()) {
                                            done()
                                        } else {
                                            error()
                                            readHeaders = true
                                            view.loadUrl("https://www.twitch.tv/login")
                                        }
                                    }
                                } else {
                                    if (valid) {
                                        gqlWebClientId = clientId
                                        gqlWebToken = token
                                        var getTvToken = false
                                        this@LoginActivity.getAlertDialogBuilder()
                                            .setMessage(getString(R.string.tv_login_message))
                                            .setPositiveButton(android.R.string.ok) { _, _ ->
                                                getTvToken = true
                                            }
                                            .setNegativeButton(getString(android.R.string.cancel), null)
                                            .setOnDismissListener {
                                                if (getTvToken) {
                                                    setupSecondaryWebView(networkLibrary, helixClientId, helixAuthUrl)
                                                } else {
                                                    done()
                                                }
                                            }
                                            .show()
                                    } else {
                                        if (!helixToken.isNullOrBlank()) {
                                            done()
                                        } else {
                                            error()
                                            readHeaders = true
                                            view.loadUrl("https://www.twitch.tv/login")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    return super.shouldInterceptRequest(view, webViewRequest)
                }

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (checkUrl) {
                        loginIfValidUrl(request.url.toString(), networkLibrary, helixClientId, helixAuthUrl, apiSetting)
                    }
                    return super.shouldOverrideUrlLoading(view, request)
                }

                @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                    if (!WebViewFeature.isFeatureSupported(WebViewFeature.SHOULD_OVERRIDE_WITH_REDIRECTS)) {
                        if (checkUrl && url != null) {
                            loginIfValidUrl(url, networkLibrary, helixClientId, helixAuthUrl, apiSetting)
                        }
                    }
                    return super.shouldOverrideUrlLoading(view, url)
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceErrorCompat) {
                    super.onReceivedError(view, request, error)
                    if (request.isForMainFrame) {
                        val errorCode = if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_CODE)) {
                            error.errorCode
                        } else null
                        val errorMessage = if (errorCode == ERROR_FAILED_SSL_HANDSHAKE) {
                            getString(R.string.browser_workaround)
                        } else {
                            getString(R.string.error, "${errorCode ?: ""} ${
                                if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_RESOURCE_ERROR_GET_DESCRIPTION)) {
                                    error.description
                                } else ""
                            }")
                        }
                        val html = "<html><body><div align=\"center\">$errorMessage</div></body>"
                        view.loadUrl("about:blank")
                        view.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                }

                @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
                override fun onReceivedError(view: WebView?, errorCode: Int, description: String?, failingUrl: String?) {
                    super.onReceivedError(view, errorCode, description, failingUrl)
                    if (!WebViewFeature.isFeatureSupported(WebViewFeature.RECEIVE_WEB_RESOURCE_ERROR)) {
                        val errorMessage = if (errorCode == ERROR_FAILED_SSL_HANDSHAKE) {
                            getString(R.string.browser_workaround)
                        } else {
                            getString(R.string.error, "$errorCode $description")
                        }
                        val html = "<html><body><div align=\"center\">$errorMessage</div></body>"
                        view?.loadUrl("about:blank")
                        view?.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    }
                }
            }
            when {
                clipDeviceAuth -> setupExternalCodeLogin(networkLibrary, helixClientId, helixAuthUrl)
                apiSetting == 1 -> {
                    readHeaders = true
                    webView.loadUrl("https://www.twitch.tv/login")
                }
                else -> {
                    checkUrl = true
                    webView.loadUrl(helixAuthUrl)
                }
            }
        }
    }

    private fun setupButtons(networkLibrary: String?, helixClientId: String?, helixAuthUrl: String) {
        with(binding) {
            textZoom.setOnClickListener {
                val slider = Slider(this@LoginActivity).apply {
                    value = (webView.settings.textZoom.toFloat() / 100)
                }
                this@LoginActivity.getAlertDialogBuilder()
                    .setTitle(getString(R.string.text_size))
                    .setView(LinearLayout(this@LoginActivity).apply {
                        addView(slider)
                        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()
                        setPadding(padding, 0, padding, 0)
                    })
                    .setPositiveButton(getString(android.R.string.ok)) { _, _ ->
                        webView.settings.textZoom = (slider.value * 100).roundToInt()
                    }
                    .setNegativeButton(getString(android.R.string.cancel), null)
                    .show()
            }
            havingTrouble.setOnClickListener {
                val textInput = TextInputLayout(this@LoginActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                }
                textInput.addView(TextInputEditText(textInput.context).apply {
                    maxLines = 2
                })
                this@LoginActivity.getAlertDialogBuilder()
                    .setMessage(getString(R.string.external_login_message))
                    .setView(LinearLayout(this@LoginActivity).apply {
                        addView(textInput)
                        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20f, resources.displayMetrics).toInt()
                        setPadding(padding, padding, padding, 0)
                    })
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        val text = textInput.editText?.text
                        if (!text.isNullOrBlank()) {
                            val matcher = tokenPattern.matcher(text)
                            if (matcher.find()) {
                                val token = matcher.group(1)
                                if (!token.isNullOrBlank()) {
                                    lifecycleScope.launch {
                                        val valid = validateHelixToken(networkLibrary, helixClientId, token)
                                        if (valid && reauthorize) {
                                            helixToken = token
                                            done()
                                        } else if (valid) {
                                            helixToken = token
                                            var getTvToken = false
                                            this@LoginActivity.getAlertDialogBuilder()
                                                .setMessage(getString(R.string.external_tv_login_message))
                                                .setPositiveButton(android.R.string.ok) { _, _ ->
                                                    getTvToken = true
                                                }
                                                .setNegativeButton(getString(android.R.string.cancel), null)
                                                .setOnDismissListener {
                                                    if (getTvToken) {
                                                        setupExternalCodeLogin(networkLibrary, helixClientId, helixAuthUrl)
                                                    } else {
                                                        done()
                                                    }
                                                }
                                                .show()
                                        } else {
                                            Toast.makeText(this@LoginActivity, R.string.invalid_url, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else {
                                    Toast.makeText(this@LoginActivity, R.string.invalid_url, Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(this@LoginActivity, R.string.invalid_url, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .setNeutralButton(R.string.open_url) { _, _ ->
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, helixAuthUrl.toUri()).apply {
                                addCategory(Intent.CATEGORY_BROWSABLE)
                            }
                            startActivity(intent)
                            webView.reload()
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(this@LoginActivity, R.string.no_browser_found, Toast.LENGTH_LONG).show()
                        }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newNightMode = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (newNightMode == nightMode) return
        nightMode = newNightMode
        // The manifest keeps this screen alive through a uiMode change, so the sign-in in
        // progress survives; its colors follow the system theme here instead (#118).
        if (prefs().getSafeBoolean(C.UI_THEME_FOLLOW_SYSTEM, false)) refreshTheme()
    }

    private fun refreshTheme() {
        applyTheme()
        obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground)).use { it.getDrawable(0) }
            ?.let { window.setBackgroundDrawable(it) }
        LoginThemeRefresh.apply(this, R.layout.activity_login, binding.root)
        LoginThemeRefresh.applyDarkMode(binding.webView, isLightTheme)
        // Only once it is set up: its profile must be chosen before anything else touches it.
        if (binding.secondaryWebView.isVisible) LoginThemeRefresh.applyDarkMode(binding.secondaryWebView, isLightTheme)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupSecondaryWebView(networkLibrary: String?, helixClientId: String?, helixAuthUrl: String) {
        with(binding) {
            webView.visibility = View.INVISIBLE
            secondaryWebView.visibility = View.VISIBLE
            textZoom.setOnClickListener {
                val slider = Slider(this@LoginActivity).apply {
                    value = (secondaryWebView.settings.textZoom.toFloat() / 100)
                }
                this@LoginActivity.getAlertDialogBuilder()
                    .setTitle(getString(R.string.text_size))
                    .setView(LinearLayout(this@LoginActivity).apply {
                        addView(slider)
                        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()
                        setPadding(padding, 0, padding, 0)
                    })
                    .setPositiveButton(getString(android.R.string.ok)) { _, _ ->
                        secondaryWebView.settings.textZoom = (slider.value * 100).roundToInt()
                    }
                    .setNegativeButton(getString(android.R.string.cancel), null)
                    .show()
            }
            havingTrouble.text = getString(R.string.next)
            havingTrouble.setOnClickListener {
                secondaryWebView.visibility = View.GONE
                webView.visibility = View.VISIBLE
                havingTrouble.text = getString(R.string.trouble_logging_in)
                setupButtons(networkLibrary, helixClientId, helixAuthUrl)
                if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                    CookieManager.getInstance().setCookie("https://www.twitch.tv", "auth-token=$gqlWebToken")
                }
                webView.loadUrl("https://www.twitch.tv/activate")
            }
            readHeaders2 = true
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                WebViewCompat.setProfile(secondaryWebView, "profile2")
            } else {
                CookieManager.getInstance().removeAllCookies(null)
            }
            LoginThemeRefresh.applyDarkMode(secondaryWebView, this@LoginActivity.isLightTheme)
            secondaryWebView.settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                builtInZoomControls = true
                displayZoomControls = false
            }
            secondaryWebView.webChromeClient = WebChromeClient()
            secondaryWebView.webViewClient = object : WebViewClientCompat() {
                override fun shouldInterceptRequest(view: WebView, webViewRequest: WebResourceRequest): WebResourceResponse? {
                    if (readHeaders2) {
                        val token = webViewRequest.requestHeaders.entries.firstOrNull {
                            it.key.equals(C.HEADER_TOKEN, true) && !it.value.equals("undefined", true)
                        }?.value?.removePrefix("OAuth ")
                        if (!token.isNullOrBlank() && token != gqlWebToken) {
                            val clientId = webViewRequest.requestHeaders.entries.firstOrNull { it.key.equals(C.HEADER_CLIENT_ID, true) }?.value
                            if (!clientId.isNullOrBlank() && clientId != gqlWebClientId) {
                                readHeaders2 = false
                                lifecycleScope.launch {
                                    val valid = validateGQLToken(networkLibrary, clientId, token)
                                    if (valid) {
                                        gqlClientId = clientId
                                        gqlToken = token
                                        done()
                                    } else {
                                        if (!helixToken.isNullOrBlank()) {
                                            done()
                                        } else {
                                            error()
                                            secondaryWebView.visibility = View.GONE
                                            webView.visibility = View.VISIBLE
                                            havingTrouble.text = getString(R.string.trouble_logging_in)
                                            setupButtons(networkLibrary, helixClientId, helixAuthUrl)
                                            readHeaders = true
                                            webView.loadUrl("https://www.twitch.tv/login")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    return super.shouldInterceptRequest(view, webViewRequest)
                }
            }
            secondaryWebView.loadUrl("https://android.tv.twitch.tv/login")
        }
    }

    private fun loginIfValidUrl(url: String, networkLibrary: String?, helixClientId: String?, helixAuthUrl: String, apiSetting: Int) {
        with(binding) {
            val matcher = tokenPattern.matcher(url)
            if (matcher.find()) {
                val token = matcher.group(1)
                if (!token.isNullOrBlank()) {
                    checkUrl = false
                    webView.visibility = View.GONE
                    textZoom.visibility = View.GONE
                    havingTrouble.visibility = View.GONE
                    progressBar.visibility = View.VISIBLE
                    lifecycleScope.launch {
                        val valid = validateHelixToken(networkLibrary, helixClientId, token)
                        if (apiSetting == 0) {
                            if (valid) {
                                helixToken = token
                            }
                            webView.visibility = View.VISIBLE
                            textZoom.visibility = View.VISIBLE
                            havingTrouble.visibility = View.VISIBLE
                            progressBar.visibility = View.GONE
                            readHeaders = true
                            webView.loadUrl("https://www.twitch.tv/login")
                        } else {
                            if (valid) {
                                helixToken = token
                                done()
                            } else {
                                error()
                                checkUrl = true
                                webView.loadUrl(helixAuthUrl)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupExternalCodeLogin(networkLibrary: String?, helixClientId: String?, helixAuthUrl: String) {
        deviceCodeController?.dispose()
        renderedDeviceCode = null
        binding.webView.visibility = View.GONE
        binding.secondaryWebView.visibility = View.GONE
        binding.textZoom.visibility = View.GONE
        binding.havingTrouble.visibility = View.GONE
        binding.deviceCodeLogin.visibility = View.GONE
        binding.deviceCodePane.root.visibility = View.VISIBLE
        binding.webView.stopLoading()
        binding.secondaryWebView.stopLoading()
        readHeaders = false
        readHeaders2 = false
        checkUrl = false
        val clientId = if (clipDeviceAuth) helixClientId else prefs().getString(C.GQL_CLIENT_ID2, "ue6666qo983tsx6so1t0vnawi233wa")
        val panel = binding.deviceCodePane
        if (clipDeviceAuth) {
            panel.browserSignIn.isVisible = false
            panel.codeInstructions.setText(R.string.clip_device_instructions)
        }
        panel.codeText.isFocusable = !isTelevision()
        panel.copyCode.isVisible = !isTelevision()
        panel.browserSignIn.setOnClickListener {
            deviceCodeController?.dispose()
            deviceCodeController = null
            renderedDeviceCode = null
            panel.codeQr.setImageDrawable(null)
            panel.root.visibility = View.GONE
            binding.webView.visibility = View.VISIBLE
            binding.textZoom.visibility = View.VISIBLE
            binding.havingTrouble.visibility = View.VISIBLE
            binding.deviceCodeLogin.isVisible = isTelevision()
            setupButtons(networkLibrary, helixClientId, helixAuthUrl)
            if (prefs().getString(C.API_LOGIN, "0") == "1" || !helixToken.isNullOrBlank()) {
                readHeaders = true
                binding.webView.loadUrl("https://www.twitch.tv/login")
            } else {
                checkUrl = true
                binding.webView.loadUrl(helixAuthUrl)
            }
            if (isTelevision()) binding.deviceCodeLogin.requestFocus()
        }
        val controller = DeviceCodeLoginController(lifecycleScope, SystemClock::elapsedRealtime,
            request = {
                val scopes = if (clipDeviceAuth) URLEncoder.encode(ClipAuthorization.SCOPES, "UTF-8") else "channel_read+chat%3Aread+user_blocks_edit+user_blocks_read+user_follows_edit+user_read"
                authRepository.getDeviceCode(networkLibrary, "client_id=${URLEncoder.encode(clientId, "UTF-8")}&scopes=$scopes")
            },
            check = { code ->
                if (clipDeviceAuth) checkClipDeviceApproval(networkLibrary, clientId, code) else checkDeviceApproval(networkLibrary, clientId, code)
            },
            authorized = { token ->
                if (clipDeviceAuth) {
                    finishClipAuthorization()
                    return@DeviceCodeLoginController
                }
                if (token != null) {
                    gqlClientId = clientId
                    gqlToken = token
                }
                done()
            },
            changed = ::renderDeviceCode)
        deviceCodeController = controller
        panel.retryCode.setOnClickListener { controller.requestCode() }
        panel.next.setOnClickListener { controller.checkApproval() }
        controller.resume()
        controller.requestCode()
    }

    internal suspend fun checkDeviceApproval(networkLibrary: String?, clientId: String?, code: String): DeviceCodeLoginController.Approval {
        val response = authRepository.getToken(networkLibrary,
            "client_id=${URLEncoder.encode(clientId, "UTF-8")}&device_code=${URLEncoder.encode(code, "UTF-8")}&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code")
        val token = response.token
        if (!token.isNullOrBlank()) {
            if (validateGQLToken(networkLibrary, clientId, token)) return DeviceCodeLoginController.Approval.Token(token)
            // The optional device grant must not discard the Helix account already validated above.
            if (!helixToken.isNullOrBlank()) return DeviceCodeLoginController.Approval.ExistingAccount
            throw DeviceCodeLoginController.Rejected(DeviceCodeLoginController.Failure.VALIDATION_FAILED)
        }
        return deviceApprovalStatus(response.message)
    }

    /** Approves the separate clip grant without replacing any stored sign-in. */
    internal suspend fun checkClipDeviceApproval(networkLibrary: String?, clientId: String?, code: String): DeviceCodeLoginController.Approval {
        val response = authRepository.getToken(networkLibrary,
            "client_id=${URLEncoder.encode(clientId, "UTF-8")}&scopes=${URLEncoder.encode(ClipAuthorization.SCOPES, "UTF-8")}&device_code=${URLEncoder.encode(code, "UTF-8")}&grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code")
        val token = response.token
        if (!token.isNullOrBlank()) {
            if (clientId.isNullOrBlank() || !clipGrantUsable(networkLibrary, clientId, token)) {
                throw DeviceCodeLoginController.Rejected(DeviceCodeLoginController.Failure.VALIDATION_FAILED)
            }
            clipCredentials = ClipAuthorization.fromGrant(clientId, response, System.currentTimeMillis())
            return DeviceCodeLoginController.Approval.Token(token)
        }
        return deviceApprovalStatus(response.message)
    }

    /**
     * Twitch just issued this token and its code works only once, so only a clear answer rejects
     * it: a refusal, or a token for another app. Anything inconclusive, such as a lost connection
     * or a 503, must not cost the viewer their approval. A bad token is refused when used.
     */
    private suspend fun clipGrantUsable(networkLibrary: String?, clientId: String, token: String): Boolean = try {
        authRepository.validate(networkLibrary, TwitchApiHelper.addTokenPrefixHelix(token)).clientId == clientId
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        !(failure is IllegalStateException && failure.message == "401")
    }

    private fun deviceApprovalStatus(message: String?): DeviceCodeLoginController.Approval = when (message) {
        "authorization_pending" -> DeviceCodeLoginController.Approval.Pending
        "access_denied" -> throw DeviceCodeLoginController.Rejected(DeviceCodeLoginController.Failure.DENIED)
        "expired_token" -> throw DeviceCodeLoginController.CodeExpired()
        "invalid device code", "invalid_device_code" -> throw DeviceCodeLoginController.Rejected(DeviceCodeLoginController.Failure.INVALID_CODE)
        else -> throw java.io.IOException("Device approval failed")
    }

    private fun finishClipAuthorization() {
        clipCredentials?.let {
            ClipAuthorization.save(tokenPrefs(), it)
            setResult(RESULT_OK)
        }
        finish()
    }

    private fun renderDeviceCode(state: DeviceCodeLoginController.State) {
        val panel = binding.deviceCodePane
        val ready = state as? DeviceCodeLoginController.State.Ready
        panel.next.isEnabled = ready?.canCheck == true
        panel.copyCode.isEnabled = ready != null
        panel.openUrl.isEnabled = ready != null
        panel.retryCode.isVisible = state == DeviceCodeLoginController.State.Error || state == DeviceCodeLoginController.State.Expired ||
            state is DeviceCodeLoginController.State.Rejected
        panel.codeExpiry.isVisible = ready != null
        panel.next.setText(if (ready?.checking == true) R.string.device_code_checking else R.string.device_code_check)
        if (ready != null) {
            if (renderedDeviceCode != ready.userCode) {
                renderedDeviceCode = ready.userCode
                panel.codeText.text = ready.userCode
                try {
                    panel.codeQr.setImageBitmap(DeviceCodeQr.create(ready.url))
                    panel.codeQr.visibility = View.VISIBLE
                } catch (_: Exception) {
                    // The visible code and activation address still work if QR encoding fails.
                    panel.codeQr.visibility = View.GONE
                }
                panel.next.requestFocus()
            }
            panel.codeExpiry.text = getString(R.string.device_code_expiry, ready.seconds / 60, ready.seconds % 60)
            panel.codeStatus.text = when (ready.status) {
                DeviceCodeLoginController.Status.APPROVE -> ""
                DeviceCodeLoginController.Status.PENDING -> getString(R.string.device_code_pending)
                DeviceCodeLoginController.Status.CONNECTION_ERROR -> getString(R.string.connection_error)
            }
            panel.copyCode.setOnClickListener {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager)
                    .setPrimaryClip(ClipData.newPlainText("code", ready.userCode))
            }
            panel.openUrl.setOnClickListener {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, ready.url.toUri()).addCategory(Intent.CATEGORY_BROWSABLE))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.no_browser_found, Toast.LENGTH_LONG).show()
                }
            }
        } else {
            renderedDeviceCode = null
            panel.copyCode.setOnClickListener(null)
            panel.openUrl.setOnClickListener(null)
            panel.codeQr.setImageDrawable(null)
            panel.codeQr.visibility = View.GONE
            panel.codeText.setText(if (state == DeviceCodeLoginController.State.Loading) R.string.loading else R.string.device_code_phone)
            panel.codeStatus.setText(when (state) {
                DeviceCodeLoginController.State.Error -> R.string.device_code_failed
                DeviceCodeLoginController.State.Expired -> R.string.device_code_expired
                is DeviceCodeLoginController.State.Rejected -> when (state.reason) {
                    DeviceCodeLoginController.Failure.DENIED -> R.string.device_code_denied
                    DeviceCodeLoginController.Failure.INVALID_CODE -> R.string.device_code_invalid
                    DeviceCodeLoginController.Failure.VALIDATION_FAILED -> R.string.device_code_validation_failed
                }
                else -> R.string.loading
            })
            if (panel.retryCode.isVisible) panel.retryCode.requestFocus()
        }
    }

    private suspend fun validateGQLToken(networkLibrary: String?, gqlClientId: String?, token: String): Boolean {
        return try {
            val response = authRepository.validate(networkLibrary, TwitchApiHelper.addTokenPrefixGQL(token))
            if (response.clientId.isNotBlank() && response.clientId == gqlClientId) {
                response.userId?.let { userId = it }
                response.login?.let { userLogin = it }
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    private suspend fun validateHelixToken(networkLibrary: String?, helixClientId: String?, token: String): Boolean {
        return try {
            val response = authRepository.validate(networkLibrary, TwitchApiHelper.addTokenPrefixHelix(token))
            if (response.clientId.isNotBlank() && response.clientId == helixClientId) {
                response.userId?.let { userId = it }
                response.login?.let { userLogin = it }
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    private fun error() {
        with(binding) {
            Toast.makeText(this@LoginActivity, R.string.connection_error, Toast.LENGTH_LONG).show()
            CookieManager.getInstance().removeAllCookies(null)
            helixToken = null
            gqlClientId = null
            gqlToken = null
            gqlWebClientId = null
            gqlWebToken = null
            userId = null
            userLogin = null
            webView.visibility = View.VISIBLE
            textZoom.visibility = View.VISIBLE
            havingTrouble.visibility = View.VISIBLE
            progressBar.visibility = View.GONE
        }
    }

    private fun finishReauthorization() {
        val newToken = helixToken
        if (newToken.isNullOrBlank()) {
            finish()
            return
        }
        val networkLibrary = prefs().getString(C.NETWORK_LIBRARY, "OkHttp")
        val helixHeaders = TwitchApiHelper.getHelixHeaders(this)
        val gqlHeaders = TwitchApiHelper.getGQLHeaders(this, true)
        val clip = ClipAuthorization.load(tokenPrefs())
        val plan = Reauthorization.plan(
            CurrentSignIn(
                helixClientId = helixHeaders[C.HEADER_CLIENT_ID],
                helixToken = helixHeaders[C.HEADER_TOKEN]?.removePrefix("Bearer "),
                gqlClientId = gqlHeaders[C.HEADER_CLIENT_ID],
                gqlToken = gqlHeaders[C.HEADER_TOKEN]?.removePrefix("OAuth "),
                gqlWebClientId = prefs().getString(C.GQL_CLIENT_ID_WEB, "kimne78kx3ncx6brgo4mv6wki5h1ko"),
                gqlWebToken = tokenPrefs().getString(C.GQL_TOKEN_WEB, null),
                userId = tokenPrefs().getString(C.USER_ID, null),
                login = tokenPrefs().getString(C.USERNAME, null),
                clipClientId = clip?.clientId,
                clipToken = clip?.token,
            ),
            newToken,
            userId,
            userLogin,
        )
        TwitchApiHelper.checkedValidation = true
        Reauthorization.commit(tokenPrefs(), plan, newToken, userId, userLogin)
        plan.revokeNow.forEach { authRepository.revokeInBackground(networkLibrary, it.body) }
        if (plan.accountChanged) {
            Reauthorization.revokePending(tokenPrefs()) { body, answered -> authRepository.revokeInBackground(networkLibrary, body, answered) }
        }
        setResult(RESULT_OK, Intent().putExtra(EXTRA_ACCOUNT_CHANGED, plan.accountChanged))
        finish()
    }

    private fun done() {
        if (reauthorize) {
            finishReauthorization()
            return
        }
        if (!gqlToken.isNullOrBlank() || !helixToken.isNullOrBlank()) {
            TwitchApiHelper.checkedValidation = true
            prefs().edit {
                if (!gqlClientId.isNullOrBlank()) {
                    putString(C.GQL_CLIENT_ID2, gqlClientId)
                }
                if (!gqlWebClientId.isNullOrBlank()) {
                    putString(C.GQL_CLIENT_ID_WEB, gqlWebClientId)
                }
            }
            tokenPrefs().edit {
                if (!helixToken.isNullOrBlank()) {
                    putString(C.TOKEN, helixToken)
                }
                if (!gqlToken.isNullOrBlank()) {
                    putString(C.GQL_TOKEN2, gqlToken)
                }
                if (!gqlWebToken.isNullOrBlank()) {
                    putString(C.GQL_TOKEN_WEB, gqlWebToken)
                }
                putString(C.USER_ID, userId)
                putString(C.USERNAME, userLogin)
            }
        }
        setResult(RESULT_OK)
        finish()
    }

    companion object {
        /** Ask for the current Helix permissions, keeping the sign-in until a new token is validated. */
        const val EXTRA_REAUTHORIZE = "reauthorize"

        /** Approve a device-code clip grant, stored apart from the sign-in. */
        const val EXTRA_CLIP_DEVICE_AUTH = "clipDeviceAuth"

        /** Result of [EXTRA_REAUTHORIZE]: a different account signed in, so the app must restart. */
        const val EXTRA_ACCOUNT_CHANGED = "accountChanged"

        private const val API_HELIX_ONLY = 2
    }

    override fun onDestroy() {
        deviceCodeController?.dispose()
        deviceCodeController = null
        binding.webView.loadUrl("about:blank")
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        deviceCodeController?.resume()
    }

    override fun onStop() {
        deviceCodeController?.pause()
        super.onStop()
    }
}
