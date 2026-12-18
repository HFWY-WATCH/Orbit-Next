package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.MaterialTheme

import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.LoginPager
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import kotlinx.coroutines.delay

/**
 * 首次启动引导。
 *
 * 四步（配色统一由 miuix-wear 色板决定，不再让用户在引导里选主题色）：
 *   0. 欢迎使用 Orbit-Next —— 标题在上、圆形应用图标居中、底部标准 EdgeButton「开始」
 *   1. 登录 —— 复用登录页那三页（扫码 / 手机号 / Cookie），底下给一个「不登录，继续」
 *   2. 用户协议 —— 正文懒加载，底部 EdgeButton 停 10 秒后可点
 *   3. 声明 —— GPL-3.0 开源 + AI 辅助制作，底部 EdgeButton 停 3 秒后可点，点完直接进主界面
 *
 * 按钮一律用官方 EdgeButton：钉在屏幕底部那条弧上，上下滚动时随弧度拉伸，
 * 不自己量尺寸、拼形状。正文都走 EdgeButtonScrollPage，
 * 由 ScreenScaffold 统一分配内容与按钮的空间，避免两者在圆屏上重叠。
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 顶栏时间，跟应用其它页保持一致。登录页整屏是黑的，就不要再叠一行时间了。
        if (step != 1) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                WysTimeText()
            }
        }

        // 换页**不做整页动画**。
        // 之前套了 graphicsLayer（alpha + translationY）做淡入上浮，结果整页被提成独立图层：
        // 圆屏上 EdgeButton 和正文的形变落在不同图层里各自合成，滚动时互相穿透，
        // 内容看着像从按钮底下穿过去。截图上「开始」按钮压住选色块就是这么来的。
        // 图层混合是硬件合成的既成事实，调数值解决不了，只能不要这层。
        key(step) {
            when (step) {
                0 -> WelcomeStep(onNext = { step = 1 })
                1 -> LoginStep(onDone = { step = 2 })
                2 -> AgreementStep(onNext = { step = 3 })
                3 -> StatementStep(onNext = onFinished)
            }
        }
    }
}

/* ---------------- 第 1 步：登录（可跳过） ---------------- */

@Composable
private fun LoginStep(onDone: () -> Unit) {
    // 登录成功和「不登录，继续」都走同一个出口
    LoginPager(
        onLoginSuccess = onDone,
        onSkip = onDone
    )
}

/* ---------------- 第 2 步：用户协议（10 秒） ---------------- */

@Composable
private fun AgreementStep(onNext: () -> Unit) {
    val context = LocalContext.current
    val agreement = remember { readAsset(context, "USER_AGREEMENT.txt") }
    val paragraphs = remember(agreement) { splitParagraphs(agreement) }

    val remain = countdownSeconds(10)
    val enabled = remain <= 0

    EdgeButtonScrollPage(
        buttonText = if (enabled) "我已阅读并同意" else "$remain 秒后可继续",
        buttonEnabled = enabled,
        onButtonClick = onNext
    ) {
        item { OnboardingHeader(title = "Orbit-Next 用户协议", subtitle = "请仔细阅读以下内容") }
        items(paragraphs.size) { index -> OnboardingParagraph(paragraphs[index]) }
    }
}

/* ---------------- 第 3 步：声明（GPL-3.0 + AI，3 秒） ---------------- */

@Composable
private fun StatementStep(onNext: () -> Unit) {
    val remain = countdownSeconds(3)
    val enabled = remain <= 0

    EdgeButtonScrollPage(
        buttonText = if (enabled) "我已了解" else "$remain 秒后可继续",
        buttonEnabled = enabled,
        onButtonClick = onNext
    ) {
        item {
            // 不要用 fillMaxSize：LazyColumn 的 item 里它会按整屏高度撑开，
            // 内容就顶到 EdgeButton 底下去了。声明只有两行，用固定留白居中即可。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // 两行声明，各自居中
                Text(
                    text = "本项目使用 GPL-3.0 协议开源",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "本项目为 AI 辅助制作，无法保证质量",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/* ---------------- 公共小件 ---------------- */

/**
 * 倒计时。[totalSeconds] 秒内返回剩余秒数，归零后一直是 0。
 *
 * 按真实时间推进而不是累加、每次重组 delay 一次 —— 屏幕熄灭或 recomposition
 * 丢帧也不会少走秒。200ms 轮询，秒数跳变看着干脆。
 */
@Composable
private fun countdownSeconds(totalSeconds: Int): Int {
    var remain by remember(totalSeconds) { mutableIntStateOf(totalSeconds) }
    LaunchedEffect(totalSeconds) {
        if (totalSeconds <= 0) {
            remain = 0
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (true) {
            val elapsed = (System.currentTimeMillis() - start) / 1000
            val left = totalSeconds - elapsed.toInt()
            remain = if (left > 0) left else 0
            if (remain <= 0) break
            delay(200)
        }
    }
    return remain
}

/** 从 assets 读文本；读不到时给一句占位，绝不让引导页崩掉。 */
private fun readAsset(context: android.content.Context, name: String): String = try {
    context.assets.open(name).bufferedReader().use { it.readText() }
} catch (e: Exception) {
    "内容加载失败：${e.message}"
}
