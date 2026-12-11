package com.qx.orbit.bili.data.model

import com.google.gson.JsonElement

data class PlayerMetadata(
    val interaction: PlayerInteraction? = null,
    val subtitleLinks: List<SubtitleLink> = emptyList(),
    val viewPoints: List<ViewPoint> = emptyList(),
    val history: History? = null,
    /** 番剧片头/片尾片段（秒）。普通投稿为空。 */
    val clips: List<VideoClip> = emptyList()
)

/**
 * 番剧片头片尾。
 *
 * 来源两个：
 *  1. `pgc/player/web/playurl` 的 `clip_info_list` —— 官方给的正片片段
 *  2. `view_points`（type = 2）—— 早期接口就用这个标记 OP/ED
 * 两路合并后去重，[kind] 决定按钮文案是「跳过片头」还是「跳过片尾」。
 */
data class VideoClip(
    val start: Int,
    val end: Int,
    /** true = 片头，false = 片尾 */
    val isOpening: Boolean,
    /** 服务端给的提示文案，如「即将跳过片头」；没有就空串。 */
    val toastText: String = ""
) {
    /** 当前进度是否落在这段区间内（留 1 秒容差，让按钮早一点出现，不然老是点不上）。 */
    fun contains(positionMs: Long): Boolean {
        val sec = positionMs / 1000.0
        return sec >= start - 1.0 && sec < end
    }

    /** 区间还剩多久（毫秒）。B 站自己也是「剩不到 3 秒就不跳了」，否则等于没跳。 */
    fun remainingMs(positionMs: Long): Long = end * 1000L - positionMs

    val label: String get() = if (isOpening) "跳过片头" else "跳过片尾"

    val shortLabel: String get() = if (isOpening) "片头" else "片尾"
}

data class PlayerInteraction(
    val graphVersion: Long,
    val message: String = "",
    val errorToast: String = "",
    val mark: Int = 0,
    val needReload: Int? = null,
    val historyNode: JsonElement? = null
)
