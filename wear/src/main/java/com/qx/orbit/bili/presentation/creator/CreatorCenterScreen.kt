package com.qx.orbit.bili.presentation.creator

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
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
import com.qx.orbit.bili.presentation.ui.components.WearPullTimeText
import com.qx.orbit.bili.presentation.ui.components.WearPullToRefreshBox
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior

/**
 * 创作中心。
 *
 * 表盘上能看的东西只保留三样：**今日数据**、**稿件管理**、**黑名单**。
 * 删除稿件、改标题这类写操作不放进来 —— 手表上误触一次代价太大，
 * 需要的用户去官方创作中心操作。
 *
 * 版式按「数据面板」重排（参考 ui-ux-pro-max 的 data-dense dashboard 与
 * Wear M3 的深色 OLED 规范）：
 * - 总览卡用主色容器做 hero：粉丝大数字（官方 Numeral 排版角色）打头，
 *   下面是播放 / 点赞两格；加载、失败都在卡片内部就地切换；
 * - 管理入口沿用设置页的 Button + 圆形图标底座，和全应用同一套规格；
 * - 支持下拉刷新，指示器用统一的圆底加载条。
 */
@Composable
fun CreatorCenterScreen(navController: NavHostController) {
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
                        Text(text = "创作中心", color = MaterialTheme.colorScheme.primary)
                    }
                }

                item {
                    CreatorOverviewCard(
                        stats = state.stats,
                        creatorAge = state.creatorAge,
                        loading = state.loading,
                        error = state.error,
                        onClick = {
                            if (state.error != null && state.stats == null) {
                                viewModel.load(force = true)
                            } else {
                                navController.navigate("creator_stats")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    )
                }

                item {
                    CreatorSectionHeader(
                        title = "管理",
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                    )
                }

                item {
                    CreatorEntry(
                        title = "稿件管理",
                        description = "已发布与审核中的稿件",
                        icon = Icons.Default.VideoLibrary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        onClick = { navController.navigate("creator_archives") }
                    )
                }

                item {
                    CreatorEntry(
                        title = "黑名单",
                        description = "管理已拉黑的用户",
                        icon = Icons.Default.Block,
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        onClick = { navController.navigate("creator_blacklist") }
                    )
                }

                item {
                    Text(
                        text = "稿件删除与标题修改请前往官方创作中心操作",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, start = 4.dp, end = 4.dp, bottom = 16.dp)
                    )
                }
            }
        }
    }
}
