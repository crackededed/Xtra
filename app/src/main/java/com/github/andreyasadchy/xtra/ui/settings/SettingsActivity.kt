package com.github.andreyasadchy.xtra.ui.settings

import android.Manifest
import android.annotation.SuppressLint
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.ext.SdkExtensions
import android.text.method.LinkMovementMethod
import android.text.util.Linkify
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.core.app.ActivityCompat
import androidx.core.content.edit
import androidx.core.content.res.use
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.navigation.NavController
import androidx.navigation.NavDirections
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.navOptions
import androidx.navigation.ui.setupWithNavController
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.forEach
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.github.andreyasadchy.xtra.BuildConfig
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.SettingsNavGraphDirections
import com.github.andreyasadchy.xtra.databinding.ActivitySettingsBinding
import com.github.andreyasadchy.xtra.databinding.FragmentChangelogSettingsBinding
import com.github.andreyasadchy.xtra.model.ui.ReleaseInfo
import com.github.andreyasadchy.xtra.model.ui.SettingsDragListItem
import com.github.andreyasadchy.xtra.model.ui.SettingsSearchItem
import com.github.andreyasadchy.xtra.model.ui.UpdateInfo
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeConsent
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeRepository
import com.github.andreyasadchy.xtra.repository.TwitchVodResumeSync
import com.github.andreyasadchy.xtra.ui.common.IntegrityDialog
import com.github.andreyasadchy.xtra.ui.common.SpoilerShield
import com.github.andreyasadchy.xtra.ui.common.UpdateAvailableDialog
import com.github.andreyasadchy.xtra.ui.common.UpdateDialogController
import com.github.andreyasadchy.xtra.ui.player.CastSdk
import com.github.andreyasadchy.xtra.ui.player.CastSessionControl
import com.github.andreyasadchy.xtra.ui.player.PlayerGestureGuideContext
import com.github.andreyasadchy.xtra.ui.player.PlayerGestureGuideDialog
import com.github.andreyasadchy.xtra.util.BuildFeatures
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.UpdateUtils
import com.github.andreyasadchy.xtra.util.applyRestingOrientation
import com.github.andreyasadchy.xtra.util.applyTheme
import com.github.andreyasadchy.xtra.util.applyTvFocusOutline
import com.github.andreyasadchy.xtra.util.getAlertDialogBuilder
import com.github.andreyasadchy.xtra.util.isTelevision
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.restingOrientation
import com.github.andreyasadchy.xtra.util.tokenPrefs
import com.github.andreyasadchy.xtra.util.update.UpdateHost
import com.google.android.material.color.MaterialColors
import com.google.android.material.appbar.AppBarLayout
import dagger.hilt.android.AndroidEntryPoint
import io.noties.markwon.Markwon
import io.noties.markwon.linkify.LinkifyPlugin
import javax.inject.Inject
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.chromium.net.CronetProvider

private fun renderMarkdown(textView: TextView, markdown: String) {
    // Web links only: the default phone matcher underlines commit hashes and dates.
    Markwon.builder(textView.context)
        .usePlugin(LinkifyPlugin.create(Linkify.WEB_URLS))
        .build()
        .setMarkdown(textView, markdown)
    textView.movementMethod = LinkMovementMethod.getInstance()
}

private fun readRawText(context: Context, resId: Int): String {
    return context.resources.openRawResource(resId)
        .bufferedReader()
        .use { it.readText() }
}

private fun releaseNotes(context: Context, releaseInfo: ReleaseInfo): String {
    return UpdateAvailableDialog.releaseNotesMarkdown(
        releaseInfo.releaseNotes, releaseInfo.tagName, releaseInfo.versionName, releaseInfo.title
    ).ifBlank { context.getString(R.string.no_release_notes) }
}

private fun buildReleaseMarkdown(context: Context, releaseInfo: ReleaseInfo): String {
    val date = UpdateAvailableDialog.releaseDate(releaseInfo.publishedAt)?.let { "*$it*\n\n" }.orEmpty()
    return "### ${releaseInfo.tagName}\n\n$date${releaseNotes(context, releaseInfo)}"
}

