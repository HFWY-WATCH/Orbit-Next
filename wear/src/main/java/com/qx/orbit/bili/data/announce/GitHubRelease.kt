package com.qx.orbit.bili.data.announce

import android.util.Log
import com.google.gson.JsonParser
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * 获取最新版本。主数据源已经换成 Gitee。
 *
 * 数据源按顺序回退：
 *  1. Gitee OpenAPI v5 `releases/latest` —— **首选**。GitHub 在国内经常连不上，
 *     而 Gitee 每次发版都会同步上传同一颗 APK（同一个 sha256），等于天然镜像。
 *  2. GitHub REST API `releases/latest` —— Gitee 挂了或者还没同步时的备用。
 *  3. 仓库根目录的 `update.json`（由 CI 每次发版时重写）—— 静态文件，不消耗 API 配额。
 *
 * 不管从哪家拿到，最后都会把两边的 APK 地址都列进下载入口，让用户自己挑快的。
 *
 * 版本号从 tag 解析：`v0.5.24.11.4` -> `0.5.24.11.4`，
 * versionCode 用和 build.gradle.kts 完全相同的五段式规则算出来，
 * 保证客户端拿到的 code 和 APK 里的 versionCode 一致。
 */
object GitHubRelease {
    private const val TAG = "Release"

    /** GitHub 侧仓库（主仓库，同时是 Gitee 的镜像目标） */
    const val OWNER = "HFWY-WATCH"
    const val REPO = "Orbit-Next"
    const val BRANCH = "main"

    /** Gitee 侧仓库（更新信息的主数据源） */
    const val GITEE_OWNER = "hefengwanye"
    const val GITEE_REPO = "orbit-next"

    const val API_LATEST = "https://api.github.com/repos/$OWNER/$REPO/releases/latest"
    const val UPDATE_JSON =
        "https://raw.githubusercontent.com/$OWNER/$REPO/$BRANCH/update.json"

    /** Gitee 最新 Release（不带令牌的公开接口）。 */
    const val GITEE_API_LATEST =
        "https://gitee.com/api/v5/repos/$GITEE_OWNER/$GITEE_REPO/releases/latest"

    /** Gitee 上某个 tag 的 APK 直链，拼在版本号前面。 */
    const val GITEE_DOWNLOAD_BASE =
        "https://gitee.com/$GITEE_OWNER/$GITEE_REPO/releases/download"

    /**
     * 下载镜像。用法：域名 + "/" + 完整的 GitHub releases 链接。
     * 名称直接用域名，界面上就显示这两个。
     */
    val MIRRORS: List<String> = listOf("gh.acmsz.top", "github.xxlab.tech")

    /** Gitee 仓库里那一份的展示名，放在镜像列表里一起测速。 */
    const val GITEE_LABEL = "gitee.com"

    /** 拼镜像地址：host 后面接完整的原始链接。 */
    fun mirrorUrl(host: String, originalUrl: String): String =
        "https://${host.trim('/')}/$originalUrl"

    /**
     * 这次要展示的下载入口，只保留两条，名称就是 Gitee 和 GitHub：
     *
     *   1. Gitee —— 国内直连；
     *   2. GitHub —— 官方源。
     *
     * 不再列第三方反代，也不做测速：条目固定、文案固定，
     * 用户看到的就是两个可选项，点哪个下哪个。
     */
    fun entriesFor(info: ReleaseInfo): List<Entry> = buildList {
        if (info.giteeUrl.isNotBlank()) {
            add(
                Entry(
                    host = GITEE_LABEL,
                    url = info.giteeUrl,
                    label = "Gitee",
                    note = "国内直连"
                )
            )
        }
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
     * [host] 用于逻辑判断（gitee / github），[label] 是条目主标题，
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
     * 主*1_000_000 + 次*100_000 + 日更*10_000 + 月*1_000 + 本月序号
     */
    fun parseVersionCode(versionName: String): Int {
        val parts = versionName.trim().removePrefix("v").removePrefix("V").split(".")
        fun seg(i: Int) = parts.getOrNull(i)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        return seg(0) * 1_000_000 + seg(1) * 100_000 + seg(2) * 10_000 + seg(3) * 1_000 + seg(4)
    }

    suspend fun fetchLatest(): Result<CheckResult> = withContext(Dispatchers.IO) {
        // 1) 先试 Gitee（国内直连，不会 502）
        val giteeJson = runCatching { get(GITEE_API_LATEST) }.getOrNull()
        if (giteeJson != null) {
            runCatching { parseGiteeRelease(giteeJson) }.getOrNull()?.let {
                return@withContext Result.success(CheckResult(it, "Gitee"))
            }
        }

        // 2) Gitee 不可用时退 GitHub API
        val apiJson = runCatching { get(API_LATEST) }.getOrNull()
        if (apiJson != null) {
            runCatching { parseRelease(apiJson) }.getOrNull()?.let {
                return@withContext Result.success(CheckResult(it, "GitHub API"))
            }
        }

        // 3) 最后退 update.json（CI 生成，字段与 ReleaseInfo 一致）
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
            // GitHub 这一侧拿到的结果，也把 Gitee 的同版本包列出来
            giteeUrl = guessGiteeUrl(versionName)
        )
    }

