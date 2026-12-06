package com.qx.orbit.bili.presentation.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.qx.orbit.bili.presentation.ui.components.WysTimeText
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 菜单排序。
 *
 * 交互：**长按**某个条目把它「拎起来」，上下拖动换位置；松手落盘。
 * 拖到列表上下边缘时列表自动滚动，从第一项拖到最后一项不用松手重来。
 *
 * 版式按 Wear Compose M3 的规范来，不再自造条目：
 *  - `ScreenScaffold` 负责时间栏与圆屏安全边距；
 *  - 标题用 `ListHeader`；
 *  - 每个条目就是标准 `Button`，图标走 `icon` 槽，标题走 `label` 槽，
 *    「第 N 位 · 长按拖动」走 `secondaryLabel` 槽 —— 不手写 Row、不写死高度，
 *    字号、内边距、圆角全交给组件自己算，跟设置页、创作中心的条目是同一套规格；
 *  - 被拎起的条目像按下的按钮：抬到上层、投影、放大 4%、换 primaryContainer；
 *  - 重排时其余条目用弹簧滑到新位置，松手后也有回弹，不再瞬移。
 *
 * 用普通 LazyColumn 而不是 TransformingLazyColumn：
 * 滚动缩放会把正在拖的条目一起缩小、命中区跟着变，拖动位移会漂。
 * 排序页要的是精确行高，普通列表更稳；圆屏留白由 contentPadding 统一给。
 */
@Composable
fun MenuOrderScreen() {
    var order by remember { mutableStateOf(MenuOrder.entries) }
    val listState = rememberLazyListState()
    val rotaryFocus = remember { FocusRequester() }
    val rotaryBehavior = RotaryScrollableDefaults.behavior(listState)
    LaunchedEffect(Unit) { runCatching { rotaryFocus.requestFocus() } }
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var autoScrollDir by remember { mutableIntStateOf(0) }

    val shape = remember { RoundedCornerShape(26.dp) }
    val edgePx = with(density) { 30.dp.toPx() }

    /** 松手时把残余位移弹簧归零，条目不会「啪」地弹回原位。 */
    val settle = remember { Animatable(0f) }

    /**
     * 行距（行高 + 间隙）。
     *
     * 以前写死 52dp + 2dp，一旦 Button 因为 secondaryLabel 变高，换位阈值就错位，
     * 拖动会「一格一格跳」。现在直接从布局里量**正在拖的这一项**和它邻居的 offset 差：
     * 列表头、重置按钮高度都不一样，不能拿第一对可见项来算。
     * 量不到（比如拖到最后一项且只露出它自己）才退回 66dp。
     */
    fun pitchFor(key: String): Float {
        val visible = listState.layoutInfo.visibleItemsInfo
        val index = visible.indexOfFirst { it.key == key }
        if (index >= 0) {
            visible.getOrNull(index + 1)?.let {
                return abs(it.offset - visible[index].offset).toFloat()
            }
            visible.getOrNull(index - 1)?.let {
                return abs(visible[index].offset - it.offset).toFloat()
            }
        }
        return with(density) { 66.dp.toPx() }
    }

    /**
     * 越过半个行距就跟邻居换位。
     * 用 while 而非 if：快速拖动一次事件可能跨好几行，只换一格会「拖不动」。
     */
    val swapIfNeeded: (String) -> Unit = swap@{ key ->
        var index = order.indexOfFirst { it.key == key }
        if (index < 0) return@swap
        val pitch = pitchFor(key)
        val threshold = pitch / 2f
        if (dragOffset > 0f) {
            while (dragOffset > threshold && index < order.lastIndex) {
                val target = index + 1
                order = order.toMutableList().apply { add(target, removeAt(index)) }
                dragOffset -= pitch
                index = target
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } else {
            while (dragOffset < -threshold && index > 0) {
                val target = index - 1
                order = order.toMutableList().apply { add(target, removeAt(index)) }
                dragOffset += pitch
                index = target
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // 拖到边缘自动滚：滚动多少补多少位移，条目才能跟着手指；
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

    ScreenScaffold(
        scrollState = listState,
        timeText = { WysTimeText() }
    ) { contentPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .rotaryScrollable(
                    behavior = rotaryBehavior,
                    focusRequester = rotaryFocus,
                    reverseDirection = false
                ),
            contentPadding = PaddingValues(
                start = 26.dp,
                end = 26.dp,
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            overscrollEffect = null
        ) {
            item {
                ListHeader {
                    Text("菜单排序", color = MaterialTheme.colorScheme.primary)
                }
            }

            item {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        order = MenuEntry.entries.toList()
                        MenuOrder.reset()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        secondaryContentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text("恢复默认顺序") },
                    secondaryLabel = {
                        Text(
                            text = "共 ${MenuEntry.entries.size} 项",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            itemsIndexed(order, key = { _, entry -> entry.key }) { index, entry ->
                val dragging = draggingKey == entry.key

                // 让位动画：重排后其它条目从「旧位置的偏移」弹到 0。
                val place by animateDpAsState(
                    targetValue = 0.dp,
                    animationSpec = spring(
                        dampingRatio = 0.72f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "menuPlace"
                )
                val scale by animateFloatAsState(
                    targetValue = if (dragging) 1.04f else 1f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "menuScale"
                )
                val elevation by animateDpAsState(
                    targetValue = if (dragging) 8.dp else 0.dp,
                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                    label = "menuElevation"
                )

                Button(
                    onClick = { },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (dragging) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        contentColor = if (dragging) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        secondaryContentColor = if (dragging) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (dragging) Modifier.zIndex(1f) else Modifier)
                        .graphicsLayer {
                            translationY = if (dragging) dragOffset + settle.value else place.toPx()
                            scaleX = scale
                            scaleY = scale
                            shadowElevation = elevation.toPx()
                            this.shape = shape
                            clip = false
                        }
                        .pointerInput(entry.key) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch { settle.snapTo(0f) }
                                    draggingKey = entry.key
                                    dragOffset = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.y
                                    swapIfNeeded(entry.key)

                                    // 用「条目视觉中心」判断要不要自动滚，比摸指针坐标稳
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
                                    val residual = dragOffset
                                    draggingKey = null
                                    dragOffset = 0f
                                    autoScrollDir = 0
                                    MenuOrder.save(order)
                                    scope.launch {
                                        settle.snapTo(residual)
                                        settle.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = 0.62f,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                },
                                onDragCancel = {
                                    draggingKey = null
                                    dragOffset = 0f
                                    autoScrollDir = 0
                                    MenuOrder.save(order)
                                }
                            )
                        },
                    icon = {
                        Icon(
                            imageVector = entry.icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(
                            text = if (dragging) {
                                "松手即保存"
                            } else {
                                "第 ${index + 1} 位 · 长按拖动"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            item {
                Text(
                    text = "关注、消息、创作中心登录后才显示；未登录时即使排在这里也不会出现",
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
