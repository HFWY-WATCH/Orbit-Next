package com.qx.orbit.bili.presentation.creator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.data.api.CreatorApi
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.navigateToVideoDetail
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import com.qx.orbit.bili.util.biliImage
import com.qx.orbit.bili.util.formatCountLong
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.Refresh

/**
 * 稿件管理。
 *
 * 只读列表：点开即进视频详情，不在这里做删除 / 改标题。
 * 筛选只有三档（全部 / 已发布 / 未发布），点筛选按钮循环切换 ——
 * 手表上开弹窗选一项，多两次点击还容易点偏。
 */
@Composable
fun CreatorArchivesScreen(navController: NavHostController) {
    val viewModel: CreatorArchivesViewModel = viewModel()
    val state by viewModel.state.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    LaunchedEffect(Unit) { viewModel.load(reset = true) }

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
                    Text(text = "稿件管理", color = MaterialTheme.colorScheme.onSurface)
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
                        secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    icon = {
                        Icon(
                            imageVector = MiuixIcons.Regular.Filter,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "筛选：${CreatorApi.FILTER_LABELS[state.filterIndex]}",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                        Text(
                            text = if (state.total > 0) "共 ${formatCountLong(state.total)} 个稿件" else "点击切换筛选",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when {
                state.error != null && state.items.isEmpty() -> {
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
                        Button(
                            onClick = { viewModel.load(reset = true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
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
                        ArchiveCard(
                            archive = archive,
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
                            Text(
                                text = "正在加载更多稿件",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

/** 一条稿件：左边封面，右边标题 + 播放/点赞 + 状态。 */
@Composable
private fun ArchiveCard(
    archive: CreatorApi.Archive,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 52.dp, height = 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                if (archive.cover.isNotBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(archive.cover.biliImage(width = 208, height = 128))
                            .crossfade(false)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(32.dp)
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = archive.title,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("播放 ")
                        append(if (archive.views >= 0) formatCountLong(archive.views) else "—")
                        append(" · 点赞 ")
                        append(if (archive.likes >= 0) formatCountLong(archive.likes) else "—")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = archive.stateText,
                style = MaterialTheme.typography.labelSmall,
                color = if (archive.published) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}
