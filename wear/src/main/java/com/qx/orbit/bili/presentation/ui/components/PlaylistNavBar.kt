package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.qx.orbit.bili.presentation.miuix.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.data.cache.PlaylistQueue
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.ChevronForward

/**
 * 「上一个 / 下一个」连播条。
 *
 * 队列为空（不是从列表进来的）就整块不画，避免详情页多出一排没用的按钮。
 * 两边按钮各占一半，中间不放位置指示 —— 圆表盘上三段式会被切角。
 */
@Composable
fun PlaylistNavBar(
    queue: PlaylistQueue,
    onNavigate: (PlaylistQueue.Entry) -> Unit,
    modifier: Modifier = Modifier
) {
    if (queue.isEmpty()) return
    // 「UP 主投稿」不在详情页显示这条 —— 从 UP 空间点进任意一个视频，
    // 简介下面都会多出「UP 主投稿 · 3/50」加两个按钮，用户嫌碍眼。
    // 合集 / 收藏夹 / 缓存歌单进来时仍然显示，那里确实需要手动切下一个。
    if (queue.currentSourceName == "UP 主投稿") return
    val prev = queue.previous()
    val next = queue.next()
    if (prev == null && next == null) return

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = buildString {
                val pos = queue.positionText()
                append(queue.currentSourceName.ifBlank { "播放列表" })
                if (pos != null) append(" · $pos")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { prev?.let(onNavigate) },
                enabled = prev != null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                icon = {
                    Icon(
                        imageVector = MiuixIcons.Regular.ChevronBackward,
                        contentDescription = "上一个",
                        modifier = Modifier.size(18.dp)
                    )
                }
            ) {
                Text("上一个", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = { next?.let(onNavigate) },
                enabled = next != null,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                icon = {
                    Icon(
                        imageVector = MiuixIcons.Regular.ChevronForward,
                        contentDescription = "下一个",
                        modifier = Modifier.size(18.dp)
                    )
                }
            ) {
                Text("下一个", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
