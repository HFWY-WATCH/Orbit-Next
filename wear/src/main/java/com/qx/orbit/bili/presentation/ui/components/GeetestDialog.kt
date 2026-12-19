package com.qx.orbit.bili.presentation.ui.components

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.data.api.CaptchaInfo
import com.qx.orbit.bili.data.api.CaptchaResult
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close

/** 极验页面的入口地址。这个请求由 WebViewClient 自己拦截，不会真的发出去。 */
private const val GEETEST_ENTRY_URL = "https://www.bilibili.com/orbit_geetest_entry.html"

/**
 * 极验 v3 的验证面板是按桌面尺寸画的，宽度固定约 300 CSS px、高度约 240 CSS px。
 * 手表表盘边长只有 190dp 上下，1:1 显示会直接撑爆、四角被圆形表盘切掉。
 * 所以这里按「面板刚好放进可用区域」反算出缩放比，用户还能再手动微调。
 */
private const val GEETEST_PANEL_WIDTH_CSS = 230f
private const val MIN_ZOOM = 0.40f
private const val MAX_ZOOM = 1.10f
private const val ZOOM_STEP = 0.06f

/**
 * 人机验证（极验 v3）弹窗。
 *
 * B 站登录接口（密码 / 短信）每一次都要求带上极验结果，缺了就是 `-105 验证码错误`。
 * 极验的滑块是动态拼图，必须由它自己的 JS 渲染，所以这里只把「验证这一步」交给 WebView，
 * 登录、发码、结果处理全在原生侧，不跳浏览器、不打开 B 站网页。
 *
 * 参数来自 `GET /x/passport-login/captcha`（gt + challenge），
 * 通过后回传 `geetest_challenge / geetest_validate / geetest_seccode`。
 * 注意：B 站要求 seccode 形如 `xxx|jordan`，而极验 9.x 返回的只是纯 validate，
 * 所以这里统一把后缀补上（不补的话服务端一律回 -105 验证码错误）。
 *
 * 缩放用 CSS `zoom`，**不能用 viewport 的 `initial-scale`**：
 * 实测（400x400 视口、同一份页面）只要 `initial-scale != 1`，
 * 极验就直接走 `onError`、连按钮都不渲染——它对页面缩放比例有自己的校验。
 * 而 `zoom` 只缩 CSS 像素尺寸，`visualViewport.scale` 仍是 1，极验完全不敏感，
 * 实测面板从 348px 缩到 216px 且垂直居中准确、拖动正常。
 */
