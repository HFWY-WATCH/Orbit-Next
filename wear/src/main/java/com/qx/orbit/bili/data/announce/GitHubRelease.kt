package com.qx.orbit.bili.data.announce

import android.util.Log
import com.google.gson.JsonParser
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 获取最新版本。只走 GitHub，不再依赖 Gitee。
 *
 * 数据源按顺序回退：
 *  1. GitHub REST API `releases/latest` —— **首选**，带 APK 附件与 sha256。
 *  2. 仓库根目录的 `update.json`（发版时重写）—— 静态文件，不消耗 API 配额，
 *     API 被限流或连不上时兜底。
 *
 * 下载入口只列 GitHub 一个，不再拼 Gitee 镜像地址。
 *
 * 版本号从 tag 解析：`v0.5.24.11.4` -> `0.5.24.11.4`，
 * versionCode 用和 build.gradle.kts 完全相同的五段式规则算出来，
 * 保证客户端拿到的 code 和 APK 里的 versionCode 一致。
 */
object GitHubRelease {
    private const val TAG = "Release"

    /** GitHub 仓库（唯一的发布源） */
    const val OWNER = "HFWY-WATCH"
    const val REPO = "Orbit-Next"
    const val BRANCH = "main"

    const val API_LATEST = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val UPDATE_JSON =
        "https://raw.githubusercontent.com/$OWNER/$REPO/$BRANCH/update.json"

    /**
     * 下载镜像。用法：域名 + "/" + 完整的 GitHub releases 链接。
     * 仅用于内部记录，界面不再展示。
     */
    val MIRRORS: List<String> = listOf("gh.acmsz.top", "github.xxlab.tech")

    /** 拼镜像地址：host 后面接完整的原始链接。 */
    fun mirrorUrl(host: String, originalUrl: String): String =
        "https://${host.trim('/')}/$originalUrl"

    /**
     * 这次要展示的下载入口，只保留 GitHub 一条（官方发布源）。
     *
     * 不做测速、不列反代：条目固定、文案固定，点了就下。
     */
    fun entriesFor(info: ReleaseInfo): List<Entry> = buildList {
        if (info.apkUrl.isNotBlank()) {
            add(
                Entry(
                    host = "github.com",
                    url = info.apkUrl,
                    label = "GitHub",
                    note = "官方发布"
                )
            )
        }
    }

    /**
     * 一个下载入口。
     *
     * [host] 用于逻辑判断（github），[label] 是条目主标题，
     * [note] 是副标题，界面只负责按标准 Wear M3 条目渲染。
     */
    data class Entry(
        val host: String,
        val url: String,
        val label: String = host,
        val note: String = ""
    )

    /** 一次检查的结果。 */
    data class CheckResult(
        val info: ReleaseInfo,
        /** GitHub API / update.json，用于界面上标注数据来源 */
        val source: String,
        val checkedAt: Long = System.currentTimeMillis()
    )

    /** 单个镜像的测速结果，[latencyMs] < 0 表示失败。 */
    data class MirrorLatency(val host: String, val latencyMs: Long) {
        /** 500ms 以内算绿，超了算红。 */
        val isFast: Boolean get() = latencyMs in 0..500
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val UA = "Orbit-Next-Android"

    /**
     * 版本号 -> versionCode，规则必须和 build.gradle.kts 保持一致：
     * 主*10_000_000 + 次*1_000_000 + 日更*10_000 + 月*100 + 本月序号
     */
    fun parseVersionCode(versionName: String): Int {
        val parts = versionName.trim().removePrefix("v").removePrefix("V").split(".")
        fun seg(i: Int) = parts.getOrNull(i)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        return seg(0) * 10_000_000 + seg(1) * 1_000_000 + seg(2) * 10_000 + seg(3) * 100 + seg(4)
    }

