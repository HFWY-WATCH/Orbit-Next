package dev.roundwear.widgets

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import kotlin.math.hypot
import kotlin.math.sqrt

enum class XwGlass { Regular, Thick, Highlight, Card }
enum class XwTextButtonSize(val width: Dp, val height: Dp) {
    Normal(144.dp, 48.dp), Medium(88.dp, 40.dp), Small(80.dp, 32.dp), Shortest(60.dp, 32.dp)
}
enum class XwIconButtonSize(val width: Dp, val height: Dp) {
    Capsule(69.dp, 48.dp), Circle(56.dp, 56.dp), SmallCircle(48.dp, 48.dp)
}

@Composable
internal fun shaderText(resource: Int): String {
    val resources = LocalContext.current.resources
    return remember(resources, resource) { resources.openRawResource(resource).bufferedReader().use { it.readText() } }
}

private fun RuntimeShader.contentColor(material: XwGlass) {
    val rgba = when (material) {
        XwGlass.Regular -> floatArrayOf(.12f, .12f, .12f, 1f)
        XwGlass.Highlight -> floatArrayOf(.28f, .53f, 1f, 1f)
        else -> floatArrayOf(1f, 1f, 1f, .12f)
    }
    setFloatUniform("uContentColor", rgba)
}

/** Paints the firmware's directional inner light and outer stroke behind the content. */
fun Modifier.xwBloomStroke(material: XwGlass, radius: Dp): Modifier = composed {
    // AGSL 的 RuntimeShader 从 API 33 才有；低版本退回纯色胶囊 + 细描边，保证还能用。
    if (Build.VERSION.SDK_INT < 33) {
        val fill = when (material) {
            XwGlass.Highlight -> Color(0xFF2F5BB8)
            XwGlass.Regular -> Color(0xFF1F1F1F)
            XwGlass.Thick -> Color(0xFF2C2C2C)
            XwGlass.Card -> Color(0xFF1E1E1E)
        }
        return@composed drawBehind {
            drawRect(fill)
            drawRect(Color.White.copy(alpha = .14f), style = Stroke(1.dp.toPx()))
        }
    }
    val source = shaderText(R.raw.roundwear_bloom)
    drawWithCache {
        val r = radius.toPx().coerceIn(0f, size.minDimension / 2)
        val card = material == XwGlass.Card
        val highlight = material == XwGlass.Highlight
        val shader = RuntimeShader(source).apply {
            contentColor(material)
            setFloatUniform("uResolution", size.width, size.height)
            setFloatUniform("originRadiusArr", r, r, r, r)
            setFloatUniform("uStrokeWidth", 2.dp.toPx())
            setFloatUniform("uInnerBlurRadius", (if (card) 4.dp else 2.dp).toPx())
            setFloatUniform("uStrokeColor", 1f, 1f, 1f, when { card -> .03f; highlight -> .05f; else -> .01f })
            setFloatUniform("uLightDir1", 0f, if (card) -.857493f else 0f, if (card) -.514496f else -1f)
            setFloatUniform("uLightDir2", 0f, if (card) .099504f else -.196116f, if (card) -.995037f else -.980581f)
            setFloatUniform("uLightColor1", 1f, 1f, 1f, when { card -> .15f; highlight -> .4f; else -> .2f })
            setFloatUniform("uLightColor2", 1f, 1f, 1f, when { card -> .04f; highlight -> .1f; else -> .05f })
        }
        val brush = ShaderBrush(shader)
        onDrawBehind { drawRect(brush) }
    }
}

@Composable
fun XwTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                 size: XwTextButtonSize = XwTextButtonSize.Normal,
                 material: XwGlass = XwGlass.Highlight, enabled: Boolean = true) {
    Box(
        modifier.size(size.width, size.height)
            .xwButtonPress(enabled, onClick)
            .alpha(if (enabled) 1f else .45f)
            .clip(RoundedCornerShape(50)).xwBloomStroke(material, size.height / 2),
        contentAlignment = Alignment.Center
    ) {
        XwLabel(text, if (size == XwTextButtonSize.Normal) 18.sp else 16.sp, maxLines = 1)
    }
}

@Composable
fun XwIconButton(description: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                 size: XwIconButtonSize = XwIconButtonSize.Capsule, material: XwGlass = XwGlass.Regular,
                 enabled: Boolean = true, icon: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.size(size.width, size.height)
            .semantics { contentDescription = description }
            .xwButtonPress(enabled, onClick)
            .alpha(if (enabled) 1f else .45f)
            .clip(RoundedCornerShape(50)).xwBloomStroke(material, size.height / 2),
        contentAlignment = Alignment.Center, content = icon
    )
}

/** Left or mirrored right bottom corner key from the watch numeric pad. */
@Composable
fun XwBevelKey(description: String, right: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
               material: XwGlass = XwGlass.Regular, content: @Composable BoxScope.() -> Unit) {
    if (Build.VERSION.SDK_INT < 33) {
        Box(
            modifier.size(62.dp, 46.dp)
                .semantics { contentDescription = description }
                .xwButtonPress(onClick = onClick)
                .drawBehind {
                    drawRect(Color(0xFF1F1F1F))
                    drawRect(Color.White.copy(alpha = .14f), style = Stroke(1.dp.toPx()))
                },
            contentAlignment = Alignment.Center,
            content = content
        )
        return
    }
    val source = shaderText(R.raw.roundwear_bevel)
    Box(
        modifier.size(62.dp, 46.dp)
            .semantics { contentDescription = description }
            .xwButtonPress(onClick = onClick)
            .drawWithCache {
                val unit = size.minDimension / 92f
                val corner = 20 * unit
                val outer = 233 * unit
                val dx = size.width - 2 * corner
                val dy = size.height - 2 * corner
                val chord = hypot(dx, dy).coerceAtLeast(.001f)
                val distance = outer - corner
                val normal = sqrt((distance * distance - chord * chord / 4).coerceAtLeast(0f)) / chord
                val cx = size.width / 2 + dy * normal
                val cy = size.height / 2 - dx * normal
                val ratio = outer / distance.coerceAtLeast(.001f)
                val shader = RuntimeShader(source).apply {
                    contentColor(material)
                    setFloatUniform("uResolution", size.width, size.height)
                    setFloatUniform("originRadiusArr", corner, 40 * unit, outer, corner)
                    setFloatUniform("uGeoOffset", outer - cx, outer - cy)
                    setFloatUniform("uPointCoord", cx + (corner - cx) * ratio, cy + (corner - cy) * ratio,
                        cx + (size.width - corner - cx) * ratio, cy + (size.height - corner - cy) * ratio)
                    setFloatUniform("uStrokeWidth", 4 * unit)
                    setFloatUniform("uInnerBlurRadius", 8 * unit)
                    setFloatUniform("uStrokeColor", 1f, 1f, 1f, .03f)
                    setFloatUniform("uLightDir1", 0f, -.957826f, -.287348f)
                    setFloatUniform("uLightDir2", 0f, -1f, 0f)
                    setFloatUniform("uLightColor1", 1f, 1f, 1f, .12f)
                    setFloatUniform("uLightColor2", 1f, 1f, 1f, .06f)
                    setIntUniform("uHorizontalMirror", if (right) 1 else 0)
                }
                val brush = ShaderBrush(shader)
                onDrawBehind { drawRect(brush) }
            },
        contentAlignment = Alignment.Center,
        content = content
    )
}