@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun GeetestDialog(
    captcha: CaptchaInfo,
    onSuccess: (CaptchaResult) -> Unit,
    onFailed: (String) -> Unit,
    onCancel: () -> Unit
) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val context = LocalContext.current
        val conf = LocalConfiguration.current
        val density = LocalDensity.current

        var webView by remember { mutableStateOf<WebView?>(null) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }

        // 卡片占表盘的 94%，圆屏上四角会被屏幕裁成圆弧，看起来就是一个圆形对话框
        val cardFraction = 0.94f
        val shortSideDp = minOf(conf.screenWidthDp, conf.screenHeightDp).toFloat()
        // 扣掉卡片左右内边距后，WebView 实际可用的宽度（单位 px）
        val contentPx = with(density) {
            (shortSideDp * cardFraction).dp.toPx() - 24.dp.toPx()
        }
        // 让验证面板刚好占到可用宽度的 96%
        val autoZoom = (contentPx * 0.96f / (GEETEST_PANEL_WIDTH_CSS * density.density))
            .coerceIn(MIN_ZOOM, MAX_ZOOM)

        var zoom by remember { mutableFloatStateOf(autoZoom) }

        // 部分 Wear 设备没有 WebView provider，创建会直接抛异常，提前兜住
        val webAvailable = remember {
            runCatching { WebView(context).also { it.destroy() } }.isSuccess
        }

        if (!webAvailable) {
            LaunchedEffect(Unit) {
                onFailed("当前设备缺少 WebView，无法显示人机验证，请改用扫码登录")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE6000000)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize(cardFraction)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    if (webAvailable) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.WHITE)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
                                        // 交给页面自己的 viewport meta 控制缩放，
                                        // 三者必须一起打开，否则 initial-scale 会被忽略。
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        builtInZoomControls = false
                                        displayZoomControls = false
                                        // 系统字号放大过的话会把极验的固定布局撑变形
                                        textZoom = 100
                                        mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                                        cacheMode = WebSettings.LOAD_NO_CACHE
                                        userAgentString =
                                            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 " +
                                                "(KHTML, like Gecko) Chrome/122.0.6261.95 Mobile Safari/537.36"
                                    }
                                    // 极验内部会用 console / alert 反馈错误，没有 WebChromeClient 时
                                    // 某些机型会直接中断脚本执行，导致面板空白。
                                    webChromeClient = android.webkit.WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        // 关键：不用 loadDataWithBaseURL。那种方式下页面是 data: 协议，
                                        // 极验内部靠 location.protocol 拼 fullpage 脚本地址，会拼成
                                        // data://static.geetest.com/... 直接加载失败，页面就永远空白。
                                        // 这里用一个假的 https://www.bilibili.com 地址，由自己拦截并返回 HTML，
                                        // 页面 origin / 协议都是真的 https，极验才会正常渲染。
                                        override fun shouldInterceptRequest(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): WebResourceResponse? {
                                            val url = request?.url?.toString().orEmpty()
                                            if (url.startsWith(GEETEST_ENTRY_URL)) {
                                                return WebResourceResponse(
                                                    "text/html",
                                                    "UTF-8",
                                                    buildGeetestHtml(captcha, zoom).byteInputStream()
                                                )
                                            }
                                            return super.shouldInterceptRequest(view, request)
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            loading = false
                                            // 首帧已经是缩放后的（缩放比写进了 viewport），
                                            // 这里再同步一次，覆盖用户加载过程中点过 +/- 的情况。
                                            view?.evaluateJavascript("OrbitZoom.set($zoom)", null)
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            errorResponse: WebResourceError?
                                        ) {
                                            super.onReceivedError(view, request, errorResponse)
                                            // 只有主文档失败才算致命
                                            if (request?.isForMainFrame == true) {
                                                loading = false
                                                error = "验证页面加载失败，请检查网络"
                                            }
                                        }
                                    }
                                    addJavascriptInterface(
                                        GeetestBridge(
                                            onResult = { result ->
                                                onSuccess(result.copy(token = captcha.token))
                                            },
                                            onFailed = { message ->
                                                error = message
                                                loading = false
                                            }
                                        ),
                                        "OrbitBridge"
                                    )
                                    loadUrl(GEETEST_ENTRY_URL)
                                    webView = this
                                    // 下一帧再套用一次，避开「刚 loadUrl 还没导航」的空窗
                                    post { evaluateJavascript("OrbitZoom.set($zoom)", null) }
                                }
                            }
                        )
                    }

                    if (loading && error == null) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            WearLoadingIndicator(size = 22.dp, color = Color(0xFF00AEEC))
                            Text(
                                text = "正在加载人机验证…",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF666666),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }

                    error?.let { message ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF333333),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                            )
                        }
                    }
                }

                // 底部工具条：缩小 / 当前比例 / 放大 / 关闭
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(Color(0xFFF3F4F6)),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZoomButton(
                        enabled = zoom > MIN_ZOOM + 0.001f,
                        onClick = {
                            zoom = (zoom - ZOOM_STEP).coerceAtLeast(MIN_ZOOM)
                            webView?.evaluateJavascript("OrbitZoom.set($zoom)", null)
                        }
                    ) {
                        Text(
                            text = "−",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF555555)
                        )
                    }
                    Text(
                        text = "${(zoom * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF666666),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(40.dp)
                    )
                    ZoomButton(
                        enabled = zoom < MAX_ZOOM - 0.001f,
                        onClick = {
                            zoom = (zoom + ZOOM_STEP).coerceAtMost(MAX_ZOOM)
                            webView?.evaluateJavascript("OrbitZoom.set($zoom)", null)
                        }
                    ) {
                        Text(
                            text = "+",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF555555)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    ZoomButton(onClick = onCancel) {
                        Icon(
                            imageVector = MiuixIcons.Regular.Close,
                            contentDescription = "取消验证",
                            tint = Color(0xFF555555),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 用户点了 +/- 后要立刻生效；加载中的点击在 onPageFinished 里补一次
        LaunchedEffect(zoom, webView) {
            webView?.evaluateJavascript("OrbitZoom.set($zoom)", null)
        }

        DisposableEffect(Unit) {
            onDispose {
                runCatching {
                    webView?.apply {
                        stopLoading()
                        loadUrl("about:blank")
                        destroy()
                    }
                }
                webView = null
            }
        }
    }
}

/** 底部工具条上的小圆钮。Wear 默认 IconButton 有 48dp 触摸区，这里塞不下。 */
@Composable
private fun ZoomButton(
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(32.dp)
    ) {
        content()
    }
}

/** JS 与原生之间的桥：只回传三个字符串，不做任何其它事情。 */
private class GeetestBridge(
    private val onResult: (CaptchaResult) -> Unit,
    private val onFailed: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onSuccess(challenge: String, validate: String, seccode: String) {
        if (validate.isBlank()) return
        // B 站要 seccode = validate + "|jordan"，极验 9.x 不再自带后缀
        val sec = when {
            seccode.isBlank() -> "$validate|jordan"
            seccode.contains("|") -> seccode
            else -> "$seccode|jordan"
        }
        main.post { onResult(CaptchaResult(challenge, validate, sec)) }
    }

    @JavascriptInterface
    fun onError(message: String) {
        main.post { onFailed(message.ifBlank { "人机验证失败，请重试" }) }
    }
}

