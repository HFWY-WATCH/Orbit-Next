package com.qx.orbit.bili.presentation.creator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.PullToRefreshState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.data.model.VideoCard
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.ui.components.RecommendVideoCard
import com.qx.orbit.bili.presentation.ui.components.WearLoadingIndicator
import com.qx.orbit.bili.presentation.ui.components.WearPullTimeText
import com.qx.orbit.bili.presentation.ui.components.WearPullToRefreshBox
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.formatCountLong

/**
 * 稿件管理。
 *
 * 只读列表：点开即进视频详情，不在这里做删除 / 改标题。
 * 筛选只有三档（全部 / 已发布 / 未发布），点筛选按钮循环切换 ——
 * 手表上开弹窗选一项，多两次点击还容易点偏；右侧三颗小圆点提示当前在第几档。
 *
 * 条目直接复用首页推荐视频的卡片版式：整张封面铺满、标题压在上方、
 * 左下角放状态胶囊、右下角放播放量，和首页推荐流保持同一种观感。
 */
@Composable
fun CreatorArchivesScreen(navController: NavHostController) {
    val viewModel: CreatorArchivesViewModel = viewModel()
    val state by viewModel.state.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val pullState = remember { PullToRefreshState() }
    val refreshing = state.loading && state.loaded

    LaunchedEffect(Unit) { viewModel.load(reset = true) }

    WearPullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { viewModel.load(reset = true) },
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
                        Text(text = "稿件管理", color = MaterialTheme.colorScheme.primary)
                    }
                }

                item {
                    Button(
                        onClick = {
                            viewModel.setFilter((state.filterIndex + 1) % CreatorApi.FILTER_LABELS.size)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .adaptiveTransformedHeight(this, transformationSpec),
                        transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "筛选：${CreatorApi.FILTER_LABELS[state.filterIndex]}",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                            Text(
                                text = if (state.total > 0) {
                                    "共 ${formatCountLong(state.total)} 个稿件"
                                } else {
                                    "点击切换筛选"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        FilterDots(
                            count = CreatorApi.FILTER_LABELS.size,
                            active = state.filterIndex
                        )
                    }
                }

                if (state.error != null && state.items.isNotEmpty()) {
                    item {
                        Text(
                            text = "刷新失败：${state.error}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }

                when {
                    state.items.isEmpty() && state.error != null -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec)
                            ) {
                                EmptyStateCard(
                                    title = "稿件列表读取失败",
                                    hint = state.error,
                                    modifier = Modifier.fillMaxWidth(),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                )
                            }
                        }
                        item {
                            CreatorRetryButton(
                                onClick = { viewModel.load(reset = true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            )
                        }
                    }

                    state.items.isEmpty() && !state.loaded -> {
                        item {
                            CreatorLoadingBlock(
                                text = "正在读取稿件",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec)
                            )
                        }
                    }

                    state.items.isEmpty() && state.loaded && !state.loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec)
                            ) {
                                EmptyStateCard(
                                    title = "这里还没有稿件",
                                    hint = "换个筛选条件看看",
                                    modifier = Modifier.fillMaxWidth(),
                                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                                )
                            }
                        }
                    }

                    else -> {
                        items(state.items.size, key = { state.items[it].aid }) { index ->
                            val archive = state.items[index]
                            if (index >= state.items.size - 3 && !state.end) {
                                LaunchedEffect(index) { viewModel.loadMore() }
                            }
                            RecommendVideoCard(
                                item = archiveToVideoCard(archive),
                                badge = archive.stateText,
                                badgeHighlighted = archive.published,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                                onClick = {
                                    if (archive.bvid.isNotBlank()) {
                                        navController.navigateToVideoDetail(archive.bvid, archive.aid)
                                    }
                                }
                            )
                        }
                        if (state.loading) {
                            item {
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    WearLoadingIndicator(size = 18.dp)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "正在加载更多稿件",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}

/** 三颗小圆点：当前筛选档位高亮，提示这个按钮是三档循环。 */
@Composable
private fun FilterDots(count: Int, active: Int) {
    val color = MaterialTheme.colorScheme.onSecondaryContainer
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == active) 6.dp else 4.dp)
                    .clip(CircleShape)
                    .background(if (index == active) color else color.copy(alpha = 0.35f))
            )
        }
    }
}

/** 稿件转成首页推荐卡片的数据模型：封面、标题、播放量与首页推荐保持同一套显示。 */
internal fun archiveToVideoCard(archive: CreatorApi.Archive): VideoCard = VideoCard(
    title = archive.title,
    upName = "",
    view = if (archive.views >= 0) formatCountLong(archive.views) else "",
    cover = archive.cover,
    aid = archive.aid,
    bvid = archive.bvid,
    type = "video"
)
