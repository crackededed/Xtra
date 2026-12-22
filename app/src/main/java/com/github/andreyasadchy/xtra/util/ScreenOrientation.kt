package com.github.andreyasadchy.xtra.util

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo

/** Orientation used whenever the player isn't holding the screen in landscape. */
fun Context.restingOrientation(): Int = restingOrientation(prefs().getBoolean(C.UI_REVERSE_PORTRAIT, false))

fun restingOrientation(allowReversePortrait: Boolean): Int =
    if (allowReversePortrait) ActivityInfo.SCREEN_ORIENTATION_FULL_USER else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

/** Applies [restingOrientation] unless something, such as fullscreen, has requested another one. */
fun Activity.applyRestingOrientation() {
    val current = requestedOrientation
    val resting = restingOrientation()
    if (current != resting &&
        (current == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED || current == ActivityInfo.SCREEN_ORIENTATION_FULL_USER)
    ) {
        requestedOrientation = resting
    }
}
