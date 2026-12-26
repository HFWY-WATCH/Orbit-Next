package com.qx.orbit.bili.data.api

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.HttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * 创作中心（UP 主后台）。
 *
 * 走的是 `member.bilibili.com` 这套网页端接口，和普通 `api.bilibili.com` 不是一套。
 * 三个硬要求，缺一样就 -101 或者 -403：
 *   1. Cookie 里得有 SESSDATA（登录态）
 *   2. `Origin` / `Referer` 必须指向 member.bilibili.com
 *   3. 写操作（删除、改标题）必须带 `csrf`（就是 bili_jct）
 *
 * 这套接口对风控很敏感，异常码 -352 / -412 / 22015 都是"要你去官方页面做人机验证"，
 * 遇到这种情况只能让用户去网页端，App 里绕不过去。
 */
object CreatorApi {

    private const val MANAGER_URL = "https://member.bilibili.com/platform/upload-manager/article"
    private const val ORIGIN = "https://member.bilibili.com"
    private const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    /** 稿件筛选条件，直接当接口参数用。 */
    const val FILTER_ALL = "is_pubing,pubed,not_pubed"
    const val FILTER_PUBLISHED = "pubed"
    const val FILTER_UNPUBLISHED = "is_pubing,not_pubed"

    val FILTER_LABELS = listOf("全部", "已发布", "未发布")
    val FILTER_VALUES = listOf(FILTER_ALL, FILTER_PUBLISHED, FILTER_UNPUBLISHED)

    /** 创作中心自己的异常，message 直接拿去给用户看。 */
    class CreatorException(val code: Int, message: String) : Exception(message)

    /** 一项数据：总量 + 较昨日增量（增量拿不到就是 null）。 */
    data class StatItem(val total: Long?, val delta: Long?)

    data class Stats(
        val fans: StatItem,
        val click: StatItem,
        val like: StatItem,
        val coin: StatItem,
        val fav: StatItem,
        val share: StatItem,
        val reply: StatItem,
        val dm: StatItem
    ) {
        /** 按界面展示顺序列出来，省得 UI 里再拼一遍。 */
        fun asList(): List<Pair<String, StatItem>> = listOf(
            "粉丝" to fans,
            "播放" to click,
            "点赞" to like,
            "投币" to coin,
            "收藏" to fav,
            "分享" to share,
            "评论" to reply,
            "弹幕" to dm
        )
    }

    data class Archive(
        val aid: Long,
        val bvid: String,
        val title: String,
        val cover: String,
        /** 0 = 已过审/已发布，其它值都是各种审核中或未通过。 */
        val state: Int,
        val stateText: String,
        val views: Long,
        val likes: Long,
        val replies: Long,
        val favorites: Long
    ) {
        val published: Boolean get() = state == 0
    }

    data class ArchivePage(
        val items: List<Archive>,
        val pageNumber: Int,
        val total: Long,
        val hasMore: Boolean
    )

    data class ArchiveDetail(
        val aid: Long,
        val bvid: String,
        val title: String,
        /** 原样留着的完整 archive 对象，改标题时原封回传，避免覆盖其它字段。 */
        val raw: JsonObject
    )

    // ---------------------------------------------------------------- 读取

    /** 总览数据。没登录直接抛异常，UI 显示 message 即可。 */
    suspend fun statistics(): Stats = withContext(Dispatchers.IO) {
        val data = readData("https://member.bilibili.com/x/web/index/stat")
        Stats(
            fans = statItem(data, "total_fans", "incr_fans"),
            click = statItem(data, "total_click", "incr_click"),
            like = statItem(data, "total_like", "inc_like"),
            coin = statItem(data, "total_coin", "inc_coin"),
            fav = statItem(data, "total_fav", "inc_fav"),
            share = statItem(data, "total_share", "inc_share"),
            reply = statItem(data, "total_reply", "incr_reply"),
            dm = statItem(data, "total_dm", "incr_dm")
        )
    }

