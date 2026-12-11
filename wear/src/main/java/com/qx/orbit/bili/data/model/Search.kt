package com.qx.orbit.bili.data.model

import com.google.gson.JsonElement

data class SearchData(
    val seid: String = "",
    val result: List<SearchResultGroup> = emptyList()
)

data class SearchResultGroup(
    val result_type: String = "",
    val data: List<JsonElement> = emptyList()
)

/**
 * 搜索筛选：排序方式 / 时长 / 发布时间，对应 B 站搜索页那三排筛选条。
 * 三个都是默认值时等价于「不筛选」，走的是原来的综合搜索接口。
 */
data class SearchFilter(
    val order: SearchOrder = SearchOrder.DEFAULT,
    val duration: SearchDuration = SearchDuration.ALL,
    val pubtime: SearchPubtime = SearchPubtime.ALL
) {
    val isDefault: Boolean
        get() = order == SearchOrder.DEFAULT &&
                duration == SearchDuration.ALL &&
                pubtime == SearchPubtime.ALL

    /** 生效了几项，给顶栏那个小胶囊做个标记 */
    val activeCount: Int
        get() = listOf(
            order != SearchOrder.DEFAULT,
            duration != SearchDuration.ALL,
            pubtime != SearchPubtime.ALL
        ).count { it }

    /** 一句话摘要，菜单里那一行显示这个 */
    fun summary(): String = buildList {
        if (order != SearchOrder.DEFAULT) add(order.label)
        if (duration != SearchDuration.ALL) add(duration.label)
        if (pubtime != SearchPubtime.ALL) add(pubtime.label)
    }.joinToString(" · ").ifEmpty { "综合排序 · 全部时长 · 全部时间" }
}

/** 排序方式，value 就是接口的 order 参数 */
enum class SearchOrder(val value: String, val label: String) {
    DEFAULT("totalrank", "综合排序"),
    LATEST("pubdate", "最新发布"),
    PLAY("click", "最多播放"),
    DANMAKU("dm", "最多弹幕"),
    FAVORITE("stow", "最多收藏")
}

/** 时长筛选，value 是接口的 duration 参数；ALL 不发这个参数 */
enum class SearchDuration(val value: String, val label: String) {
    ALL("", "全部时长"),
    UNDER_10("1", "10 分钟以下"),
    TEN_TO_30("2", "10~30 分钟"),
    THIRTY_TO_60("3", "30~60 分钟"),
    OVER_60("4", "60 分钟以上")
}

/** 发布时间，按天数换算成 pubtime_begin_s / pubtime_end_s */
enum class SearchPubtime(val days: Int, val label: String) {
    ALL(0, "全部时间"),
    DAY(1, "一天内"),
    WEEK(7, "一周内"),
    MONTH(30, "一个月内"),
    HALF_YEAR(182, "半年内"),
    YEAR(365, "一年内")
}
