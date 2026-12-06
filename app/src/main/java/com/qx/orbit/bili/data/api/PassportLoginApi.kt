package com.qx.orbit.bili.data.api

import android.util.Base64
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.qx.orbit.bili.data.remote.CookieManager
import com.qx.orbit.bili.data.remote.HttpClient
import java.net.URI
import java.net.URLDecoder
import java.security.KeyFactory
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import okhttp3.Response

/** 极验人机验证参数，来自 `/x/passport-login/captcha`。 */
data class CaptchaInfo(
    val token: String,
    val gt: String,
    val challenge: String
) {
    val usable: Boolean get() = gt.isNotBlank() && challenge.isNotBlank()
}

/** 滑块通过后极验给出的三个值，原样提交给 B 站。
 *
 * [token] 是申请验证码时一起拿到的登录 token（B 站要求同时提交），
 * 所以这里把它从 [CaptchaInfo] 带下来。
 */
data class CaptchaResult(
    val challenge: String,
    val validate: String,
    val seccode: String,
    val token: String = ""
)

/** 登录结果。 */
sealed class LoginOutcome {
    data class Ok(val cookies: Map<String, String>) : LoginOutcome()

    /** 需要先过极验：把 [captcha] 交给界面弹滑块，通过后再带着结果重试。 */
    data class NeedCaptcha(
        val captcha: CaptchaInfo,
        val message: String = "请先完成人机验证"
    ) : LoginOutcome()

    /** 登录环境被判定有风险，要走 safecenter「手机号验证」流程。 */
    data class NeedRiskVerify(
        val tmpToken: String,
        val requestId: String,
        val hint: String
    ) : LoginOutcome()

    data class Fail(val message: String) : LoginOutcome()
}

/** 发送短信验证码的结果。 */
sealed class SmsOutcome {
    /** [captchaKey] 是后面短信登录必须带上的凭证。 */
    data class Sent(val captchaKey: String) : SmsOutcome()

    data class NeedCaptcha(
        val captcha: CaptchaInfo,
        val message: String = "请先完成人机验证"
    ) : SmsOutcome()

    data class Fail(val message: String) : SmsOutcome()
}

/** safecenter（登录环境风险）流程用的极验参数。 */
data class RiskCaptcha(
    val recaptchaToken: String,
    val geeGt: String,
    val geeChallenge: String
) {
    fun toCaptchaInfo(): CaptchaInfo = CaptchaInfo(recaptchaToken, geeGt, geeChallenge)
}

/**
 * B 站手机号登录（原生实现，全程不走网页）。
 *
 * 与网页端完全一致的流程（见 bilibili-API-collect /login/login_action）：
 *
 * 1. `GET /x/passport-login/captcha?source=main-fe-header`
 *    → `data.token` + `data.geetest.gt` + `data.geetest.challenge`；
 * 2. 把 gt/challenge 交给 [com.qx.orbit.bili.presentation.ui.components.GeetestDialog] 渲染极验滑块，
 *    通过后拿到 `geetest_challenge / geetest_validate / geetest_seccode`；
 * 3. 密码登录：`/x/passport-login/web/key` 取 RSA 公钥，`RSA(hash + 密码)` 加密，
 *    然后 `POST /x/passport-login/web/login`，**必须**同时提交 token/challenge/validate/seccode，
 *    否则一律返回 `-105 验证码错误`；
 * 4. 短信：`POST /x/passport-login/web/sms/send`（同样要极验参数）→ 返回 `captcha_key`，
 *    再 `POST /x/passport-login/web/login/sms`（带 captcha_key）完成登录；
 * 5. 若登录返回 `data.status == 2`（本次登录环境存在风险），转 safecenter：
 *    `/x/safecenter/captcha/pre` → `/x/safecenter/common/sms/send` →
 *    `/x/safecenter/login/tel/verify` → `/x/passport-login/web/exchange_cookie`。
 */
object PassportLoginApi {

    private const val PASSPORT = "https://passport.bilibili.com"
    private const val REFERER = "https://www.bilibili.com/"

    private const val WEB_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.6261.95 Safari/537.36"

    // ===== 极验参数 =====

    /**
     * B 站要求 `seccode = validate + "|jordan"`。
     *
     * 极验 9.x 起 JS 返回的 `geetest_seccode` 只是纯 validate、不再自带后缀
     * （在 fullpage.9.2.0 里已经搜不到 jordan 字样）。不补这个后缀，
     * 服务端一律回 -105 验证码错误——表现就是「滑块明明显示通过了，
     * 验证码还是发不出去」，而且每次都重弹滑块，永远过不去。
     */
    private fun seccodeOf(result: CaptchaResult): String =
        if (result.seccode.contains("|")) result.seccode
        else "${result.validate}|jordan"