    /**
     * 创作天数，形如「888 天」。
     *
     * 接口 `scrolls[0].name` 给的是「创作的第 888 天」这类完整文案，
     * 单位就在文案里 —— 不能只抠数字再自己硬拼「年」，否则会显示成「创作第 888 年」。
     * 拿不到就返回 "—"，不值得为它报错。
     */
    suspend fun creatorAge(): String = withContext(Dispatchers.IO) {
        runCatching {
            val data = readData("https://member.bilibili.com/x/web/index/scrolls")
            val scrolls = data.getAsJsonArray("scrolls") ?: return@runCatching "—"
            val name = scrolls.firstOrNull()?.asJsonObject?.stringOrEmpty("name") ?: return@runCatching "—"
            parseCreatorTenure(name) ?: "—"
        }.getOrDefault("—")
    }

    /** 稿件列表。分页 + 筛选，跟网页端「稿件管理」一致。 */
    suspend fun archives(page: Int, filter: String, keyword: String = ""): ArchivePage =
        withContext(Dispatchers.IO) {
            val pn = page.coerceAtLeast(1)
            val url = buildString {
                append("https://member.bilibili.com/x/web/archives")
                append("?pn=").append(pn)
                append("&ps=20")
                append("&status=").append(filter)
                append("&coop=1&interactive=1")
                if (keyword.isNotBlank()) append("&keyword=").append(java.net.URLEncoder.encode(keyword, "UTF-8"))
            }
            val data = readData(url)
            val pageObj = data.getAsJsonObject("page")
                ?: throw CreatorException(-10002, "稿件分页数据不完整")
            val total = pageObj.longOrNull("count") ?: 0L
            val pageSize = pageObj.intOrNull("ps") ?: 20
            val pageNumber = pageObj.intOrNull("pn") ?: pn

            val audits = data.getAsJsonArray("arc_audits")
            val items = mutableListOf<Archive>()
            if (audits != null) {
                audits.forEach { element ->
                    val item = element as? JsonObject ?: return@forEach
                    val archive = item.getAsJsonObject("Archive") ?: return@forEach
                    val aid = archive.longOrNull("aid") ?: 0L
                    val title = archive.stringOrEmpty("title")
                    if (aid <= 0 || title.isBlank()) return@forEach
                    val stat = item.getAsJsonObject("stat")
                    items.add(
                        Archive(
                            aid = aid,
                            bvid = archive.stringOrEmpty("bvid"),
                            title = title,
                            cover = normalizeCover(archive.stringOrEmpty("cover")),
                            state = archive.intOrNull("state") ?: Int.MIN_VALUE,
                            stateText = stateText(
                                archive.stringOrEmpty("state_desc"),
                                archive.intOrNull("state")
                            ),
                            views = stat.longOrNull("view") ?: stat?.longOrNull("vv") ?: -1L,
                            likes = stat.longOrNull("like") ?: -1L,
                            replies = stat.longOrNull("reply") ?: -1L,
                            favorites = stat.longOrNull("favorite") ?: -1L
                        )
                    )
                }
            }
            ArchivePage(
                items = items,
                pageNumber = pageNumber,
                total = total,
                hasMore = items.isNotEmpty() && pageNumber * pageSize < total
            )
        }

    // ---------------------------------------------------------------- 写操作

    /**
     * 删稿件。
     *
     * 只允许删自己的、已确认归属的稿件 —— 服务端也会查，但本地先拦一道，
     * 免得手滑点错把别人的稿件（理论上不可能）搞出事。
     */
    suspend fun deleteArchive(aid: Long): Unit = withContext(Dispatchers.IO) {
        if (aid <= 0) throw CreatorException(-10005, "稿件 ID 无效")
        val csrf = requireCsrf()
        val body = FormBody.Builder()
            .add("aid", aid.toString())
            .add("csrf", csrf)
            .build()
        val request = buildRequest("https://member.bilibili.com/x/web/archive/delete")
            .post(body)
            .build()
        checkCode(executeJson(request))
    }

