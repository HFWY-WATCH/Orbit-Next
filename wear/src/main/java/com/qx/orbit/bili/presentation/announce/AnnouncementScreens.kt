package com.qx.orbit.bili.presentation.announce

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import com.qx.orbit.bili.presentation.miuix.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import com.qx.orbit.bili.presentation.miuix.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import com.qx.orbit.bili.presentation.miuix.MiuixScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.data.announce.Announcement
import com.qx.orbit.bili.data.announce.AnnouncementRepository
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.ui.components.WysAlertDialog
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import com.qx.orbit.bili.presentation.ui.components.adaptiveTransformedHeight
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior

/**
 * 公告中心。
 *
 * 列表照搬「万译」：顶部「公告」标题 + 公告卡片（标题单行、正文两行、时间、置顶红标）。
 * 点某条公告后弹出**关于页「支持开发」同款弹窗**（WysAlertDialog：顶部 Info 图标、
 * 居中标题、居中正文、底部两个会变形的图标按钮），只是把里面的图片和文案换成公告内容。
 * 唯一改动是数据来源：改为从本项目的 Gitee 仓库读取。
 */
@Composable
fun AnnouncementCenterScreen(
    onExit: () -> Unit,
    markReadOnOpen: Boolean = true
) {
    val context = LocalContext.current
    val items by AnnouncementRepository.items.collectAsState()
    var opened by remember { mutableStateOf<Announcement?>(null) }
    // 提到这里：弹窗开关导致重组时，列表的滚动位置不会丢
    val listState = rememberTransformingLazyColumnState()

    LaunchedEffect(Unit) {
        AnnouncementRepository.init(context)
        AnnouncementRepository.refresh(context)
        // markReadOnOpen 已废弃：进页面不等于读过，已读只能由弹窗里的 ✓ 决定。
        // 保留参数只为兼容旧的调用点。
    }

    AnnouncementList(
        items = items,
        listState = listState,
        onOpen = { announcement -> opened = announcement }
    )

    // 只有真正打开时才组合弹窗，避免一个常驻的空 Dialog 干扰列表的滑动
    opened?.let { announcement ->
        AnnouncementDialog(
            announcement = announcement,
            onDismiss = {
                // ✕：先关掉再看——只是关窗，不算读过，未读角标照旧
                opened = null
            },
            onConfirm = {
                // ✓：看过并确认，这时才把它改成已读（不影响列表里的显示）
                AnnouncementRepository.markRead(context, announcement.id)
                opened = null
            }
        )
    }
}

/**
 * 公告弹窗，直接复用「关于 → 支持开发」那个弹窗组件（WysAlertDialog），
 * 只把标题和正文换成公告内容，其余视觉与交互（Info 图标、居中排版、变形按钮）保持一致。
 *
 * ✕ / ✓ 语义不同：✕ 只是关闭，✓ 才是「读过了」。
 */
@Composable
fun AnnouncementDialog(
    announcement: Announcement,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    // 正文按行拆段，交给弹窗逐条渲染：单个 item 不会高过屏幕，圆屏上才能正常滚
    val paragraphs = remember(announcement.id) {
        announcement.content
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    WysAlertDialog(
        show = true,
        // 点空白处等同 ✕：关闭但不标记已读
        onDismissRequest = onDismiss,
        onConfirm = onConfirm,
        title = announcement.title,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (announcement.pinned) PinnedBadge()
                if (announcement.date.isNotBlank()) {
                    if (announcement.pinned) Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = announcement.date,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                // 正文按行分段，段间留一点空；整段交给弹窗自带的滚动区，长公告也能读全
                paragraphs.forEachIndexed { index, line ->
                    if (index > 0) Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = line,
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    )
}

/**
 * 列表页。
 *
 * 这里必须用 [ScreenScaffold] 包一层 [TransformingLazyColumn]：只有它会把时间栏和屏幕
 * 边缘算进 contentPadding，item 进出屏幕时按圆屏弧度缩放。之前直接用 ScalingLazyColumn
 * 手动给 26dp padding，结果顶部公告标题压到时间显示上、底部最后一条被圆屏切掉。
 */
@Composable
private fun AnnouncementList(
    items: List<Announcement>,
    listState: TransformingLazyColumnState,
    onOpen: (Announcement) -> Unit
) {
    val transformationSpec = rememberTransformationSpec()
    val isRound = LocalScreenRound.current

    MiuixScaffold(
        scrollState = listState,
        timeText = { WysTimeText() },
        modifier = Modifier.fillMaxSize()
    ) { contentPadding ->
    TransformingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
        // 关掉触底回弹：公告没几条，滑到底弹一下很突兀
        overscrollEffect = null
    ) {
        item {
            ListHeader(
                modifier = Modifier
                    .fillMaxWidth()
                    .adaptiveTransformedHeight(this, transformationSpec),
                transformation = if (isRound) SurfaceTransformation(transformationSpec) else null
            ) {
                Text(
                    text = "公告",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.W700
                )
            }
        }

        if (items.isEmpty()) {
            item {
                Card(
                    onClick = { },
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "暂无公告",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { announcement ->
                AnnouncementCard(
                    announcement = announcement,
                    modifier = Modifier
                        .fillMaxWidth()
                        .adaptiveTransformedHeight(this, transformationSpec),
                    transformation = if (isRound) SurfaceTransformation(transformationSpec) else null,
                    onClick = { onOpen(announcement) }
                )
            }
        }

        item {
            Spacer(
                Modifier
                    .height(16.dp)
                    .adaptiveTransformedHeight(this, transformationSpec)
            )
        }
    }
    }
}

/** 单条公告卡片：标题（1 行）+ 置顶标签 + 内容（2 行）+ 时间。 */
@Composable
private fun AnnouncementCard(
    announcement: Announcement,
    modifier: Modifier = Modifier,
    transformation: SurfaceTransformation? = null,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (announcement.pinned) {
                    Spacer(Modifier.width(4.dp))
                    PinnedBadge()
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = announcement.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = announcement.shortTime(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 红底「置顶」标签（固定红底白字，深浅色主题下都保持醒目）。 */
@Composable
private fun PinnedBadge() {
    Box(
        modifier = Modifier
            .background(
                color = Color(0xFF277AF7),
                shape = RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = "置顶",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            lineHeight = 11.sp,
            color = Color.White,
            fontWeight = FontWeight.W600,
            maxLines = 1
        )
    }
}

/** 与「万译」一致，卡片时间显示为 MM-dd HH:mm。 */
private fun Announcement.shortTime(): String {
    val raw = date.ifBlank { return "" }
    return if (raw.length >= 16 && raw[4] == '-' && raw[7] == '-') {
        raw.substring(5, 16)
    } else {
        raw
    }
}
