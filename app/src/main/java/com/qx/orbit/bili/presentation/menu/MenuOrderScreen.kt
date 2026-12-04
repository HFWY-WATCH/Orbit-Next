package com.qx.orbit.bili.presentation.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import kotlinx.coroutines.isActive

/**
 * 菜单排序。
 *
 * 「菜单」页里那一长串入口（搜索、关注、追番、收藏……）按用户自己的习惯排。
 *
 * 交互：**长按**某个条目把它「拎起来」，上下拖动换位置；松手落盘，
 * 下次打开菜单就是新顺序。拖到列表上下边缘时列表会自动滚动，
 * 所以从第一项拖到最后一项不用松手重来。
 *
 * 这里没有用 TransformingLazyColumn：滚动缩放会把正在拖的卡片一起缩小，
 * 而且命中区域会跟着变，手感很怪。用普通 LazyColumn + 固定行高，位置计算最稳。
 */
@Composable
fun MenuOrderScreen() {
    var order by remember { mutableStateOf(MenuOrder.entries) }
    val listState = rememberLazyListState()
    // 普通 LazyColumn 不收 TransformingLazyColumn 那套 rotary 参数，
    // 用官方 rotaryScrollable + behavior 挂上去，表冠才能滚这一列。
    val rotaryFocus = remember { FocusRequester() }
    val rotaryBehavior = RotaryScrollableDefaults.behavior(listState)
    LaunchedEffect(Unit) { runCatching { rotaryFocus.requestFocus() } }
    val haptics = LocalHapticFeedback.current

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var autoScrollDir by remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val rowHeight = 44.dp
    val rowSpacing = 4.dp
    val pitchPx = with(density) { (rowHeight + rowSpacing).toPx() }
    val edgePx = with(density) { 30.dp.toPx() }

    /**
     * 越过半个行高就跟邻居换位。
     *
     * 用 while 而不是 if：快速拖动时一次事件可能跨过好几行，
     * 只换一格会「拖不动」，手感发黏。
     */
    val swapIfNeeded: (String) -> Unit = swap@{ key ->
        var index = order.indexOfFirst { it.key == key }
        if (index < 0) return@swap
        if (dragOffset > 0f) {
            while (dragOffset > pitchPx / 2f && index < order.lastIndex) {
                val target = index + 1
                order = order.toMutableList().apply { add(target, removeAt(index)) }
                dragOffset -= pitchPx
                index = target
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else {
            while (dragOffset < -pitchPx / 2f && index > 0) {
                val target = index - 1
                order = order.toMutableList().apply { add(target, removeAt(index)) }
                dragOffset += pitchPx
                index = target
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // 拖到边缘自动滚：滚动多少，补偿多少位移，卡片才能老老实实跟着手指不跑偏；
    // 滚过去的每一行再依次触发换位，于是「一路拖到底」是连续的。
    LaunchedEffect(draggingKey, autoScrollDir) {
        val key = draggingKey ?: return@LaunchedEffect
        if (autoScrollDir == 0) return@LaunchedEffect
        while (isActive) {
            val consumed = listState.scrollBy(autoScrollDir * 6f)
            if (consumed == 0f) break
            dragOffset += consumed
            swapIfNeeded(key)
            withFrameNanos { }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, end = 30.dp, top = 26.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "菜单排序",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1
                )
                Text(
                    text = if (draggingKey != null) "松开保存" else "长按拖动",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(50)
                    )
                    .clickable {
                        order = MenuEntry.entries.toList()
                        MenuOrder.reset()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "重置",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .rotaryScrollable(
                    behavior = rotaryBehavior,
                    focusRequester = rotaryFocus,
                    reverseDirection = false
                ),
            contentPadding = PaddingValues(start = 30.dp, end = 30.dp, top = 4.dp, bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            overscrollEffect = null,
        ) {
            itemsIndexed(order, key = { _, entry -> entry.key }) { index, entry ->
                val dragging = draggingKey == entry.key
                Card(
                    onClick = { },
                    colors = if (dragging) {
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .then(
                            // 被拖的那张不参与位移动画，位移动画会跟手指的 translationY 打架；
                            // 其余条目在换位时平滑滑过去。
                            if (dragging) Modifier.zIndex(1f) else Modifier.animateItem()
                        )
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset else 0f
                            val scale = if (dragging) 1.05f else 1f
                            scaleX = scale
                            scaleY = scale
                        }
                        .pointerInput(entry.key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingKey = entry.key
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    swapIfNeeded(entry.key)

                                    // 用「卡片视觉中心」判断要不要自动滚，比摸指针坐标稳
                                    val info = listState.layoutInfo
                                    val slot = info.visibleItemsInfo.firstOrNull { it.key == entry.key }
                                    if (slot != null) {
                                        val center = slot.offset + slot.size / 2f + dragOffset
                                        autoScrollDir = when {
                                            center < info.viewportStartOffset + edgePx -> -1
                                            center > info.viewportEndOffset - edgePx -> 1
                                            else -> 0
                                        }
                                    }
                                },
                                onDragEnd = {
                                    draggingKey = null
                                    dragOffset = 0f
                                    autoScrollDir = 0
                                    MenuOrder.save(order)
                                },
                                onDragCancel = {
                                    draggingKey = null
                                    dragOffset = 0f
                                    autoScrollDir = 0
                                    MenuOrder.save(order)
                                }
                            )
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = entry.title,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.DragHandle,
                            contentDescription = "拖动",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "登录后才会出现的条目（关注、消息）也在上面，只是未登录时不显示",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 2.dp, end = 2.dp)
                )
            }
        }
    }
}