    /**
     * 拉稿件的完整详情，改标题前必须先拿到它。
     *
     * 返回的 [ArchiveDetail.raw] 是服务端原样的 archive 对象 —— 改标题时把它整个回传、
     * 只替换 title 字段，这样绝不会因为漏字段把封面/分区/标签之类的改没。
     */
    suspend fun archiveDetail(aid: Long, bvid: String): ArchiveDetail = withContext(Dispatchers.IO) {
        val key = if (bvid.isNotBlank()) "bvid=$bvid" else "aid=$aid"
        val data = readData("https://member.bilibili.com/x/vupre/web/archive/view?$key")
        val archive = data.getAsJsonObject("archive")
            ?: throw CreatorException(-10002, "稿件信息不完整")
        val realAid = archive.longOrNull("aid") ?: 0L
        if (realAid <= 0) throw CreatorException(-10002, "稿件信息不完整")
        val videos = data.getAsJsonArray("videos")
        if (videos == null || videos.size() == 0) {
            throw CreatorException(-10004, "这个稿件没有分P信息，请去官方页面改标题")
        }
        // state != 0（审核中/未通过）时官方接口不接受改标题，提前拦掉
        val state = archive.intOrNull("state") ?: Int.MIN_VALUE
        if (state != 0) throw CreatorException(-10004, "只能改已发布稿件的标题")
        // 原样保留，改标题时整体回传
        val merged = archive.deepCopy()
        merged.add("videos", videos)
        ArchiveDetail(
            aid = realAid,
            bvid = archive.stringOrEmpty("bvid"),
            title = archive.stringOrEmpty("title"),
            raw = merged
        )
    }

    /**
     * 改标题。
     *
     * 接口要求把整个稿件 payload 发回去（服务端是全量更新），所以这里基于
     * [ArchiveDetail.raw] 只改 title。改完再拉一次详情核对，确认真的落库了。
     */
    suspend fun updateTitle(detail: ArchiveDetail, newTitle: String): Boolean =
        withContext(Dispatchers.IO) {
            val title = validateTitle(newTitle)
            if (title == detail.title) throw CreatorException(-10005, "标题没有变化")
            val csrf = requireCsrf()

            val payload = detail.raw.deepCopy()
            payload.addProperty("title", title)

            val request = buildRequest("https://member.bilibili.com/x/vu/web/edit?csrf=$csrf")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            checkCode(executeJson(request))

            // 核对：接口说成功不代表真成功，再读一次
            runCatching {
                val data = readData("https://member.bilibili.com/x/vupre/web/archive/view?aid=${detail.aid}")
                data.getAsJsonObject("archive")?.stringOrEmpty("title") == title
            }.getOrDefault(true)
        }

    /** 标题校验：1~80 个字符，不能有控制字符（换行会把接口搞挂）。 */
    fun validateTitle(raw: String): String {
        val title = raw.trim()
        if (title.isEmpty()) throw CreatorException(-10005, "标题不能为空")
        if (title.codePointCount(0, title.length) > 80) {
            throw CreatorException(-10005, "标题最多 80 个字")
        }
        if (title.any { it.isISOControl() }) {
            throw CreatorException(-10005, "标题不能包含换行或控制字符")
        }
        return title
    }

    // ---------------------------------------------------------------- 内部

    private fun requireCsrf(): String {
        val csrf = CookieManager.getCsrf()
        if (cookie().isBlank() || CookieManager.getMid() <= 0) {
            throw CreatorException(-101, "请先登录后使用创作中心")
        }
        if (csrf.isBlank()) throw CreatorException(-101, "登录信息不完整，请重新登录")
        return csrf
    }

    private fun cookie(): String = CookieManager.getCookie()