    /** 取一组新的极验参数；失败返回 null。 */
    suspend fun fetchCaptcha(source: String = "main-fe-header"): CaptchaInfo? =
        withContext(Dispatchers.IO) {
            val json = get("$PASSPORT/x/passport-login/captcha?source=$source&t=${System.currentTimeMillis()}")
            parseCaptcha(json)
        }

    private fun parseCaptcha(json: JsonObject?): CaptchaInfo? {
        val data = json?.getAsJsonObject("data") ?: return null
        val geetest = runCatching { data.getAsJsonObject("geetest") }.getOrNull() ?: return null
        val info = CaptchaInfo(
            token = data.get("token")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
            gt = geetest.get("gt")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
            challenge = geetest.get("challenge")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        )
        return info.takeIf { it.usable }
    }

    // ===== 密码登录 =====

    suspend fun loginByPassword(
        tel: String,
        password: String,
        captcha: CaptchaResult?
    ): LoginOutcome = withContext(Dispatchers.IO) {
        if (tel.length != 11) return@withContext LoginOutcome.Fail("请输入 11 位手机号")
        if (password.isEmpty()) return@withContext LoginOutcome.Fail("请输入密码")
        ensureBuvid()

        val key = runCatching { fetchKey() }.getOrNull()
            ?: return@withContext LoginOutcome.Fail("获取登录密钥失败，请检查网络")
        val encrypted = runCatching { rsaEncrypt(key.first + password, key.second) }.getOrNull()
            ?: return@withContext LoginOutcome.Fail("密码加密失败")

        val form = FormBody.Builder()
            .add("username", tel)
            .add("password", encrypted)
            .add("keep", "0")
            .add("go_url", "https://www.bilibili.com")
            .add("source", "main_web")
            .add("ts", (System.currentTimeMillis()).toString())
        captcha?.let {
            form.add("token", it.token)
            form.add("challenge", it.challenge)
            form.add("validate", it.validate)
            form.add("seccode", seccodeOf(it))
        }

        val response = post("$PASSPORT/x/passport-login/web/login", form.build())
            ?: return@withContext LoginOutcome.Fail("登录返回异常，请稍后重试")
        handleLoginResponse(response)
    }

    // ===== 短信验证码登录 =====

    /** 发短信验证码；成功时返回后续登录要用的 captcha_key。 */
    suspend fun sendSms(tel: String, captcha: CaptchaResult?): SmsOutcome =
        withContext(Dispatchers.IO) {
            if (tel.length != 11) return@withContext SmsOutcome.Fail("请输入 11 位手机号")
            ensureBuvid()

            val form = FormBody.Builder()
                .add("tel", tel)
                .add("cid", "86")
                .add("source", "main-fe-header")
                .add("ts", System.currentTimeMillis().toString())
            captcha?.let {
                form.add("token", it.token)
                form.add("challenge", it.challenge)
                form.add("validate", it.validate)
                form.add("seccode", seccodeOf(it))
            }

            val response = post("$PASSPORT/x/passport-login/web/sms/send", form.build())
                ?: return@withContext SmsOutcome.Fail("发送验证码失败，请检查网络")
            val json = parseBody(response) ?: return@withContext SmsOutcome.Fail("发送验证码失败，请检查网络")

            when (val code = json.get("code")?.asInt ?: -1) {
                0 -> {
                    val data = runCatching { json.getAsJsonObject("data") }.getOrNull()
                    // 正常会返回 captcha_key；老版本没有时退回极验 validate
                    val captchaKey = data?.get("captcha_key")?.takeIf { !it.isJsonNull }?.asString
                        .orEmpty()
                        .ifBlank { captcha?.validate.orEmpty() }
                    SmsOutcome.Sent(captchaKey)
                }

                -105, -352, -412 -> {
                    // 已经带着极验结果还被拒：再弹一次滑块也是白弹，用户会陷入
                    // 「验证通过 → 又要求验证」的死循环。直接把真实原因说出来。
                    if (captcha != null) {
                        SmsOutcome.Fail(
                            "人机验证未通过（$code），已重试仍失败。" +
                                "请过几分钟或换个网络再试，也可以改用扫码登录"
                        )
                    } else {
                        val info = fetchCaptcha()
                        if (info != null) SmsOutcome.NeedCaptcha(info, "请先完成人机验证")
                        else SmsOutcome.Fail("触发风控且拿不到验证参数（$code），请改用扫码登录")
                    }
                }

                else -> SmsOutcome.Fail(describeSendCode(code, message(json)))
            }
        }

