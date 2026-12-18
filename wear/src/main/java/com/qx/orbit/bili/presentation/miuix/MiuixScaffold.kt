package com.qx.orbit.bili.presentation.miuix

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyListState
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
 * - `timeText` 固定在顶部、`edgeButton` 固定在底部。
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
        when (scrollState) {
            is TransformingLazyColumnState -> XwScrollFrame(
                state = scrollState, modifier = Modifier.fillMaxSize()
            ) { content(contentPadding) }

            is LazyListState -> XwScrollFrame(
                state = scrollState, modifier = Modifier.fillMaxSize()
            ) { content(contentPadding) }

            else -> content(contentPadding)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            content = timeText
        )
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            edgeButton()
        }
    }
}
