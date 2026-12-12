package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme

/**
 * 全应用统一的加载指示器。
 *
 * 直接用 Material 3 Expressive 的官方 [LoadingIndicator] 本体：
 * 实心多边形（软爆花 → 九边曲奇 → 五边形 → 胶囊 → 太阳 → 四边曲奇 → 椭圆）连续变形。
 *
 * [contained] = true 时改用 [ContainedLoadingIndicator]：多边形底下多一层圆形底座。
 * 只用在「检查更新」「存储空间」「下拉刷新」这三处整块等待态。
 *
 * 底座颜色必须显式传 Wear 主题的颜色：官方组件的默认值取的是
 * `androidx.compose.material3.MaterialTheme`（手机版 M3），本应用只提供了 Wear 主题，
 * 取不到就会落回默认的浅紫配色 —— 在深色表盘上就是一块发白的圆，对比度很难看。
 *
 * @param size 控件边长；传 null 时使用 [modifier] 传入的尺寸
 * @param color 指示器颜色（默认取 Wear 主题的 primary）
 * @param containerColor 圆底颜色（默认取 Wear 主题的 surfaceContainerHigh）
 * @param trackColor 已不再使用，保留参数仅为兼容旧调用点
 * @param strokeWidth 已不再使用，保留参数仅为兼容旧调用点
 * @param contained 是否带圆形底座
 * @param progress 传入时使用定量进度版本（0f..1f）
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WearLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp? = 24.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    @Suppress("UNUSED_PARAMETER") trackColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Dp = 0.dp,
    contained: Boolean = false,
    progress: (() -> Float)? = null
) {
    val target = if (size != null) modifier.size(size) else modifier
    when {
        contained && progress != null -> ContainedLoadingIndicator(
            progress = progress,
            modifier = target,
            containerColor = containerColor,
            indicatorColor = color
        )
        contained -> ContainedLoadingIndicator(
            modifier = target,
            containerColor = containerColor,
            indicatorColor = color
        )
        progress != null -> LoadingIndicator(
            progress = progress,
            modifier = target,
            color = color
        )
        else -> LoadingIndicator(
            modifier = target,
            color = color
        )
    }
}
