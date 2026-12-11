package com.qx.orbit.bili.data.announce

import android.util.Base64
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.qx.orbit.bili.util.AppConfig
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Gitee 仓库读写封装。
 *
 * 仓库里托管两类文件：
 *  - announcements.json：公告（读） — 走 raw 直链，免令牌、可加 CDN 缓存头
 *  - release.json：      版本信息（读 / 写）
 *  - announcements.json：公告（写）
 *
 * 写入走 Gitee OpenAPI v5 的 contents 接口（PUT），会自动带上上次读取的 sha 做乐观并发控制。
 */
object GiteeRepo {
    private const val TAG = "GiteeRepo"

    /** 发布者身份，写入公告时用于展示「发布人」。 */
    const val PUBLISHER = "鹤枫万叶"

    private val gson = Gson()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    @Volatile
    private var cachedSha: String? = null

    /** 发布者令牌（可选）：为空时走匿名直链读取，仅能「同步」不能「发布」。 */
    fun publisherToken(): String = AppConfig.repoToken

    val repoApiBase: String get() = "https://gitee.com/api/v5/repos/${AppConfig.REPO_OWNER}/${AppConfig.REPO_NAME}"

    val repoHtml: String get() = "https://gitee.com/${AppConfig.REPO_OWNER}/${AppConfig.REPO_NAME}"

    /**
     * Gitee 的 raw 直链有两套域名，行为不一样：
     *  - gitee.com/{owner}/{repo}/raw/{branch}/{path}
     *      小文件正常，但**大文件（APK）会 403：large file require login for access**
     *  - raw.giteeusercontent.com/{owner}/{repo}/raw/{branch}/{path}
     *      不限制大文件，APK 能直接匿名下载
     * 所以优先用 giteeusercontent，失败再回退主站。
     */
    fun rawUrl(path: String): String =
        "https://raw.giteeusercontent.com/${AppConfig.REPO_OWNER}/${AppConfig.REPO_NAME}/raw/${AppConfig.REPO_BRANCH}/${path.trimStart('/')}"

    /** 主站 raw 地址，作为 giteeusercontent 不可用时的回退。 */
    fun rawUrlFallback(path: String): String =
        "https://gitee.com/${AppConfig.REPO_OWNER}/${AppConfig.REPO_NAME}/raw/${AppConfig.REPO_BRANCH}/${path.trimStart('/')}"

    /**
     * 读取仓库中的 JSON 文件。
     * 优先走 raw 直链（快、不受 API 频率限制），失败时回退到 contents 接口（带令牌）。
     */
    suspend fun readJson(
        path: String,
        forceApi: Boolean = false,
        /** 走 raw 直链时在 URL 上追加时间戳，绕过 Gitee CDN 的旧文件缓存。 */
        noCache: Boolean = false
    ): JsonElement? = withContext(Dispatchers.IO) {
        if (!forceApi) {
            runCatching { fetchRaw(path, noCache) }.getOrNull()?.let { return@withContext parse(it, path) }
        }
        runCatching { fetchViaApi(path) }.getOrNull()?.let { return@withContext parse(it, path) }
        null
    }

    private fun fetchRaw(path: String, noCache: Boolean = false): String? {
        for (url in listOf(rawUrl(path), rawUrlFallback(path))) {
            val body = runCatching { fetchRawOnce(url, noCache) }.getOrNull()
            if (!body.isNullOrBlank()) return body
        }
        return null
    }

    private fun fetchRawOnce(url: String, noCache: Boolean = false): String? {
        // raw.giteeusercontent.com 是 CDN，会缓存旧版本；加个唯一参数让每次都是新请求
        val target = if (noCache) {
            url + (if (url.contains('?')) "&" else "?") + "_t=" + System.currentTimeMillis()
        } else url
        val request = Request.Builder()
            .url(target)
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .header("User-Agent", "Orbit-Next/Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body.string()
            if (body.isBlank() || body.trimStart().startsWith("<")) return null
            return body
        }
    }

