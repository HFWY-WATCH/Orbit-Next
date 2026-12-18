package dev.roundwear.widgets

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class EdgeButtonSize(val width: Dp, val height: Dp, val iconSize: Dp) {
    Normal(122.dp, 45.dp, 28.dp),
    Mid(90.dp, 36.dp, 24.dp)
}

enum class EdgeButtonMaterial { Highlight, Regular, Thick }

@Immutable
data class EdgeButtonMotion(
    val size: EdgeButtonSize = EdgeButtonSize.Normal,
    val reveal: Float = 1f,
    val stretch: Dp = 0.dp
)

/** Text action. Pass the motion supplied by FisheyeColumn to follow the scroll gesture. */
@Composable
fun EdgeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    motion: EdgeButtonMotion = EdgeButtonMotion(),
    material: EdgeButtonMaterial = EdgeButtonMaterial.Highlight,
    enabled: Boolean = true,
    textStyle: TextStyle = TextStyle(color = Color.White, fontSize = if (motion.size == EdgeButtonSize.Mid) 14.sp else 15.sp)
) {
    EdgeButton(onClick, modifier, motion, material, enabled) {
        BasicText(
            text = text,
            modifier = Modifier.padding(horizontal = if (motion.size == EdgeButtonSize.Mid) 12.dp else 16.dp).alpha(motion.reveal.coerceIn(0f, 1f)),
            style = textStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Icon action using the firmware's normal or mid icon dimensions. */
@Composable
fun EdgeIconButton(
    painter: Painter,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    motion: EdgeButtonMotion = EdgeButtonMotion(),
    material: EdgeButtonMaterial = EdgeButtonMaterial.Highlight,
    enabled: Boolean = true
) {
    EdgeButton(onClick, modifier, motion, material, enabled) {
        Image(painter, contentDescription, Modifier.size(motion.size.iconSize))
    }
}

/** Custom content, including an icon with its own accessibility description. */
@Composable
fun EdgeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    motion: EdgeButtonMotion = EdgeButtonMotion(),
    material: EdgeButtonMaterial = EdgeButtonMaterial.Highlight,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val reveal = motion.reveal.coerceIn(0f, 1f)
    if (reveal <= 0f) return
    val resources = LocalContext.current.resources
    val source = remember(resources) {
        resources.openRawResource(R.raw.roundwear_edge).bufferedReader().use { it.readText() }
    }
    val pxPerDp = LocalDensity.current.density
    val shader = if (Build.VERSION.SDK_INT >= 33) {
        remember(source, material, pxPerDp) { edgeShader(source, material, pxPerDp) }
    } else null
    val brush = remember(shader) { shader?.let { ShaderBrush(it) } }
    val dimensions = motion.size
    val height = dimensions.height + motion.stretch.coerceIn(0.dp, 90.dp - dimensions.height)
    Box(
        modifier.size(dimensions.width, height)
            .graphicsLayer {
                transformOrigin = TransformOrigin(.5f, 1f)
                scaleX = reveal
                scaleY = reveal
                alpha = if (enabled) 1f else .45f
            }
            .xwButtonPress(enabled, onClick)
            .drawBehind {
                if (shader != null && brush != null) {
                    shader.setFloatUniform("uViewSize", size.width, size.height)
                    shader.setFloatUniform("uDrawableSize", size.width, size.height)
                    drawRect(brush)
                } else {
                    val fill = when (material) {
                        EdgeButtonMaterial.Highlight -> Color(0xFF2F5BB8)
                        EdgeButtonMaterial.Regular -> Color(0xFF1F1F1F)
                        EdgeButtonMaterial.Thick -> Color(0xFF2C2C2C)
                    }
                    drawRoundRect(fill, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2, size.height / 2))
                }
            }
            .padding(bottom = 3.dp),
        contentAlignment = Alignment.Center,
        content = content
    )
}

private fun edgeShader(source: String, material: EdgeButtonMaterial, pxPerDp: Float): RuntimeShader {
    val color = when (material) {
        EdgeButtonMaterial.Highlight -> floatArrayOf(.28f, .53f, 1f, 1f)
        EdgeButtonMaterial.Regular -> floatArrayOf(.12f, .12f, .12f, 1f)
        EdgeButtonMaterial.Thick -> floatArrayOf(1f, 1f, 1f, .12f)
    }
    val highlight = material == EdgeButtonMaterial.Highlight
    return RuntimeShader(source).apply {
        setFloatUniform("uContentColor", color)
        setFloatUniform("uRectRatio", .31868133f)
        setFloatUniform("uStrokeWidth", 2f * pxPerDp)
        setFloatUniform("uInnerBlurRadius", 2f * pxPerDp)
        setFloatUniform("uStrokeColor", 1f, 1f, 1f, if (highlight) .05f else .01f)
        setFloatUniform("uLightDir1", 0f, 0f, -1f)
        setFloatUniform("uLightDir2", 0f, -.19611613f, -.9805807f)
        setFloatUniform("uLightColor1", 1f, 1f, 1f, if (highlight) .4f else .2f)
        setFloatUniform("uLightColor2", 1f, 1f, 1f, if (highlight) .1f else .05f)
        setFloatUniform("uStretchHeight", 91f * pxPerDp)
        setFloatUniform("uMaxHeightD", 15f * pxPerDp)
        setFloatUniform("uRectStretchRatio", 1.35f)
    }
}
