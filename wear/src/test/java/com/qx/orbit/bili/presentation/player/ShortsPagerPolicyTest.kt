package com.qx.orbit.bili.presentation.player

import com.qx.orbit.bili.data.api.StoryApi.StoryVideo
import com.qx.orbit.bili.data.model.PlayerData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsPagerPolicyTest {
    private fun story(aid: Long, cid: Long = aid * 10, title: String = "v$aid") = StoryVideo(
        id = aid, aid = aid, cid = cid, bvid = "BV$aid", title = title, cover = "cover$aid"
    )

    @Test
    fun currentVideoStaysAsFirstPageAndFeedIsDeduped() {
        val current = PlayerData(aid = 7, cid = 70, bvid = "BV7", title = "current", cover = "cover7")
        val pages = buildShortsPages(current, listOf(story(7), story(8), story(9), story(8)))
        assertEquals(listOf(7L, 8L, 9L), pages.map { it.aid })
        assertEquals("current", pages.first().title)
        assertEquals(current, pages.first().originalData)
        assertNull(pages[1].originalData)
    }

    @Test
    fun liveOrLocalCurrentCannotSeedTheFeed() {
        val live = PlayerData(aid = 7, cid = 70, type = PlayerData.TYPE_LIVE)
        val local = PlayerData(aid = 8, cid = 80, type = PlayerData.TYPE_LOCAL)
        assertEquals(listOf(9L), buildShortsPages(live, listOf(story(9))).map { it.aid })
        assertEquals(listOf(9L), buildShortsPages(local, listOf(story(9))).map { it.aid })
        assertTrue(buildShortsPages(null, emptyList()).isEmpty())
    }

    @Test
    fun unplayableFeedItemsAreDropped() {
        val pages = buildShortsPages(null, listOf(story(0), story(5, cid = 0), story(6)))
        assertEquals(listOf(6L), pages.map { it.aid })
    }

    @Test
    fun mergingMoreKeepsExistingPagesAndSkipsDuplicates() {
        val existing = buildShortsPages(
            PlayerData(aid = 1, cid = 10),
            listOf(story(2))
        )
        val merged = mergeShortsPages(existing, listOf(story(2), story(3), story(1), story(3), story(4)))
        assertEquals(listOf(1L, 2L, 3L, 4L), merged.map { it.aid })
        assertEquals(existing, mergeShortsPages(existing, listOf(story(2))))
    }

    @Test
    fun pageIsCommittedOnlyAfterScrollSettlesOnANewPage() {
        assertNull(resolveShortsCommittedPage(isScrollInProgress = true, currentPage = 1, lastCommittedPage = 0))
        assertNull(resolveShortsCommittedPage(isScrollInProgress = false, currentPage = 0, lastCommittedPage = 0))
        assertEquals(1, resolveShortsCommittedPage(isScrollInProgress = false, currentPage = 1, lastCommittedPage = 0))
    }

    @Test
    fun prefetchTriggersNearTheEndOnly() {
        assertFalse(shouldLoadMoreShorts(committedPage = 4, totalPages = 10, loading = false))
        assertTrue(shouldLoadMoreShorts(committedPage = 7, totalPages = 10, loading = false))
        assertFalse(shouldLoadMoreShorts(committedPage = 9, totalPages = 10, loading = true))
        assertTrue(shouldLoadMoreShorts(committedPage = 0, totalPages = 2, loading = false))
        assertFalse(shouldLoadMoreShorts(committedPage = 0, totalPages = 0, loading = false))
    }

    @Test
    fun pagerOnlySwipesWhenControlsAreHiddenAndNotZoomed() {
        assertTrue(shouldHandleShortsPagerGesture(controlsVisible = false, scale = 1f))
        assertFalse(shouldHandleShortsPagerGesture(controlsVisible = true, scale = 1f))
        assertFalse(shouldHandleShortsPagerGesture(controlsVisible = false, scale = 1.2f))
    }

    @Test
    fun videoLayerFollowsThePagerOffset() {
        assertEquals(
            0f,
            shortsPageTranslationFraction(ownerPage = 0, currentPage = 0, currentPageOffsetFraction = 0f),
            0.0001f
        )
        // 手指上滑、准备进入下一页：当前页跟着手指上移
        assertEquals(-0.3f, shortsPageTranslationFraction(0, 0, 0.3f), 0.0001f)
        // 翻过一半后 Pager 的 currentPage 切到下一页，偏移保持连续
        assertEquals(-0.6f, shortsPageTranslationFraction(0, 1, -0.4f), 0.0001f)
        // 页面落定后回到原位
        assertEquals(0f, shortsPageTranslationFraction(1, 1, 0f), 0.0001f)
        // 下滑回上一页
        assertEquals(0.25f, shortsPageTranslationFraction(1, 1, -0.25f), 0.0001f)
    }
}
