package com.qx.orbit.bili.presentation.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import com.qx.orbit.bili.presentation.miuix.CompactButton
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.R
import com.qx.orbit.bili.presentation.theme.OrbitTheme
import com.qx.orbit.bili.util.CrashHandler
import kotlinx.coroutines.delay

/**
 * 崩溃报告页，跑在 `:crash` 独立进程里。
 *
 * 按 Wear Compose Material 3（Expressive）重排：
 * - 顶部只留一颗错误色圆点 + 「应用崩溃了」，第二行是复制状态与版本号；
 * - 中间卡片：标题行是异常类名与消息，下面用等宽小字滚动显示完整报告，
 *   长按卡片整段复制，未滚到底时底部有一层渐隐提示还有内容；
 * - 底部两颗 CompactButton：「复制」用中性容器色，「重启」用 primaryContainer，
 *   和全应用 EdgeButton 的配色一致，不再是一整条被圆屏裁掉的亮粉色长条。
 */
class CrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val report = intent.getStringExtra(CrashHandler.EXTRA_REPORT)
            ?.takeIf { it.isNotBlank() }
            ?: CrashHandler.readLastReport(this)
            ?: "没有拿到崩溃信息。"

        setContent {
            OrbitTheme {
                CrashScreen(
                    report = report,
                    onRestart = { restartApp() }
                )
            }
        }
    }

    /** 重新拉起主界面；随后结束当前崩溃进程。 */
    private fun restartApp() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        if (launch != null) {
            runCatching { startActivity(launch) }
        }
        finish()
        Process.killProcess(Process.myPid())
    }
}

@Composable
private fun CrashScreen(
    report: String,
    onRestart: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val version = stringResource(R.string.app_version)
    val headline = remember(report) { crashHeadline(report) }
    val scrollState = rememberScrollState()

    var copied by remember { mutableStateOf(false) }
    var restarting by remember { mutableStateOf(false) }

    // 留一点时间把「重启中」画出来，再真正拉起主界面
    LaunchedEffect(restarting) {
        if (restarting) {
            delay(180)
            onRestart()
        }
    }

    val statusColor by animateColorAsState(
        targetValue = if (copied) scheme.primary else scheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "crashStatusColor"
    )

    val copyReport = {
        copyToClipboard(context, report)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        copied = true
    }

    MiuixScaffold(
        // 崩溃页不显示时间，把顶部空间留给报告本身
        timeText = {}
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(scheme.error)
                )
                Text(
                    text = "应用崩溃了",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.error,
                    maxLines = 1
                )
            }
            Text(
                text = if (copied) "已复制到剪贴板" else "长按卡片复制 · v$version",
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            Card(
                onClick = {},
                onLongClick = copyReport,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh),
                contentPadding = PaddingValues(0.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp)
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.outlineVariant)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = report,
                            style = MaterialTheme.typography.bodyExtraSmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            color = scheme.onSurface,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(scrollState)
                                .padding(start = 10.dp, end = 8.dp, bottom = 8.dp)
                        )
                        if (scrollState.canScrollForward) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, scheme.surfaceContainerHigh)
                                        )
                                    )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                CompactButton(
                    onClick = copyReport,
                    enabled = !restarting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.surfaceContainerHigh,
                        contentColor = if (copied) scheme.primary else scheme.onSurface
                    )
                ) {
                    Text(
                        text = if (copied) "已复制" else "复制",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                CompactButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        restarting = true
                    },
                    enabled = !restarting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primaryContainer,
                        contentColor = scheme.onPrimaryContainer
                    )
                ) {
                    Text(
                        text = if (restarting) "重启中" else "重启",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

/**
 * 从报告里挑一行当标题：优先堆栈首行（异常类名 + 消息），退回首行非空文本。
 * 例：`java.lang.NullPointerException: Attempt to ...` -> `NullPointerException: Attempt to ...`
 */
private fun crashHeadline(report: String): String {
    val lines = report.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    val stackLine = lines.firstOrNull { line ->
        line.startsWith("Caused by") || line.contains("Exception") || line.contains("Error")
    } ?: lines.firstOrNull() ?: return "未知错误"

    val head = stackLine.removePrefix("Caused by: ").substringBefore(": at ")
    val looksLikeThrowable = head.contains("Exception") || head.contains("Error")
    val className = if (looksLikeThrowable) head.substringBefore(':').substringAfterLast('.') else head
    val message = head.substringAfter(':', "").trim()
    return if (message.isEmpty()) className else "$className: $message"
}

private fun copyToClipboard(context: Context, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText("崩溃报告", text))
}
