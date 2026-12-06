package com.qx.orbit.bili.data.announce

import com.google.gson.annotations.SerializedName

/**
 * 公告。
 *
 * 仓库中的文件格式（announcements.json）：
 * ```json
 * {
 *   "version": 1,
 *   "updated_at": "2026-10-25 10:00:00",
 *   "items": [
 *     {
 *       "id": "20261025-001",
 *       "title": "Orbit-Next v0.6.0 发布",
 *       "content": "多行正文……",
 *       "date": "2026-10-25 09:30:00",
 *       "pinned": true,
 *       "author": "鹤枫万叶",
 *       "level": "info"
 *     }
 *   ]
 * }
 * ```
 */
data class Announcement(
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("content") val content: String = "",
    /** 精确到秒，格式 yyyy-MM-dd HH:mm:ss */
    @SerializedName("date") val date: String = "",
    @SerializedName("pinned") val pinned: Boolean = false,
    @SerializedName("author") val author: String = GiteeRepo.PUBLISHER,
    /** info / important / update */
    @SerializedName("level") val level: String = LEVEL_INFO
) {
    companion object {
        const val LEVEL_INFO = "info"
        const val LEVEL_IMPORTANT = "important"
        const val LEVEL_UPDATE = "update"

        val LEVELS = listOf(LEVEL_INFO, LEVEL_IMPORTANT, LEVEL_UPDATE)

        fun levelLabel(level: String): String = when (level) {
            LEVEL_IMPORTANT -> "重要"
            LEVEL_UPDATE -> "更新"
            else -> "公告"
        }
    }
}

data class AnnouncementFile(
    @SerializedName("version") val version: Int = 1,
    @SerializedName("updated_at") val updatedAt: String = "",
    @SerializedName("items") val items: List<Announcement> = emptyList()
)

/**
 * 版本 / 更新信息（release.json），供「检查更新」使用。
 *
 * 下载地址既可以直接写 APK 链接，也可以写 Gitee 发行版的 assets 链接；
 * 若写了 sha256，下载后会校验完整性与签名一致性。
 */
data class ReleaseInfo(
    @SerializedName("version_name") val versionName: String = "",
    @SerializedName("version_code") val versionCode: Int = 0,
    @SerializedName("changelog") val changelog: String = "",
    @SerializedName("published_at") val publishedAt: String = "",
    /** universal / arm64-v8a / armeabi-v7a */
    @SerializedName("abi") val abi: String = "universal",
    @SerializedName("apk_url") val apkUrl: String = "",
    @SerializedName("apk_size") val apkSize: Long = 0L,
    @SerializedName("sha256") val sha256: String = "",
    @SerializedName("force") val force: Boolean = false,
    @SerializedName("mirrors") val mirrors: List<String> = emptyList(),
    /**
     * Gitee 上的同版本 APK 直链。
     *
     * GitHub 在国内经常连不上，所以每次发版都会往 Gitee 也传一份，
     * 客户端把这条当成一个「镜像」列出来参与测速，让用户自己挑能下的。
     * 老版本没有这个字段时是空串，界面会自动跳过。
     */
    @SerializedName("gitee_url") val giteeUrl: String = ""
) {
    fun allUrls(): List<String> = (listOf(apkUrl) + mirrors).filter { it.isNotBlank() }
}
