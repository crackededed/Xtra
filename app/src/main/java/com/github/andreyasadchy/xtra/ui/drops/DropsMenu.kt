package com.github.andreyasadchy.xtra.ui.drops

import androidx.appcompat.widget.Toolbar
import androidx.navigation.NavController
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper

/** Shows Drops in this toolbar's menu for a viewer whose sign-in can read them. */
fun Toolbar.setUpDropsItem(navController: NavController) {
    val item = menu.findItem(R.id.drops) ?: return
    item.isVisible = !TwitchApiHelper.getGQLHeaders(context, true)[C.HEADER_TOKEN].isNullOrBlank()
    // The item's own listener runs before the toolbar's.
    item.setOnMenuItemClickListener {
        navController.navigate(R.id.action_global_dropsFragment)
        true
    }
}
