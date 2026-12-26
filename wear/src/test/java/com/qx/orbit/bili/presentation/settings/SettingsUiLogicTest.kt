package com.qx.orbit.bili.presentation.settings

import com.qx.orbit.bili.util.StorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUiLogicTest {

    private fun bucket(key: String, size: Long) = StorageManager.Bucket(
        key = key,
        title = key,
        description = "desc",
        size = size,
        iconRes = 0,
        targets = emptyList()
    )

    @Test
    fun storageBreakdownSumsAppDataAndCache() {
        val snapshot = StorageManager.Snapshot(
            buckets = emptyList(),
            totalCache = 300L,
            appSize = 100L,
            dataSize = 600L,
            freeSpace = 1000L
        )
        val breakdown = storageBreakdown(snapshot)
        assertEquals(1000L, breakdown.total)
        assertEquals(0.1f, breakdown.share(breakdown.app), 0.0001f)
        assertEquals(0.6f, breakdown.share(breakdown.data), 0.0001f)
        assertEquals(0.3f, breakdown.share(breakdown.cache), 0.0001f)
    }

    @Test
    fun emptyBreakdownHasZeroShares() {
        val breakdown = StorageBreakdown(app = 0L, data = 0L, cache = 0L)
        assertEquals(0f, breakdown.share(0L), 0f)
    }

    @Test
    fun downloadedVideoIsSplitOutOfCacheBuckets() {
        val buckets = listOf(
            bucket("image", 1L),
            bucket("temp", 2L),
            bucket("update", 3L),
            bucket(StorageManager.KEY_VIDEO, 4L)
        )
        val (cache, userFiles) = splitStorageBuckets(buckets)
        assertEquals(listOf("image", "temp", "update"), cache.map { it.key })
        assertEquals(listOf(StorageManager.KEY_VIDEO), userFiles.map { it.key })
    }

    @Test
    fun maskLabelShowsPercentAndDefault() {
        assertEquals("0% · 原图直出", maskLabel(0f))
        assertEquals("100% · 纯黑", maskLabel(1f))
        assertTrue(maskLabel(0.5f).startsWith("50%"))
    }
}