@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    private val updateViewModel: SettingsViewModel by viewModels()
    @Inject
    lateinit var twitchVodResumeSync: TwitchVodResumeSync
    private lateinit var binding: ActivitySettingsBinding
    private var changed = false
    var searchItem: String? = null
    private var tvFocusChangeListener: ViewTreeObserver.OnGlobalFocusChangeListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState?.getBoolean(KEY_CHANGED) == true) {
            setResult()
        }
        applyTheme()
        applyRestingOrientation()
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        UpdateDialogController(this, updateViewModel.updater, UpdateHost.SETTINGS)
        val ignoreCutouts = prefs().getBoolean(C.UI_DRAW_BEHIND_CUTOUTS, false)
        val tvOverscanHorizontalPx = if (isTelevision()) {
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, TV_OVERSCAN_HORIZONTAL_DP, resources.displayMetrics).toInt()
        } else 0
        val tvOverscanVerticalPx = if (isTelevision()) {
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, TV_OVERSCAN_VERTICAL_DP, resources.displayMetrics).toInt()
        } else 0
        if (isTelevision()) {
            // Match MainActivity's TV focus behavior: keep toolbar actions reachable even when
            // a TV advertises touch input, and show crisp focus rings on every setting row.
            configureTvSettingsToolbarFocus(binding.appBar, binding.toolbar)
            val listener = ViewTreeObserver.OnGlobalFocusChangeListener { _, focused ->
                focused?.applyTvFocusOutline()
            }
            tvFocusChangeListener = listener
            binding.root.viewTreeObserver.addOnGlobalFocusChangeListener(listener)
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            binding.toolbar.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = maxOf(insets.top, tvOverscanVerticalPx)
            }
            val cutoutInsets = if (ignoreCutouts) {
                windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            } else {
                insets
            }
            val leftInset = maxOf(cutoutInsets.left, tvOverscanHorizontalPx)
            val rightInset = maxOf(cutoutInsets.right, tvOverscanHorizontalPx)
            binding.appBar.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                leftMargin = leftInset
                rightMargin = rightInset
            }
            (binding.panes ?: binding.navHostFragment).apply {
                updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    leftMargin = leftInset
                    rightMargin = rightInset
                }
                if (tvOverscanVerticalPx > 0) {
                    updatePadding(bottom = tvOverscanVerticalPx)
                }
            }
            windowInsets
        }
        val navController = (supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment).navController
        val appBarConfiguration = AppBarConfiguration(setOf(), fallbackOnNavigateUpListener = {
            onBackPressedDispatcher.onBackPressed()
            true
        })
        binding.toolbar.setupWithNavController(navController, appBarConfiguration)
        if (binding.settingsListPane != null) {
            setUpTwoPane(navController)
        } else {
            // A sections list restored from a wider window has no container in this layout.
            supportFragmentManager.findFragmentById(R.id.settingsListPane)?.let {
                supportFragmentManager.beginTransaction().remove(it).commitNowAllowingStateLoss()
            }
        }
        binding.toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.search -> {
                    navController.navigate(SettingsNavGraphDirections.actionGlobalSettingsSearchFragment())
                    true
                }
                else -> false
            }
        }
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            private var job: Job? = null

            override fun onQueryTextSubmit(query: String): Boolean {
                (supportFragmentManager.findFragmentById(R.id.navHostFragment)?.childFragmentManager?.fragments?.getOrNull(0) as? SettingsSearchFragment)?.search(query)
                return false
            }

            override fun onQueryTextChange(newText: String): Boolean {
                job?.cancel()
                if (newText.isNotEmpty()) {
                    job = lifecycleScope.launch {
                        delay(750)
                        withResumed {
                            (supportFragmentManager.findFragmentById(R.id.navHostFragment)?.childFragmentManager?.fragments?.getOrNull(0) as? SettingsSearchFragment)?.search(newText)
                        }
                    }
                } else {
                    (supportFragmentManager.findFragmentById(R.id.navHostFragment)?.childFragmentManager?.fragments?.getOrNull(0) as? SettingsSearchFragment)?.search(newText)
                }
                return false
            }
        })
    }

    private val navController: NavController
        get() = (supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment).navController

    private val sectionsList: SettingsFragment?
        get() = supportFragmentManager.findFragmentById(R.id.settingsListPane) as? SettingsFragment

    /**
     * Wide windows keep the root list in its own pane and show one section at a time on the
     * right, always directly above the root entry so Back from a section leaves Settings.
     */
    private fun setUpTwoPane(navController: NavController) {
        val host = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        // Same owner as the NavController's own callback and added after it, so this runs first while enabled.
        val leaveSettings = onBackPressedDispatcher.addCallback(host, enabled = false) { finish() }
        binding.toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }
        navController.addOnDestinationChangedListener { controller, destination, _ ->
            val section = SettingsPanes.sectionKey(destination.id)
            // Only a section sitting directly on the root leaves Settings; search and sub-screens pop.
            leaveSettings.isEnabled = section != null &&
                controller.previousBackStackEntry?.destination?.id == R.id.settingsFragment
            section?.let { sectionsList?.selectSection(it) }
            if (destination.id == R.id.settingsFragment) {
                // The list pane already shows the root, so the right pane always holds a section.
                // Reached when search opened over the root list in a narrow window is closed here.
                binding.root.post {
                    if (controller.currentDestination?.id == R.id.settingsFragment) {
                        controller.navigate(SettingsPanes.DEFAULT_SECTION, null, navOptions { launchSingleTop = true })
                    }
                }
            }
        }
        if (navController.currentDestination?.id == R.id.settingsFragment) {
            navController.navigate(SettingsPanes.DEFAULT_SECTION, null, navOptions { launchSingleTop = true })
        }
    }

    /** Opens a section from the root list or a search result, replacing the open section on wide windows. */
    fun openSection(directions: NavDirections) {
        binding.appBar.setExpanded(true)
        val nav = navController
        if (binding.settingsListPane == null) {
            nav.navigate(directions)
            return
        }
        val destination = nav.graph.getAction(directions.actionId)?.destinationId
        when {
            destination == null -> nav.navigate(directions)
            destination == R.id.settingsFragment -> {
                // Root rows already sit in the list pane: close search and point at the row there.
                if (nav.currentDestination?.id == R.id.settingsSearchFragment) nav.popBackStack()
                getSelectedSearchItem()?.let { sectionsList?.scrollToPreference(it) }
            }
            nav.currentDestination?.id == destination -> Unit
            nav.popBackStack(destination, false) -> Unit
            else -> nav.navigate(directions, navOptions {
                popUpTo(R.id.settingsFragment) { inclusive = false }
            })
        }
    }

    fun showDragListDialog(list: List<SettingsDragListItem>, prefKey: String, title: CharSequence?) {
        val listAdapter = SettingsDragListAdapter()
        val itemTouchHelper = ItemTouchHelper(
            object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
                override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                    moveDragListItem(list, viewHolder.bindingAdapterPosition, target.bindingAdapterPosition, listAdapter::notifyItemMoved)
                    return true
                }

                override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

                override fun isLongPressDragEnabled(): Boolean {
                    return false
                }
            }
        )
        listAdapter.itemTouchHelper = itemTouchHelper
        val recyclerView = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@SettingsActivity)
            adapter = listAdapter
            val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10F, resources.displayMetrics).toInt()
            setPadding(0, padding, 0, 0)
        }
        listAdapter.setDefault = { item ->
            list.find { it.default }?.let { previous ->
                previous.default = false
                recyclerView.findViewHolderForAdapterPosition(
                    list.indexOf(previous)
                )?.itemView?.findViewById<ImageButton>(R.id.setAsDefault)?.let {
                    it.setImageResource(R.drawable.outline_home_black_24)
                    it.isClickable = true
                }
            }
            item.default = true
        }
        itemTouchHelper.attachToRecyclerView(recyclerView)
        listAdapter.submitList(list)
        getAlertDialogBuilder()
            .setTitle(title)
            .setView(recyclerView)
            .setPositiveButton(getString(android.R.string.ok)) { _, _ ->
                prefs().edit {
                    putString(prefKey, listAdapter.currentList.joinToString(",") {
                        "${it.key}:${if (it.default) "1" else "0"}:${if (it.enabled) "1" else "0"}"
                    })
                    setResult()
                }
            }
            .setNegativeButton(getString(android.R.string.cancel), null)
            .show()
    }

    private fun showSearchView(showSearch: Boolean) {
        with(binding) {
            if (showSearch) {
                toolbar.menu.findItem(R.id.search).isVisible = false
                searchView.visibility = View.VISIBLE
            } else {
                toolbar.menu.findItem(R.id.search).isVisible = true
                searchView.setQuery(null, false)
                searchView.visibility = View.GONE
            }
        }
    }

    private fun getSelectedSearchItem(): String? {
        return searchItem?.also {
            searchItem = null
        }
    }

    private fun setResult() {
        if (!changed) {
            changed = true
            setResult(RESULT_OK)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(KEY_CHANGED, changed)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        tvFocusChangeListener?.let { listener ->
            if (::binding.isInitialized && binding.root.viewTreeObserver.isAlive) {
                binding.root.viewTreeObserver.removeOnGlobalFocusChangeListener(listener)
            }
        }
        tvFocusChangeListener = null
        super.onDestroy()
    }

    companion object {
        const val KEY_CHANGED = "changed"
        private const val KEY_SELECTED_SECTION = "selected_section"
        private const val TV_OVERSCAN_HORIZONTAL_DP = 24f
        private const val TV_OVERSCAN_VERTICAL_DP = 16f

        internal fun configureTvSettingsToolbarFocus(vararg containers: ViewGroup) {
            containers.forEach { it.touchscreenBlocksFocus = false }
        }
    }

    class SettingsFragment : MaterialPreferenceFragment() {

        private val viewModel: SettingsViewModel by activityViewModels()
        private var selectedSection: String? = null
        private var sectionDecoration: SelectedSectionDecoration? = null
        private var castSessionPreference: CastSessionControl? = null
        private var backupResultLauncher: ActivityResultLauncher<Intent>? = null
        private var restoreResultLauncher: ActivityResultLauncher<Intent>? = null

        /** True for the sections list beside the open section on wide windows. */
        private val isListPane: Boolean
            get() = id == R.id.settingsListPane

        private fun openSection(directions: NavDirections) {
            (requireActivity() as SettingsActivity).openSection(directions)
        }

        fun selectSection(key: String) {
            selectedSection = key
            sectionDecoration?.let {
                it.selectedKey = key
                // The mark is drawn by the list itself. Rows opened from search or Back are not
                // touched, so without a redraw the previous section stayed marked.
                listView?.invalidate()
            }
        }

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)
            outState.putString(KEY_SELECTED_SECTION, selectedSection)
        }

        override fun onStart() {
            super.onStart()
            castSessionPreference?.start()
        }

        override fun onStop() {
            castSessionPreference?.stop()
            super.onStop()
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            selectedSection = savedInstanceState?.getString(KEY_SELECTED_SECTION) ?: selectedSection
            backupResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK) {
                    result.data?.data?.let {
                        viewModel.backupSettings(it.toString())
                    }
                }
            }
            restoreResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
                if (result.resultCode == RESULT_OK) {
                    val list = mutableListOf<String>()
                    result.data?.clipData?.let { clipData ->
                        for (i in 0 until clipData.itemCount) {
                            val item = clipData.getItemAt(i)
                            item.uri?.let {
                                list.add(it.toString())
                            }
                        }
                    } ?: result.data?.data?.let {
                        list.add(it.toString())
                    }
                    viewModel.restoreSettings(
                        list = list,
                        networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), true),
                        helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext())
                    )
                }
            }
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.root_preferences, rootKey)
            hideUnavailablePreferences()
            findPreference<SwitchPreferenceCompat>("live_notifications_enabled")?.setOnPreferenceChangeListener { _, newValue ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ActivityCompat.checkSelfPermission(requireActivity(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    ActivityCompat.requestPermissions(requireActivity(), arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                }
                viewModel.toggleNotifications(
                    enabled = newValue as Boolean,
                    networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    gqlHeaders = TwitchApiHelper.getGQLHeaders(requireContext(), true),
                    helixHeaders = TwitchApiHelper.getHelixHeaders(requireContext())
                )
                true
            }
            findPreference<Preference>("theme_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalThemeSettingsFragment())
                true
            }
            findPreference<Preference>("ui_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalUiSettingsFragment())
                true
            }
            findPreference<Preference>("chat_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalChatSettingsFragment())
                true
            }
            findPreference<Preference>("spoiler_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalSpoilerSettingsFragment())
                true
            }
            findPreference<Preference>("player_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalPlayerSettingsFragment())
                true
            }
            findPreference<Preference>("player_button_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalPlayerButtonSettingsFragment())
                true
            }
            findPreference<Preference>("buffer_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalBufferSettingsFragment())
                true
            }
            findPreference<Preference>("proxy_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalProxySettingsFragment())
                true
            }
            findPreference<Preference>("playback_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalPlaybackSettingsFragment())
                true
            }
            findPreference<Preference>("api_token_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalApiTokenSettingsFragment())
                true
            }
            findPreference<Preference>("download_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalDownloadSettingsFragment())
                true
            }
            findPreference<Preference>("check_updates")?.summary = getString(R.string.current_version, BuildConfig.VERSION_NAME)
            findPreference<Preference>("check_updates")?.setOnPreferenceClickListener {
                viewModel.checkUpdates(
                    requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    UpdateUtils.resolveReleaseApiUrl(requireContext().prefs().getString(C.UPDATE_URL, null))
                )
                true
            }
            findPreference<Preference>("changelog_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalChangelogSettingsFragment())
                true
            }
            findPreference<Preference>("update_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalUpdateSettingsFragment())
                true
            }
            findPreference<Preference>("about_settings")?.setOnPreferenceClickListener {
                showAboutDialog()
                true
            }
            findPreference<Preference>("new_version_available")?.apply {
                isVisible = false
                setOnPreferenceClickListener {
                    viewModel.checkUpdates(
                        requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                        UpdateUtils.resolveReleaseApiUrl(requireContext().prefs().getString(C.UPDATE_URL, null))
                    )
                    true
                }
            }
            findPreference<Preference>("backup_settings")?.setOnPreferenceClickListener {
                backupResultLauncher?.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
                true
            }
            findPreference<Preference>("restore_settings")?.setOnPreferenceClickListener {
                restoreResultLauncher?.launch(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                })
                true
            }
            findPreference<Preference>("debug_settings")?.setOnPreferenceClickListener {
                openSection(SettingsNavGraphDirections.actionGlobalDebugSettingsFragment())
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            if (isListPane) {
                sectionDecoration = SelectedSectionDecoration(requireContext()).also {
                    it.selectedKey = selectedSection
                    listView.addItemDecoration(it)
                }
            }
            // The open section on the right drives the app bar's lift, not the list beside it.
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.takeUnless { isListPane }?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
            viewLifecycleOwner.lifecycleScope.launch {
                viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    viewModel.updateChecks.state.collectLatest { result ->
                        if (result == null || !viewModel.updateChecks.consume(result)) return@collectLatest
                        val it = result.value
                        if (it != null) {
                            showUpdateDialog(it)
                        } else {
                            Toast.makeText(requireContext(), R.string.no_updates_found, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
            viewLifecycleOwner.lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.latestReleaseInfo.collectLatest { releaseInfo ->
                        val updateInfo = releaseInfo
                            ?.takeIf { UpdateUtils.isVersionNewer(it.tagName, BuildConfig.VERSION_NAME) }
                            ?.toUpdateInfo()
                        findPreference<Preference>("new_version_available")?.apply {
                            isVisible = updateInfo != null && BuildFeatures.selfUpdater
                            summary = updateInfo?.versionName
                        }
                    }
                }
            }
            castSessionPreference = if (BuildFeatures.cast) CastSdk.attachStopPreference(preferenceScreen) else null
            if (BuildFeatures.selfUpdater) {
                viewModel.loadLatestRelease(
                    requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    UpdateUtils.resolveReleaseApiUrl(requireContext().prefs().getString(C.UPDATE_URL, null))
                )
            }
        }

        override fun onDestroyView() {
            castSessionPreference?.stop()
            castSessionPreference = null
            sectionDecoration = null
            super.onDestroyView()
        }

        private fun showAboutDialog() {
            requireActivity().getAlertDialogBuilder()
                .setTitle(getString(R.string.app_name))
                .setMessage(getString(R.string.about_thysttv_message, BuildConfig.VERSION_NAME))
                .setPositiveButton(getString(android.R.string.ok), null)
                .setNeutralButton(getString(R.string.view_on_github)) { _, _ ->
                    openUpdateUrl("https://github.com/tzii/ThystTV", markChecked = false)
                }
                .show()
        }

        private fun showUpdateDialog(updateInfo: UpdateInfo) {
            UpdateAvailableDialog.show(
                context = requireContext(),
                inflater = layoutInflater,
                updateInfo = updateInfo,
                onDownload = {
                    if (requireContext().prefs().getBoolean(C.UPDATE_USE_BROWSER, false)) {
                        openUpdateUrl(updateInfo.downloadUrl, markChecked = true)
                    } else {
                        requireContext().tokenPrefs().edit {
                            putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                        }
                        showUpdateDownloadDialog(updateInfo.downloadUrl)
                    }
                },
                onLater = {
                    requireContext().tokenPrefs().edit {
                        putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                    }
                },
                onGithub = { url -> openUpdateUrl(url, markChecked = false) }
            )
        }

        private fun showUpdateDownloadDialog(downloadUrl: String) {
            viewModel.downloadUpdate(requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"), downloadUrl)
        }

        private fun openUpdateUrl(url: String, markChecked: Boolean) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
                startActivity(intent)
                if (markChecked) {
                    requireContext().tokenPrefs().edit {
                        putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                    }
                }
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(requireContext(), R.string.no_browser_found, Toast.LENGTH_LONG).show()
            }
        }
    }

    class ThemeSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.theme_preferences, rootKey)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                findPreference<ListPreference>(C.THEME)?.apply {
                    setEntries(R.array.themeNoDynamicEntries)
                    setEntryValues(R.array.themeNoDynamicValues)
                }
                findPreference<ListPreference>(C.UI_THEME_DARK_ON)?.apply {
                    setEntries(R.array.themeNoDynamicEntries)
                    setEntryValues(R.array.themeNoDynamicValues)
                }
                findPreference<ListPreference>(C.UI_THEME_DARK_OFF)?.apply {
                    setEntries(R.array.themeNoDynamicEntries)
                    setEntryValues(R.array.themeNoDynamicValues)
                }
            }
            val changeListener = Preference.OnPreferenceChangeListener { _, _ ->
                (requireActivity() as? SettingsActivity)?.changed = true
                requireActivity().recreate()
                true
            }
            findPreference<SwitchPreferenceCompat>(C.UI_ROUNDUSERIMAGE)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.THEME)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_FOLLOW_SYSTEM)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.UI_THEME_DARK_ON)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.UI_THEME_DARK_OFF)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.UI_THEME_ROUNDED_CORNERS)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_REDUCED_PADDING)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_COMPACT_TEXT)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_APPBAR_LIFT)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_BOTTOM_NAV_COLOR)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_THEME_MATERIAL3)?.onPreferenceChangeListener = changeListener
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class UiSettingsFragment : MaterialPreferenceFragment() {
        private val viewModel: SettingsViewModel by activityViewModels()

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.ui_preferences, rootKey)
            findPreference<ListPreference>(C.UI_LANGUAGE)?.apply {
                val lang = AppCompatDelegate.getApplicationLocales()
                if (lang.isEmpty) {
                    setValueIndex(findIndexOfValue("auto"))
                } else {
                    try {
                        setValueIndex(findIndexOfValue(lang.toLanguageTags()))
                    } catch (e: Exception) {
                        try {
                            setValueIndex(findIndexOfValue(
                                lang.toLanguageTags().substringBefore("-").let {
                                    when (it) {
                                        "id" -> "in"
                                        "pt" -> "pt-BR"
                                        "zh" -> "zh-TW"
                                        else -> it
                                    }
                                }
                            ))
                        } catch (e: Exception) {
                            setValueIndex(findIndexOfValue("en"))
                        }
                    }
                }
                setOnPreferenceChangeListener { _, value ->
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(
                            if (value.toString() == "auto") {
                                null
                            } else {
                                value.toString()
                            }
                        )
                    )
                    true
                }
            }
            findPreference<SwitchPreferenceCompat>(C.UI_REVERSE_PORTRAIT)?.setOnPreferenceChangeListener { _, newValue ->
                requireActivity().requestedOrientation = restingOrientation(newValue == true)
                true
            }
            findPreference<SwitchPreferenceCompat>(C.UI_DRAW_BEHIND_CUTOUTS)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    setOnPreferenceChangeListener { _, _ ->
                        (requireActivity() as? SettingsActivity)?.changed = true
                        requireActivity().recreate()
                        true
                    }
                } else {
                    isVisible = false
                }
            }
            val changeListener = Preference.OnPreferenceChangeListener { _, _ ->
                (requireActivity() as? SettingsActivity)?.setResult()
                true
            }
            findPreference<SwitchPreferenceCompat>(C.UI_ROUNDUSERIMAGE)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_TRUNCATEVIEWCOUNT)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_UPTIME)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_TAGS)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_BROADCASTERSCOUNT)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_BOOKMARK_TIME_LEFT)?.onPreferenceChangeListener = changeListener
            findPreference<SwitchPreferenceCompat>(C.UI_SCROLLTOP)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.PORTRAIT_COLUMN_COUNT)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.LANDSCAPE_COLUMN_COUNT)?.onPreferenceChangeListener = changeListener
            findPreference<ListPreference>(C.COMPACT_STREAMS)?.onPreferenceChangeListener = changeListener
            findPreference<Preference>("ui_navigation_tab_list_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_NAVIGATION_TAB_LIST, null).let { tabPref ->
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.games)
                            "1" -> getString(R.string.popular)
                            "2" -> getString(R.string.following)
                            "3" -> getString(R.string.saved)
                            "4" -> getString(R.string.stats)
                            else -> getString(R.string.popular)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_NAVIGATION_TAB_LIST, preference.title)
                true
            }
            findPreference<Preference>("ui_following_tabs_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_FOLLOWING_TABS, null).let { tabPref ->
                    val defaultTabs = C.DEFAULT_FOLLOWING_TABS.split(',')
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.games)
                            "1" -> getString(R.string.live)
                            "2" -> getString(R.string.videos)
                            "3" -> getString(R.string.channels)
                            else -> getString(R.string.live)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_FOLLOWING_TABS, preference.title)
                true
            }
            findPreference<Preference>("ui_saved_tabs_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_SAVED_TABS, null).let { tabPref ->
                    val defaultTabs = C.DEFAULT_SAVED_TABS.split(',')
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.bookmarks)
                            "1" -> getString(R.string.downloads)
                            "2" -> getString(R.string.filters)
                            else -> getString(R.string.downloads)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_SAVED_TABS, preference.title)
                true
            }
            findPreference<Preference>("ui_channel_tabs_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_CHANNEL_TABS, null).let { tabPref ->
                    val defaultTabs = C.DEFAULT_CHANNEL_TABS.split(',')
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.suggested)
                            "1" -> getString(R.string.videos)
                            "2" -> getString(R.string.clips)
                            "3" -> getString(R.string.chat)
                            "4" -> getString(R.string.about)
                            else -> getString(R.string.videos)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_CHANNEL_TABS, preference.title)
                true
            }
            findPreference<Preference>("ui_game_tabs_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_GAME_TABS, null).let { tabPref ->
                    val defaultTabs = C.DEFAULT_GAME_TABS.split(',')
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.videos)
                            "1" -> getString(R.string.live)
                            "2" -> getString(R.string.clips)
                            else -> getString(R.string.live)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_GAME_TABS, preference.title)
                true
            }
            findPreference<Preference>("ui_search_tabs_dialog")?.setOnPreferenceClickListener { preference ->
                val tabList = requireContext().prefs().getString(C.UI_SEARCH_TABS, null).let { tabPref ->
                    val defaultTabs = C.DEFAULT_SEARCH_TABS.split(',')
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
                val tabs = tabList.map {
                    val split = it.split(':')
                    SettingsDragListItem(
                        key = split[0],
                        text = when (split[0]) {
                            "0" -> getString(R.string.videos)
                            "1" -> getString(R.string.streams)
                            "2" -> getString(R.string.channels)
                            "3" -> getString(R.string.games)
                            else -> getString(R.string.channels)
                        },
                        default = split[1] != "0",
                        enabled = split[2] != "0",
                    )
                }
                (requireActivity() as? SettingsActivity)?.showDragListDialog(tabs, C.UI_SEARCH_TABS, preference.title)
                true
            }
            findPreference<Preference>("delete_recent_searches")?.setOnPreferenceClickListener {
                requireActivity().getAlertDialogBuilder()
                    .setMessage(getString(R.string.delete_recent_searches_message))
                    .setPositiveButton(getString(R.string.yes)) { _, _ ->
                        viewModel.deleteRecentSearches()
                    }
                    .setNegativeButton(getString(R.string.no), null)
                    .show()
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    /** Spoiler Shield and spoiler-free VODs, which used to sit on the UI and Player screens. */
    class SpoilerSettingsFragment : MaterialPreferenceFragment() {
        private val viewModel: SettingsViewModel by activityViewModels()
        private val spoilerRulesListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == C.SPOILER_SHIELD_RULES || key == null) {
                findPreference<Preference>(C.SPOILER_SHIELD_MANAGE)?.let(::bindSpoilerShield)
            }
        }

        override fun onResume() {
            super.onResume()
            requireContext().prefs().registerOnSharedPreferenceChangeListener(spoilerRulesListener)
            findPreference<Preference>(C.SPOILER_SHIELD_MANAGE)?.let(::bindSpoilerShield)
        }

        override fun onPause() {
            requireContext().prefs().unregisterOnSharedPreferenceChangeListener(spoilerRulesListener)
            super.onPause()
        }

        private fun bindSpoilerShield(preference: Preference) {
            val rules = SpoilerShield.rules(requireContext().prefs())
            val count = rules.channels.size + rules.categories.size
            preference.summary = if (rules.isEmpty) getString(R.string.spoiler_shield_manage_empty) else getString(R.string.spoiler_shield_manage_summary, count)
            preference.setOnPreferenceClickListener {
                showSpoilerShieldManager(viewModel) { bindSpoilerShield(preference) }
                true
            }
        }

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.spoiler_preferences, rootKey)
            findPreference<Preference>(C.SPOILER_SHIELD_MANAGE)?.let(::bindSpoilerShield)
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class ChatSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.chat_preferences, rootKey)
            findPreference<SeekBarPreference>("chatWidth")?.apply {
                setOnPreferenceChangeListener { _, newValue ->
                    (requireActivity() as? SettingsActivity)?.setResult()
                    val width = resources.displayMetrics.widthPixels
                    val height = resources.displayMetrics.heightPixels
                    val chatWidth = ((if (height > width) height else width) * (newValue as Int / 100f)).toInt()
                    requireContext().prefs().edit { putInt(C.LANDSCAPE_CHAT_WIDTH, chatWidth) }
                    true
                }
            }
            val translation = BuildFeatures.chatTranslation
            if (translation != null) {
                val languages = translation.languages()
                val names = languages.map { Locale.forLanguageTag(it).displayLanguage }.toTypedArray()
                findPreference<Preference>("downloaded_languages")?.setOnPreferenceClickListener {
                    translation.downloadedModels { downloaded ->
                        val checked = languages.map { downloaded.contains(it) }.toBooleanArray()
                        val selectedItems = downloaded.toMutableList()
                        requireActivity().getAlertDialogBuilder()
                            .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                                languages.getOrNull(which)?.let { language ->
                                    if (isChecked) {
                                        if (!selectedItems.contains(language)) {
                                            selectedItems.add(language)
                                        }
                                    } else {
                                        selectedItems.remove(language)
                                    }
                                }
                            }
                            .setPositiveButton(android.R.string.ok) { _, _ ->
                                downloaded.filter { !selectedItems.contains(it) }.forEach(translation::deleteModel)
                                selectedItems.filter { !downloaded.contains(it) }.forEach(translation::downloadModel)
                            }
                            .setNegativeButton(getString(android.R.string.cancel), null)
                            .show()
                    }
                    true
                }
                findPreference<ListPreference>("chat_translate_target")?.apply {
                    entries = names
                    entryValues = languages.toTypedArray()
                }
            } else {
                findPreference<PreferenceCategory>("chat_translation_category")?.isVisible = false
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class PlayerSettingsFragment : MaterialPreferenceFragment() {
        private val viewModel: SettingsViewModel by activityViewModels()

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.player_preferences, rootKey)
            hideUnavailablePreferences()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !requireActivity().packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
                findPreference<SwitchPreferenceCompat>(C.PLAYER_PICTURE_IN_PICTURE)?.isVisible = false
                findPreference<SwitchPreferenceCompat>(C.PLAYER_PIP_CHAT)?.isVisible = false
                findPreference<SwitchPreferenceCompat>(C.PLAYER_BACKGROUND_AUDIO_PIP_CLOSED)?.isVisible = false
                findPreference<SwitchPreferenceCompat>(C.PLAYER_BACKGROUND_AUDIO_PIP_LOCKED)?.isVisible = false
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                findPreference<SwitchPreferenceCompat>(C.PLAYER_ROUNDED_CORNER_PADDING)?.isVisible = false
            }
            // Magnifying scales the video surface, which is unreliable before API 24.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                findPreference<SwitchPreferenceCompat>(C.PLAYER_EXTENDED_ZOOM)?.isVisible = false
            }
            findPreference<Preference>("delete_video_positions")?.setOnPreferenceClickListener {
                requireActivity().getAlertDialogBuilder()
                    .setMessage(getString(R.string.delete_video_positions_message))
                    .setPositiveButton(getString(R.string.yes)) { _, _ ->
                        viewModel.deletePositions()
                    }
                    .setNegativeButton(getString(R.string.no), null)
                    .show()
                true
            }
            findPreference<Preference>("player_gesture_guide")?.setOnPreferenceClickListener {
                PlayerGestureGuideDialog.newInstance(PlayerGestureGuideContext.SETTINGS)
                    .show(childFragmentManager, null)
                true
            }
        }

        override fun onResume() {
            super.onResume()
            // Refresh after Android restores view state, including on account changes.
            configureTwitchVodResumePreferences()
        }

        private fun configureTwitchVodResumePreferences() {
            val master = findPreference<SwitchPreferenceCompat>(C.PLAYER_TWITCH_VOD_RESUME) ?: return
            val write = findPreference<SwitchPreferenceCompat>(C.PLAYER_TWITCH_VOD_RESUME_WRITE) ?: return
            val sync = (activity as? SettingsActivity)?.twitchVodResumeSync
            val accountId = sync?.snapshotAccount()?.id
            val consent = TwitchVodResumeConsent(requireContext().tokenPrefs())
            master.isChecked = accountId != null && consent.canRead(accountId)
            write.isChecked = accountId != null && consent.canWrite(accountId)
            master.isEnabled = accountId != null
            write.isEnabled = accountId != null
            if (accountId == null) {
                master.summary = getString(R.string.settings_twitch_vod_resume_signed_out)
                write.summary = getString(R.string.settings_twitch_vod_resume_signed_out)
                return
            }
            write.summary = getString(R.string.settings_twitch_vod_resume_write_summary)
            write.setOnPreferenceChangeListener { _, newValue -> consent.setWrite(accountId, newValue == true) }
            val sessionFailure = sync?.currentAccountFailure(accountId)
            val statusSuffix = when (sessionFailure) {
                TwitchVodResumeRepository.Failure.UNSUPPORTED_OPERATION ->
                    "\n${getString(R.string.settings_twitch_vod_resume_status_unsupported)}"
                TwitchVodResumeRepository.Failure.TOKEN_REJECTED,
                TwitchVodResumeRepository.Failure.ACCOUNT_MISMATCH,
                TwitchVodResumeRepository.Failure.CLIENT_MISMATCH,
                -> "\n${getString(R.string.settings_twitch_vod_resume_status_auth)}"
                TwitchVodResumeRepository.Failure.RATE_LIMITED,
                TwitchVodResumeRepository.Failure.SERVER_ERROR,
                -> "\n${getString(R.string.settings_twitch_vod_resume_status_cooldown)}"
                else -> ""
            }
            master.summary = getString(R.string.settings_twitch_vod_resume_summary) + statusSuffix
            master.setOnPreferenceChangeListener { _, newValue ->
                if (newValue != true) {
                    if (!consent.setSync(accountId, false)) return@setOnPreferenceChangeListener false
                    write.isChecked = false
                    return@setOnPreferenceChangeListener true
                }
                requireActivity().getAlertDialogBuilder()
                    .setTitle(R.string.settings_twitch_vod_resume_consent_title)
                    .setMessage(R.string.settings_twitch_vod_resume_consent_message)
                    .setPositiveButton(R.string.settings_twitch_vod_resume_enable) { _, _ ->
                        if (consent.setSync(accountId, true)) {
                            write.isChecked = false
                            master.isChecked = true
                        }
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
                false
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class PlayerButtonSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.player_button_preferences, rootKey)
            findPreference<SwitchPreferenceCompat>("sleep_timer_lock")?.setOnPreferenceChangeListener { _, newValue ->
                if (newValue == true) {
                    val devicePolicyManager = requireContext().getSystemService(DEVICE_POLICY_SERVICE) as DevicePolicyManager
                    val admin = ComponentName(requireContext(), DeviceAdminReceiver::class.java)
                    if (!devicePolicyManager.isAdminActive(admin)) {
                        startActivity(
                            Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
                            }
                        )
                    }
                }
                true
            }
            findPreference<Preference>("admin_settings")?.setOnPreferenceClickListener {
                startActivity(Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.DeviceAdminSettings")))
                true
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                findPreference<SwitchPreferenceCompat>(C.PLAYER_AUDIO_COMPRESSOR_BUTTON)?.isVisible = false
            }
            findPreference<Preference>("player_menu_settings")?.setOnPreferenceClickListener {
                requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.setExpanded(true)
                findNavController().navigate(SettingsNavGraphDirections.actionGlobalPlayerMenuSettingsFragment())
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class PlayerMenuSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.player_menu_preferences, rootKey)
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class BufferSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.buffer_preferences, rootKey)
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class ProxySettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.proxy_preferences, rootKey)
            val hostPreference = findPreference<EditTextPreference>(C.PROXY_HOST)
            val portPreference = findPreference<EditTextPreference>(C.PROXY_PORT)
            val mediaPlaylistPreference = findPreference<SwitchPreferenceCompat>(C.PROXY_MEDIA_PLAYLIST)
            fun updateMediaPlaylistSummary(host: String? = hostPreference?.text, port: String? = portPreference?.text) {
                mediaPlaylistPreference?.summary = getString(
                    if (ProxySettingsSummary.hasHttpProxyEndpoint(host, port)) {
                        R.string.proxy_media_playlist_desc_configured
                    } else {
                        R.string.proxy_media_playlist_desc_unconfigured
                    }
                )
            }
            updateMediaPlaylistSummary()
            hostPreference?.setOnPreferenceChangeListener { _, newValue ->
                updateMediaPlaylistSummary(host = newValue as? String)
                true
            }
            portPreference?.setOnPreferenceChangeListener { _, newValue ->
                updateMediaPlaylistSummary(port = newValue as? String)
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class PlaybackSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.playback_preferences, rootKey)
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class ApiTokenSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.api_token_preferences, rootKey)
            findPreference<EditTextPreference>("user_id")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.USER_ID, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.USER_ID, newValue.toString())
                    }
                    true
                }
            }
            findPreference<EditTextPreference>("username")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.USERNAME, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.USERNAME, newValue.toString())
                    }
                    true
                }
            }
            findPreference<EditTextPreference>("token")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.TOKEN, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.TOKEN, newValue.toString())
                    }
                    true
                }
            }
            findPreference<EditTextPreference>("gql_token2")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.GQL_TOKEN2, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.GQL_TOKEN2, newValue.toString())
                    }
                    true
                }
            }
            findPreference<EditTextPreference>("gql_token_web")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.GQL_TOKEN_WEB, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.GQL_TOKEN_WEB, newValue.toString())
                    }
                    true
                }
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class DownloadSettingsFragment : MaterialPreferenceFragment() {
        private val viewModel: SettingsViewModel by activityViewModels()

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.download_preferences, rootKey)
            findPreference<Preference>("import_app_downloads")?.setOnPreferenceClickListener {
                viewModel.importDownloads()
                true
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class ChangelogSettingsFragment : Fragment() {

        private val viewModel: SettingsViewModel by activityViewModels()
        private var _binding: FragmentChangelogSettingsBinding? = null
        private val binding get() = _binding!!
        private var latestUpdateInfo: UpdateInfo? = null
        private var latestReleaseTag: String? = null
        private var changelogReleases: List<ReleaseInfo>? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            applySettingsMotion()
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
            _binding = FragmentChangelogSettingsBinding.inflate(inflater, container, false)
            return binding.root
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            view.settingsMotionGroup()
            val baseBottomPadding = binding.root.paddingBottom
            ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                binding.root.updatePadding(bottom = baseBottomPadding + insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    appBar.setLiftOnScrollTargetView(binding.root)
                    binding.root.setOnScrollChangeListener { _, _, scrollY, _, _ ->
                        appBar.isLifted = scrollY > 0
                    }
                    binding.root.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                        appBar.isLifted = binding.root.canScrollVertically(-1)
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }

            binding.updaterStatus.text = getString(R.string.current_version, BuildConfig.VERSION_NAME)
            ViewCompat.setAccessibilityHeading(binding.updaterTitle, true)
            ViewCompat.setAccessibilityHeading(binding.latestReleaseTitle, true)
            ViewCompat.setAccessibilityHeading(binding.changelogTitle, true)
            renderMarkdown(binding.bundledChangelog, bundledChangelog())
            if (!BuildFeatures.selfUpdater) {
                // Builds that update through their store show the bundled notes only.
                binding.updaterCard.isVisible = false
                binding.latestReleaseCard.isVisible = false
                return
            }
            showCheckingRelease()

            binding.checkUpdatesButton.setOnClickListener {
                showCheckingRelease()
                viewModel.checkUpdates(
                    requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                    UpdateUtils.resolveReleaseApiUrl(requireContext().prefs().getString(C.UPDATE_URL, null))
                )
            }
            binding.updateSettingsButton.setOnClickListener {
                findNavController().navigate(SettingsNavGraphDirections.actionGlobalUpdateSettingsFragment())
            }
            binding.downloadUpdateButton.setOnClickListener {
                latestUpdateInfo?.let(::startUpdate)
            }
            binding.viewOnGithubButton.setOnClickListener {
                latestUpdateInfo?.releaseUrl
                    ?.let { openUpdateUrl(it, markChecked = false) }
                    ?: viewModel.latestReleaseInfo.replayCache.firstOrNull()?.releaseUrl?.let {
                        openUpdateUrl(it, markChecked = false)
                    }
            }

            viewLifecycleOwner.lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.latestReleaseInfo.collectLatest(::bindLatestRelease)
                }
            }
            viewLifecycleOwner.lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    viewModel.changelogReleases.collectLatest(::bindChangelogReleases)
                }
            }
            viewLifecycleOwner.lifecycleScope.launch {
                viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    viewModel.updateChecks.state.collectLatest { result ->
                        if (result == null || !viewModel.updateChecks.consume(result)) return@collectLatest
                        val updateInfo = result.value
                        if (updateInfo != null) {
                            latestUpdateInfo = updateInfo
                            bindLatestRelease(updateInfo.toReleaseInfo())
                            showUpdateDialog(updateInfo)
                        } else {
                            Toast.makeText(requireContext(), R.string.no_updates_found, Toast.LENGTH_LONG).show()
                            viewModel.loadLatestRelease(
                                requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
                                UpdateUtils.resolveReleaseApiUrl(requireContext().prefs().getString(C.UPDATE_URL, null))
                            )
                        }
                    }
                }
            }

            val networkLibrary = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp")
            val releaseUrl = requireContext().prefs().getString(C.UPDATE_URL, null)
            viewModel.loadLatestRelease(networkLibrary, UpdateUtils.resolveReleaseApiUrl(releaseUrl))
            viewModel.loadChangelogReleases(networkLibrary, UpdateUtils.resolveReleasesApiUrl(releaseUrl))
        }

        private fun showCheckingRelease() {
            binding.latestReleaseTitle.text = getString(R.string.checking_for_updates)
            binding.latestReleaseDate.isVisible = false
            binding.latestReleaseStatus.isVisible = false
            binding.latestReleaseNotesPanel.isVisible = false
            binding.downloadUpdateButton.isVisible = false
            binding.viewOnGithubButton.isVisible = false
        }

        private fun bindLatestRelease(releaseInfo: ReleaseInfo?) {
            if (releaseInfo == null) {
                latestUpdateInfo = null
                binding.latestReleaseTitle.text = getString(R.string.latest_release_unavailable)
                binding.latestReleaseDate.isVisible = false
                binding.latestReleaseStatus.isVisible = false
                binding.latestReleaseNotesPanel.isVisible = false
                binding.downloadUpdateButton.isVisible = false
                binding.viewOnGithubButton.isVisible = false
                return
            }

            val newer = UpdateUtils.isVersionNewer(releaseInfo.tagName, BuildConfig.VERSION_NAME)
            latestUpdateInfo = releaseInfo.takeIf { newer }?.toUpdateInfo()
            binding.latestReleaseTitle.text = releaseInfo.title?.takeIf { it.isNotBlank() } ?: releaseInfo.tagName
            val date = UpdateAvailableDialog.releaseDate(releaseInfo.publishedAt)
            binding.latestReleaseDate.text = date
            binding.latestReleaseDate.isVisible = date != null
            binding.latestReleaseStatus.isVisible = true
            binding.latestReleaseStatus.text = getString(if (newer) R.string.new_version_available else R.string.latest_release_installed)
            binding.latestReleaseStatus.setBackgroundResource(if (newer) R.drawable.bg_update_version_pill_new else R.drawable.bg_update_version_pill)
            binding.latestReleaseStatus.setTextColor(MaterialColors.getColor(
                binding.latestReleaseStatus, if (newer) androidx.appcompat.R.attr.colorPrimary else com.google.android.material.R.attr.colorOnSurfaceVariant
            ))
            binding.latestReleaseNotesPanel.isVisible = true
            renderMarkdown(binding.latestReleaseNotes, releaseNotes(requireContext(), releaseInfo))
            binding.downloadUpdateButton.isVisible = latestUpdateInfo != null
            binding.viewOnGithubButton.isVisible = !releaseInfo.releaseUrl.isNullOrBlank()
            if (latestReleaseTag != releaseInfo.tagName) {
                latestReleaseTag = releaseInfo.tagName
                renderChangelog()
            }
        }

        private fun bindChangelogReleases(releases: List<ReleaseInfo>?) {
            changelogReleases = releases
            renderChangelog()
        }

        /** Earlier releases only: the latest one already has its own card above. */
        private fun renderChangelog() {
            val markdown = changelogReleases
                ?.filter { it.tagName != latestReleaseTag }
                ?.takeIf { it.isNotEmpty() }
                ?.joinToString("\n\n") { buildReleaseMarkdown(requireContext(), it) }
                ?: bundledChangelog()
            renderMarkdown(binding.bundledChangelog, markdown)
        }

        /** Version titles match the release list headings; their sections read as bold body text. */
        private fun bundledChangelog() = readRawText(requireContext(), R.raw.thysttv_changelog)
            .replace(Regex("(?m)^(#{1,3}) ")) { if (it.groupValues[1].length == 1) "### " else "#### " }

        private fun showUpdateDialog(updateInfo: UpdateInfo) {
            UpdateAvailableDialog.show(
                context = requireContext(),
                inflater = layoutInflater,
                updateInfo = updateInfo,
                onDownload = { startUpdate(updateInfo) },
                onLater = {
                    requireContext().tokenPrefs().edit {
                        putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                    }
                },
                onGithub = { url -> openUpdateUrl(url, markChecked = false) }
            )
        }

        private fun startUpdate(updateInfo: UpdateInfo) {
            if (requireContext().prefs().getBoolean(C.UPDATE_USE_BROWSER, false)) {
                openUpdateUrl(updateInfo.downloadUrl, markChecked = true)
            } else {
                requireContext().tokenPrefs().edit {
                    putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                }
                showUpdateDownloadDialog(updateInfo.downloadUrl)
            }
        }

        private fun showUpdateDownloadDialog(downloadUrl: String) {
            viewModel.downloadUpdate(requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp"), downloadUrl)
        }

        private fun openUpdateUrl(url: String, markChecked: Boolean) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
                startActivity(intent)
                if (markChecked) {
                    requireContext().tokenPrefs().edit {
                        putLong(C.UPDATE_LAST_CHECKED, System.currentTimeMillis())
                    }
                }
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(requireContext(), R.string.no_browser_found, Toast.LENGTH_LONG).show()
            }
        }

        private fun UpdateInfo.toReleaseInfo(): ReleaseInfo {
            return ReleaseInfo(
                versionName = versionName,
                tagName = tagName,
                title = title,
                publishedAt = publishedAt,
                releaseNotes = releaseNotes,
                releaseUrl = releaseUrl,
                downloadUrl = downloadUrl,
            )
        }

        override fun onDestroyView() {
            _binding = null
            super.onDestroyView()
        }
    }

    class UpdateSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.update_preferences, rootKey)
            findPreference<EditTextPreference>("update_check_frequency")?.apply {
                summary = getString(R.string.update_check_frequency_summary, text)
                setOnPreferenceChangeListener { _, newValue ->
                    summary = getString(R.string.update_check_frequency_summary, newValue)
                    true
                }
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class DebugSettingsFragment : MaterialPreferenceFragment() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.debug_preferences, rootKey)
            findPreference<Preference>("api_settings")?.setOnPreferenceClickListener { preference ->
                var newId = 1000
                val view = LinearLayout(requireContext()).apply {
                    id = R.id.layout
                    orientation = LinearLayout.VERTICAL
                }
                val list = listOf(
                    Triple(getString(R.string.games), C.API_PREFS_GAMES, C.DEFAULT_API_PREFS_GAMES),
                    Triple(getString(R.string.streams), C.API_PREFS_STREAMS, C.DEFAULT_API_PREFS_STREAMS),
                    Triple(getString(R.string.followed_games), C.API_PREFS_FOLLOWED_GAMES, C.DEFAULT_API_PREFS_FOLLOWED_GAMES),
                    Triple(getString(R.string.followed_streams), C.API_PREFS_FOLLOWED_STREAMS, C.DEFAULT_API_PREFS_FOLLOWED_STREAMS),
                    Triple(getString(R.string.followed_videos), C.API_PREFS_FOLLOWED_VIDEOS, C.DEFAULT_API_PREFS_FOLLOWED_VIDEOS),
                    Triple(getString(R.string.followed_channels), C.API_PREFS_FOLLOWED_CHANNELS, C.DEFAULT_API_PREFS_FOLLOWED_CHANNELS),
                    Triple(getString(R.string.channel_videos), C.API_PREFS_CHANNEL_VIDEOS, C.DEFAULT_API_PREFS_CHANNEL_VIDEOS),
                    Triple(getString(R.string.channel_clips), C.API_PREFS_CHANNEL_CLIPS, C.DEFAULT_API_PREFS_CHANNEL_CLIPS),
                    Triple(getString(R.string.game_videos), C.API_PREFS_GAME_VIDEOS, C.DEFAULT_API_PREFS_GAME_VIDEOS),
                    Triple(getString(R.string.game_streams), C.API_PREFS_GAME_STREAMS, C.DEFAULT_API_PREFS_GAME_STREAMS),
                    Triple(getString(R.string.game_clips), C.API_PREFS_GAME_CLIPS, C.DEFAULT_API_PREFS_GAME_CLIPS),
                    Triple(getString(R.string.search_videos), C.API_PREFS_SEARCH_VIDEOS, C.DEFAULT_API_PREFS_SEARCH_VIDEOS),
                    Triple(getString(R.string.search_streams), C.API_PREFS_SEARCH_STREAMS, C.DEFAULT_API_PREFS_SEARCH_STREAMS),
                    Triple(getString(R.string.search_channels), C.API_PREFS_SEARCH_CHANNELS, C.DEFAULT_API_PREFS_SEARCH_CHANNELS),
                    Triple(getString(R.string.search_games), C.API_PREFS_SEARCH_GAMES, C.DEFAULT_API_PREFS_SEARCH_GAMES),
                ).map { item ->
                    newId++
                    view.addView(TextView(requireContext()).apply {
                        text = item.first
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply {
                            val horizontalMargin = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 20f, resources.displayMetrics).toInt()
                            val verticalMargin = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 3f, resources.displayMetrics).toInt()
                            setMargins(horizontalMargin, verticalMargin, horizontalMargin, verticalMargin)
                        }
                        context.obtainStyledAttributes(intArrayOf(com.google.android.material.R.attr.textAppearanceTitleMedium)).use {
                            TextViewCompat.setTextAppearance(this, it.getResourceId(0, 0))
                        }
                    })
                    val prefKey = item.second
                    val list = (requireContext().prefs().getString(prefKey, null) ?: item.third).split(',').map {
                        val split = it.split(':')
                        SettingsDragListItem(
                            key = split[0],
                            text = when (split[0]) {
                                "0" -> getString(R.string.api_gql)
                                "1" -> getString(R.string.api_gql_persisted_query)
                                "2" -> getString(R.string.api_helix)
                                else -> getString(R.string.api_gql)
                            },
                            default = false,
                            enabled = split[1] != "0",
                        )
                    }
                    val listAdapter = SettingsDragListAdapter()
                    val itemTouchHelper = ItemTouchHelper(
                        object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
                            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                                moveDragListItem(list, viewHolder.bindingAdapterPosition, target.bindingAdapterPosition, listAdapter::notifyItemMoved)
                                return true
                            }

                            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

                            override fun isLongPressDragEnabled(): Boolean {
                                return false
                            }
                        }
                    )
                    listAdapter.itemTouchHelper = itemTouchHelper
                    val recyclerView = RecyclerView(requireContext()).apply {
                        id = newId
                        layoutManager = LinearLayoutManager(requireContext())
                        adapter = listAdapter
                    }
                    itemTouchHelper.attachToRecyclerView(recyclerView)
                    listAdapter.submitList(list)
                    view.addView(recyclerView)
                    prefKey to listAdapter
                }
                requireContext().getAlertDialogBuilder()
                    .setTitle(preference.title)
                    .setView(NestedScrollView(requireContext()).apply {
                        addView(view)
                        val padding = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 10f, resources.displayMetrics).toInt()
                        setPadding(0, padding, 0, 0)
                    })
                    .setPositiveButton(getString(android.R.string.ok)) { _, _ ->
                        requireContext().prefs().edit {
                            list.forEach { item ->
                                putString(item.first, item.second.currentList.joinToString(",") {
                                    "${it.key}:${if (it.enabled) "1" else "0"}"
                                })
                            }
                            (requireActivity() as? SettingsActivity)?.setResult()
                        }
                    }
                    .setNegativeButton(getString(android.R.string.cancel), null)
                    .show()
                true
            }
            findPreference<EditTextPreference>("gql_headers")?.apply {
                isPersistent = false
                text = requireContext().tokenPrefs().getString(C.GQL_HEADERS, null)
                setOnPreferenceChangeListener { _, newValue ->
                    requireContext().tokenPrefs().edit {
                        putString(C.GQL_HEADERS, newValue.toString())
                    }
                    true
                }
            }
            findPreference<Preference>("get_integrity_token")?.setOnPreferenceClickListener {
                IntegrityDialog.show(childFragmentManager)
                true
            }
            val httpEngine = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.S) >= 7
            val cronet = CronetProvider.getAllProviders(requireContext()).any { it.isEnabled }
            if (!httpEngine || !cronet) {
                findPreference<ListPreference>(C.NETWORK_LIBRARY)?.apply {
                    when {
                        !httpEngine && !cronet -> {
                            isVisible = false
                        }
                        !cronet -> {
                            setEntries(R.array.networkLibraryEntriesNoCronet)
                            setEntryValues(R.array.networkLibraryEntriesNoCronet)
                        }
                        else -> {
                            setEntries(R.array.networkLibraryEntriesNoHttpEngine)
                            setEntryValues(R.array.networkLibraryEntriesNoHttpEngine)
                        }
                    }
                }
            }
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                listView.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    listView.let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.getSelectedSearchItem()?.let { scrollToPreference(it) }
        }
    }

    class SettingsSearchFragment : Fragment() {
        private var preferences: List<SettingsSearchItem>? = null
        private var adapter: SettingsSearchAdapter? = null
        private var savedQuery: String? = null

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            applySettingsMotion()
        }

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
            return RecyclerView(requireContext()).apply {
                clipToPadding = false
                layoutManager = LinearLayoutManager(requireContext())
            }
        }

        @SuppressLint("RestrictedApi")
        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            super.onViewCreated(view, savedInstanceState)
            view.settingsMotionGroup()
            ViewCompat.setOnApplyWindowInsetsListener(view) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.updatePadding(bottom = insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
            requireActivity().findViewById<AppBarLayout>(R.id.appBar)?.let { appBar ->
                if (requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                    (view as RecyclerView).let {
                        appBar.setLiftOnScrollTargetView(it)
                        it.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                                super.onScrolled(recyclerView, dx, dy)
                                appBar.isLifted = recyclerView.canScrollVertically(-1)
                            }
                        })
                        it.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                            appBar.isLifted = it.canScrollVertically(-1)
                        }
                    }
                } else {
                    appBar.setLiftable(false)
                    appBar.background = null
                }
            }
            (requireActivity() as? SettingsActivity)?.showSearchView(true)
            adapter = SettingsSearchAdapter(this).also {
                it.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {

                    override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                        it.unregisterAdapterDataObserver(this)
                        it.registerAdapterDataObserver(object : RecyclerView.AdapterDataObserver() {
                            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                                try {
                                    if (positionStart == 0) {
                                        (view as RecyclerView).scrollToPosition(0)
                                    }
                                } catch (e: Exception) {

                                }
                            }
                        })
                    }
                })
            }
            (view as RecyclerView).adapter = adapter
            if (preferences == null) {
                preferences = settingsSearchItems(requireContext(), settingsSearchScreens(requireContext()))
            }
            requireActivity().findViewById<SearchView>(R.id.searchView)?.let {
                savedQuery?.let { query -> it.setQuery(query, true) }
                it.requestFocus()
                WindowCompat.getInsetsController(requireActivity().window, it).show(WindowInsetsCompat.Type.ime())
            }
        }

        fun search(query: String) {
            savedQuery = query
            if (query.isNotBlank()) {
                preferences?.filter { it.matches(query) }?.let { list ->
                    adapter?.submitList(list)
                }
            } else {
                adapter?.submitList(emptyList())
            }
        }

        override fun onDestroyView() {
            super.onDestroyView()
            (requireActivity() as? SettingsActivity)?.showSearchView(false)
        }
    }
}