    suspend fun loginBySms(
        tel: String,
        code: String,
        captchaKey: String
    ): LoginOutcome = withContext(Dispatchers.IO) {
        if (tel.length != 11) return@withContext LoginOutcome.Fail("请输入 11 位手机号")
        if (code.length < 4) return@withContext LoginOutcome.Fail("请输入短信验证码")
        if (captchaKey.isBlank()) return@withContext LoginOutcome.Fail("验证码已失效，请重新获取")

        val form = FormBody.Builder()
            .add("cid", "86")
            .add("tel", tel)
            .add("code", code.filter { it.isDigit() })
            .add("captcha_key", captchaKey)
            .add("source", "main-fe-header")
            .add("keep_web", "true")
            .add("go_url", "https://www.bilibili.com")
            .add("ts", System.currentTimeMillis().toString())

        val response = post("$PASSPORT/x/passport-login/web/login/sms", form.build())
            ?: return@withContext LoginOutcome.Fail("登录返回异常，请稍后重试")
        handleLoginResponse(response)
    }

    // ===== 登录环境风险验证（safecenter） =====

    suspend fun fetchRiskCaptcha(): RiskCaptcha? = withContext(Dispatchers.IO) {
        val json = post("$PASSPORT/x/safecenter/captcha/pre", FormBody.Builder().add("source", "risk").build())
            ?: return@withContext null
        val data = parseBody(json)?.getAsJsonObject("data") ?: return@withContext null
        val info = RiskCaptcha(
            recaptchaToken = data.get("recaptcha_token")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
            geeGt = data.get("gee_gt")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
            geeChallenge = data.get("gee_challenge")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        )
        info.takeIf { it.geeGt.isNotBlank() && it.geeChallenge.isNotBlank() }
    }

    /** 风险验证流程里发短信，成功返回 captcha_key。 */
    suspend fun sendRiskSms(
        tmpToken: String,
        risk: RiskCaptcha,
        geetest: CaptchaResult
    ): SmsOutcome = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("sms_type", "loginTelCheck")
            .add("tmp_code", tmpToken)
            .add("recaptcha_token", risk.recaptchaToken)
            .add("gee_challenge", geetest.challenge.ifBlank { risk.geeChallenge })
            .add("gee_validate", geetest.validate)
            .add("gee_seccode", geetest.seccode)
            .add("source", "risk")

