package com.github.andreyasadchy.xtra.repository.datasource

import androidx.paging.PagingSource.LoadResult
import com.github.andreyasadchy.xtra.model.ui.Stream
import com.github.andreyasadchy.xtra.model.ui.User
import kotlinx.coroutines.CancellationException

/** Twitch lets an account follow 2000 channels and returns 100 at a time. */
private const val MAX_PAGES = 20

/**
 * Adds every later page to [first], for an order Twitch can't sort by: a channel on the last page
 * may belong at the top. A page that fails ends it early, and the list continues from there as usual.
 */
internal suspend fun <T : Any> loadRemainingPages(
    first: LoadResult.Page<Int, T>,
    loadMore: suspend () -> LoadResult<Int, T>,
): LoadResult<Int, T> {
    val items = first.data.toMutableList()
    var nextKey = first.nextKey
    var pages = 1
    while (nextKey != null && pages < MAX_PAGES) {
        val page = try {
            loadMore()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            break
        }
        if (page !is LoadResult.Page) return page
        items.addAll(page.data)
        nextKey = page.nextKey
        pages++
    }
    return LoadResult.Page(data = items, prevKey = null, nextKey = nextKey)
}

/** [seconds] is the time watched on this device by channel ID. Ties go to the latest broadcast. */
internal fun List<User>.sortedByWatched(seconds: Map<String, Long>, ascending: Boolean): List<User> {
    val latest = sortedWith(compareByDescending(nullsFirst()) { it.lastBroadcast })
    return if (ascending) latest.sortedBy { seconds[it.id] ?: 0L } else latest.sortedByDescending { seconds[it.id] ?: 0L }
}

/** Ties go to the stream with more viewers. */
internal fun MutableList<Stream>.sortByWatched(seconds: Map<String, Long>) {
    sortWith(compareByDescending<Stream> { seconds[it.channelId] ?: 0L }.thenByDescending { it.viewerCount ?: 0 })
}
