package com.github.andreyasadchy.xtra.ui.stats

import com.github.andreyasadchy.xtra.model.stats.StreamWatchStats
import com.github.andreyasadchy.xtra.model.stats.StreamerLoyalty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsDataHelperTest {

    // ==================== normalizeHeatmapData Tests ====================

    @Test
    fun `normalizeHeatmapData with empty list returns 24 zeros`() {
        val result = StatsDataHelper.normalizeHeatmapData(emptyList())
        
        assertEquals(24, result.size)
        assertTrue(result.all { it == 0f })
    }

    @Test
    fun `normalizeHeatmapData with all zeros returns 24 zeros`() {
        val data = listOf(0 to 0L, 12 to 0L, 23 to 0L)
        val result = StatsDataHelper.normalizeHeatmapData(data)
        
        assertEquals(24, result.size)
        assertTrue(result.all { it == 0f })
    }

    @Test
    fun `normalizeHeatmapData normalizes max value to 1`() {
        val data = listOf(
            0 to 100L,
            12 to 200L,  // max
            23 to 50L
        )
        val result = StatsDataHelper.normalizeHeatmapData(data)
        
        assertEquals(24, result.size)
        assertEquals(0.5f, result[0], 0.001f)   // 100/200
        assertEquals(1.0f, result[12], 0.001f)  // 200/200 (max)
        assertEquals(0.25f, result[23], 0.001f) // 50/200
        assertEquals(0f, result[6], 0.001f)     // missing hour = 0
    }

    @Test
    fun `normalizeHeatmapData handles single data point`() {
        val data = listOf(15 to 1000L)
        val result = StatsDataHelper.normalizeHeatmapData(data)
        
        assertEquals(24, result.size)
        assertEquals(1.0f, result[15], 0.001f)
        assertEquals(0f, result[0], 0.001f)
    }

    // ==================== interpolateColor Tests ====================

    @Test
    fun `interpolateColor at fraction 0 returns start color`() {
        val start = 0xFF112233.toInt()
        val end = 0xFFAABBCC.toInt()
        
        val result = StatsDataHelper.interpolateColor(start, end, 0f)
        
        assertEquals(start, result)
    }

    @Test
    fun `interpolateColor at fraction 1 returns end color`() {
        val start = 0xFF112233.toInt()
        val end = 0xFFAABBCC.toInt()
        
        val result = StatsDataHelper.interpolateColor(start, end, 1f)
        
        assertEquals(end, result)
    }

    @Test
    fun `interpolateColor at fraction 0_5 returns midpoint`() {
        val start = 0xFF000000.toInt()
        val end = 0xFF646464.toInt() // RGB(100, 100, 100)
        
        val result = StatsDataHelper.interpolateColor(start, end, 0.5f)
        
        // Midpoint should be RGB(50, 50, 50)
        val r = (result shr 16) and 0xFF
        val g = (result shr 8) and 0xFF
        val b = result and 0xFF
        
        assertEquals(50, r)
        assertEquals(50, g)
        assertEquals(50, b)
    }

    @Test
    fun `interpolateColor clamps fraction below 0`() {
        val start = 0xFF000000.toInt()
        val end = 0xFFFFFFFF.toInt()
        
        val result = StatsDataHelper.interpolateColor(start, end, -0.5f)
        
        assertEquals(start, result)
    }

    @Test
    fun `interpolateColor clamps fraction above 1`() {
        val start = 0xFF000000.toInt()
        val end = 0xFFFFFFFF.toInt()
        
        val result = StatsDataHelper.interpolateColor(start, end, 1.5f)
        
        assertEquals(end, result)
    }

    // ==================== buildFavoriteChannels Tests ====================

    @Test
    fun `buildFavoriteChannels keeps watch time order and merges loyalty metadata`() {
        val topStreams = listOf(
            StreamWatchStats(
                channelId = "alpha",
                channelName = "Alpha",
                totalSecondsWatched = 360L,
                lastWatchedTimestamp = 1L,
            ),
            StreamWatchStats(
                channelId = "beta",
                channelName = "Beta",
                totalSecondsWatched = 180L,
                lastWatchedTimestamp = 2L,
            ),
        )
        val loyalty = listOf(
            StreamerLoyalty(
                channelId = "beta",
                channelName = "Beta",
                channelLogin = "beta_login",
                totalWatchSeconds = 180L,
                sessionCount = 2,
                distinctDaysWatched = 2,
                loyaltyScore = 55f,
            ),
            StreamerLoyalty(
                channelId = "alpha",
                channelName = "Alpha",
                channelLogin = "alpha_login",
                totalWatchSeconds = 360L,
                sessionCount = 3,
                distinctDaysWatched = 3,
                loyaltyScore = 100f,
            ),
        )

        val rows = StatsDataHelper.buildFavoriteChannels(topStreams, loyalty)

        assertEquals(2, rows.size)
        assertEquals(
            FavoriteChannelRow(
                channelId = "alpha",
                channelName = "Alpha",
                totalSecondsWatched = 360L,
                sessionCount = 3,
                loyaltyScore = 100,
                watchTimeProgress = 1f,
            ),
            rows[0],
        )
        assertEquals(
            FavoriteChannelRow(
                channelId = "beta",
                channelName = "Beta",
                totalSecondsWatched = 180L,
                sessionCount = 2,
                loyaltyScore = 55,
                watchTimeProgress = 0.5f,
            ),
            rows[1],
        )
    }

    @Test
    fun `buildFavoriteChannels fills missing loyalty metadata with defaults`() {
        val rows = StatsDataHelper.buildFavoriteChannels(
            topStreams = listOf(
                StreamWatchStats(
                    channelId = "gamma",
                    channelName = "Gamma",
                    totalSecondsWatched = 120L,
                    lastWatchedTimestamp = 3L,
                ),
            ),
            loyalty = emptyList(),
        )

        assertEquals(
            listOf(
                FavoriteChannelRow(
                    channelId = "gamma",
                    channelName = "Gamma",
                    totalSecondsWatched = 120L,
                    sessionCount = 0,
                    loyaltyScore = 0,
                    watchTimeProgress = 1f,
                ),
            ),
            rows,
        )
    }
}
