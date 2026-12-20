package com.qx.orbit.bili.presentation.announce

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.AlertDialog
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Card
import com.qx.orbit.bili.presentation.miuix.CircularProgressIndicator
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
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
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Update

/**
 * 检查更新页面：Gitee / GitHub 取版本 → 选下载来源 → 弹窗下载 → 应用内安装。
 *
 * 发现新版本时不直接开下，而是先摆出两个来源（Gitee、GitHub），点哪条就从哪条下，
 * 下载以 Wear M3 弹窗的形式进行，中间是波浪形进度环，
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

    MiuixScaffold(scrollState = listState, timeText = { WysTimeText() }, modifier = Modifier.fillMaxSize()) { contentPadding ->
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
                    Text("检查更新", color = MaterialTheme.colorScheme.onSurface)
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
                            WearLoadingIndicator(size = 48.dp, contained = true)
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
                    // 版本信息统一放在卡片里逐行居中，避免和上面的标题挤在一起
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
                            Text("已是最新版本", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "当前 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            state.info?.versionName?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = "远端 $it (${state.info?.versionCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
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
                                    CheckStamp(state = state)
                                }
                            }
                        }

                        item {
                            Box(
                                // 左右各留 8dp：圆屏最宽处也在弧线上，文字贴边会被切掉
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .adaptiveTransformedHeight(this, spec),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "选择下载来源",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // 固定两个入口：Gitee、GitHub。不测速、不显示延迟。
                        val entries = state.entries
                        items(entries.size) { index ->
                            val entry = entries[index]
                            Button(
                                onClick = { viewModel.download(context, entry.host) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, spec),
                                transformation = if (isRound) SurfaceTransformation(spec) else null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                icon = {
                                    SettingIconBadge(
                                        imageVector = if (entry.host == "github.com") {
                                            Icons.Default.Public
                                        } else {
                                            MiuixIcons.Regular.Download
                                        }
                                    )
                                },
                                label = { Text(entry.label) },
                                secondaryLabel = {
                                    Text(
                                        text = entry.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }

                        if (info.changelog.isNotBlank()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .adaptiveTransformedHeight(this, spec),
                                    contentAlignment = Alignment.CenterStart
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
                            icon = { Icon(MiuixIcons.Regular.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("重新检查") }
                        )
                    }
                }
            }

            item {
                // 底部留白：滚到底时最后一张卡片不会贴在圆屏下边缘
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .adaptiveTransformedHeight(this, spec)
                )
            }
        }
    }
}

/**
 * 下载弹窗：中间波浪形进度环，下方「暂停 / 安装」。
 *
 * 安装按钮只在 [UpdatePhase.READY] 时出现，下载中和暂停时都只有暂停/继续。
 */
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
                // 定量进度环：官方 Miuix CircularProgressIndicator（圆头、带底环）
                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.size(56.dp),
                    strokeWidth = 6.dp,
                    colors = ProgressIndicatorDefaults.colors(
                        indicatorColor = scheme.primary,
                        trackColor = scheme.primary.copy(alpha = 0.24f)
                    )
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
                    icon = { Icon(MiuixIcons.Regular.Update, contentDescription = null, modifier = Modifier.size(18.dp)) },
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
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
        textAlign = TextAlign.Center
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
                    imageVector = MiuixIcons.Regular.Update,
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
