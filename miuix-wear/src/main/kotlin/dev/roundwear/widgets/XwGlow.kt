package dev.roundwear.widgets

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

enum class XwGlowShape { Circle, BottomEllipse }

/** OS4 glow profiles, including the shader's 8 x 8 Bayer dithering. */
fun Modifier.xwGlow(
    shape: XwGlowShape = XwGlowShape.Circle,
    color: Color = Color(0xFF006EA1),
    background: Color = if (shape == XwGlowShape.Circle) Color.Black else Color(0xFF12050B),
    peakAlpha: Float = if (shape == XwGlowShape.Circle) .49411765f else .4745098f
): Modifier = composed {
    val circle = shape == XwGlowShape.Circle
    if (Build.VERSION.SDK_INT < 33) {
        return@composed drawWithCache {
            val side = size.minDimension
            if (side <= 0f) return@drawWithCache onDrawBehind {}
            val peak = peakAlpha.coerceIn(0f, 1f)
            val center = if (circle) Offset(size.width * .5f, size.height * .5f)
            else Offset(size.width * .498f, size.height * .793f)
            val brush = Brush.radialGradient(
                listOf(color.copy(alpha = peak * color.alpha), color.copy(alpha = peak * .35f * color.alpha), Color.Transparent),
                center = center,
                radius = if (circle) side * .5f else side * .62f
            )
            onDrawBehind { drawRect(background); drawRect(brush) }
        }
    }
    val source = shaderText(if (circle) R.raw.xw_glow_circle else R.raw.xw_glow_ellipse)
    drawWithCache {
        val side = size.minDimension
        if (side <= 0f) return@drawWithCache onDrawBehind {}
        val shader = RuntimeShader(source).apply {
            if (circle) {
                setFloatUniform("uCenter", size.width * .5f, size.height * .5f)
                setFloatUniform("uInvRadius", 2f / side)
            } else {
                setFloatUniform("uCenter", size.width * .498f, size.height * .793f)
                setFloatUniform("uInvRadius", 1f / (.988f * side), 1f / (.784f * side))
            }
            val peak = peakAlpha.coerceIn(0f, 1f)
            setFloatUniform("uColor", color.red * peak, color.green * peak, color.blue * peak, peak)
            setFloatUniform("uDither", 1f / 255f)
        }
        val brush = ShaderBrush(shader)
        onDrawBehind { drawRect(background); drawRect(brush, alpha = color.alpha) }
    }
}

/** [target] is measured in pixels in the same coordinate system as this overlay. */
@Composable
fun XwHighlightOverlay(target: Rect, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val amount by rememberInfiniteTransition(label = "highlight").animateFloat(
        1f, 1.1f,
        infiniteRepeatable(tween(800, easing = { (1f - kotlin.math.cos(Math.PI * it).toFloat()) / 2 }),
            RepeatMode.Reverse), label = "highlight bounds")
    Box(modifier) {
        content()
        Canvas(Modifier.matchParentSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color(0x99000000))
            if (!target.isEmpty) {
                val extent = target.size * amount
                val origin = target.center - androidx.compose.ui.geometry.Offset(extent.width / 2, extent.height / 2)
                drawRoundRect(Color.Transparent, origin, extent, CornerRadius(50.dp.toPx()), blendMode = BlendMode.Clear)
            }
        }
    }
}
