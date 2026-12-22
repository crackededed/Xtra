package com.github.andreyasadchy.xtra.repository.datasource

import androidx.paging.PagingSource.LoadResult
import com.github.andreyasadchy.xtra.model.ui.Stream
import com.github.andreyasadchy.xtra.model.ui.User
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class WatchedSortTest {
    private val watched = mapOf("a" to 10L, "b" to 500L)

    @Test fun `channels sort by time watched and then by last broadcast`() {
        val channels = listOf(
            User(id = "old", lastBroadcast = "2026-01-01T00:00:00Z"),
            User(id = "a", lastBroadcast = "2026-02-01T00:00:00Z"),
            User(id = "never"),
            User(id = "new", lastBroadcast = "2026-03-01T00:00:00Z"),
            User(id = "b"),
        )
        assertEquals(listOf("b", "a", "new", "old", "never"), channels.sortedByWatched(watched, ascending = false).map { it.id })
        assertEquals(listOf("new", "old", "never", "a", "b"), channels.sortedByWatched(watched, ascending = true).map { it.id })
    }

    @Test fun `streams sort by time watched and then by viewers`() {
        val streams = mutableListOf(
            Stream(channelId = "small", viewerCount = 5),
            Stream(channelId = "a", viewerCount = 1),
            Stream(channelId = "big", viewerCount = 9000),
            Stream(channelId = "b", viewerCount = 2),
        )
        streams.sortByWatched(watched)
        assertEquals(listOf("b", "a", "big", "small"), streams.map { it.channelId })
    }

    @Test fun `loading stops after twenty pages`() = runTest {
        var loaded = 1
        val result = loadRemainingPages(LoadResult.Page(listOf(1), null, 2)) {
            loaded++
            LoadResult.Page(listOf(loaded), null, 2)
        } as LoadResult.Page
        assertEquals((1..20).toList(), result.data)
        assertEquals(2, result.nextKey)
    }
}
