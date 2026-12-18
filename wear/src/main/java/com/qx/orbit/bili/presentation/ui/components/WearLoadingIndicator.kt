package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme

/**
 * 全应用统一的加载指示器（miuix 版）。
 *
 * 换成 miuix-wear 那套粗圆弧转圈：粗描边、圆头、#277AF7 高亮色，跑一圈约 900ms，
 * 弧长在 40°~300° 之间来回伸缩，比原来 M3 的变形多边形在圆表上更收敛、也更好认。
 *
 * [contained] = true 时在圆弧底下垫一层圆形底座（默认 surfaceContainerHigh）。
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

    val transition = rememberInfiniteTransition(label = "miuixSpin")
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "rotation"
    )
    val sweep by transition.animateFloat(
        initialValue = 40f, targetValue = 300f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sweep"
    )

    Canvas(target) {
        val side = this.size.minDimension
        val stroke = side * .12f
        val diameter = side - stroke
        val topLeft = Offset((this.size.width - diameter) / 2f, (this.size.height - diameter) / 2f)
        val area = Size(diameter, diameter)
        if (contained) {
            drawCircle(containerColor, side / 2f)
        }
        rotate(rotation) {
            drawArc(
                color, -90f, sweep, false, topLeft, area,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
    }
}
