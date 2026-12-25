package com.qx.orbit.bili.data.api

import android.content.Context
import com.google.gson.annotations.SerializedName
import com.qx.orbit.bili.data.model.PlayerData
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.GsonConfig
import com.qx.orbit.bili.data.remote.HttpClient
import com.qx.orbit.bili.util.NetworkQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

/**
 * 故事模式（竖屏视频流）接口。
 *
 * 接口行为参考 BiliPai 的 StoryRepository：
 * `app.bilibili.com/x/v2/feed/index/story` 返回一列随机推荐的竖屏视频，
 * 带上上一批最后一条的 aid 可以继续往后翻页。每条都带 aid / cid / bvid，
 * 直接交给现有播放器走普通投稿的取流流程即可播放。
 */
object StoryApi {

    data class StoryVideo(
        val id: Long = 0,
        val aid: Long = 0,
        val cid: Long = 0,
        val bvid: String = "",
        val title: String = "",
        val cover: String = "",
        val desc: String = "",
        val duration: Int = 0,
        val ownerName: String = "",
        val ownerMid: Long = 0,
        val ownerFace: String = ""
    ) {
        fun toPlayerData(context: Context): PlayerData = PlayerData(
            title = title,
            aid = aid,
            bvid = bvid,
            cid = cid,
            mid = ownerMid,
            cover = cover,
            qn = NetworkQuality.effectiveQn(context),
            type = PlayerData.TYPE_VIDEO
        )
    }

    private data class StoryResponse(
        @SerializedName("code") val code: Int = -1,
        @SerializedName("message") val message: String? = null,
        @SerializedName("data") val data: StoryData? = null
    )

    private data class StoryData(
        @SerializedName("items") val items: List<StoryItem>? = null
    )

    private data class StoryItem(
        @SerializedName("id") val id: Long = 0,
        @SerializedName("bvid") val bvid: String? = null,
        @SerializedName("title") val title: String? = null,
        @SerializedName("cover") val cover: String? = null,
        @SerializedName("desc") val desc: String? = null,
        @SerializedName("duration") val duration: Int = 0,
        @SerializedName("player_args") val playerArgs: StoryPlayerArgs? = null,
        @SerializedName("owner") val owner: StoryOwner? = null
    )

    private data class StoryPlayerArgs(
        @SerializedName("aid") val aid: Long = 0,
        @SerializedName("cid") val cid: Long = 0,
        @SerializedName("bvid") val bvid: String? = null,
        @SerializedName("type") val type: String? = null
    )

    private data class StoryOwner(
        @SerializedName("mid") val mid: Long = 0,
        @SerializedName("name") val name: String? = null,
        @SerializedName("face") val face: String? = null
    )

    /**
     * 拉取故事流。aid > 0 时从该视频之后继续加载；返回空列表表示没有更多或请求失败。
     */
    suspend fun getStoryFeed(aid: Long = 0, bvid: String = "", ps: Int = 20): List<StoryVideo> =
        withContext(Dispatchers.IO) {
            val url = buildString {
                append("https://app.bilibili.com/x/v2/feed/index/story")
                append("?fnval=4048&fnver=0&force_host=0&fourk=1&qn=32&ps=")
                append(ps.coerceIn(1, 30))
                if (aid > 0) append("&aid=").append(aid)
                if (bvid.isNotBlank()) append("&bvid=").append(bvid)
            }
            val request = Request.Builder().url(url)
                .addHeader("Cookie", CookieManager.getCookie())
                .addHeader(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36"
                )
                .addHeader("Referer", "https://www.bilibili.com/")
                .build()
            val json = runCatching {
                HttpClient.client.newCall(request).execute().use { it.body?.string().orEmpty() }
            }.getOrDefault("")
            if (json.isBlank()) return@withContext emptyList()
            // 外层 { code, message, data: { items: [...] } }
            val parsed = runCatching {
                GsonConfig.gson.fromJson(json, StoryResponse::class.java)
            }.getOrNull() ?: return@withContext emptyList()
            if (parsed.code != 0) return@withContext emptyList()
            parsed.data?.items?.mapNotNull { item ->
                val args = item.playerArgs ?: return@mapNotNull null
                val itemAid = args.aid.takeIf { it > 0 } ?: return@mapNotNull null
                val itemCid = args.cid.takeIf { it > 0 } ?: return@mapNotNull null
                StoryVideo(
                    id = item.id,
                    aid = itemAid,
                    cid = itemCid,
                    bvid = item.bvid?.takeIf { it.isNotBlank() } ?: args.bvid.orEmpty(),
                    title = item.title.orEmpty(),
                    cover = item.cover.orEmpty(),
                    desc = item.desc.orEmpty(),
                    duration = item.duration,
                    ownerName = item.owner?.name.orEmpty(),
                    ownerMid = item.owner?.mid ?: 0L,
                    ownerFace = item.owner?.face.orEmpty()
                )
            } ?: emptyList()
        }
}
