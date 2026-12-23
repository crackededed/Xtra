package com.github.andreyasadchy.xtra.ui.drops

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.ui.setupWithNavController
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.FragmentDropsBinding
import com.github.andreyasadchy.xtra.ui.adaptive.AdaptiveWindowInfo
import com.github.andreyasadchy.xtra.ui.adaptive.WidthTier
import com.github.andreyasadchy.xtra.ui.common.IntegrityDialog
import com.github.andreyasadchy.xtra.ui.common.Scrollable
import com.github.andreyasadchy.xtra.ui.view.DashboardSpacingItemDecoration
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.isTelevision
import com.github.andreyasadchy.xtra.util.prefs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The viewer's Drops progress, with a button to claim each earned reward. */
@AndroidEntryPoint
class DropsFragment : Fragment(R.layout.fragment_drops), Scrollable, IntegrityDialog.CallbackListener {

    private val viewModel: DropsViewModel by viewModels()
    private var binding: FragmentDropsBinding? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentDropsBinding.bind(view)
        this.binding = binding
        val adapter = DropCampaignsAdapter(
            onClaim = { viewModel.claim(networkLibrary(), headers(), it) },
            onLinkAccount = ::openInBrowser,
        )
        with(binding) {
            toolbar.setupWithNavController(findNavController())
            toolbar.setOnMenuItemClickListener {
                if (it.itemId == R.id.refresh) load(byUser = true)
                it.itemId == R.id.refresh
            }
            if (!requireContext().prefs().getBoolean(C.UI_THEME_APPBAR_LIFT, true)) {
                appBar.setLiftable(false)
                appBar.background = null
            }
            recyclerView.adapter = adapter
            // The minute's update must not animate, or take the remote's focus away.
            recyclerView.itemAnimator = null
            recyclerView.layoutManager = StaggeredGridLayoutManager(columns(), StaggeredGridLayoutManager.VERTICAL)
            recyclerView.addItemDecoration(DashboardSpacingItemDecoration(resources.getDimensionPixelSize(R.dimen.stats_dashboard_item_spacing)))
            if (requireContext().isTelevision()) {
                recyclerView.isFocusable = false
                recyclerView.isFocusableInTouchMode = false
            }
            swipeRefresh.setOnRefreshListener { load(byUser = true) }
            ViewCompat.setOnApplyWindowInsetsListener(root) { _, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
                toolbar.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = insets.top }
                if (requireActivity().findViewById<LinearLayout>(R.id.navBarContainer)?.isVisible == false) {
                    recyclerView.updatePadding(bottom = resources.getDimensionPixelSize(R.dimen.stats_page_padding) + insets.bottom)
                }
                WindowInsetsCompat.CONSUMED
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(binding, adapter, it) } }
                launch { viewModel.events.collect(::show) }
                // Twitch counts whole minutes, so progress moves while a stream plays in the small player.
                while (true) {
                    load(byUser = false)
                    delay(REFRESH_MILLIS)
                }
            }
        }
    }

    private fun render(binding: FragmentDropsBinding, adapter: DropCampaignsAdapter, state: DropsViewModel.State) {
        with(binding) {
            adapter.submit(state.campaigns.orEmpty(), state.claiming, System.currentTimeMillis())
            progressBar.isVisible = state.loading && state.campaigns == null && state.problem == null
            if (!state.loading) swipeRefresh.isRefreshing = false
            val text = when {
                state.problem == DropsViewModel.Problem.SIGNED_OUT -> R.string.drops_signed_out
                state.campaigns != null -> R.string.drops_empty.takeIf { state.campaigns.isEmpty() }
                state.problem == DropsViewModel.Problem.UNAVAILABLE -> R.string.drops_unavailable
                else -> null
            }
            // The minutes on screen are old when the last update failed.
            staleNote.isVisible = state.problem == DropsViewModel.Problem.UNAVAILABLE && !state.campaigns.isNullOrEmpty()
            message.isVisible = text != null
            text?.let(message::setText)
        }
    }

    private fun show(event: DropsViewModel.Event) {
        val text = when (event) {
            DropsViewModel.Event.IntegrityCheck -> {
                val prefs = requireContext().prefs()
                if (prefs.getBoolean(C.ENABLE_INTEGRITY, false) && prefs.getBoolean(C.USE_WEBVIEW_INTEGRITY, true) &&
                    childFragmentManager.fragments.none { it is IntegrityDialog }
                ) {
                    IntegrityDialog.show(childFragmentManager, "refresh")
                }
                return
            }
            is DropsViewModel.Event.Claimed -> getString(R.string.drops_claim_done, event.name)
            is DropsViewModel.Event.LinkFirst -> getString(R.string.drops_claim_link_first, event.name)
            is DropsViewModel.Event.ClaimFailed -> getString(R.string.drops_claim_failed, event.name)
        }
        Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show()
    }

    private fun load(byUser: Boolean) = viewModel.load(networkLibrary(), headers(), byUser)

    private fun networkLibrary() = requireContext().prefs().getString(C.NETWORK_LIBRARY, "OkHttp")

    private fun headers() = TwitchApiHelper.getGQLHeaders(requireContext(), true)

    /** Some campaigns link accounts on twitch.tv, which ThystTV may be set to open itself. */
    private fun openInBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            selector = Intent(Intent.ACTION_VIEW, "https:".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.no_browser_found, Toast.LENGTH_LONG).show()
        }
    }

    private fun columns() = if (AdaptiveWindowInfo.widthTierFor(requireContext()) == WidthTier.EXPANDED) 2 else 1

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        (binding?.recyclerView?.layoutManager as? StaggeredGridLayoutManager)?.spanCount = columns()
    }

    override fun scrollToTop() {
        binding?.appBar?.setExpanded(true, true)
        binding?.recyclerView?.scrollToPosition(0)
    }

    override fun onIntegrityDialogCallback(callback: String?) {
        if (callback == "refresh") load(byUser = false)
    }

    override fun onDestroyView() {
        binding?.recyclerView?.adapter = null
        binding = null
        super.onDestroyView()
    }

    private companion object {
        const val REFRESH_MILLIS = 60_000L
    }
}
