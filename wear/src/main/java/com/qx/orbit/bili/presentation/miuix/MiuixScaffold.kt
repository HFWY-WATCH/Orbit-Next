package com.qx.orbit.bili.presentation.miuix

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffoldDefaults
import dev.roundwear.widgets.XwScrollFrame

/**
 * miuix-wear 重构版的页面骨架，用来整体替换 Wear M3 的 `ScreenScaffold`。
 *
 * 和原版参数一致（`scrollState` / `modifier` / `contentPadding` / `timeText` / `edgeButton` / `content`），
 * 所以各页面只需要换导入和函数名，布局代码一行不用动：
 * - 纯黑底；
 * - 传入 `scrollState` 时在右侧画 miuix 的圆弧滚动条，按住表缘拖动可以快速定位；
 * - `timeText` 固定在顶部；
 * - `edgeButton` 始终固定在屏幕最下方（和引导页第 1 页的 EdgeButton 一致），
 *   不随列表滚动淡入淡出；按钮的固有高度会加到列表底部 contentPadding 里，
 *   内容不会被按钮压住；
 * - 底键不参与任何滚动联动：不做显现/隐藏动画，也不做上拉拉伸或跟手上移，
 *   永远钉在屏幕最下方，滚动列表时位置保持不变。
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        MiuixScaffoldBody(scrollState, contentPadding, edgeButton, content)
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
    contentPadding: PaddingValues,
    edgeButton: @Composable BoxScope.() -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val density = LocalDensity.current
    // 与 ScreenScaffold 一致：EdgeButton 自己底部留了 3dp，视觉间距 16dp 实际只需再补 13dp
    val effectiveSpacing: Dp = (16.dp - 3.dp).coerceAtLeast(0.dp)

    // 底键固有高度（px）：由 EdgeButton 外层固定高度决定，同时用来算底部留白
    var edgeHeightPx by remember { mutableIntStateOf(0) }

    SubcomposeLayout(
        Modifier
            .fillMaxSize()
            .clipToBounds()
    ) { constraints ->
        // 先量边缘按钮，拿到它的固有高度，内容才能按这个高度补底部留白
        val edgePlaceables = subcompose("MiuixEdge") {
            CompositionLocalProvider(
                LocalMiuixEdgeButtonReveal provides 1f,
                LocalMiuixEdgeButtonStretch provides 0.dp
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
