package com.github.andreyasadchy.xtra.ui.drops

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.andreyasadchy.xtra.model.gql.drops.DropsInventory
import com.github.andreyasadchy.xtra.model.ui.Drop
import com.github.andreyasadchy.xtra.model.ui.DropCampaign
import com.github.andreyasadchy.xtra.repository.DropsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DropsViewModel @Inject constructor(
    private val repository: DropsRepository,
) : ViewModel() {

    data class State(
        /** Null until Twitch has answered once. */
        val campaigns: List<DropCampaign>? = null,
        val loading: Boolean = false,
        val problem: Problem? = null,
        /** Claim ids sent to Twitch and not answered yet. */
        val claiming: Set<String> = emptySet(),
    )

    enum class Problem { SIGNED_OUT, UNAVAILABLE }

    sealed interface Event {
        data object IntegrityCheck : Event
        data object RefreshFailed : Event
        data class Claimed(val name: String) : Event
        data class ClaimFailed(val name: String) : Event
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var loadJob: Job? = null

    // Twitch's list can lag behind a claim, and must not offer the same reward again.
    private val claimed = mutableSetOf<String>()

    /** Loads the campaigns. [byUser] says when a failed reload replaces nothing on screen but was asked for. */
    fun load(networkLibrary: String?, headers: Map<String, String>, byUser: Boolean = false) {
        if (loadJob?.isActive == true && !byUser) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val inventory = try {
                repository.load(networkLibrary, headers)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                DropsInventory.Unavailable
            }
            when (inventory) {
                is DropsInventory.Loaded -> _state.update {
                    it.copy(campaigns = shown(inventory.campaigns, claimed, System.currentTimeMillis()), loading = false, problem = null)
                }
                DropsInventory.SignedOut -> _state.update { it.copy(campaigns = null, loading = false, problem = Problem.SIGNED_OUT) }
                DropsInventory.IntegrityCheck, DropsInventory.Unavailable -> {
                    _state.update { it.copy(loading = false, problem = Problem.UNAVAILABLE) }
                    if (inventory == DropsInventory.IntegrityCheck) {
                        _events.send(Event.IntegrityCheck)
                    } else if (byUser && _state.value.campaigns != null) {
                        _events.send(Event.RefreshFailed)
                    }
                }
            }
        }
    }

    fun claim(networkLibrary: String?, headers: Map<String, String>, drop: Drop) {
        val claimId = drop.claimId?.takeIf { drop.claimable } ?: return
        if (claimId in _state.value.claiming || claimId in claimed) return
        _state.update { it.copy(claiming = it.claiming + claimId) }
        viewModelScope.launch {
            val done = try {
                repository.claim(headers, claimId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Twitch's answer didn't arrive. The reload shows whether the claim went through.
                false
            }
            if (done) claimed += claimId
            _state.update {
                it.copy(
                    claiming = it.claiming - claimId,
                    campaigns = it.campaigns?.let { campaigns -> markClaimed(campaigns, claimed) },
                )
            }
            _events.send(if (done) Event.Claimed(drop.name) else Event.ClaimFailed(drop.name))
            loadJob?.cancel()
            load(networkLibrary, headers)
        }
    }

    internal companion object {
        /** Twitch keeps listing ended campaigns. Only a reward still waiting there is worth showing. */
        fun shown(campaigns: List<DropCampaign>, claimed: Set<String>, now: Long): List<DropCampaign> =
            markClaimed(campaigns, claimed)
                .filter { it.claimable || !it.ended(now) }
                .sortedWith(compareByDescending<DropCampaign> { it.claimable }.thenBy { it.endsAt ?: Long.MAX_VALUE }.thenBy { it.name })

        fun markClaimed(campaigns: List<DropCampaign>, claimed: Set<String>): List<DropCampaign> = campaigns.map { campaign ->
            campaign.copy(drops = campaign.drops.map { if (it.claimId in claimed) it.copy(claimed = true) else it })
        }
    }
}