    suspend fun fetchLatest(): Result<CheckResult> = withContext(Dispatchers.IO) {
        // 1) 先试 GitHub API（官方源，带附件与 sha256）
        val apiJson = runCatching { get(API_LATEST) }.getOrNull()
        if (apiJson != null) {
            runCatching { parseRelease(apiJson) }.getOrNull()?.let {
                return@withContext Result.success(CheckResult(it, "GitHub API"))
            }
        }

        // 2) API 不通（限流/网络）时退 update.json（发版时重写，字段与 ReleaseInfo 一致）
        val flatJson = runCatching { get(UPDATE_JSON, noCache = true) }.getOrNull()
            ?: return@withContext Result.failure(Exception("无法连接更新服务器，请检查网络后重试"))
        val info = runCatching {
            val type = object : com.google.gson.reflect.TypeToken<ReleaseInfo>() {}.type
            com.qx.orbit.bili.data.remote.GsonConfig.gson.fromJson<ReleaseInfo>(flatJson, type)
        }.getOrNull() ?: return@withContext Result.failure(Exception("更新信息格式错误"))

        if (info.versionName.isBlank()) {
            return@withContext Result.failure(Exception("更新信息不完整，请稍后重试"))
        }
        Result.success(
            CheckResult(
                info = info.copy(
                    versionCode = info.versionCode.takeIf { it > 0 }
                        ?: parseVersionCode(info.versionName)
                ),
                source = "update.json"
            )
        )
    }

    private fun parseRelease(json: String): ReleaseInfo {
        val root = JsonParser.parseString(json).asJsonObject
        val tag = root.get("tag_name")?.asString.orEmpty()
        val versionName = tag.trim().removePrefix("v").removePrefix("V")
        val body = root.get("body")?.asString.orEmpty()
        val published = root.get("published_at")?.asString.orEmpty()
        val assets = root.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray

        val apkAsset = assets?.firstOrNull { element ->
            val name = element.asJsonObject.get("name")?.asString.orEmpty()
            name.endsWith(".apk", ignoreCase = true) && apkNameRegex.containsMatchIn(name)
        }?.asJsonObject ?: throw IllegalStateException("这个版本没有附带 APK")

        val apkUrl = apkAsset.get("browser_download_url")?.asString.orEmpty()
        val size = apkAsset.get("size")?.takeIf { it.isJsonPrimitive }?.asLong ?: 0L

        // 同一个 release 里如果有 .sha256 附件，把内容当成校验值用（CI 会生成）
        val shaAsset = assets.firstOrNull { element ->
            element.asJsonObject.get("name")?.asString.orEmpty().endsWith(".sha256")
        }?.asJsonObject
        val sha256 = shaAsset?.get("browser_download_url")?.asString
            ?.let { runCatching { get(it) }.getOrNull() }
            ?.substringBefore(' ')
            ?.trim()
            .orEmpty()

        return ReleaseInfo(
            versionName = versionName,
            versionCode = parseVersionCode(versionName),
            changelog = body.trim(),
            publishedAt = published.take(10),
            abi = "universal",
            apkUrl = apkUrl,
            apkSize = size,
            sha256 = sha256,
            mirrors = MIRRORS.map { mirrorUrl(it, apkUrl) },
            // 不再提供 Gitee 入口
            giteeUrl = ""
        )
    }


    /**
     * 给每个下载入口测一次延迟。
     *
     * 用 `Range: bytes=0-0` 只要 1 个字节：能拿到响应头就说明通了，
     * 也不至于为了测速把 45MB 的包拖下来。
     */
    suspend fun probeMirrors(info: ReleaseInfo): List<MirrorLatency> = withContext(Dispatchers.IO) {
        entriesFor(info).map { entry ->
            MirrorLatency(entry.host, probeOne(entry.url))
        }
    }

    private fun probeOne(url: String): Long {
        val start = System.currentTimeMillis()
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .header("Range", "bytes=0-0")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val elapsed = System.currentTimeMillis() - start
                if (response.code in 200..399) elapsed else -1L
            }
        }.getOrDefault(-1L)
    }

    private fun get(url: String, noCache: Boolean = false): String {
        val finalUrl = if (noCache) {
            val sep = if (url.contains('?')) '&' else '?'
            "$url${sep}t=${System.currentTimeMillis()}"
        } else {
            url
        }
        val request = Request.Builder()
            .url(finalUrl)
            .header("User-Agent", UA)
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.w(TAG, "GET $url -> ${response.code}")
                throw java.io.IOException("HTTP ${response.code}")
            }
            return response.body.string()
        }
    }

    private val apkNameRegex = Regex("""(?i)orbit[-_ ]?next.*?\.apk""")
}
