package com.qx.orbit.bili.presentation.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.formatCountLong
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh

/**
 * 创作数据详情。
 *
 * 八项数据（粉丝 / 播放 / 点赞 / 投币 / 收藏 / 分享 / 评论 / 弹幕）各占一行，
 * 每行左边名称、右边总量，下面一行「较昨日 +N」。
 * 接口只给「总量 + 较昨日增量」，没有 30 天曲线，所以这里不做折线图 ——
 * 画一条假曲线不如不画。
 */
@Composable
fun CreatorStatsScreen() {
    val viewModel: CreatorCenterViewModel = viewModel()
    val state by viewModel.state.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    LaunchedEffect(Unit) { viewModel.load() }

    MiuixScaffold(
        scrollState = listState,
        timeText = { WysTimeText() }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = listState,
            contentPadding = contentPadding,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth(),
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
            overscrollEffect = null
        ) {
            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                ) {
                    Text(text = "数据总览", color = MaterialTheme.colorScheme.onSurface)
                }
            }

            val stats = state.stats
            when {
                state.error != null -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            EmptyStateCard(
                                title = "数据读取失败",
                                hint = state.error,
                                modifier = Modifier.fillMaxWidth(),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            )
                        }
                    }
                    item {
                        Button(
                            onClick = { viewModel.load(force = true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            icon = {
                                Icon(
                                    imageVector = MiuixIcons.Regular.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        ) {
                            Text("重试")
                        }
                    }
                }

                stats == null -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "正在读取创作数据",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                else -> {
                    items(stats.asList().size) { index ->
                        val (label, item) = stats.asList()[index]
                        StatRow(
                            label = label,
                            total = item.total,
                            delta = item.delta,
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        )
                    }
                    item {
                        Text(
                            text = "统计口径以 B 站创作中心为准，次日 12 点刷新",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/** 一行数据：名称 + 较昨日增量在左，总量在右。 */
@Composable
private fun StatRow(
    label: String,
    total: Long?,
    delta: Long?,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null
) {
    // 和设置页 SettingEntry 用同一个 Button 规格：默认 contentPadding + 默认形状，
    // 条目高度、左右留白、圆角都一致，不再出现「设置页胖、数据页瘦」。
    Button(
        onClick = { },
        modifier = modifier,
        transformation = transformation,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            secondaryContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
                Text(
                    text = when {
                        delta == null -> "较昨日 —"
                        delta >= 0 -> "较昨日 +${formatCountLong(delta)}"
                        else -> "较昨日 -${formatCountLong(-delta)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatCountLong(total ?: -1L),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

