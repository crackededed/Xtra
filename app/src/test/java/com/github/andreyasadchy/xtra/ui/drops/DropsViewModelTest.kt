package com.github.andreyasadchy.xtra.ui.drops

import com.github.andreyasadchy.xtra.model.gql.drops.DropClaimResult
import com.github.andreyasadchy.xtra.model.gql.drops.DropsInventory
import com.github.andreyasadchy.xtra.model.ui.Drop
import com.github.andreyasadchy.xtra.model.ui.DropCampaign
import com.github.andreyasadchy.xtra.repository.DropsRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class DropsViewModelTest {
    private val repository = mock<DropsRepository>()
    private val earned = drop("earned", watched = 60, claimId = "claim")

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun drop(id: String, watched: Int = 5, claimId: String? = null, needsLink: Boolean = false) =
        Drop(id, id, null, watched, 60, 0, unlocked = true, claimed = false, needsLink = needsLink, claimId = claimId)

    private fun campaign(id: String, endsAt: Long? = Long.MAX_VALUE, vararg drops: Drop) =
        DropCampaign(id, id, null, null, endsAt, null, drops.toList())

    private suspend fun answer(vararg campaigns: DropCampaign) {
        whenever(repository.load(anyOrNull(), any())).doReturn(DropsInventory.Loaded(campaigns.toList()))
    }

    @Test fun `an ended campaign stays only while a reward waits, and waiting rewards come first`() {
        val shown = DropsViewModel.shown(
            listOf(
                campaign("later", 300, drop("a")),
                campaign("sooner", 200, drop("b")),
                campaign("ended", 50, drop("c")),
                campaign("ended with reward", 60, earned.copy(needsLink = true)),
            ),
            claimed = emptySet(), now = 100,
        )
        assertEquals(listOf("ended with reward", "sooner", "later"), shown.map { it.id })
    }

    @Test fun `a claim is sent once and a late list can't offer it again`() = runTest {
        answer(campaign("c", drops = arrayOf(earned)))
        val gate = CompletableDeferred<DropClaimResult>()
        whenever(repository.claim(any(), any())).doSuspendableAnswer { gate.await() }
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), earned)
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(setOf("claim"), viewModel.state.value.claiming)
        gate.complete(DropClaimResult.CLAIMED)
        assertEquals(DropsViewModel.Event.Claimed("earned"), viewModel.events.first())
        verify(repository, times(1)).claim(any(), any())
        // The reload after the claim still answered with the unclaimed reward.
        verify(repository, times(2)).load(anyOrNull(), any())
        val drop = viewModel.state.value.campaigns!!.single().drops.single()
        assertTrue(drop.claimed)
        assertFalse(drop.claimable)
        assertTrue(viewModel.state.value.claiming.isEmpty())
    }

    @Test fun `a lost answer keeps the button and reloads`() = runTest {
        answer(campaign("c", drops = arrayOf(earned)))
        whenever(repository.claim(any(), any())).doSuspendableAnswer { throw IOException() }
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(DropsViewModel.Event.ClaimFailed("earned"), viewModel.events.first())
        assertTrue(viewModel.state.value.campaigns!!.single().drops.single().claimable)
        verify(repository, times(2)).load(anyOrNull(), any())
    }

    @Test fun `an accepted claim without a linked account counts only when the inventory agrees`() = runTest {
        answer(campaign("c", drops = arrayOf(earned)))
        whenever(repository.claim(any(), any())).doReturn(DropClaimResult.NOT_LINKED)
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(DropsViewModel.Event.NotGiven("earned"), viewModel.events.first())
        assertFalse(viewModel.state.value.campaigns!!.single().drops.single().claimed)

        answer(campaign("c", drops = arrayOf(earned.copy(claimed = true))))
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(DropsViewModel.Event.Claimed("earned"), viewModel.events.first())
        assertTrue(viewModel.state.value.campaigns!!.single().drops.single().claimed)
    }

    @Test fun `a badge that shows up late still counts as claimed`() = runTest {
        var loads = 0
        whenever(repository.load(anyOrNull(), any())).doSuspendableAnswer {
            // The first load, then the look right after the claim, still list it as unclaimed.
            DropsInventory.Loaded(listOf(campaign("c", drops = arrayOf(earned.copy(claimed = ++loads > 2)))))
        }
        whenever(repository.claim(any(), any())).doReturn(DropClaimResult.NOT_LINKED)
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(DropsViewModel.Event.Claimed("earned"), viewModel.events.first())
    }

    @Test fun `a claim that needs an integrity check asks for it and keeps the button`() = runTest {
        answer(campaign("c", drops = arrayOf(earned)))
        whenever(repository.claim(any(), any())).doReturn(DropClaimResult.INTEGRITY)
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), earned)
        assertEquals(
            listOf(DropsViewModel.Event.ClaimFailed("earned"), DropsViewModel.Event.IntegrityCheck),
            viewModel.events.take(2).toList(),
        )
        assertTrue(viewModel.state.value.campaigns!!.single().drops.single().claimable)
    }

    @Test fun `the integrity check is asked once until a load works or the viewer refreshes`() = runTest {
        whenever(repository.load(anyOrNull(), any())).doReturn(DropsInventory.IntegrityCheck)
        val viewModel = DropsViewModel(repository)
        val events = mutableListOf<DropsViewModel.Event>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.events.collect(events::add) }
        repeat(3) { viewModel.load(null, emptyMap()) }
        assertEquals(1, events.size)
        viewModel.load(null, emptyMap(), byUser = true)
        assertEquals(2, events.size)
        answer()
        viewModel.load(null, emptyMap())
        whenever(repository.load(anyOrNull(), any())).doReturn(DropsInventory.IntegrityCheck)
        repeat(2) { viewModel.load(null, emptyMap()) }
        assertEquals(3, events.size)
    }

    @Test fun `nothing is claimed by loading, or for an unfinished reward`() = runTest {
        answer(campaign("c", drops = arrayOf(earned)))
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        viewModel.claim(null, emptyMap(), drop("unfinished", claimId = "x"))
        viewModel.claim(null, emptyMap(), earned.copy(needsLink = true))
        verify(repository, never()).claim(any(), any())
    }

    @Test fun `a failed reload keeps the list and says so, a rejected sign-in clears it`() = runTest {
        answer(campaign("c", drops = arrayOf(drop("a"))))
        val viewModel = DropsViewModel(repository)
        viewModel.load(null, emptyMap())
        whenever(repository.load(anyOrNull(), any())).doSuspendableAnswer { throw IOException() }
        viewModel.load(null, emptyMap())
        assertEquals(DropsViewModel.Problem.UNAVAILABLE, viewModel.state.value.problem)
        assertEquals("c", viewModel.state.value.campaigns!!.single().id)
        assertFalse(viewModel.state.value.loading)
        answer(campaign("c", drops = arrayOf(drop("a", watched = 6))))
        viewModel.load(null, emptyMap())
        assertNull(viewModel.state.value.problem)
        assertEquals(6, viewModel.state.value.campaigns!!.single().drops.single().watchedMinutes)
        whenever(repository.load(anyOrNull(), any())).doReturn(DropsInventory.SignedOut)
        viewModel.load(null, emptyMap())
        assertNull(viewModel.state.value.campaigns)
        assertEquals(DropsViewModel.Problem.SIGNED_OUT, viewModel.state.value.problem)
    }
}
