package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator

/**
 * 全应用统一的加载指示器（miuix 版）。
 *
 * 加载动画直接用官方 Miuix 的 [InfiniteProgressIndicator]：
 * 一个圆环，里面有一颗小点绕着圈跑，比原来自绘圆弧更贴近 HyperOS 的等待样式。
 *
 * [contained] = true 时在圆环底下垫一层圆形底座（默认 surfaceContainerHigh）。
 * 底座颜色必须显式传 Wear 主题的颜色：取不到会落回手机版 M3 的浅紫配色。
 *
 * @param size 控件边长；传 null 时使用 [modifier] 传入的尺寸
 * @param color 指示器颜色（默认取主题 primary，即 miuix 高亮蓝）
 * @param containerColor 圆底颜色（默认取主题 surfaceContainerHigh）
 * @param trackColor 已不再使用，保留参数仅为兼容旧调用点
 * @param strokeWidth 已不再使用，保留参数仅为兼容旧调用点
 * @param contained 是否带圆形底座
 * @param progress 传入时使用定量进度版本（0f..1f）
 */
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
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val fraction = progress?.invoke()

    if (fraction != null) {
        // 定量进度：静止圆弧，从 12 点方向顺时针
        Canvas(target) {
            val stroke = this.size.minDimension * .12f
            val diameter = this.size.minDimension - stroke
            val topLeft = Offset((this.size.width - diameter) / 2f, (this.size.height - diameter) / 2f)
            val area = Size(diameter, diameter)
            if (contained) {
                drawCircle(containerColor, this.size.minDimension / 2f)
            }
            drawArc(track, 0f, 360f, false, topLeft, area, style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * fraction.coerceIn(0f, 1f), false, topLeft, area,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        return
    }

    // 加载动画统一走官方 Miuix 组件：一个圆环 + 里面一颗小点绕圈
    if (contained) {
        Box(
            modifier = target.background(containerColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            InfiniteProgressIndicator(
                color = color,
                size = (size ?: 24.dp) * 0.62f
            )
        }
    } else {
        InfiniteProgressIndicator(
            modifier = modifier,
            color = color,
            size = size ?: 24.dp
        )
    }
}
