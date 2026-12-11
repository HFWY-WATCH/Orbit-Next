package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme

/**
 * 全应用统一的加载指示器。
 *
 * 上游 0.6.0 把 Material 3 Expressive 的 `LoadingIndicator` 挪出了 Wear 用的
 * compose-bom（现在只有 `:vision` 的 material3 1.5.0-rc01 里有），所以这里退回
 * 稳定版 [CircularProgressIndicator]，参数名保持原样，几十处调用点不用改。
 *
 * @param size 控件边长；传 null 时使用 [modifier] 传入的尺寸
 * @param color 指示器颜色（默认取 Wear 主题的 primary）
 * @param trackColor 轨道颜色；不传时用主色的 24% 透明度
 * @param strokeWidth 线宽
 * @param progress 传入时使用定量进度版本（0f..1f）
 */
@Composable
fun WearLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp? = 24.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = Color.Unspecified,
    strokeWidth: Dp = 3.dp,
    progress: (() -> Float)? = null
) {
    val target = if (size != null) modifier.size(size) else modifier
    val track = if (trackColor == Color.Unspecified) color.copy(alpha = 0.24f) else trackColor
    if (progress != null) {
        CircularProgressIndicator(
            progress = { progress().coerceIn(0f, 1f) },
            modifier = target,
            color = color,
            strokeWidth = strokeWidth,
            trackColor = track
        )
    } else {
        CircularProgressIndicator(
            modifier = target,
            color = color,
            strokeWidth = strokeWidth,
            trackColor = track
        )
    }
}
