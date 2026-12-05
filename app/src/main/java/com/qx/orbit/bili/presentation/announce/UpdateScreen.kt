package com.qx.orbit.bili.presentation.announce

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.BuildConfig
import com.qx.orbit.bili.data.announce.GitHubRelease
import com.qx.orbit.bili.data.announce.UpdateApi
import com.qx.orbit.bili.presentation.settings.SettingIconBadge
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.AppConfig

/**
 * 检查更新页面：GitHub Releases 取版本 → 选镜像（带测速）→ 弹窗下载 → 应用内安装。
 *
 * 发现新版本时不直接开下，而是先把几个下载镜像摆出来：每个镜像前面点一下，
 * 就会以 Wear M3 弹窗的形式开始下载，弹窗中间是波浪形进度环，
 * 下方「暂停 / 安装」两个按钮 —— 安装要等下载完才出现。
 */
@Composable
fun UpdateScreen(
    viewModel: UpdateViewModel,
    autoCheck: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) {
        if (autoCheck && state.phase == UpdatePhase.IDLE) viewModel.check()
    }

    // 下载中/暂停/完成都用同一个弹窗，盖在列表上
    if (state.downloading) {
        DownloadDialog(
            state = state,
            onPause = { viewModel.pauseDownload(context) },
            onResume = { viewModel.resumeDownload(context) },
            onInstall = { viewModel.install(context) },
            onCancel = { viewModel.cancelDownload(context) }
        )
    }

    val listState = rememberTransformingLazyColumnState()

    ScreenScaffold(scrollState = listState, timeText = { WysTimeText() }, modifier = Modifier.fillMaxSize()) { contentPadding ->
        // 圆屏必须逐项声明「高度按弧度缩放」，否则滚到上下边缘的项不会被压扁，
        // 而是直接被屏幕切掉。
        val spec = rememberTransformationSpec()
        val isRound = LocalScreenRound.current

        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null,
        ) {
            item {
                ListHeader(
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                    transformation = if (isRound) SurfaceTransformation(spec) else null
                ) {
                    Text("检查更新", color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "当前版本 ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "versionCode ${BuildConfig.VERSION_CODE} · ${UpdateViewModel.deviceLabel()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (state.phase) {
                UpdatePhase.IDLE, UpdatePhase.CHECKING -> item {
                    Card(
                        onClick = { },
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                        transformation = if (isRound) SurfaceTransformation(spec) else null,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            WearLoadingIndicator(size = 52.dp, strokeWidth = 4.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (state.phase == UpdatePhase.CHECKING) "正在检查更新…" else "准备检查更新…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                UpdatePhase.UP_TO_DATE -> item {
                    Card(
                        onClick = { },
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                        transformation = if (isRound) SurfaceTransformation(spec) else null,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("已是最新版本", style = MaterialTheme.typography.titleSmall)
                            state.info?.versionName?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    "远端 $it (${state.info?.versionCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            CheckStamp(state = state)
                        }
                    }
                }

                UpdatePhase.AVAILABLE -> {
                    val info = state.info
                    if (info != null) {
                        item {
                            Card(
                                onClick = { },
                                modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                                transformation = if (isRound) SurfaceTransformation(spec) else null,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "发现新版本 ${info.versionName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "versionCode ${info.versionCode} · ${UpdateApi.formatSize(info.apkSize)} · ${info.abi}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    if (info.publishedAt.isNotBlank()) {
                                        Text(
                                            text = "发布于 ${info.publishedAt}",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    Text(
                                        text = "检测 ${formatStamp(state.checkedAt)} · ${state.source}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }

            item {
                // 这一条也必须有 transformation：只挂 transformedHeight 只改高度，
                // 圆屏左右两端不会被收进去，滚到边缘照样出界。
                Box(
                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "选择下载镜像",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

                        if (state.probing && state.mirrors.isEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WearLoadingIndicator(size = 18.dp, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "正在给镜像测速…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // 下载入口在检查到新版本时就算好了（官方 / 两个反代 / Gitee），
                        // 这里按同一顺序铺出来，测速结果按 host 对上号。
                        val entries = state.entries
                        val latencyByHost = state.mirrors.associateBy { it.host }
                        items(entries.size) { index ->
                            val entry = entries[index]
                            MirrorRow(
                                mirror = latencyByHost[entry.host]
                                    ?: GitHubRelease.MirrorLatency(entry.host, 0L),
                                transformation = if (isRound) SurfaceTransformation(spec) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, spec),
                                onClick = { viewModel.download(context, entry.host) }
                            )
                        }

                        if (info.changelog.isNotBlank()) {
                            item {
                                Column(
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "更新内容",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            item {
                                // 更新日志装进 Card：文字直接挂在列表项上时，
                                // 圆屏左右边缘没有 surface 兜着，滚起来会被切掉半行。
                                Card(
                                    onClick = { },
                                    modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                                    transformation = if (isRound) SurfaceTransformation(spec) else null,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                                    )
                                ) {
                                    Text(
                                        text = info.changelog,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // 下载相关状态都由弹窗承担，列表这边不用再画东西
                UpdatePhase.DOWNLOADING, UpdatePhase.PAUSED, UpdatePhase.READY -> Unit

                UpdatePhase.INSTALLING -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "已调起安装器，按提示完成更新",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                UpdatePhase.FAILED -> item {
                    Column(
                        Modifier.fillMaxWidth().adaptiveTransformedHeight(this, spec),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = state.message ?: "检查更新失败",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        CheckStamp(state = state)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { viewModel.check() },
                            modifier = Modifier.fillMaxWidth(),
                            icon = { Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("重新检查") }
                        )
                    }
                }
            }

            item {
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .adaptiveTransformedHeight(this, spec)
                )
            }
        }
    }
}

/**
 * 单个镜像条目：名称 + 颜色圆点（绿=快，红=慢）+ 延迟数值。
 *
 * 绿 / 红的判定线是 500ms，用户一眼就能挑一个快的。
 */
@Composable
private fun MirrorRow(
    mirror: GitHubRelease.MirrorLatency,
    transformation: SurfaceTransformation?,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val hasResult = mirror.latencyMs > 0
    val dotColor = when {
        !hasResult -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        mirror.isFast -> Color(0xFF4CAF50)
        else -> Color(0xFFE53935)
    }
    val latencyText = when {
        !hasResult -> "未测速"
        mirror.latencyMs < 0 -> "不可用"
        else -> "${mirror.latencyMs} ms"
    }
    val latencyColor = when {
        !hasResult -> MaterialTheme.colorScheme.onSurfaceVariant
        mirror.latencyMs < 0 -> Color(0xFFE53935)
        mirror.isFast -> Color(0xFF4CAF50)
        else -> Color(0xFFE53935)
    }

    Button(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        icon = { Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp)) },
        label = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = mirror.host,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        },
        secondaryLabel = {
            Text(
                text = latencyText,
                style = MaterialTheme.typography.labelSmall,
                color = latencyColor,
                maxLines = 1
            )
        }
    )
}

/**
 * 下载弹窗：中间波浪形进度环，下方「暂停 / 安装」。
 *
 * 安装按钮只在 [UpdatePhase.READY] 时出现，下载中和暂停时都只有暂停/继续。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadDialog(
    state: UpdateUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit
) {
    val isReady = state.phase == UpdatePhase.READY
    val isPaused = state.phase == UpdatePhase.PAUSED
    val scheme = MaterialTheme.colorScheme

    // 长连接回调的进度跳得粗，做个平滑过渡，环不会一格一格顿
    val animatedProgress by animateFloatAsState(
        targetValue = if (isReady) 1f else state.progress,
        animationSpec = tween(durationMillis = 300),
        label = "wavyProgress"
    )

    // 完成之后不再给「取消」，只留「安装」；下载中/暂停时给「暂停|继续」+「取消」
    val dismissSlot: @Composable RowScope.() -> Unit = if (isReady) {
        { }
    } else {
        {
            Button(
                onClick = onCancel,
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.surfaceContainer,
                    contentColor = scheme.onSurface
                ),
                label = { Text("取消") }
            )
        }
    }

    AlertDialog(
        visible = true,
        onDismissRequest = { /* 下载中不允许点外面关掉 */ },
        title = {
            Text(
                text = when {
                    isReady -> "下载完成"
                    isPaused -> "已暂停"
                    else -> "正在下载"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 波浪进度环：不是空心细圆环，而是带波形起伏、随进度逐渐收拢的实心带
                CircularWavyProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(56.dp),
                    color = scheme.primary,
                    trackColor = scheme.primary.copy(alpha = 0.24f)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${(animatedProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary
                )
                Text(
                    text = "${UpdateApi.formatSize(state.downloaded)} / ${UpdateApi.formatSize(state.total)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        },
        confirmButton = {
            when {
                isReady -> Button(
                    onClick = onInstall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    ),
                    icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("安装") }
                )
                isPaused -> Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.primary,
                        contentColor = scheme.onPrimary
                    ),
                    label = { Text("继续") }
                )
                else -> Button(
                    onClick = onPause,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer
                    ),
                    label = { Text("暂停") }
                )
            }
        },
        dismissButton = dismissSlot
    )
}

/** 一行小字：这次检查的时间与数据来源，用来区分「真的没有新版」和「没读到新数据」。 */
@Composable
private fun CheckStamp(state: UpdateUiState) {
    if (state.checkedAt <= 0L) return
    Text(
        text = "检测 ${formatStamp(state.checkedAt)}" + if (state.source.isNotBlank()) " · ${state.source}" else "",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    )
}

private fun formatStamp(millis: Long): String {
    if (millis <= 0L) return "--"
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = millis }
    return "%02d:%02d:%02d".format(
        cal.get(java.util.Calendar.HOUR_OF_DAY),
        cal.get(java.util.Calendar.MINUTE),
        cal.get(java.util.Calendar.SECOND)
    )
}

/** 供关于页复用的「检查更新」按钮。图标跟随「设置项图标」开关，带圆形底座跟设置条目一致。 */
@Composable
fun CheckUpdateButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    showIcon: Boolean = AppConfig.settingsIconsEnabled
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        transformation = transformation,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        icon = {
            if (showIcon) {
                // 用官方 SystemUpdate，跟自己画的矢量比线条更规整，也和设置里其它图标同一套观感
                SettingIconBadge(
                    imageVector = Icons.Default.SystemUpdate,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        label = { Text("检查更新") },
        secondaryLabel = {
            Text(
                text = "${BuildConfig.VERSION_NAME} · ${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.labelSmall
            )
        }
    )
}
