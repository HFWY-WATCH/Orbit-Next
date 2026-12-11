package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme

import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.LoginPager
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.ThemePresets
import kotlinx.coroutines.delay

/**
 * 首次启动引导。
 *
 * 五步：
 *   0. 欢迎使用 Orbit-Next —— 标题在上、圆形应用图标居中、底部标准 EdgeButton「开始」
 *   1. 登录 —— 复用登录页那三页（扫码 / 手机号 / Cookie），底下给一个「不登录，继续」
 *   2. 用户协议 —— 正文懒加载，底部 EdgeButton 停 10 秒后可点
 *   3. 声明 —— GPL-3.0 开源 + AI 辅助制作，底部 EdgeButton 停 3 秒后可点
 *   4. 选择主题色 —— 八个预设，选完点底部 EdgeButton「开始」进主界面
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
                3 -> StatementStep(onNext = { step = 4 })
                else -> ThemeStep(onFinished = onFinished)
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

/* ---------------- 第 4 步：选择主题色 ---------------- */

@Composable
private fun ThemeStep(onFinished: () -> Unit) {
    val context = LocalContext.current
    var selectedId by remember { mutableStateOf(AppConfig.themePreset) }
    val spec = rememberTransformationSpec()
    // 圆屏才需要额外的水平收缩：色块行贴边时按弧度内收
    val isRound = LocalScreenRound.current

    EdgeButtonScrollPage(
        buttonText = "开始",
        onButtonClick = onFinished
    ) {
        // 标题不再走 OnboardingHeader：那一版挂了 transformedHeight，
        // 而 EdgeButton 的高度随滚动位置变化，两者在圆屏上会算出重叠区域 ——
        // 「选择主题色」的副标题会被按钮压住，这就是一直没修掉的穿模。
        // 这里改成不参与形变的普通 item，同时把整页内容压到可视区内，
        // 让第二排色块与底部按钮之间始终留出安全距离。
        item(key = "theme-title") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "选择主题色",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "之后可在「设置 → 主题取色」随时更换",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        // 两排色块 = 两个独立 item，各自按圆屏弧度缩放。
        // 之前八颗全塞在同一个 item 里且没挂 transformedHeight，
        // 滚到上下边缘时不跟着缩，直接被圆形屏幕切掉。
        val rows = ThemePresets.list.chunked(4)
        rows.forEachIndexed { rowIndex, rowItems ->
            item(key = "theme-row-$rowIndex") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 4.dp,
                            end = 4.dp,
                            top = 2.dp,
                            // 最后一排下方留 18dp：滚到底时这一间距仍然存在，
                            // 色块名字不会贴到 EdgeButton 上。
                            bottom = if (rowIndex == rows.lastIndex) 18.dp else 2.dp
                        )
                        .adaptiveTransformedHeight(this, spec),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEach { preset ->
                        val isSelected = selectedId == preset.id
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(
                                        if (preset.seed == 0) MaterialTheme.colorScheme.primary
                                        else Color(preset.seed),
                                        CircleShape
                                    )
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedId = preset.id
                                        AppConfig.saveTheme(context, preset.id, preset.seed)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (preset.seed == 0) MaterialTheme.colorScheme.onPrimary
                                        else Color.White
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    repeat(4 - rowItems.size) { Spacer(Modifier.width(34.dp)) }
                }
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
