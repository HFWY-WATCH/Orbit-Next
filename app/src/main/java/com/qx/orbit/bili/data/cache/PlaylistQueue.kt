package com.qx.orbit.bili.data.cache

/**
 * 播放列表（连播队列）。
 *
 * 手表上翻列表很费劲，所以凡是「一长串视频」的来源（UP 主投稿、视频合集、
 * 在线收藏夹、缓存歌单）都往这里灌一份队列，进详情页时就能左右滑切上一个/下一个，
 * 不用退出去重新找。
 *
 * 队列不持久化 —— 它跟「从哪个列表点进来的」强相关，重启 App 后再留着反而莫名其妙。
 * 只保留最近 [MAX] 条，队列本身只存轻量信息（标题 / 封面 / bvid / aid）。
 */
object PlaylistQueue {

    private const val MAX = 200

    data class Entry(
        val bvid: String = "",
        val aid: Long = 0,
        val title: String = "",
        val cover: String = "",
        /** 分 P 场景下的 cid，0 表示从第 1 P 开始。 */
        val cid: Long = 0,
        /** 来源描述，界面上显示「来自 UP 主投稿」之类。 */
        val sourceName: String = ""
    )

    private var entries: List<Entry> = emptyList()
    private var currentIndex: Int = -1

    /** 用一个新队列替换旧的，并定位到 [bvid]。 */
    fun set(newEntries: List<Entry>, bvid: String, aid: Long, sourceName: String = "") {
        if (newEntries.isEmpty()) {
            clear()
            return
        }
        val trimmed = newEntries.take(MAX)
        entries = trimmed
        currentIndex = trimmed.indexOfFirst {
            (bvid.isNotBlank() && it.bvid == bvid) || (aid > 0 && it.aid == aid)
        }
        if (currentIndex < 0) {
            // 点进来的那条不在队列里（比如队列是异步刷出来的），补在最前面
            entries = listOf(Entry(bvid = bvid, aid = aid, sourceName = sourceName)) + trimmed
            currentIndex = 0
        }
        currentSourceName = sourceName
    }

    var currentSourceName: String = ""
        private set

    fun clear() {
        entries = emptyList()
        currentIndex = -1
        currentSourceName = ""
    }

    fun isEmpty(): Boolean = entries.isEmpty()

    fun size(): Int = entries.size

    fun current(): Entry? = entries.getOrNull(currentIndex)

    fun index(): Int = currentIndex

    fun next(): Entry? = entries.getOrNull(currentIndex + 1)

    fun previous(): Entry? = entries.getOrNull(currentIndex - 1)

    /** 切到另一条后同步游标，保证连续左右滑不会错位。 */
    fun moveTo(bvid: String, aid: Long) {
        val index = entries.indexOfFirst {
            (bvid.isNotBlank() && it.bvid == bvid) || (aid > 0 && it.aid == aid)
        }
        if (index >= 0) currentIndex = index
    }

    /** 「第 3/12」这种位置文案，队列为空时返回 null。 */
    fun positionText(): String? {
        if (entries.isEmpty() || currentIndex < 0) return null
        return "${currentIndex + 1}/${entries.size}"
    }

    // ---------------------------------------------------------------- 构造工具

    /** 从一堆 (bvid, aid, title, cover) 造队列，自动带去重。 */
    fun build(
        sourceName: String,
        items: List<Triple<String, Long, String>>,
        coverOf: (String) -> String = { "" }
    ): List<Entry> = items
        .filter { it.first.isNotBlank() || it.second > 0 }
        .distinctBy { if (it.first.isNotBlank()) it.first else it.second.toString() }
        .map {
            Entry(
                bvid = it.first,
                aid = it.second,
                title = it.third,
                cover = coverOf(it.first),
                sourceName = sourceName
            )
        }

}
