package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.PullToRefreshBox
import androidx.wear.compose.material3.PullToRefreshState

/**
 * 统一的 Wear 下拉刷新容器。
 *
 * 交互和 `PullToRefreshBox` 一致，只是把默认那根细圆弧指示器换成应用统一的
 * [WearLoadingIndicator]（圆底版本）：下拉时跟着手指渐显渐大，刷新中钉在 1.0。
 * 外面套一层 `ScreenScaffold` 即可，列表滚动用 `TransformingLazyColumn` 也支持。
 */
@Composable
fun WearPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = remember { PullToRefreshState() },
    content: @Composable BoxScope.() -> Unit
) {
    PullToRefreshBox(
        state = state,
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        indicator = {
            val shown = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1f)
            if (shown > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp)
                        .graphicsLayer {
                            translationY = shown * 16.dp.toPx()
                            alpha = shown
                            val scale = 0.72f + 0.28f * shown
                            scaleX = scale
                            scaleY = scale
                        }
                ) {
                    WearLoadingIndicator(size = 40.dp, contained = true)
                }
            }
        }
    ) {
        content()
    }
}

/**
 * 带下拉刷新状态的顶栏时间。
 *
 * Wear 的时间文字和刷新指示器都在屏幕正上方：下拉时把时间淡出，
 * 让指示器占住时间的位置，两者不叠在一起；松手或刷新结束后时间再淡回来。
 */
@Composable
fun WearPullTimeText(state: PullToRefreshState, isRefreshing: Boolean) {
    val shown = if (isRefreshing) 1f else state.distanceFraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (shown > 0.05f) 0f else 1f }
    ) {
        WysTimeText()
    }
}
