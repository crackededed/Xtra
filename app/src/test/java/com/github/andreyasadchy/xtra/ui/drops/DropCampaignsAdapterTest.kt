package com.github.andreyasadchy.xtra.ui.drops

import android.app.Application
import android.view.ContextThemeWrapper
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.isVisible
import com.github.andreyasadchy.xtra.R
import com.github.andreyasadchy.xtra.databinding.ItemDropBinding
import com.github.andreyasadchy.xtra.databinding.ItemDropCampaignBinding
import com.github.andreyasadchy.xtra.model.ui.Drop
import com.github.andreyasadchy.xtra.model.ui.DropCampaign
import com.github.andreyasadchy.xtra.ui.UiTestRender
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [34], qualifiers = "w360dp-mdpi")
@ConscryptMode(ConscryptMode.Mode.OFF)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DropCampaignsAdapterTest {
    private val waiting = drop("Badge", watched = 60, claimId = "claim")
    private val campaign = DropCampaign(
        "c", "Terrifier", "Dead by Daylight", null, 1_798_779_599_000, "https://account.example",
        listOf(waiting, drop("Christmas Clown Charm with a rather long name", watched = 75, required = 180), drop("Hat", claimed = true),
            drop("Coat", unlocked = false), drop("Scarf", watched = 0, required = 0, subs = 2)),
    )

    private fun drop(name: String, watched: Int = 0, required: Int = 60, subs: Int = 0, unlocked: Boolean = true, claimed: Boolean = false, needsLink: Boolean = false, claimId: String? = null) =
        Drop(name, name, null, watched, required, subs, unlocked, claimed, needsLink, claimId)

    private class Card(theme: Int) {
        val claims = mutableListOf<Drop>()
        val links = mutableListOf<String>()
        private val context = ContextThemeWrapper(RuntimeEnvironment.getApplication(), theme)
        private val holder = DropCampaignsAdapter(claims::add, links::add).onCreateViewHolder(FrameLayout(context), 0)
        val binding = ItemDropCampaignBinding.bind(holder.itemView)
        fun row(index: Int) = ItemDropBinding.bind(binding.dropList.getChildAt(index))
        fun bind(campaign: DropCampaign, claiming: Set<String> = emptySet(), ended: Boolean = false) =
            holder.bind(DropCampaignsAdapter.Item(campaign, claiming, ended))
    }

    @Test fun `each reward shows its progress, and only an earned one a claim button`() {
        val card = Card(R.style.BaseDarkTheme)
        card.bind(campaign)
        val rows = campaign.drops.indices.map(card::row)
        assertEquals(listOf("60 of 60 min", "75 of 180 min", "Claimed", "Claim the earlier reward first", "Subscribe or gift 2 subs"), rows.map { it.dropStatus.text.toString() })
        assertEquals(listOf(true, false, false, false, false), rows.map { it.claimButton.isVisible })
        assertEquals(listOf(true, true, false, false, false), rows.map { it.dropProgress.isVisible })
        assertEquals("Claim Badge", rows[0].claimButton.contentDescription)
        rows[0].claimButton.performClick()
        assertEquals(listOf(waiting), card.claims)
        card.binding.linkButton.performClick()
        assertEquals(listOf("https://account.example"), card.links)
    }

    @Test fun `an earned reward that needs a linked account says so instead of offering a claim`() {
        val card = Card(R.style.BaseDarkTheme)
        card.bind(campaign.copy(drops = listOf(waiting.copy(needsLink = true))))
        assertFalse(card.row(0).claimButton.isVisible)
        assertEquals("Earned. Link your game account to claim it.", card.row(0).dropStatus.text.toString())
        assertTrue(card.binding.linkGroup.isVisible)
    }

    @Test fun `updates reuse the rows, and a claim in flight can't be pressed again`() {
        val card = Card(R.style.BaseDarkTheme)
        card.bind(campaign)
        val first = card.row(0).root
        card.bind(campaign, claiming = setOf("claim"))
        assertSame(first, card.row(0).root)
        assertFalse(card.row(0).claimButton.isEnabled)
        assertEquals("Claiming…", card.row(0).claimButton.text.toString())
        card.bind(campaign.copy(linkUrl = null, drops = listOf(waiting)), ended = true)
        assertTrue(card.row(0).claimButton.isEnabled)
        assertFalse(card.row(1).root.isVisible)
        assertFalse(card.binding.linkGroup.isVisible)
        assertEquals("Ended. You can still claim what you earned.", card.binding.endDate.text.toString())
    }

    @Config(qualifiers = "w360dp-television-mdpi")
    @Test fun `a remote can reach every reward`() {
        val card = Card(R.style.BaseDarkTheme)
        card.bind(campaign)
        assertFalse(card.row(0).root.isFocusable)
        assertTrue(card.row(0).claimButton.isFocusable)
        assertTrue((1..4).all { card.row(it).root.isFocusable })
    }

    @Test fun `the card fits a small phone in both themes`() {
        for ((name, theme) in listOf("light" to R.style.BaseLightTheme, "dark" to R.style.BaseDarkTheme)) {
            val card = Card(theme)
            card.bind(campaign)
            val root = card.binding.root
            root.measure(View.MeasureSpec.makeMeasureSpec(336, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
            root.layout(0, 0, 336, root.measuredHeight)
            UiTestRender.save(root, "drops-card-$name")
            val button = card.row(0).claimButton
            assertTrue(button.width >= 48 && (button.parent as View).width >= button.right)
            assertTrue(card.row(1).dropName.lineCount > 1)
        }
    }
}
