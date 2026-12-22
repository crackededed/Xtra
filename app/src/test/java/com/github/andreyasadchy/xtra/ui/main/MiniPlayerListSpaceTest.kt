package com.github.andreyasadchy.xtra.ui.main

import android.app.Activity
import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(application = Application::class, sdk = [28])
class MiniPlayerListSpaceTest {

    private lateinit var activity: Activity
    private lateinit var host: FrameLayout
    private lateinit var space: MiniPlayerListSpace

    @Before fun setUp() {
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        host = FrameLayout(activity)
        activity.setContentView(host)
        space = MiniPlayerListSpace(host)
    }

    @Test fun `a list keeps its full height and gets room at its end`() {
        val list = list(drawsBehindPadding = true, bottomPadding = 8)
        layOut()

        space.update(120)
        space.update(120)
        assertEquals(128, list.paddingBottom)
        assertEquals(0, host.paddingBottom)

        space.update(90)
        assertEquals(98, list.paddingBottom)

        space.update(0)
        assertEquals(8, list.paddingBottom)
    }

    @Test fun `padding set by the page while the mini player is shown is kept`() {
        val list = list(drawsBehindPadding = true, bottomPadding = 0)
        layOut()
        space.update(120)

        list.updatePadding(bottom = 48)
        space.update(120)
        assertEquals(168, list.paddingBottom)

        space.update(0)
        assertEquals(48, list.paddingBottom)
    }

    @Test fun `a page whose list clips at its padding ends above the mini player`() {
        val chat = list(drawsBehindPadding = false, bottomPadding = 0)
        layOut()

        space.update(120)
        assertEquals(0, chat.paddingBottom)
        assertEquals(120, host.paddingBottom)

        space.update(0)
        assertEquals(0, host.paddingBottom)
    }

    @Test fun `moving from chat to a list gives the page its height back`() {
        val chat = list(drawsBehindPadding = false, bottomPadding = 0)
        val videos = list(drawsBehindPadding = true, bottomPadding = 0).apply { visibility = View.GONE }
        layOut()
        space.update(120)

        chat.visibility = View.GONE
        videos.visibility = View.VISIBLE
        layOut()
        space.update(120)

        assertEquals(0, host.paddingBottom)
        assertEquals(120, videos.paddingBottom)
    }

    private fun list(drawsBehindPadding: Boolean, bottomPadding: Int) = RecyclerView(activity).apply {
        layoutManager = LinearLayoutManager(activity)
        clipToPadding = !drawsBehindPadding
        updatePadding(bottom = bottomPadding)
        host.addView(this, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun layOut() {
        host.measure(
            View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY),
        )
        host.layout(0, 0, 400, 800)
    }
}
