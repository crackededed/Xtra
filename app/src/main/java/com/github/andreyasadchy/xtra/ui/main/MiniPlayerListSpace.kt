package com.github.andreyasadchy.xtra.ui.main

import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.RecyclerView
import java.util.WeakHashMap

/**
 * Keeps the end of a page clear of the mini-player.
 *
 * Lists that draw behind their padding get extra room at their end, so rows still scroll past
 * beside the mini-player. Pages without such a list, like a channel's chat, end above it instead.
 */
internal class MiniPlayerListSpace(private val host: ViewGroup) {

    private class Space(val base: Int, val total: Int)

    private val spaced = WeakHashMap<View, Space>()
    private val lists = ArrayList<View>()
    private val hostBounds = Rect()
    private val listBounds = Rect()

    fun update(clearance: Int) {
        lists.clear()
        if (clearance > 0 && host.getGlobalVisibleRect(hostBounds)) {
            findLists(host, hostBounds.bottom - host.paddingBottom)
        }
        if (clearance <= 0) {
            spaced.forEach { (list, space) ->
                if (list.paddingBottom == space.total) list.updatePadding(bottom = space.base)
            }
            spaced.clear()
        }
        lists.forEach { list ->
            // A page may set its own padding again, for example when the system bars change.
            val base = spaced[list]?.takeIf { it.total == list.paddingBottom }?.base ?: list.paddingBottom
            val total = base + clearance
            if (list.paddingBottom != total) {
                list.updatePadding(bottom = total)
                spaced[list] = Space(base, total)
            }
        }
        val hostSpace = if (lists.isEmpty()) clearance else 0
        if (host.paddingBottom != hostSpace) host.updatePadding(bottom = hostSpace)
        lists.clear()
    }

    private fun findLists(parent: ViewGroup, bottom: Int) {
        parent.children.forEach { view ->
            if (view !is ViewGroup || !view.isVisible) return@forEach
            if (view.scrollsVertically()) {
                if (!view.clipToPadding && view.getGlobalVisibleRect(listBounds) && listBounds.bottom >= bottom) {
                    lists.add(view)
                }
            } else {
                findLists(view, bottom)
            }
        }
    }

    private fun View.scrollsVertically() = when (this) {
        is RecyclerView -> layoutManager?.canScrollVertically() == true
        else -> this is NestedScrollView || this is ScrollView
    }
}
