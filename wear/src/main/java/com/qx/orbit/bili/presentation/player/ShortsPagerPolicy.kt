package com.qx.orbit.bili.presentation.player

import android.content.Context
import com.qx.orbit.bili.data.api.StoryApi.StoryVideo
import com.qx.orbit.bili.data.model.PlayerData

/**
 * 竖屏视频流里的一页。
 *
 * 从播放器进入时，当前正在看的视频作为第 0 页留在原地，故事流只负责往后追加，
 * 这样点「竖屏刷视频」不会把正在看的视频直接换掉。
 */
internal data class ShortsPage(
    val video: StoryVideo,
    /** 第 0 页保留原始 PlayerData（番剧等需要 season 字段），切回来时按原样重新打开。 */
    val originalData: PlayerData? = null
) {
    val aid: Long get() = video.aid
    val cid: Long get() = video.cid
    val bvid: String get() = video.bvid
    val title: String get() = video.title
    val cover: String get() = video.cover
    val ownerName: String get() = video.ownerName

    fun toPlayerData(context: Context): PlayerData =
        originalData ?: video.toPlayerData(context)
}

internal fun shortsPageOf(data: PlayerData): ShortsPage? {
    if (data.type == PlayerData.TYPE_LIVE || data.type == PlayerData.TYPE_LOCAL) return null
    if (data.aid <= 0L || data.cid <= 0L) return null
    return ShortsPage(
        video = StoryVideo(
            aid = data.aid,
            cid = data.cid,
            bvid = data.bvid,
            title = data.title,
            cover = data.cover,
            ownerMid = data.mid
        ),
        originalData = data
    )
}

/** 当前视频在前，故事流按 aid 去重后追加；没有可播放的当前视频时直接用故事流。 */
internal fun buildShortsPages(current: PlayerData?, feed: List<StoryVideo>): List<ShortsPage> {
    val pages = mutableListOf<ShortsPage>()
    val seen = mutableSetOf<Long>()
    current?.let(::shortsPageOf)?.let { page ->
        pages += page
        seen += page.aid
    }
    feed.forEach { video ->
        if (video.aid > 0L && video.cid > 0L && seen.add(video.aid)) {
            pages += ShortsPage(video)
        }
    }
    return pages
}

internal fun mergeShortsPages(existing: List<ShortsPage>, more: List<StoryVideo>): List<ShortsPage> {
    if (more.isEmpty()) return existing
    val seen = existing.mapTo(mutableSetOf()) { it.aid }
    val appended = more.mapNotNull { video ->
        if (video.aid > 0L && video.cid > 0L && seen.add(video.aid)) ShortsPage(video) else null
    }
    return if (appended.isEmpty()) existing else existing + appended
}

/**
 * 参考 BiliPai PortraitPagerSwitchPolicy.resolveCommittedPage：
 * 只在 Pager 停止滚动并落在新的一页后才提交切流，拖动过程中不切换视频。
 */
internal fun resolveShortsCommittedPage(
    isScrollInProgress: Boolean,
    currentPage: Int,
    lastCommittedPage: Int
): Int? {
    if (isScrollInProgress) return null
    if (currentPage == lastCommittedPage) return null
    return currentPage
}

internal fun shouldLoadMoreShorts(
    committedPage: Int,
    totalPages: Int,
    loading: Boolean,
    threshold: Int = 3
): Boolean {
    if (loading) return false
    if (committedPage < 0 || totalPages <= 0) return false
    return committedPage >= (totalPages - threshold).coerceAtLeast(0)
}

/** 控件展开或画面被放大时，竖向滑动交给控件/缩放，不翻页。 */
internal fun shouldHandleShortsPagerGesture(controlsVisible: Boolean, scale: Float): Boolean =
    !controlsVisible && scale <= 1.01f

/**
 * 视频层相对当前视口的竖向位移（单位：页高）。
 * 与 VerticalPager 的页面位移保持一致：ownerPage 所在页在屏幕上的位置。
 */
internal fun shortsPageTranslationFraction(
    ownerPage: Int,
    currentPage: Int,
    currentPageOffsetFraction: Float
): Float = (ownerPage - currentPage) - currentPageOffsetFraction
