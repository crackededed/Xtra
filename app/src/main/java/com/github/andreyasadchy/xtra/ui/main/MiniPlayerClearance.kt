package com.github.andreyasadchy.xtra.ui.main

import android.graphics.Rect

/** Reserve the bottom strip occupied by a corner mini-player, in screen coordinates. */
internal fun miniPlayerBottomClearance(content: Rect, player: Rect, cornerGap: Int): Int {
    if (!Rect.intersects(content, player) || content.bottom - player.bottom > cornerGap) return 0
    return content.bottom - maxOf(content.top, player.top)
}
