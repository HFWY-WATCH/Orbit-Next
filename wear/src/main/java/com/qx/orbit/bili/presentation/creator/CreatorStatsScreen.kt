package com.qx.orbit.bili.presentation.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PullToRefreshState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.ui.components.WearPullTimeText
import com.qx.orbit.bili.presentation.ui.components.WearPullToRefreshBox
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior

/**
 * 创作数据详情。
 *
 * 不再把八项数据平铺成八条一模一样的整行 —— 那样滑起来又长又难比较。
 * 现在按「数据面板」重排：
 * - 粉丝单独一张主色 hero 卡（大数字 + 较昨日）；
 * - 「内容数据」播放 / 点赞 / 投币 / 收藏 2×2 等宽格子；
 * - 「互动数据」分享 / 评论 / 弹幕 2+1；
 * 每格都是「名称 + 总数 + 较昨日」，带箭头和正负号，不靠颜色单独表达涨跌。
 *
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
    val pullState = remember { PullToRefreshState() }
    val refreshing = state.loading && state.loaded

    LaunchedEffect(Unit) { viewModel.load() }

    WearPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { viewModel.load(force = true) },
        state = pullState
    ) {
        ScreenScaffold(
            scrollState = listState,
            timeText = { WearPullTimeText(pullState, refreshing) }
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
                        Text(text = "数据总览", color = MaterialTheme.colorScheme.primary)
                    }
                }

                val stats = state.stats
                when {
                    stats == null && state.error != null -> {
                        item {
                            Box(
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
                            CreatorRetryButton(
                                onClick = { viewModel.load(force = true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            )
                        }
                    }

                    stats == null -> {
                        item {
                            CreatorLoadingBlock(
                                text = "正在读取创作数据",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec)
                            )
                        }
                    }

                    else -> {
                        val groups = groupCreatorStats(stats)

                        item {
                            val hero = groups.first().items.first()
                            CreatorStatHeroCard(
                                label = hero.first,
                                item = hero.second,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            )
                        }

                        groups.drop(1).forEach { group ->
                            item {
                                CreatorSectionHeader(
                                    title = group.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, transformationSpec),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                )
                            }
                            val rows = group.items.chunked(2)
                            items(rows.size) { rowIndex ->
                                val tileTransformation =
                                    if (isRound) SurfaceTransformation(transformationSpec) else null
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .adaptiveTransformedHeight(this, transformationSpec),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    rows[rowIndex].forEach { (label, item) ->
                                        CreatorStatTile(
                                            label = label,
                                            item = item,
                                            modifier = Modifier.weight(1f),
                                            transformation = tileTransformation
                                        )
                                    }
                                    if (rows[rowIndex].size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        item {
                            val error = state.error
                            Text(
                                text = if (error != null) {
                                    "刷新失败：$error"
                                } else {
                                    "统计口径以 B 站创作中心为准，次日 12 点刷新"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (error != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, start = 4.dp, end = 4.dp)
                            )
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
