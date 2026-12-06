package com.qx.orbit.bili.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 风控（risk control）统一捕获。
 *
 * B 站的风控不是一个统一异常，而是一段 JSON 里换了个 code：
 *  - `-352` 校验失败，请升级客户端后重试（最常见，多半是接口被限流/被判定异常）
 *  - `-412` 请求被拦截
 *  - `-401` 未登录 / 登录失效
 *
 * 以前这些码被各个 Api 当成普通的「返回空列表」吞掉了 —— 用户看到的是
 * 一片空白或者一直转圈，根本不知道是账号被风控了。这里在 OkHttp 层统一扫一遍，
 * 命中就往 [events] 里丢一条，由主界面统一弹一次提示。
 *
 * 只读响应体的一小段前缀做判断，不消费 body（peekBody），不影响后续解析。
 */
object RiskControlWatcher {
    private val _events = MutableStateFlow<String?>(null)

    /** 最近一次风控提示文案；读到后调 [consume] 清掉，避免重复弹。 */
    val events: StateFlow<String?> = _events.asStateFlow()

    fun consume() {
        _events.value = null
    }

    internal fun report(message: String) {
        // 同样的提示不覆盖，防止并发请求连弹好几次
        if (_events.value == message) return
        _events.value = message
    }

    /** code -> 用户能看懂的一句话。 */
    internal fun messageFor(code: Int): String? = when (code) {
        -352 -> "当前账号已触发平台风控（-352），请稍后重试或更换网络环境"
        -412 -> "当前请求被平台拦截（-412），请稍后重试"
        -401 -> "登录状态已失效，请重新登录"
        else -> null
    }
}

/** 挂在 HttpClient 上的响应拦截器：扫一段 body 前缀看有没有风控 code。 */
class RiskControlInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        // 只关心 JSON 响应；图片、视频流这些直接放过
        val contentType = response.header("Content-Type").orEmpty()
        if (!contentType.contains("json", ignoreCase = true)) return response
        runCatching {
            val peek = response.peekBody(512).string()
            val code = CODE_REGEX.find(peek)?.groupValues?.getOrNull(1)?.toIntOrNull()
            code?.let { RiskControlWatcher.messageFor(it)?.let(RiskControlWatcher::report) }
        }
        return response
    }

    private companion object {
        /** 只匹配最外层开头的 code，避免误伤 data 里嵌套的同名字段。 */
        val CODE_REGEX = Regex("""^\s*\{\s*"code"\s*:\s*(-?\d+)""")
    }
}
