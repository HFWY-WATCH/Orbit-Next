package com.qx.orbit.bili.presentation.miuix

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.ScrollInfoProvider
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffoldDefaults
import dev.roundwear.widgets.XwScrollFrame
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
 *   按钮显现进度 = 列表最后一项下方还剩多少空位（减去 13dp 间距）÷ 按钮高度，
 *   内容不够一屏或滚到底时按钮从底部缩放出来，列表还很长时收回去；
 *   滚动过程中直接跟手，松手后用弹簧补间；
 *   同时把按钮的固有高度加到列表底部 contentPadding 里，内容不会被按钮压住；
 * - 列表到底后继续上拉时，按钮按 miuix-wear 的拉伸底键向上长高（最多 90dp），
 *   列表跟着上移，松手后弹簧回弹，和 FisheyeColumn 的 BottomPull 一致。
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
    val scope = rememberCoroutineScope()
    // 与 ScreenScaffold 一致：EdgeButton 自己上下各留了 3dp，视觉间距 16dp 实际只需再补 13dp
    val effectiveSpacing: Dp = (16.dp - 3.dp).coerceAtLeast(0.dp)
    val correctionPx = with(density) { effectiveSpacing.toPx() }
    val thresholdPx = with(density) { 16.dp.toPx() }
    // 底键最高 90dp；45dp 的常规底键最多再拉长 45dp
    val maxStretchPx = with(density) { 45.dp.toPx() }

    // 底键固有高度（px）：由 EdgeButton 外层固定高度决定，同时用来算底部留白和显现进度
    var edgeHeightPx by remember { mutableIntStateOf(0) }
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

    // 只有真的放了底键（槽位有高度）且有滚动状态时才接管到底上拉
    val hasEdge = edgeHeightPx > 0 && scrollInfo != null
    val pull: BottomPull? = remember(scrollState, scrollInfo, hasEdge, maxStretchPx) {
        if (!hasEdge) return@remember null
        val canForward: () -> Boolean = when (scrollState) {
            is TransformingLazyColumnState -> { { scrollState.canScrollForward } }
            is LazyListState -> { { scrollState.canScrollForward } }
            is ScrollState -> { { scrollState.value < scrollState.maxValue } }
            else -> { { false } }
        }
        BottomPull(canForward, maxStretchPx, scope)
    }
    DisposableEffect(pull) { onDispose { pull?.cancel() } }

    val reveal = when {
        scrollInfo == null -> 1f
        edgeHeightPx <= 0 -> 0f
        else -> (animatedHeight.value / edgeHeightPx).coerceIn(0f, 1f)
    }
    val pullDistance = pull?.distance ?: 0f

    val gestureModifier = if (pull == null) Modifier else Modifier
        .nestedScroll(pull)
        .pointerInput(pull) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pull.beginTouch()
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                    } while (event.changes.any { it.pressed })
                } finally {
                    pull.endTouch()
                }
            }
        }

    SubcomposeLayout(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .then(gestureModifier)
    ) { constraints ->
        // 先量边缘按钮，拿到它的固有高度，内容才能按这个高度补底部留白
        val edgePlaceables = subcompose("MiuixEdge") {
            CompositionLocalProvider(
                LocalMiuixEdgeButtonReveal provides reveal,
                LocalMiuixEdgeButtonStretch provides with(density) { pullDistance.toDp() }
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    edgeButton()
                }
            }
        }.map {
            it.measure(
                Constraints(
                    minWidth = constraints.maxWidth,
                    maxWidth = constraints.maxWidth,
                    minHeight = 0,
                    maxHeight = constraints.maxHeight
                )
            )
        }
        val measuredEdge = edgePlaceables.firstOrNull()?.height ?: 0
        if (measuredEdge != edgeHeightPx) edgeHeightPx = measuredEdge

        val padded = ReplacedBottomPadding(
            contentPadding,
            with(density) { measuredEdge.toDp() } + effectiveSpacing
        )
        val mainPlaceables = subcompose("MiuixMain") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = -(pull?.distance ?: 0f) }
            ) {
                when (scrollState) {
                    is TransformingLazyColumnState -> XwScrollFrame(
                        state = scrollState, modifier = Modifier.fillMaxSize()
                    ) { content(padded) }

                    is LazyListState -> XwScrollFrame(
                        state = scrollState, modifier = Modifier.fillMaxSize()
                    ) { content(padded) }

                    else -> content(padded)
                }
            }
        }.map { it.measure(constraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            mainPlaceables.forEach { it.place(0, 0) }
            edgePlaceables.forEach {
                it.place((constraints.maxWidth - it.width) / 2, constraints.maxHeight - it.height)
            }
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
 * 复刻 miuix-wear FisheyeColumn 的 BottomPull：
 * 列表已经滚到底时继续上拉，把 overscroll 累积成底键拉伸量；往回拉时先收回拉伸再滚列表。
 */
private class BottomPull(
    private val canScrollForward: () -> Boolean,
    val limit: Float,
    private val scope: CoroutineScope
) : NestedScrollConnection {
    var distance by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null
    private var touching = false

    fun beginTouch() {
        touching = true
    }

    fun endTouch() {
        touching = false
        release()
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!touching || source != NestedScrollSource.UserInput || distance == 0f) return Offset.Zero
        settling?.cancel()
        if (available.y <= 0f) return Offset.Zero
        val consumed = available.y.coerceAtMost(distance)
        distance = (distance - consumed).coerceAtLeast(0f)
        return Offset(0f, consumed)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!touching || source != NestedScrollSource.UserInput || available.y >= 0f || canScrollForward()) {
            return Offset.Zero
        }
        settling?.cancel()
        distance = (distance - available.y / 2f).coerceAtMost(limit)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (distance == 0f) return Velocity.Zero
        release()
        return Velocity(0f, available.y)
    }

    fun release() {
        if (distance == 0f || settling?.isActive == true) return
        settling = scope.launch {
            animate(distance, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 420f)) { value, _ ->
                distance = value.coerceAtLeast(0f)
            }
        }
    }

    fun cancel() {
        settling?.cancel()
    }
}