        val response = post("$PASSPORT/x/safecenter/common/sms/send", form.build())
            ?: return@withContext SmsOutcome.Fail("发送验证码失败，请检查网络")
        val json = parseBody(response) ?: return@withContext SmsOutcome.Fail("发送验证码失败，请检查网络")
        val code = json.get("code")?.asInt ?: -1
        if (code != 0) {
            return@withContext SmsOutcome.Fail(
                describeSendCode(code, message(json)).ifBlank { "发送失败（$code）" }
            )
        }
        val key = runCatching { json.getAsJsonObject("data") }
            .getOrNull()?.get("captcha_key")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (key.isBlank()) SmsOutcome.Fail("未拿到验证凭证，请重试") else SmsOutcome.Sent(key)
    }

    /** 校验风险验证的短信验证码，返回用于换 Cookie 的交换码。 */
    suspend fun verifyRiskSms(
        tmpToken: String,
        requestId: String,
        captchaKey: String,
        code: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("tmp_code", tmpToken)
            .add("request_id", requestId)
            .add("captcha_key", captchaKey)
            .add("type", "loginTelCheck")
            .add("code", code.filter { it.isDigit() })
            .add("source", "risk")

        val response = post("$PASSPORT/x/safecenter/login/tel/verify", form.build())
            ?: return@withContext Result.failure(IllegalStateException("验证失败，请检查网络"))
        val json = parseBody(response)
            ?: return@withContext Result.failure(IllegalStateException("验证失败，请检查网络"))
        val rc = json.get("code")?.asInt ?: -1
        if (rc != 0) {
            return@withContext Result.failure(IllegalStateException(describeLoginCode(rc, message(json))))
        }
        val exchange = runCatching { json.getAsJsonObject("data") }
            .getOrNull()?.get("code")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        if (exchange.isBlank()) Result.failure(IllegalStateException("验证通过但未拿到交换码"))
        else Result.success(exchange)
    }

    /** 用交换码换登录 Cookie。 */
    suspend fun exchangeCookie(exchangeCode: String): LoginOutcome = withContext(Dispatchers.IO) {
        val form = FormBody.Builder()
            .add("source", "risk")
            .add("code", exchangeCode)
        val response = post("$PASSPORT/x/passport-login/web/exchange_cookie", form.build())
            ?: return@withContext LoginOutcome.Fail("换取登录凭证失败，请重试")
        val json = parseBody(response)
        if (json != null) {
            val rc = json.get("code")?.asInt ?: -1
            if (rc != 0) return@withContext LoginOutcome.Fail(describeLoginCode(rc, message(json)))
        }
        val cookies = collectCookies(response)
        val url = runCatching {
            json?.getAsJsonObject("data")?.get("url")?.takeIf { !it.isJsonNull }?.asString
        }.getOrNull().orEmpty()
        if (url.isNotBlank()) cookies.putAll(parseCookiesFromUrl(url))
        if (cookies["SESSDATA"].isNullOrBlank()) {
            LoginOutcome.Fail("登录凭证换取失败，请改用扫码登录")
        } else {
            LoginOutcome.Ok(cookies)
        }
    }

    // ===== 登录响应处理 =====

    private fun handleLoginResponse(response: Response): LoginOutcome {
        val json = parseBody(response) ?: return LoginOutcome.Fail("登录返回异常，请稍后重试")
        val code = json.get("code")?.asInt ?: -1

        if (code != 0) {
            if (code in CAPTCHA_CODES) {
                val info = runBlockingFetchCaptcha()
                return if (info != null) {
                    LoginOutcome.NeedCaptcha(info, "人机验证未通过，请重新验证")
                } else {
                    LoginOutcome.Fail("人机验证未通过（$code），请稍后重试")
                }
            }
            return LoginOutcome.Fail(describeLoginCode(code, message(json)))
        }

        val data = runCatching { json.getAsJsonObject("data") }.getOrNull()
            ?: return LoginOutcome.Fail("登录缺少数据")
        val status = data.get("status")?.asInt ?: 0
        val url = data.get("url")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        val innerMessage = data.get("message")?.takeIf { !it.isJsonNull }?.asString.orEmpty()

        // status=2：本次登录环境存在风险，需手机号验证或绑定
        if (status == 2) {
            val tmpToken = queryOf(url, "tmp_token")
            val requestId = queryOf(url, "request_id")
            if (tmpToken.isNotBlank()) {
                return LoginOutcome.NeedRiskVerify(
                    tmpToken = tmpToken,
                    requestId = requestId,
                    hint = innerMessage.ifBlank { "本次登录环境存在风险，需使用手机号验证" }
                )
            }
            return LoginOutcome.Fail(innerMessage.ifBlank { "本次登录环境存在风险，请改用扫码登录" })
        }

        val cookies = collectCookies(response)
        if (url.isNotBlank()) cookies.putAll(parseCookiesFromUrl(url))
        if (cookies["SESSDATA"].isNullOrBlank()) {
            return LoginOutcome.Fail(innerMessage.ifBlank { "登录失败，未拿到凭证，请改用扫码登录" })
        }
        return LoginOutcome.Ok(cookies)
    }

    /** 在同步上下文里再取一次极验参数（handleLoginResponse 运行在 IO 线程）。 */
    private fun runBlockingFetchCaptcha(): CaptchaInfo? {
        val json = get("$PASSPORT/x/passport-login/captcha?source=main-fe-header&t=${System.currentTimeMillis()}")
        return parseCaptcha(json)
    }

    // ===== 网络 =====

    private fun get(url: String): JsonObject? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Referer", REFERER)
            .build()
        return runCatching {
            HttpClient.client.newCall(request).execute().use { response ->
                parseBody(response)
            }
        }.getOrNull()
    }

    private fun post(url: String, form: FormBody): Response? {
        val request = Request.Builder()
            .url(url)
            .post(form)
            .header("User-Agent", WEB_UA)
            .header("Referer", REFERER)
            .header("Origin", "https://www.bilibili.com")
            .build()
        return runCatching {
            HttpClient.client.newCall(request).execute()
        }.getOrNull()
    }

    private fun parseBody(response: Response): JsonObject? {
        val body = runCatching { response.body?.string() }.getOrNull().orEmpty()
        return runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
    }

    private fun message(json: JsonObject): String =
        json.get("message")?.takeIf { !it.isJsonNull }?.asString.orEmpty()

    private fun collectCookies(response: Response): MutableMap<String, String> {
        val cookies = mutableMapOf<String, String>()
        response.headers("Set-Cookie").forEach { raw ->
            val pair = raw.substringBefore(';')
            val idx = pair.indexOf('=')
            if (idx <= 0) return@forEach
            val name = pair.substring(0, idx).trim()
            val value = pair.substring(idx + 1).trim()
            if (name in COOKIE_KEYS && value.isNotEmpty()) cookies[name] = value
        }
        return cookies
    }

    private fun parseCookiesFromUrl(url: String): Map<String, String> {
        val cookies = mutableMapOf<String, String>()
        val query = runCatching { URI(url).rawQuery }.getOrNull().orEmpty()
        if (query.isBlank()) return cookies
        query.split("&").forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@forEach
            val name = pair.substring(0, idx)
            val value = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }
                .getOrDefault(pair.substring(idx + 1))
            if (name in COOKIE_KEYS) cookies[name] = value
        }
        return cookies
    }

    private fun queryOf(url: String, key: String): String {
        val query = runCatching { URI(url).rawQuery }.getOrNull().orEmpty()
        if (query.isBlank()) return ""
        return query.split("&").firstOrNull { it.startsWith("$key=") }
            ?.substringAfter("=")
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            .orEmpty()
    }

    // ===== RSA / 设备指纹 =====

    private fun fetchKey(): Pair<String, String> {
        val json = get("$PASSPORT/x/passport-login/web/key")
            ?: error("key 接口无数据")
        val data = json.getAsJsonObject("data") ?: error("key 接口无数据")
        return data.get("hash").asString to data.get("key").asString
    }

    private fun rsaEncrypt(raw: String, pem: String): String {
        val cleaned = pem
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\\n", "")
            .replace("\n", "")
            .replace("\r", "")
            .trim()
        val keyBytes = Base64.decode(cleaned, Base64.DEFAULT)
        val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
        val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(Cipher.ENCRYPT_MODE, publicKey)
        return Base64.encodeToString(cipher.doFinal(raw.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    /** 补 buvid3/buvid4，passport 没有指纹时会直接按风控处理。 */
    private fun ensureBuvid() {
        if (CookieManager.getCookie().contains("buvid3=")) return
        val request = Request.Builder()
            .url("https://api.bilibili.com/x/frontend/finger/spi")
            .build()
        val body = runCatching {
            HttpClient.client.newCall(request).execute().use { it.body?.string().orEmpty() }
        }.getOrNull().orEmpty()
        val data = runCatching {
            JsonParser.parseString(body).asJsonObject.getAsJsonObject("data")
        }.getOrNull() ?: return
        data.get("b_3")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            ?.let { CookieManager.putCookie("buvid3", it) }
        data.get("b_4")?.takeIf { !it.isJsonNull }?.asString?.takeIf { it.isNotBlank() }
            ?.let { CookieManager.putCookie("buvid4", it) }
    }

    // ===== 错误码 =====

    private val CAPTCHA_CODES = setOf(-105, -352, -412)

    private fun describeSendCode(code: Int, serverMessage: String): String = when (code) {
        1002 -> "手机号格式不正确"
        1003 -> "验证码已经发过了，直接填收到的验证码即可"
        1025 -> "该手机号有过永久封禁记录，无法登录"
        2400 -> "登录密钥已过期，请重新验证"
        2406 -> "极验校验失败（2406），请重新验证或稍后再试"
        86203 -> "该号码今天发送次数已达上限，明天再试"
        86204 -> "手机号格式不正确"
        86205 -> "验证码已失效，请重新获取"
        -105, -352 -> "需要先通过人机验证"
        -412 -> "请求被风控拦截，换个网络再试"
        -509 -> "请求过于频繁，请稍后再试"
        -111 -> "短信下发失败，请稍后重试"
        else -> serverMessage.takeIf { it.isNotBlank() && it != "0" } ?: "发送失败（错误码 $code）"
    }

    private fun describeLoginCode(code: Int, serverMessage: String): String = when (code) {
        -629, -626 -> "账号或密码错误"
        -653 -> "账号或密码不能为空"
        -662 -> "提交超时，请重试"
        -105 -> "人机验证未通过，请重新验证"
        -412 -> "请求被风控拦截，请稍后重试"
        -352 -> "触发风控校验，请重新验证"
        -509 -> "请求过于频繁，请稍后再试"
        -2100 -> "需要先验证手机号或邮箱"
        2400 -> "登录密钥已过期，请重试"
        2406 -> "极验服务异常，请重试"
        86000 -> "密码解密失败，请重试"
        86203, 86204 -> "验证码错误"
        86205 -> "验证码已失效，请重新获取"
        else -> serverMessage.takeIf { it.isNotBlank() && it != "0" } ?: "登录失败（错误码 $code）"
    }

    private val COOKIE_KEYS = setOf(
        "SESSDATA", "bili_jct", "DedeUserID", "DedeUserID__ckMd5", "sid", "buvid3"
    )
}
