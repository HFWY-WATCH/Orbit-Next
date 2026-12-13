package com.qx.orbit.bili.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * 微软翻译：走 Bing 翻译网页版背后的 `ttranslatev3`。
 *
 * 这条链路不需要订阅密钥，也不需要登录：
 *
 *  1. `GET /translator` 拿一个页面级会话，里面有 `IG`（请求分组）、`IID`（组件 id）
 *     和 `params_AbusePreventionHelper` 里的 `key` / `token`；
 *  2. `POST /ttranslatev3?isVertical=1&&IG=…&IID=translator.{iid}.1`，
 *     form 里带 `fromLang=auto-detect&text=…&to=…&token=…&key=…`；
 *  3. 响应是 `[{"translations":[{"text":"…"}],"detectedLanguage":{"language":"en"}}]`。
 *
 * `fromLang=auto-detect` 就是「自动检测源语言」，所以中文评论也能翻成英文/日文，
 * 不会像官方接口那样遇到同语言直接返回空。
 *
 * 会话里的 token 有效期 1 小时，这里保守缓存 20 分钟；请求被拒（401/400）时
 * 会丢掉会话重新握手一次。Bing 单次约 1000 字符，长评论按句子切开逐段翻译再拼回。
 */
object MicrosoftTranslateApi {

    private const val PAGE_URL = "https://www.bing.com/translator"

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36 Edg/120.0.0.0"

    /** 会话缓存时长：token 官方 1 小时，留一半余量。 */
    private const val SESSION_TTL_MS = 20 * 60 * 1000L

    /** 单次请求的字符上限，Bing 侧约 1000，留一点余量。 */
    private const val CHUNK_SIZE = 900

    private val formType = "application/x-www-form-urlencoded".toMediaType()

    /** 简单的内存 CookieJar：Bing 用 cookie 绑定 IG 与 token，必须原样带回去。 */
    private val cookieJar = object : CookieJar {
        private val store = HashMap<String, MutableList<Cookie>>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            synchronized(store) {
                val list = store.getOrPut(url.host) { mutableListOf() }
                for (cookie in cookies) {
                    list.removeAll { it.name == cookie.name }
                    list.add(cookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(store) {
            store[url.host].orEmpty()
        }
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private data class Session(
        /** 最终落到哪个域名（国内会跳 cn.bing.com），接口也跟着走这个域名 */
        val baseUrl: String,
        val ig: String,
        val iid: String,
        val key: String,
        val token: String,
        val createdAt: Long
    )

    @Volatile
    private var session: Session? = null

    /**
     * 翻译一段文本。
     *
     * @param text 原文，可以带换行；超过单次上限会按句子切开逐段翻译
     * @param to   目标语言，BCP-47 代码（`zh-Hans`、`en`、`ja`…）
     * @return 译文；网络失败 / 解析失败返回 null
     */
    suspend fun translate(text: String, to: String = "zh-Hans"): String? =
        withContext(Dispatchers.IO) {
            val source = text.trim()
            if (source.isEmpty()) return@withContext null
            val chunks = splitByLength(source, CHUNK_SIZE)
            val parts = ArrayList<String>(chunks.size)
            for (chunk in chunks) {
                val part = translateChunk(chunk, to) ?: return@withContext null
                parts.add(part)
            }
            parts.joinToString("\n")
        }

    private fun translateChunk(text: String, to: String): String? {
        // 最多两轮：第一轮用缓存会话，失败就重新握手再试一次
        repeat(2) {
            val active = session
                ?.takeIf { System.currentTimeMillis() - it.createdAt < SESSION_TTL_MS }
                ?: refreshSession()
                ?: return null

            val body = buildString {
                append("fromLang=auto-detect")
                append("&text=").append(encode(text))
                append("&to=").append(encode(to))
                append("&token=").append(encode(active.token))
                append("&key=").append(encode(active.key))
            }
            val url = "${active.baseUrl}/ttranslatev3" +
                "?isVertical=1&&IG=${active.ig}&IID=translator.${active.iid}.1"

            try {
                val request = Request.Builder()
                    .url(url)
                    .post(body.toRequestBody(formType))
                    .header("User-Agent", UA)
                    .header("Referer", PAGE_URL)
                    .header("Origin", active.baseUrl)
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        parseTranslation(response.body.string())?.let { return it }
                    }
                }
            } catch (_: Exception) {
                // 网络异常也走重新握手
            }
            session = null
        }
        return null
    }

    /** 打开翻译页，抠出 IG / IID / key / token；失败返回 null。 */
    private fun refreshSession(): Session? {
        return try {
            val request = Request.Builder()
                .url(PAGE_URL)
                .header("User-Agent", UA)
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val html = response.body.string()
                val baseUrl = "${response.request.url.scheme}://${response.request.url.host}"

                val ig = Regex("IG:\"([A-Fa-f0-9]+)\"").find(html)
                    ?.groupValues?.get(1) ?: return null
                val iid = Regex("data-iid=\"([^\"]+)\"").find(html)
                    ?.groupValues?.get(1) ?: return null
                val params = Regex(
                    "params_AbusePreventionHelper\\s*=\\s*\\[(\\d+),\"([^\"]+)\",(\\d+)\\]"
                ).find(html) ?: return null

                val created = Session(
                    baseUrl = baseUrl,
                    ig = ig,
                    iid = iid,
                    key = params.groupValues[1],
                    token = params.groupValues[2],
                    createdAt = System.currentTimeMillis()
                )
                session = created
                created
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseTranslation(json: String): String? {
        return try {
            val array = JSONArray(json)
            if (array.length() == 0) return null
            val translations = array.getJSONObject(0).optJSONArray("translations")
                ?: return null
            if (translations.length() == 0) return null
            translations.getJSONObject(0).optString("text").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 按长度切分，优先在换行、句末标点、空格处断开，
     * 找不到合适的点才硬切，保证每段都不超上限、又不把句子拦腰截断。
     */
    private fun splitByLength(text: String, max: Int): List<String> {
        if (text.length <= max) return listOf(text)
        val out = ArrayList<String>()
        var rest = text
        while (rest.length > max) {
            var cut = rest.lastIndexOfAny(
                charArrayOf('\n', '。', '！', '？', '.', '!', '?', '；', ';', ' '),
                max
            )
            if (cut < max / 2) {
                cut = max
            } else {
                // 断点处的标点留在前一段，读起来不会出现「。下一句」这种开头
                cut += 1
            }
            val head = rest.substring(0, cut).trim()
            if (head.isNotEmpty()) out.add(head)
            rest = rest.substring(cut).trim()
        }
        if (rest.isNotEmpty()) out.add(rest)
        return out
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
