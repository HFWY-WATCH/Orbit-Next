package com.qx.orbit.bili.presentation.miuix

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ScrollInfoProvider
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffoldDefaults
import dev.roundwear.widgets.XwScrollFrame
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * miuix-wear 重构版的页面骨架，用来整体替换 Wear M3 的 `ScreenScaffold`。
 *
 * 和原版参数一致（`scrollState` / `modifier` / `contentPadding` / `timeText` / `edgeButton` / `content`），
 * 所以各页面只需要换导入和函数名，布局代码一行不用动：
 * - 纯黑底；
 * - 传入 `scrollState` 时在右侧画 miuix 的圆弧滚动条，按住表缘拖动可以快速定位；
 * - `timeText` 固定在顶部；
 * - `edgeButton` 复刻 Wear M3 ScreenScaffold 的「随内容长出来」行为：
 *   按钮高度 = 列表最后一项下方还剩多少空位（减去 13dp 间距），
 *   内容不够一屏或滚到底时按钮从底部顶上来（变大），列表还很长时收回去（变小），
 *   滚动过程中直接跟手，松手后用弹簧补间；
 *   同时把按钮的固有高度加到列表底部 contentPadding 里，内容不会被按钮压住。
 */
@Composable
fun MiuixScaffold(
    scrollState: Any? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ScreenScaffoldDefaults.contentPadding,
    timeText: @Composable BoxScope.() -> Unit = {},
    edgeButton: @Composable BoxScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val scrollInfo = remember(scrollState) {
        when (scrollState) {
            is TransformingLazyColumnState -> ScrollInfoProvider(scrollState)
            is LazyListState -> ScrollInfoProvider(scrollState)
            is ScrollState -> ScrollInfoProvider(scrollState)
            else -> null
        }
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        MiuixScaffoldBody(scrollState, scrollInfo, contentPadding, edgeButton, content)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            content = timeText
        )
    }
}

@Composable
private fun MiuixScaffoldBody(
    scrollState: Any?,
    scrollInfo: ScrollInfoProvider?,
    contentPadding: PaddingValues,
    edgeButton: @Composable BoxScope.() -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val density = LocalDensity.current
    // 与 ScreenScaffold 一致：EdgeButton 自己上下各留了 3dp，视觉间距 16dp 实际只需再补 13dp
    val effectiveSpacing: Dp = (16.dp - 3.dp).coerceAtLeast(0.dp)
    val correctionPx = with(density) { effectiveSpacing.toPx() }
    val thresholdPx = with(density) { 16.dp.toPx() }

    var intrinsicButtonHeight by remember { mutableStateOf<Float?>(null) }
    val targetHeightFn = remember(scrollInfo, correctionPx) {
        { ((scrollInfo?.lastItemOffset ?: 0f) - correctionPx).coerceAtLeast(0f) }
    }
    val targetHeight by remember(targetHeightFn) { derivedStateOf { targetHeightFn() } }
    val animatedHeight = remember { Animatable(0f) }

    LaunchedEffect(scrollInfo, correctionPx, thresholdPx) {
        val info = scrollInfo ?: return@LaunchedEffect
        snapshotFlow { Pair(info.isScrollInProgress, targetHeight) }
            .collectLatest { (isScrollInProgress, target) ->
                if (isScrollInProgress) {
                    // 滚动中不补间，直接跟手
                    animatedHeight.snapTo(target)
                } else if (abs(target - animatedHeight.value) > thresholdPx || animatedHeight.isRunning) {
                    launch {
                        animatedHeight.animateTo(
                            targetValue = target,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                } else if (animatedHeight.value != target) {
                    animatedHeight.snapTo(target)
                }
            }
    }

    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        // 先量边缘按钮，拿到它的固有高度，内容才能按这个高度补底部留白
        val edgePlaceables = subcompose("MiuixEdge") {
            CompositionLocalProvider(
                LocalMiuixEdgeButtonHeight provides with(density) { animatedHeight.value.toDp() }
            ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .dynamicHeight(
                        onIntrinsicHeightMeasured = { h ->
                            if (intrinsicButtonHeight != h) intrinsicButtonHeight = h
                        },
                        heightState = {
                            // 没有滚动状态（比如纯静态页）时直接按固有高度显示
                            if (scrollInfo == null) Float.MAX_VALUE else animatedHeight.value
                        }
                    )
            ) {
                edgeButton()
            }
            }
        }.map { it.measure(constraints) }

        val buttonHeight = intrinsicButtonHeight ?: 0f
        val padded = ReplacedBottomPadding(
            contentPadding,
            with(density) { buttonHeight.toDp() } + effectiveSpacing
        )
        val mainPlaceables = subcompose("MiuixMain") {
            when (scrollState) {
                is TransformingLazyColumnState -> XwScrollFrame(
                    state = scrollState, modifier = Modifier.fillMaxSize()
                ) { content(padded) }

                is LazyListState -> XwScrollFrame(
                    state = scrollState, modifier = Modifier.fillMaxSize()
                ) { content(padded) }

                else -> content(padded)
            }
        }.map { it.measure(constraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            mainPlaceables.forEach { it.place(0, 0) }
            edgePlaceables.forEach { it.place(0, 0) }
        }
    }
}

private class ReplacedBottomPadding(
    base: PaddingValues,
    private val bottom: Dp
) : PaddingValues by base {
    override fun calculateBottomPadding(): Dp = bottom
}

/**
 * 复刻 Wear M3 内部的 `dynamicHeight`：
 * 量出内容的固有高度上报给骨架，但自己只占 [heightState] 指定的高度，
 * 并把内容底边对齐到父布局底部 —— 高度从 0 长到固有高度时，按钮就是从屏幕底边顶上来。
 */
private fun Modifier.dynamicHeight(
    onIntrinsicHeightMeasured: (Float) -> Unit,
    heightState: () -> Float
): Modifier = this.layout { measurable, constraints ->
    val intrinsic = measurable.maxIntrinsicHeight(constraints.maxWidth)
    onIntrinsicHeightMeasured(intrinsic.toFloat())
    val height = heightState().roundToInt().coerceIn(0, intrinsic)
    val placeable = measurable.measure(
        Constraints(constraints.maxWidth, constraints.maxWidth, height, height)
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place(
            x = (constraints.maxWidth - placeable.width) / 2,
            y = constraints.maxHeight - placeable.height
        )
    }
}
