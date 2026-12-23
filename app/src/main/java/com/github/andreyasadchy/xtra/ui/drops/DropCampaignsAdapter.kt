package com.github.andreyasadchy.xtra.ui.drops

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.target
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.ItemDropBinding
import com.github.andreyasadchy.xtra.databinding.ItemDropCampaignBinding
import com.github.andreyasadchy.xtra.model.ui.Drop
import com.github.andreyasadchy.xtra.model.ui.DropCampaign
import com.github.andreyasadchy.xtra.util.applyTvFocusOutline
import com.github.andreyasadchy.xtra.util.isTelevision

/** One card per campaign, with a row for each of its rewards. */
class DropCampaignsAdapter(
    private val onClaim: (Drop) -> Unit,
    private val onLinkAccount: (String) -> Unit,
) : ListAdapter<DropCampaignsAdapter.Item, DropCampaignsAdapter.ViewHolder>(DIFF) {

    data class Item(val campaign: DropCampaign, val claiming: Set<String>, val ended: Boolean)

    fun submit(campaigns: List<DropCampaign>, claiming: Set<String>, now: Long) {
        submitList(campaigns.map { campaign ->
            Item(campaign, campaign.drops.mapNotNull { it.claimId }.filterTo(mutableSetOf()) { it in claiming }, campaign.ended(now))
        })
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemDropCampaignBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemDropCampaignBinding) : RecyclerView.ViewHolder(binding.root) {
        private val rows = mutableListOf<ItemDropBinding>()

        fun bind(item: Item) {
            val campaign = item.campaign
            val context = binding.root.context
            with(binding) {
                gameImage.show(campaign.imageUrl)
                campaignName.text = campaign.name
                gameName.text = campaign.gameName
                gameName.isVisible = campaign.gameName != null && campaign.gameName != campaign.name
                endDate.isVisible = campaign.endsAt != null
                endDate.text = if (item.ended) {
                    context.getString(R.string.drops_ended)
                } else {
                    campaign.endsAt?.let {
                        context.getString(R.string.drops_ends, DateUtils.formatDateTime(context, it, DATE_FORMAT))
                    }
                }
                linkGroup.isVisible = campaign.linkUrl != null
                linkButton.setOnClickListener { campaign.linkUrl?.let(onLinkAccount) }
                // Rows are kept between updates, so the remote's focus stays where it is.
                while (rows.size < campaign.drops.size) {
                    rows += ItemDropBinding.inflate(LayoutInflater.from(context), dropList, true)
                }
                rows.forEachIndexed { index, row ->
                    val drop = campaign.drops.getOrNull(index)
                    row.root.isVisible = drop != null
                    drop?.let { row.bind(it, it.claimId in item.claiming) }
                }
            }
        }

        private fun ItemDropBinding.bind(drop: Drop, claiming: Boolean) {
            val context = root.context
            dropImage.show(drop.imageUrl)
            dropName.text = drop.name
            val status = when {
                drop.claimed -> context.getString(R.string.drops_claimed)
                drop.earned && drop.needsLink -> context.getString(R.string.drops_earned_link)
                !drop.unlocked -> context.getString(R.string.drops_locked)
                drop.requiredMinutes > 0 -> context.getString(
                    R.string.drops_minutes, drop.watchedMinutes.coerceAtMost(drop.requiredMinutes), drop.requiredMinutes,
                )
                drop.requiredSubs > 0 -> context.resources.getQuantityString(R.plurals.drops_subs, drop.requiredSubs, drop.requiredSubs)
                else -> null
            }
            dropStatus.text = status
            dropStatus.isVisible = status != null
            dropProgress.isVisible = drop.requiredMinutes > 0 && !drop.claimed && drop.unlocked
            dropProgress.max = drop.requiredMinutes.coerceAtLeast(1)
            dropProgress.progress = drop.watchedMinutes.coerceAtMost(drop.requiredMinutes)
            claimButton.isVisible = drop.claimable
            claimButton.isEnabled = !claiming
            claimButton.setText(if (claiming) R.string.drops_claiming else R.string.drops_claim)
            claimButton.contentDescription = context.getString(
                if (claiming) R.string.drops_claiming_reward else R.string.drops_claim_reward, drop.name,
            )
            claimButton.setOnClickListener { onClaim(drop) }
            if (context.isTelevision()) {
                // A remote scrolls by moving focus, so a row without a button takes it itself.
                root.isFocusable = !drop.claimable
                root.applyTvFocusOutline()
            }
        }
    }

    private fun ImageView.show(url: String?) {
        if (tag == url && drawable != null) return
        tag = url
        setImageDrawable(null)
        context.imageLoader.enqueue(
            ImageRequest.Builder(context).data(url).crossfade(true).target(this).build()
        )
    }

    private companion object {
        const val DATE_FORMAT = DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH

        val DIFF = object : DiffUtil.ItemCallback<Item>() {
            override fun areItemsTheSame(oldItem: Item, newItem: Item) = oldItem.campaign.id == newItem.campaign.id
            override fun areContentsTheSame(oldItem: Item, newItem: Item) = oldItem == newItem
        }
    }
}
