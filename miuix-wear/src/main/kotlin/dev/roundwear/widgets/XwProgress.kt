package dev.roundwear.widgets

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
fun XwRectProgress(value: Float, modifier: Modifier = Modifier, onValueChange: ((Float) -> Unit)? = null,
                   color: Color = Color.White, track: Color = Color(0xFF333333),
                   icon: (@Composable (filled: Boolean) -> Unit)? = null) {
    val fraction = value.coerceIn(0f, 1f)
    val setter by rememberUpdatedState(onValueChange)
    val input = if (onValueChange == null) Modifier else Modifier.semantics {
        setProgress { setter?.invoke(it.coerceIn(0f, 1f)); true }
    }.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            setter?.invoke((1f - down.position.y / size.height).coerceIn(0f, 1f))
            do {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                setter?.invoke((1f - change.position.y / size.height).coerceIn(0f, 1f))
                change.consume()
            } while (change.pressed)
        }
    }
    BoxWithConstraints(modifier.size(48.dp, 141.dp).then(input).progressSemantics(fraction)
        .clip(XwSmoothShape(14.dp)).background(track)) {
        Spacer(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(fraction).background(color))
        val iconFilled = maxHeight * fraction >= 17.dp
        if (icon != null) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(18.dp),
            contentAlignment = Alignment.Center) { icon(iconFilled) }
    }
}

@Composable
fun XwCircleProgress(value: Int, maximum: Int = 100, unit: String = "", modifier: Modifier = Modifier,
                     color: Color = Color.Red, track: Color = Color(0xAAE8302B)) {
    require(maximum > 0)
    val fraction = (value.toFloat() / maximum).coerceIn(0f, 1f)
    Box(modifier.size(30.dp).progressSemantics(fraction), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val trackWidth = 5.dp.toPx().coerceAtMost(size.minDimension / 2)
            val diameter = size.minDimension - trackWidth
            val tl = Offset(center.x - diameter / 2, center.y - diameter / 2)
            val area = Size(diameter, diameter)
            drawArc(track, 0f, 360f, false, tl, area, style = Stroke(trackWidth))
            drawArc(color, -90f, 360 * fraction, false, tl, area, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            XwLabel(value.toString(), 8.sp, Modifier.alignByBaseline(), maxLines = 1)
            if (unit.isNotEmpty()) XwLabel(unit, 4.sp, Modifier.alignByBaseline(), maxLines = 1)
        }
    }
}

/** The dot-only mode of PageArcIndicatorDrawable, sized to the round viewport. */
@Composable
fun XwPageArcIndicator(page: Float, count: Int, modifier: Modifier = Modifier, centerAngle: Float = 90f) {
    if (count < 2) return
    Canvas(modifier.fillMaxSize()) {
        val pos = page.coerceIn(0f, count - 1f)
        val slots = min(count, 6)
        val origin = (pos - (slots - 1) / 2f).coerceIn(0f, (count - slots).toFloat())
        val dot = size.minDimension * (5f / 480f)
        val radius = size.minDimension / 2 - dot - 2.dp.toPx()
        for (i in floor(origin).toInt()..min(count - 1, ceil(origin + slots - 1).toInt())) {
            val slot = i - origin
            val edge = min(slot + 1, slots - slot).coerceIn(0f, 1f)
            val angle = Math.toRadians((centerAngle + (slot - (slots - 1) / 2f) * 5.5f).toDouble())
            val selected = (1f - abs(i - pos)).coerceIn(0f, 1f)
            drawCircle(lerp(XwTrack, Color.White, selected), dot * edge,
                Offset(center.x + radius * cos(angle).toFloat(), center.y + radius * sin(angle).toFloat()))
        }
    }
}

@Composable
fun XwRateProgress(label: String, value: Float, modifier: Modifier = Modifier, clockwise: Boolean = true,
                   color: Color = XwSecondary, track: Color = XwSecondary) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        XwOrbitProgress(value, clockwise = clockwise, color = color, track = track)
        XwLabel(label, 14.sp, color = XwSecondary)
    }
}
