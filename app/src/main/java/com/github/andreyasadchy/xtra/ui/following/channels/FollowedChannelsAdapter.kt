package com.github.andreyasadchy.xtra.ui.following.channels

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.request.target
import coil3.request.transformations
import coil3.transform.CircleCropTransformation
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.FragmentFollowedChannelsListItemBinding
import com.github.andreyasadchy.xtra.model.ui.FollowedChannelRow
import com.github.andreyasadchy.xtra.model.ui.User
import com.github.andreyasadchy.xtra.ui.channel.ChannelPagerFragmentDirections
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs

class FollowedChannelsAdapter(
    private val fragment: Fragment,
    private val setPinned: (User, Boolean) -> Unit,
) : PagingDataAdapter<FollowedChannelRow, FollowedChannelsAdapter.PagingViewHolder>(
    object : DiffUtil.ItemCallback<FollowedChannelRow>() {
        override fun areItemsTheSame(oldItem: FollowedChannelRow, newItem: FollowedChannelRow): Boolean =
            oldItem.channel.id == newItem.channel.id

        override fun areContentsTheSame(oldItem: FollowedChannelRow, newItem: FollowedChannelRow): Boolean =
            oldItem == newItem
    }) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PagingViewHolder {
        val binding = FragmentFollowedChannelsListItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PagingViewHolder(binding, fragment)
    }

    override fun onBindViewHolder(holder: PagingViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PagingViewHolder(
        private val binding: FragmentFollowedChannelsListItemBinding,
        private val fragment: Fragment,
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: FollowedChannelRow?) {
            with(binding) {
                pinChannel.isVisible = row?.channel?.id != null
                pinChannel.setOnClickListener(null)
                if (row != null) {
                    val item = row.channel
                    val context = fragment.requireContext()
                    val rtl = root.layoutDirection == View.LAYOUT_DIRECTION_RTL
                    root.nextFocusRightId = if (rtl) View.NO_ID else R.id.pinChannel
                    root.nextFocusLeftId = if (rtl) R.id.pinChannel else View.NO_ID
                    pinChannel.nextFocusRightId = if (rtl) R.id.followedChannelCard else View.NO_ID
                    pinChannel.nextFocusLeftId = if (rtl) View.NO_ID else R.id.followedChannelCard
                    pinChannel.isSelected = row.pinned
                    pinChannel.alpha = if (row.pinned) 1f else 0.6f
                    val name = item.name ?: item.login ?: item.id.orEmpty()
                    pinChannel.contentDescription = context.getString(
                        if (row.pinned) R.string.following_unpin_channel else R.string.following_pin_channel,
                        name,
                    )
                    pinChannel.setOnClickListener { setPinned(item, !row.pinned) }
                    root.setOnClickListener {
                        fragment.findNavController().navigate(
                            ChannelPagerFragmentDirections.actionGlobalChannelPagerFragment(
                                channelId = item.id,
                                channelLogin = item.login,
                                channelName = item.name,
                                channelImage = item.profileImage,
                            )
                        )
                    }
                    if (item.profileImage != null) {
                        userImage.visibility = View.VISIBLE
                        fragment.requireContext().imageLoader.enqueue(
                            ImageRequest.Builder(fragment.requireContext()).apply {
                                data(item.profileImage)
                                if (context.prefs().getBoolean(C.UI_ROUNDUSERIMAGE, true)) {
                                    transformations(CircleCropTransformation())
                                }
                                crossfade(true)
                                target(userImage)
                            }.build()
                        )
                    } else {
                        userImage.visibility = View.GONE
                    }
                    if (item.name != null) {
                        username.visibility = View.VISIBLE
                        username.text = if (item.login != null && !item.login.equals(item.name, true)) {
                            when (context.prefs().getString(C.UI_NAME_DISPLAY, "0")) {
                                "0" -> "${item.name}(${item.login})"
                                "1" -> item.name
                                else -> item.login
                            }
                        } else {
                            item.name
                        }
                    } else {
                        username.visibility = View.GONE
                    }
                    if (item.lastBroadcast != null) {
                        val text = item.lastBroadcast?.let { TwitchApiHelper.formatTimeString(context, it) }
                        if (text != null) {
                            userStream.visibility = View.VISIBLE
                            userStream.text = context.getString(R.string.last_broadcast_date, text)
                        } else {
                            userStream.visibility = View.GONE
                        }
                    } else {
                        userStream.visibility = View.GONE
                    }
                    if (item.followedAt != null) {
                        val text = TwitchApiHelper.formatTimeString(context, item.followedAt!!)
                        if (text != null) {
                            userFollowed.visibility = View.VISIBLE
                            userFollowed.text = context.getString(R.string.followed_at, text)
                        } else {
                            userFollowed.visibility = View.GONE
                        }
                    } else {
                        userFollowed.visibility = View.GONE
                    }
                    if (item.accountFollow) {
                        accountText.visibility = View.VISIBLE
                    } else {
                        accountText.visibility = View.GONE
                    }
                    if (item.localFollow) {
                        localText.visibility = View.VISIBLE
                    } else {
                        localText.visibility = View.GONE
                    }
                }
            }
        }
    }
}
