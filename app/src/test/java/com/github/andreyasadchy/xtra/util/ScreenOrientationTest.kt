package com.github.andreyasadchy.xtra.util

import android.app.Activity
import android.app.Application
import android.content.pm.ActivityInfo
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(application = Application::class, sdk = [28])
class ScreenOrientationTest {

    private val activity = Robolectric.buildActivity(Activity::class.java).create().get()

    private fun allowReversePortrait(allow: Boolean) {
        activity.prefs().edit().putBoolean(C.UI_REVERSE_PORTRAIT, allow).commit()
    }

    @Test
    fun `system decides the orientation by default`() {
        activity.applyRestingOrientation()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    fun `setting applies in both directions`() {
        allowReversePortrait(true)
        activity.applyRestingOrientation()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_FULL_USER, activity.requestedOrientation)
        allowReversePortrait(false)
        activity.applyRestingOrientation()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, activity.requestedOrientation)
    }

    @Test
    fun `fullscreen landscape is left alone`() {
        allowReversePortrait(true)
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity.applyRestingOrientation()
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE, activity.requestedOrientation)
    }
}
