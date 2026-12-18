package com.qx.orbit.bili.presentation.creator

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.AlertDialog
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.qx.orbit.bili.data.api.BlacklistApi
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.EmptyStateCard
import com.qx.orbit.bili.presentation.ui.components.RoundToast
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior
import kotlinx.coroutines.launch

/**
 * 黑名单（创作中心入口）。
 *
 * 和个人主页第 4 页是同一份数据（`x/relation/blacks`），
 * 只是这里从「设置 → 实验室 → 创作中心」这一侧进得来，不用先绕到自己的主页。
 *
 * 点击条目即移出黑名单：手表上没有右键菜单，用一次确认弹窗兜住误触。
 */
@Composable
fun CreatorBlacklistScreen() {
    val viewModel: CreatorBlacklistViewModel = viewModel()
    val state by viewModel.state.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<BlacklistApi.BlacklistUser?>(null) }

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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("黑名单", color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.weight(1f))
                        if (state.users.isNotEmpty()) {
                            Text(
                                text = "${state.users.size} 人",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            when {
                state.error != null && state.users.isEmpty() -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            EmptyStateCard(
                                title = "黑名单读取失败",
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
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                        ) {
                            Text("重试")
                        }
                    }
                }

                state.users.isEmpty() && state.loaded && !state.loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec)
                        ) {
                            EmptyStateCard(
                                title = "黑名单为空",
                                hint = "在评论或动态中长按用户，即可加入黑名单",
                                modifier = Modifier.fillMaxWidth(),
                                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
                            )
                        }
                    }
                }

                else -> {
                    items(state.users.size, key = { state.users[it].mid }) { index ->
                        val user = state.users[index]
                        if (index >= state.users.size - 3 && !state.end) {
                            LaunchedEffect(index) { viewModel.loadMore() }
                        }
                        Card(
                            onClick = { pending = user },
                            modifier = Modifier
                                .fillMaxWidth()
                                .adaptiveTransformedHeight(this, transformationSpec),
                            transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(user.avatar.replace("http://", "https://"))
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = user.name.ifBlank { "用户 ${user.mid}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "点击移出黑名单",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    if (state.loading) {
                        item {
                            Text(
                                text = "正在加载",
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

    pending?.let { user ->
        AlertDialog(
            visible = true,
            onDismissRequest = { pending = null },
            title = { Text("移出黑名单") },
            text = {
                Text(
                    text = "确定将「${user.name.ifBlank { user.mid.toString() }}」移出黑名单？",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = user
                        pending = null
                        scope.launch {
                            val ok = viewModel.unblock(target.mid)
                            RoundToast.show(
                                context,
                                if (ok) "已移出黑名单" else "操作失败，请稍后重试"
                            )
                        }
                    },
                    label = { Text("确定") }
                )
            },
            dismissButton = {
                Button(
                    onClick = { pending = null },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    label = { Text("取消") }
                )
            }
        )
    }
}