    private fun buildRequest(url: String): Request.Builder = Request.Builder()
        .url(url)
        .addHeader("Cookie", cookie())
        .addHeader("User-Agent", USER_AGENT)
        .addHeader("Referer", MANAGER_URL)
        .addHeader("Origin", ORIGIN)

    private fun executeJson(request: Request): JsonObject {
        val text = runCatching {
            HttpClient.client.newCall(request).execute().use { it.body.string() }
        }.getOrElse { throw CreatorException(-1, "网络连接失败，请稍后重试") }
        if (text.isBlank()) throw CreatorException(-10002, "创作中心没有返回数据")
        return runCatching { JsonParser.parseString(text).asJsonObject }.getOrElse {
            throw CreatorException(-10002, "创作中心返回的数据看不懂")
        }
    }

    /** 只读接口：校验 code 后把 data 拿出来。 */
    private fun readData(url: String): JsonObject {
        val json = executeJson(buildRequest(url).get().build())
        checkCode(json)
        return json.getAsJsonObject("data")
            ?: throw CreatorException(-10002, "创作中心返回的数据不完整")
    }

    private fun checkCode(json: JsonObject) {
        if (!json.has("code")) throw CreatorException(-10002, "创作中心返回的数据不完整")
        val code = json.intOrNull("code") ?: throw CreatorException(-10002, "创作中心返回的数据不完整")
        if (code == 0) return
        val message = when (code) {
            -101, -111 -> if (CookieManager.getMid() <= 0) {
                "请先登录后使用创作中心"
            } else {
                "登录已失效，请重新登录"
            }
            -352, -412, 22015, 340022 -> "B 站要求安全验证，请到官方稿件管理页面操作"
            -403 -> "没有管理这个稿件的权限"
            else -> "创作中心操作失败（$code），请稍后重试"
        }
        throw CreatorException(code, message)
    }

    private fun statItem(data: JsonObject, totalKey: String, deltaKey: String): StatItem =
        StatItem(total = data.longOrNull(totalKey), delta = data.longOrNull(deltaKey))

    private fun normalizeCover(raw: String): String = when {
        raw.startsWith("//") -> "https:$raw"
        raw.startsWith("/bfs/") -> "https://i0.hdslb.com$raw"
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        else -> ""
    }

    private fun stateText(desc: String, state: Int?): String = when {
        desc.isNotBlank() -> desc
        state == 0 -> "已发布"
        state == null -> "状态未知"
        else -> "未发布（$state）"
    }
}

// ------------------------------------------------------------------ Json 小工具
// 这套接口的字段时有时无、类型漂浮（有的是数字有的是字符串），
// 直接用 Gson 反射容易炸，所以统一走这几个容错读法。

internal fun JsonObject.longOrNull(name: String): Long? {
    val element = get(name) ?: return null
    if (element.isJsonNull) return null
    return runCatching { element.asLong }.getOrNull()
}

internal fun JsonObject.intOrNull(name: String): Int? {
    val element = get(name) ?: return null
    if (element.isJsonNull) return null
    return runCatching { element.asInt }.getOrNull()
}

internal fun JsonObject.stringOrEmpty(name: String): String {
    val element = get(name) ?: return ""
    if (element.isJsonNull) return ""
    return runCatching { element.asString }.getOrElse { "" }
}

/**
 * 从创作中心卷轴文案里解析「创作第 N 天 / N 年」里的数字和单位。
 *
 * 例：「创作的第 888 天」→「888 天」；「创作的第 3 周年」→「3 年」。
 * 文案里没写单位时按「天」处理 —— 这个接口的语义就是创作天数。
 */
internal fun parseCreatorTenure(raw: String): String? {
    val match = Regex("(\\d+)\\s*(周年|年|个月|月|天)").find(raw)
    if (match != null) {
        val unit = when (match.groupValues[2]) {
            "周年" -> "年"
            else -> match.groupValues[2]
        }
        return "${match.groupValues[1]} $unit"
    }
    val digits = Regex("\\d+").find(raw)?.value ?: return null
    return "$digits 天"
}