    /**
     * 解析 Gitee OpenAPI v5 的 release 对象。
     *
     * Gitee 的字段名是 snake_case（tag_name / created_at / assets[].browser_download_url），
     * 结构和 GitHub 基本一致，区别只在没有 `published_at`、`prerelease` 之外没有额外字段。
     * `.sha256` 附件同样会去读一次内容——Gitee 的附件的 browser_download_url
     * 需要跟随一次 302 才拿到真实文件，这里的 get() 已经处理了重定向。
     */
    private fun parseGiteeRelease(json: String): ReleaseInfo {
        val root = JsonParser.parseString(json).asJsonObject
        val tag = root.get("tag_name")?.asString.orEmpty()
        val versionName = tag.trim().removePrefix("v").removePrefix("V")
        if (versionName.isBlank()) throw IllegalStateException("Gitee 返回的版本号为空")

        val body = root.get("body")?.asString.orEmpty()
        val published = (root.get("created_at") ?: root.get("published_at"))
            ?.asString.orEmpty()
        val assets = root.get("assets")?.takeIf { it.isJsonArray }?.asJsonArray

        val apkAsset = assets?.firstOrNull { element ->
            val name = element.asJsonObject.get("name")?.asString.orEmpty()
            name.endsWith(".apk", ignoreCase = true)
        }?.asJsonObject

        val apkUrl = apkAsset?.get("browser_download_url")?.asString.orEmpty()
        // Gitee 的 assets 里**没有 size 字段**（只有 name 和 browser_download_url），
        // 所以这里用 HEAD 探一次 Content-Length。探不到就退回默认值，
        // 下载时 OkHttp 还会从响应头再取一次真实长度，不影响续传。
        val size = apkAsset?.get("size")?.takeIf { it.isJsonPrimitive }?.asLong
            ?: probeSize(apkUrl)

        val shaAsset = assets?.firstOrNull { element ->
            element.asJsonObject.get("name")?.asString.orEmpty().endsWith(".sha256")
        }?.asJsonObject
        val sha256 = shaAsset?.get("browser_download_url")?.asString
            ?.let { runCatching { get(it) }.getOrNull() }
            ?.substringBefore(' ')
            ?.trim()
            .orEmpty()

        val giteeUrl = apkUrl.ifBlank { guessGiteeUrl(versionName) }
        val githubUrl = guessGitHubUrl(versionName)

        return ReleaseInfo(
            versionName = versionName,
            versionCode = parseVersionCode(versionName),
            changelog = body.trim(),
            publishedAt = published.take(10),
            abi = "universal",
            apkUrl = githubUrl,
            apkSize = size,
            sha256 = sha256,
            mirrors = MIRRORS.map { mirrorUrl(it, githubUrl) },
            giteeUrl = giteeUrl
        )
    }

    /** 按发版约定拼 Gitee 上的 APK 直链（CI 与手工发版都用同一个文件名）。 */
    private fun guessGiteeUrl(versionName: String): String {
        if (versionName.isBlank()) return ""
        return "$GITEE_DOWNLOAD_BASE/v$versionName/" +
            "Orbit-Next-$versionName-full-universal-release.apk"
    }

    /**
     * HEAD 探一次 APK 的 Content-Length。
     * 探不到返回 0 —— 界面会显示「--」，下载时仍按响应头算进度，不影响功能。
     */
    private fun probeSize(url: String): Long {
        if (url.isBlank()) return 0L
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", UA)
                .head()
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    response.header("Content-Length")?.toLongOrNull() ?: 0L
                } else 0L
            }
        }.getOrDefault(0L)
    }

    /** 按发版约定拼 GitHub Release 的 APK 直链。 */
    private fun guessGitHubUrl(versionName: String): String {
        if (versionName.isBlank()) return ""
        return "https://github.com/$OWNER/$REPO/releases/download/v$versionName/" +
            "Orbit-Next-$versionName-full-universal-release.apk"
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
