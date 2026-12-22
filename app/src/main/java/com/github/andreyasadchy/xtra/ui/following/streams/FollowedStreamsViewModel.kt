package com.github.andreyasadchy.xtra.ui.following.streams

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.cachedIn
import com.github.andreyasadchy.xtra.model.ui.SortChannel
import com.github.andreyasadchy.xtra.repository.GraphQLRepository
import com.github.andreyasadchy.xtra.repository.HelixRepository
import com.github.andreyasadchy.xtra.repository.LocalFollowChannelRepository
import com.github.andreyasadchy.xtra.repository.SortChannelRepository
import com.github.andreyasadchy.xtra.repository.datasource.FollowedStreamsDataSource
import com.github.andreyasadchy.xtra.ui.stats.StatsRepository
import com.github.andreyasadchy.xtra.util.C
import com.github.andreyasadchy.xtra.util.TwitchApiHelper
import com.github.andreyasadchy.xtra.util.prefs
import com.github.andreyasadchy.xtra.util.tokenPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import javax.inject.Inject

@HiltViewModel
class FollowedStreamsViewModel @Inject constructor(
    @param:ApplicationContext private val applicationContext: Context,
    private val localFollowsChannel: LocalFollowChannelRepository,
    private val graphQLRepository: GraphQLRepository,
    private val helixRepository: HelixRepository,
    private val sortChannelRepository: SortChannelRepository,
    private val statsRepository: StatsRepository,
) : ViewModel() {

    /** Null until the saved sort is known. */
    val sort = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val flow = sort.filterNotNull().flatMapLatest { selected ->
        Pager(
            if (applicationContext.prefs().getString(C.COMPACT_STREAMS, "disabled") != "disabled") {
                PagingConfig(pageSize = 30, prefetchDistance = 10, initialLoadSize = 30)
            } else {
                PagingConfig(pageSize = 30, prefetchDistance = 3, initialLoadSize = 30)
            }
        ) {
            FollowedStreamsDataSource(
                loadWatchedSeconds = if (selected == FollowedStreamsSortDialog.SORT_WATCHED) statsRepository::getWatchedSeconds else null,
                userId = applicationContext.tokenPrefs().getString(C.USER_ID, null),
                localFollowsChannel = localFollowsChannel,
                gqlHeaders = TwitchApiHelper.getGQLHeaders(applicationContext, true),
                graphQLRepository = graphQLRepository,
                helixHeaders = TwitchApiHelper.getHelixHeaders(applicationContext),
                helixRepository = helixRepository,
                enableIntegrity = applicationContext.prefs().getBoolean(C.ENABLE_INTEGRITY, false),
                apiPref = (applicationContext.prefs().getString(C.API_PREFS_FOLLOWED_STREAMS, null) ?: C.DEFAULT_API_PREFS_FOLLOWED_STREAMS).split(',').mapNotNull {
                    val split = it.split(':')
                    val key = split[0]
                    val enabled = split[1] != "0"
                    if (enabled) key else null
                },
                networkLibrary = applicationContext.prefs().getString(C.NETWORK_LIBRARY, "OkHttp"),
            )
        }.flow
    }.cachedIn(viewModelScope)

    suspend fun loadSavedSort() {
        if (sort.value == null) {
            sort.value = sortChannelRepository.getById(SORT_ID)?.videoSort ?: FollowedStreamsSortDialog.SORT_VIEWERS
        }
    }

    suspend fun saveSort(sort: String) {
        sortChannelRepository.save(SortChannel(id = SORT_ID, videoSort = sort))
    }

    suspend fun hasLocalFollows(): Boolean = localFollowsChannel.loadFollows().isNotEmpty()

    private companion object {
        const val SORT_ID = "followed_streams"
    }
}
