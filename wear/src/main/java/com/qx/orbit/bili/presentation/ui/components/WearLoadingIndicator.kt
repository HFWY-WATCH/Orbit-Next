package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.size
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
 * 之前手写的「描边变形」是自己拼路径画出来的，观感偏细，已弃用。
 *
 * 0.6.0 迁移时这个组件一度被换成 [androidx.compose.material3.CircularProgressIndicator]
 * （当时 BOM 里的 material3 1.4 没有 Expressive 的 LoadingIndicator），
 * 现在给 wear 单独加了 material3 1.5 依赖，恢复原来的多边形变形动画。
 *
 * 这里只做一个很薄的适配层，保留原来的 `size` / `color` 参数名，
 * 避免把全应用几十处调用点全部改一遍。
 *
 * @param size 控件边长；传 null 时使用 [modifier] 传入的尺寸
 * @param color 指示器颜色（默认取 Wear 主题的 primary）
 * @param trackColor 已不再使用，保留参数仅为兼容旧调用点
 * @param strokeWidth 已不再使用，保留参数仅为兼容旧调用点
 * @param progress 传入时使用定量进度版本（0f..1f）
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WearLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp? = 24.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    @Suppress("UNUSED_PARAMETER") trackColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Dp = 0.dp,
    progress: (() -> Float)? = null
) {
    val target = if (size != null) modifier.size(size) else modifier
    if (progress != null) {
        LoadingIndicator(
            progress = progress,
            modifier = target,
            color = color
        )
    } else {
        LoadingIndicator(
            modifier = target,
            color = color
        )
    }
}