    private fun fetchViaApi(path: String): String? {
        val url = "${repoApiBase}/contents/$path?ref=${AppConfig.REPO_BRANCH}" +
            publisherToken().takeIf { it.isNotBlank() }?.let { "&access_token=$it" }.orEmpty()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Orbit-Next/Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val root = JsonParser.parseString(response.body.string()).takeIf { it.isJsonObject }?.asJsonObject ?: return null
            cachedSha = root.get("sha")?.takeIf { it.isJsonPrimitive }?.asString
            val content = root.get("content")?.takeIf { it.isJsonPrimitive }?.asString ?: return null
            return String(Base64.decode(content.replace("\n", ""), Base64.DEFAULT))
        }
    }

    private fun parse(body: String, path: String): JsonElement? = runCatching {
        JsonParser.parseString(body)
    }.onFailure { Log.w(TAG, "解析 $path 失败: ${it.message}") }.getOrNull()

    /** 读取任意文本资源（用于 Gitee 发行版等开放接口）。 */
    suspend fun readText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Orbit-Next/Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body.string()
            }
        }.getOrNull()
    }

    /**
     * 下载文件到本地，支持进度回调。
     * Gitee 主站 raw 会对大文件要求登录（403），这里自动换成 giteeusercontent 域名重试。
     */
    suspend fun download(
        url: String,
        target: java.io.File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val candidates = buildList {
            add(url)
            // gitee.com/{o}/{r}/raw/{b}/{p} -> raw.giteeusercontent.com/{o}/{r}/raw/{b}/{p}
            val swapped = url.replace(
                Regex("^https://gitee\\.com/([^/]+)/([^/]+)/raw/"),
                "https://raw.giteeusercontent.com/$1/$2/raw/"
            )
            if (swapped != url) add(swapped)
        }
        var lastError: Exception? = null
        for (candidate in candidates) {
            try {
                downloadOnce(candidate, target, onProgress)
                return@withContext
            } catch (e: Exception) {
                lastError = e
                target.delete()
            }
        }
        throw lastError ?: IOException("下载失败")
    }

    private fun downloadOnce(
        url: String,
        target: java.io.File,
        onProgress: (downloaded: Long, total: Long) -> Unit
    ) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/122 Mobile Safari/537.36")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                // 把 Gitee 的「large file require login」之类原文带出来，便于排查
                val hint = runCatching { response.body.string().take(200) }.getOrDefault("")
                throw IOException("HTTP ${response.code} $hint".trim())
            }
            val body = response.body
            val total = body.contentLength().takeIf { it > 0 } ?: -1L
            var downloaded = 0L
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport > 200 || (total > 0 && downloaded >= total)) {
                            lastReport = now
                            onProgress(downloaded, total)
                        }
                    }
                }
            }
            // 下载到的可能是几百字节的错误页，尺寸明显不对就当作失败
            if (total > 0 && downloaded < total) throw IOException("下载不完整（$downloaded/$total）")
            if (downloaded < 1024) throw IOException("下载内容异常（$downloaded 字节）")
            onProgress(downloaded, total)
        }
    }

    /**
     * 上传 / 覆盖仓库文件。
     * @param message 提交信息
     * @param sha 文件已存在时的 blob sha；为空则先尝试读取一次
     */
    suspend fun writeFile(path: String, content: String, message: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            val token = publisherToken()
            if (token.isBlank()) {
                return@withContext Result.failure(
                    IOException("未配置 Gitee 令牌，无法发布。请在「公告台 → 发布令牌」中填写。")
                )
            }
            val payload = JsonObject().apply {
                addProperty("access_token", token)
                addProperty("content", Base64.encodeToString(content.toByteArray(), Base64.NO_WRAP))
                addProperty("message", message)
                addProperty("branch", AppConfig.REPO_BRANCH)
            }
            val sha = cachedSha ?: fetchSha(path)
            if (!sha.isNullOrBlank()) payload.addProperty("sha", sha)

            val request = Request.Builder()
                .url("${repoApiBase}/contents/$path")
                .put(payload.toString().toRequestBody(jsonMedia))
                .header("User-Agent", "Orbit-Next/Android")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body.string()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IOException(describeError(response.code, body)))
                    }
                    runCatching {
                        cachedSha = JsonParser.parseString(body).asJsonObject.get("content")
                            ?.asJsonObject?.get("sha")?.asString
                    }
                    Result.success(Unit)
                }
            } catch (e: Exception) {
                Result.failure(IOException(e.message ?: "网络错误"))
            }
        }

    private fun fetchSha(path: String): String? {
        return runCatching {
            val token = publisherToken()
            if (token.isBlank()) return@runCatching null
            val request = Request.Builder()
                .url("${repoApiBase}/contents/$path?ref=${AppConfig.REPO_BRANCH}&access_token=$token")
                .header("User-Agent", "Orbit-Next/Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val root = JsonParser.parseString(response.body.string())
                if (root.isJsonArray) {
                    root.asJsonArray.firstOrNull()?.asJsonObject?.get("sha")?.asString
                } else {
                    root.asJsonObject.get("sha")?.asString
                }
            }
        }.getOrNull()
    }

    private fun describeError(code: Int, body: String): String {
        val message = runCatching {
            JsonParser.parseString(body).asJsonObject.get("message")?.asString
        }.getOrNull()
        return when (code) {
            401 -> "令牌无效或已过期（401）"
            403 -> "无权写入该仓库，请确认令牌具备 projects 权限（403）"
            404 -> "仓库或文件不存在：" + AppConfig.REPO_OWNER + "/" + AppConfig.REPO_NAME
            409, 422 -> "版本冲突，请点击「同步」后重试"
            else -> message ?: "HTTP $code"
        }
    }

    fun toJson(element: JsonElement?): String =
        gson.toJson(element ?: JsonArray())
}
