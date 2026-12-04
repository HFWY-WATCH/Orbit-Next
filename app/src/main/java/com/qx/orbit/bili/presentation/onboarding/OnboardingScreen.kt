package com.qx.orbit.bili.presentation.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.LoginPager
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.ThemePresets
import kotlinx.coroutines.delay

/**
 * 首次启动引导。
 *
 * 五步：
 *   0. 欢迎使用 Orbit-Next —— 官方 FilledIconButton（52dp 圆形），点击立即进入
 *   1. 登录 —— 复用登录页那三页（扫码 / 手机号 / Cookie），底下给一个「不登录，继续」
 *   2. 用户协议 —— 正文懒加载，底部 EdgeButton 停 10 秒后可点
 *   3. 声明 —— GPL-3.0 开源 + AI 辅助制作，底部 EdgeButton 停 3 秒后可点
 *   4. 选择主题色 —— 八个预设，选完点底部 EdgeButton「开始」进主界面
 *
 * 按钮一律用官方 EdgeButton：钉在屏幕底部那条弧上，上下滚动时随弧度拉伸，
 * 不自己量尺寸、拼形状。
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

        // 换页淡入 + 轻微上浮。key 变化即重启动画，避免内容直接硬切
        key(step) {
            val appear = remember { Animatable(0f) }
            LaunchedEffect(step) {
                appear.animateTo(1f, tween(durationMillis = 380))
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = appear.value
                        translationY = (1f - appear.value) * 22f
                    }
            ) {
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
}

/* ---------------- 第 0 步：欢迎 ---------------- */

@Composable
private fun WelcomeStep(onNext: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "欢迎使用",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Orbit-Next",
            fontSize = 24.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))

        // 官方 FilledIconButton：52dp 圆形容器，不自己定尺寸
        FilledIconButton(
            onClick = onNext,
            colors = IconButtonDefaults.filledIconButtonColors()
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "开始",
                modifier = Modifier.size(IconButtonDefaults.DefaultIconSize),
                tint = MaterialTheme.colorScheme.onPrimary
            )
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

    EdgeButtonScrollPage(
        buttonText = "开始",
        onButtonClick = onFinished
    ) {
        item {
            OnboardingHeader(title = "选择主题色", subtitle = "之后可在「设置 → 主题取色」随时更换")
        }
        item {
            // 八个预设两排铺满，点一下立即生效；引导里不搞 RGB 滑块
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemePresets.list.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
