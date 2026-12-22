package com.github.andreyasadchy.xtra.ui.player

import kotlin.math.abs

/** Require both travel and speed so small taps and diagonal horizontal flings keep their meaning. */
internal fun miniPlayerSwipeDown(distance: Float, xVelocity: Float, yVelocity: Float, density: Float): Boolean =
    distance >= 40f * density && yVelocity > 600f * density && yVelocity > abs(xVelocity)
