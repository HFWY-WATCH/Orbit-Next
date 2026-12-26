package com.qx.orbit.bili.presentation.creator

import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.data.api.parseCreatorTenure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CreatorUiLogicTest {

    private fun stat(total: Long?, delta: Long? = null) = CreatorApi.StatItem(total, delta)

    private val stats = CreatorApi.Stats(
        fans = stat(12000, 120),
        click = stat(3450000, 21000),
        like = stat(89000, 300),
        coin = stat(1200, 5),
        fav = stat(5600, -2),
        share = stat(300, 0),
        reply = stat(120, null),
        dm = stat(40, 1)
    )

    @Test
    fun statsAreGroupedWithoutLosingOrReorderingItems() {
        val groups = groupCreatorStats(stats)
        assertEquals(listOf("粉丝", "内容数据", "互动数据"), groups.map { it.title })
        assertEquals(listOf(1, 4, 3), groups.map { it.items.size })
        assertEquals(stats.asList(), groups.flatMap { it.items })
    }

    @Test
    fun deltaTrendCoversPositiveNegativeZeroAndUnknown() {
        assertEquals(CreatorDeltaTrend.Up, creatorDeltaTrend(12))
        assertEquals(CreatorDeltaTrend.Down, creatorDeltaTrend(-12))
        assertEquals(CreatorDeltaTrend.Flat, creatorDeltaTrend(0))
        assertEquals(CreatorDeltaTrend.Unknown, creatorDeltaTrend(null))
    }

    @Test
    fun deltaTextKeepsSignSoDirectionIsNotColorOnly() {
        assertEquals("+120", formatCreatorDelta(120))
        assertEquals("+2.1万", formatCreatorDelta(21000))
        assertEquals("-2", formatCreatorDelta(-2))
        assertEquals("持平", formatCreatorDelta(0))
        assertEquals("—", formatCreatorDelta(null))
    }

    @Test
    fun deltaDescriptionIsReadableForScreenReaders() {
        assertEquals("较昨日增加 120", describeCreatorDelta(120))
        assertEquals("较昨日减少 2", describeCreatorDelta(-2))
        assertEquals("较昨日持平", describeCreatorDelta(0))
        assertEquals("较昨日暂无数据", describeCreatorDelta(null))
    }

    @Test
    fun interactionTilesSplitIntoPairsWithATrailingSingle() {
        val rows = groupCreatorStats(stats)[2].items.chunked(2)
        assertEquals(listOf(2, 1), rows.map { it.size })
        assertEquals(listOf("分享", "评论"), rows[0].map { it.first })
        assertEquals(listOf("弹幕"), rows[1].map { it.first })
    }

    @Test
    fun creatorTenureUsesUnitFromApiInsteadOfHardcodingYears() {
        assertEquals("888 天", parseCreatorTenure("创作的第 888 天"))
        assertEquals("3 年", parseCreatorTenure("创作的第3周年"))
        assertEquals("888 天", parseCreatorTenure("888"))
        assertNull(parseCreatorTenure(""))
    }

    @Test
    fun archiveMapsToHomeRecommendationCardData() {
        val archive = CreatorApi.Archive(
            aid = 123L,
            bvid = "BV1xx411c7mD",
            title = "测试稿件",
            cover = "https://i0.hdslb.com/bfs/archive/cover.jpg",
            state = 0,
            stateText = "已发布",
            views = 12345L,
            likes = 67L,
            replies = 0L,
            favorites = 0L
        )
        val card = archiveToVideoCard(archive)
        assertEquals("测试稿件", card.title)
        assertEquals("1.2万", card.view)
        assertEquals(archive.cover, card.cover)
        assertEquals(archive.aid, card.aid)
        assertEquals(archive.bvid, card.bvid)
        assertEquals("video", card.type)
    }

    @Test
    fun archiveWithUnknownViewsHidesViewCount() {
        val archive = CreatorApi.Archive(
            aid = 1L,
            bvid = "BV1",
            title = "无数据",
            cover = "",
            state = 2,
            stateText = "审核中",
            views = -1L,
            likes = -1L,
            replies = -1L,
            favorites = -1L
        )
        assertEquals("", archiveToVideoCard(archive).view)
    }
}