/**
 * 极验 v3 初始化页面。
 *
 * gt / challenge 都是十六进制串，直接拼进 JS 是安全的。
 *
 * ⚠️ `product` 必须是 `float`（或 `popup`）。之前用的是 `bind`，而 bind 是
 * 「绑定到你自己按钮」的模式——`appendTo()` 只会创建一个隐藏的悬浮面板，
 * **不会往容器里插入任何可见元素**，表现就是弹窗一片空白、什么都不显示。
 * float 模式会自己渲染一行「点击按钮进行验证」，点开就是验证面板。
 *
 * @param zoom 初始缩放比，直接写进 viewport 的 `initial-scale`，
 *             这样第一帧就是缩小后的，不会先闪一下大尺寸再缩。
 */
private fun buildGeetestHtml(captcha: CaptchaInfo, zoom: Float): String = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<style>
  html, body { margin:0; padding:0; height:100%; background:#ffffff; }
  #wrap { display:flex; align-items:center; justify-content:center; height:100%; padding:0 2px; box-sizing:border-box; }
  #captcha { width:100%; min-height:40px; }
  /* 极验面板偶尔会比容器宽一点点，兜一层，避免出现横向滚动条 */
  .geetest_panel, .geetest_window { max-width:100% !important; }
</style>
<script src="https://static.geetest.com/static/js/gt.0.4.9.js"></script>
</head>
<body>
<div id="wrap"><div id="captcha"></div></div>
<script>
// 缩放走 viewport 的 initial-scale：浏览器内核整体缩放，
// 极验自己量到的 innerWidth 同步变化，拖动轨迹和居中计算都不会错位。
window.OrbitZoom = {
  set: function (k) {
    k = Number(k) || 1;
    if (k < 0.4) k = 0.4;
    if (k > 1.2) k = 1.2;
    if (window.__orbitZoom === k) return;
    window.__orbitZoom = k;
    var de = document.documentElement;
    // 特性检测：支持 zoom 就用 zoom（只改 CSS 像素尺寸，极验完全无感）
    if ('zoom' in de.style) {
      de.style.zoom = k;
      return;
    }
    // 极个别老内核不支持 zoom，退回 transform。
    // transform 会改变 fixed 元素的包含块，面板可能偏一点，但总比撑爆强。
    de.style.transform = 'scale(' + k + ')';
    de.style.transformOrigin = '0 0';
    de.style.width = (100 / k) + '%';
    de.style.height = (100 / k) + '%';
  }
};

(function () {
  var started = false;
  var ready = false;
  function fail(msg) { try { OrbitBridge.onError(msg); } catch (e) {} }

  function start() {
    if (started) return;
    if (typeof initGeetest !== 'function') {
      fail('验证组件加载失败，请检查网络后重试');
      return;
    }
    started = true;
    initGeetest({
      gt: '${captcha.gt}',
      challenge: '${captcha.challenge}',
      offline: false,
      new_captcha: true,
      product: 'float',
      width: '100%',
      lang: 'zh-cn'
    }, function (obj) {
      ready = true;
      obj.appendTo('#captcha');
      obj.onSuccess(function () {
        var result = obj.getValidate();
        if (result && result.geetest_validate) {
          OrbitBridge.onSuccess(result.geetest_challenge, result.geetest_validate, result.geetest_seccode);
        } else {
          fail('未取到验证结果，请重试');
        }
      });
      obj.onError(function (err) {
        fail('验证失败：' + ((err && err.msg) ? err.msg : '请重试'));
      });
    });
  }

  window.addEventListener('load', start);
  setTimeout(function () { if (!started) start(); }, 1200);

  // 兜底自检：如果 6 秒后页面上仍然没有任何可见控件，说明渲染真的失败了，
  // 直接把原因抛给原生侧，别再让用户对着白屏干等。
  setTimeout(function () {
    if (!ready) {
      fail('验证组件未能初始化（可能被网络拦截），请换网络重试，或改用扫码登录');
      return;
    }
    var btn = document.querySelector('.geetest_btn');
    if (btn) {
      var r = btn.getBoundingClientRect();
      if (r.width < 4 || r.height < 4) {
        fail('验证控件渲染异常，请改用扫码登录');
      }
    }
  }, 6000);
})();
// 首帧就把缩放套上，避免先按 1:1 渲染一下再缩小
window.OrbitZoom.set(${"%.3f".format(zoom)});
</script>
</body>
</html>
""".trimIndent()
