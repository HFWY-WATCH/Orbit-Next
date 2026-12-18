package dev.roundwear.widgets

import android.graphics.Color as AndroidColor
import android.widget.TextClock
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun XwClock(modifier: Modifier = Modifier, size: TextUnit = 16.sp) {
    val px = with(LocalDensity.current) { size.toPx() }
    AndroidView(modifier = modifier, factory = { context -> TextClock(context).apply {
        format12Hour = "h:mm"
        format24Hour = "HH:mm"
        letterSpacing = 0f
        setTextColor(AndroidColor.WHITE)
        includeFontPadding = false
    } }, update = { it.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px) })
}

@Composable
fun XwTimeTitleBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null, curved: Boolean = true) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (curved) XwArcClock() else XwClock()
        XwTitleBar(title, onBack = onBack)
    }
}

/** Press-origin ripple from RippleView's 400 ms expanding-circle mode. */
fun Modifier.xwRipple(color: Color = Color.White, centered: Boolean = false): Modifier = composed {
    val phase = remember { Animatable(1f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    clipToBounds().pointerInput(centered) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            origin = down.position
            scope.launch { phase.snapTo(0f); phase.animateTo(1f, tween(400, easing = LinearEasing)) }
        }
    }.drawWithContent {
        drawContent()
        val t = phase.value
        if (t < 1f) drawCircle(color, size.maxDimension * t, if (centered) center else origin, (90f / 255) * (1 - t))
    }
}

/** Trailing swipe menu with the SDK's half-width threshold and 300 ms settling duration. */
@Composable
fun XwSwipeItem(open: Boolean, onOpenChange: (Boolean) -> Unit, menuWidth: Dp,
                modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit, content: @Composable () -> Unit) {
    require(menuWidth > 0.dp)
    val width = with(LocalDensity.current) { menuWidth.toPx() }
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1f else 1f
    var drag by remember { mutableFloatStateOf(Float.NaN) }
    val resting by animateFloatAsState(if (open) width else 0f, tween(300), label = "menu")
    val notify by rememberUpdatedState(onOpenChange)
    val current by rememberUpdatedState(resting)
    Box(modifier.fillMaxWidth().clipToBounds(), contentAlignment = Alignment.CenterEnd) {
        if (open || !drag.isNaN() || resting > 0f) Row(Modifier.width(menuWidth), content = actions)
        Box(Modifier.fillMaxWidth().absoluteOffset { IntOffset((sign * (if (drag.isNaN()) resting else drag)).roundToInt(), 0) }
            .pointerInput(width, sign) {
                detectHorizontalDragGestures(onDragStart = { drag = current }, onDragCancel = { drag = Float.NaN },
                    onDragEnd = { notify(drag > width / 2); drag = Float.NaN }) { change, dx ->
                    change.consume()
                    drag = (drag + sign * dx).coerceIn(0f, width)
                }
            }) { content() }
    }
}

/** Minute changes, format preference and time zone are handled by the platform clock. */
@Composable
fun XwArcClock(modifier: Modifier = Modifier, size: TextUnit = 16.sp) {
    val density = LocalDensity.current
    val textPx = with(density) { size.toPx() }
    val height = with(density) { (textPx + 10f).toDp() }
    AndroidView(modifier = modifier.size(70.dp, height), factory = { context ->
        object : TextClock(context) {
            private val arc = android.graphics.Path()
            init {
                format12Hour = "h:mm"
                format24Hour = "HH:mm"
                setTextColor(AndroidColor.WHITE)
                letterSpacing = .097f
                paint.textAlign = android.graphics.Paint.Align.CENTER
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                val metrics = resources.displayMetrics
                val screenWidth = metrics.widthPixels.toFloat()
                arc.rewind()
                arc.addArc(0f, 0f, screenWidth, metrics.heightPixels.toFloat(), 180f, 180f)
                val fm = paint.fontMetrics
                val baseline = (fm.bottom - fm.top + textSize.toInt() + 10) / 2f - fm.bottom
                canvas.save()
                canvas.translate((width - screenWidth) / 2f, 0f)
                paint.color = currentTextColor
                canvas.drawTextOnPath(text.toString(), arc, 0f, baseline, paint)
                canvas.restore()
            }
        }
    }, update = { it.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textPx) })
}
