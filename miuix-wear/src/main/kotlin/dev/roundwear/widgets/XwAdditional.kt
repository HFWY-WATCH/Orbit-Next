package dev.roundwear.widgets

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlin.math.*

@Composable
fun XwInputRow(value: String, hint: String, onClick: () -> Unit, modifier: Modifier = Modifier,
               leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF222222))
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { leading() }
        XwLabel(value.ifEmpty { hint }, 16.sp, Modifier.weight(1f), if (value.isEmpty()) XwSecondary else Color.White, maxLines = 1)
        if (trailing != null) Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { trailing() }
    }
}

@Composable
fun XwTip(title: String?, description: String?, modifier: Modifier = Modifier, background: Boolean = true,
          icon: (@Composable () -> Unit)? = null) {
    val shape = RoundedCornerShape(18.dp)
    val surface = if (background) Modifier.background(Color(0xF2333333), shape).border(1.dp, Color(0xFF444444), shape) else Modifier
    Row(modifier.widthIn(max = 142.dp).then(surface).padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Column {
            if (!title.isNullOrEmpty()) XwLabel(title, 16.sp)
            if (!description.isNullOrEmpty()) XwLabel(description, 14.sp, color = XwSecondary)
        }
    }
}

@Composable
fun XwExpandableItem(title: String, expanded: Boolean, onExpandedChange: (Boolean) -> Unit,
                     modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        XwListItem(title, onClick = { onExpandedChange(!expanded) })
        AnimatedVisibility(expanded, enter = expandVertically(tween(300), expandFrom = Alignment.Top),
            exit = shrinkVertically(tween(300), shrinkTowards = Alignment.Top)) { Column(content = content) }
    }
}

@Composable
fun XwLineProgress(value: Float, modifier: Modifier = Modifier, title: String? = null,
                   color: Color = XwBlue, track: Color = XwTrack) {
    val fraction = value.coerceIn(0f, 1f)
    Column(modifier.width(100.dp).progressSemantics(fraction)) {
        if (!title.isNullOrEmpty()) { XwLabel(title, 14.sp); Spacer(Modifier.height(8.dp)) }
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            val start = Offset(center.y, center.y)
            val end = Offset(maxOf(center.y, size.width - center.y), center.y)
            drawLine(track, start, end, size.height, StrokeCap.Round)
            if (fraction > 0f) drawLine(color, start, start + (end - start) * fraction, 6.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
fun XwStepProgressItem(title: String, value: Int, range: IntRange, decreaseLabel: String, increaseLabel: String,
                       onValueChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    require(!range.isEmpty() && value in range)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Color(0xFF222222))
        .padding(horizontal = 12.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        XwLabel(title, 16.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            @Composable fun Step(label: String, glyph: String, enabled: Boolean, onClick: () -> Unit) {
                Box(Modifier.size(32.dp)
                    .semantics { contentDescription = label }
                    .xwButtonPress(enabled, onClick)
                    .clip(RoundedCornerShape(50)).xwBloomStroke(XwGlass.Regular, 16.dp),
                    contentAlignment = Alignment.Center) { XwLabel(glyph, 18.sp, color = if (enabled) Color.White else XwSecondary) }
            }
            Step(decreaseLabel, "−", value > range.first) { onValueChange(value - 1) }
            val span = range.last.toLong() - range.first
            XwLineProgress(if (span == 0L) 1f else (value.toLong() - range.first).toFloat() / span, Modifier.weight(1f))
            Step(increaseLabel, "+", value < range.last) { onValueChange(value + 1) }
        }
    }
}

@Composable
fun XwOrbitProgress(value: Float, modifier: Modifier = Modifier, clockwise: Boolean = true,
                    color: Color = XwSecondary, track: Color = XwSecondary) {
    val fraction = value.coerceIn(0f, 1f)
    Canvas(modifier.size(30.dp).progressSemantics(fraction)) {
        val unit = size.minDimension / 30
        drawCircle(track, size.minDimension / 2 - 1.5f * unit, style = Stroke(3 * unit))
        val angle = fraction * 2 * PI * (if (clockwise) 1 else -1)
        drawCircle(color, 3 * unit, center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (6 * unit))
    }
}

/** Three by four keypad with mirrored bevel keys in the corners of its last row. */
@Composable
fun XwNumericPad(onDigit: (Int) -> Unit, leftLabel: String, onLeft: () -> Unit,
                 rightLabel: String, onRight: () -> Unit, modifier: Modifier = Modifier,
                 left: @Composable BoxScope.() -> Unit, right: @Composable BoxScope.() -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        @Composable fun Digit(digit: Int) {
            XwTextButton(digit.toString(), { onDigit(digit) }, Modifier.size(62.dp, 46.dp), material = XwGlass.Regular)
        }
        for (row in 0..2) Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (column in 1..3) Digit(row * 3 + column)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            XwBevelKey(leftLabel, false, onLeft, content = left)
            Digit(0)
            XwBevelKey(rightLabel, true, onRight, content = right)
        }
    }
}
