package dev.roundwear.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.RotaryScrollableBehavior
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.asin

private data class ArcRange(val start: Float, val extent: Float, val contentPixels: Float)
private val NoScroll = ArcRange(0f, 1f, 0f)

private fun itemRange(count: Int, viewport: Int, first: Float, last: Float,
                      backward: Boolean, forward: Boolean): ArcRange {
    if (count == 0 || viewport <= 0 || (!backward && !forward)) return NoScroll
    val span = (last - first).coerceIn(.001f, count.toFloat())
    val extent = span / count
    val start = when {
        !backward -> 0f
        !forward -> 1f - extent
        else -> (first / count).coerceIn(0f, 1f - extent)
    }
    return ArcRange(start, extent, viewport / extent)
}

/** Wrap the list and pass the same state to both. The crown event continues to the focused list. */
@Composable
fun XwScrollFrame(state: TransformingLazyColumnState, modifier: Modifier = Modifier, autoHide: Boolean = true,
                  content: @Composable BoxScope.() -> Unit) {
    val range by remember(state) { derivedStateOf {
        val layout = state.layoutInfo
        val items = layout.visibleItems
        val first = items.firstOrNull()
        val last = items.lastOrNull()
        if (first == null || last == null) NoScroll else {
            val height = layout.viewportSize.height
            val from = first.index + (-first.offset.toFloat() / first.transformedHeight.coerceAtLeast(1)).coerceIn(0f, 1f)
            val to = last.index + ((height - last.offset).toFloat() / last.transformedHeight.coerceAtLeast(1)).coerceIn(0f, 1f)
            itemRange(layout.totalItemsCount, height, from, to, state.canScrollBackward, state.canScrollForward)
        }
    } }
    ScrollFrame(modifier, range, state.isScrollInProgress, autoHide, { state.stopScroll() }, { state.dispatchRawDelta(it) }, content)
}

@Composable
fun XwScrollFrame(state: ScrollState, modifier: Modifier = Modifier, autoHide: Boolean = true,
                  content: @Composable BoxScope.() -> Unit) {
    val max = state.maxValue
    val range = if (max == Int.MAX_VALUE || max == 0 || state.viewportSize == 0) NoScroll else {
        val total = state.viewportSize.toFloat() + max
        ArcRange(state.value / total, state.viewportSize / total, total)
    }
    ScrollFrame(
        modifier, range, state.isScrollInProgress, autoHide,
        { state.stopScroll() }, { state.dispatchRawDelta(it) }, content,
        rotaryBehavior = RotaryScrollableDefaults.behavior(state)
    )
}

@Composable
fun XwScrollFrame(state: LazyListState, modifier: Modifier = Modifier, autoHide: Boolean = true,
                  content: @Composable BoxScope.() -> Unit) {
    val range by remember(state) { derivedStateOf {
        val layout = state.layoutInfo
        val first = layout.visibleItemsInfo.firstOrNull()
        val last = layout.visibleItemsInfo.lastOrNull()
        if (first == null || last == null) NoScroll else {
            val from = first.index + ((layout.viewportStartOffset - first.offset).toFloat() / first.size.coerceAtLeast(1)).coerceIn(0f, 1f)
            val to = last.index + ((layout.viewportEndOffset - last.offset).toFloat() / last.size.coerceAtLeast(1)).coerceIn(0f, 1f)
            itemRange(layout.totalItemsCount, layout.viewportEndOffset - layout.viewportStartOffset, from, to,
                state.canScrollBackward, state.canScrollForward)
        }
    } }
    val reversed by remember(state) { derivedStateOf { state.layoutInfo.reverseLayout } }
    ScrollFrame(
        modifier, range, state.isScrollInProgress, autoHide,
        { state.stopScroll() }, { state.dispatchRawDelta(it) }, content,
        rotaryBehavior = RotaryScrollableDefaults.behavior(state),
        reverseRotaryDirection = reversed
    )
}

@Composable
private fun ScrollFrame(modifier: Modifier, range: ArcRange, moving: Boolean, autoHide: Boolean,
                        stop: suspend () -> Unit, scroll: (Float) -> Unit, content: @Composable BoxScope.() -> Unit,
                        rotaryBehavior: RotaryScrollableBehavior? = null, reverseRotaryDirection: Boolean = false) {
    var pressed by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var crownTick by remember { mutableLongStateOf(0) }
    var crown by remember { mutableStateOf(false) }
    LaunchedEffect(crownTick) {
        if (crownTick != 0L) {
            crown = true
            delay(200)
            crown = false
        }
    }
    val scrollable = range.extent < 1f
    LaunchedEffect(range.start, moving, pressed, crown, autoHide, scrollable) {
        visible = scrollable
        if (autoHide && !moving && !pressed && !crown) { delay(1000); visible = false }
    }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(300), label = "scroll arc opacity")
    val latestRange by rememberUpdatedState(range)
    val latestStop by rememberUpdatedState(stop)
    val latestScroll by rememberUpdatedState(scroll)
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val rotary = if (rotaryBehavior == null) Modifier else Modifier
        .requestFocusOnHierarchyActive()
        .rotaryScrollable(rotaryBehavior, focusRequester, reverseDirection = reverseRotaryDirection)
    BoxWithConstraints(
        modifier.fillMaxSize()
            .onPreRotaryScrollEvent { crownTick++; false }
            .then(rotary)
    ) {
        content()
        if (scrollable && alpha > 0f) {
            Canvas(Modifier.matchParentSize()) {
                val width = 4.dp.toPx()
                val radius = size.minDimension / 2 - 3.5.dp.toPx() - width / 2
                if (radius <= 0f) return@Canvas
                val chord = (if (pressed) 132.dp else 60.dp).toPx()
                val sweep = Math.toDegrees(2 * asin(((chord - width) / (2 * radius)).coerceIn(0f, 1f).toDouble())).toFloat()
                val start = -sweep / 2
                val corner = Offset(center.x - radius, center.y - radius)
                val bounds = Size(radius * 2, radius * 2)
                val stroke = Stroke(width, cap = StrokeCap.Round)
                drawArc(if (crown) Color(0x33317AFF) else Color(0xFF404040), start, sweep, false, corner, bounds, alpha, style = stroke)
                drawArc(if (crown) Color(0xFF317AFF) else Color.White, start + range.start * sweep,
                    range.extent * sweep, false, corner, bounds, alpha, style = stroke)
            }
            // Only the narrow strip at the outer rim intercepts touch.
            Box(Modifier.align(Alignment.Center).offset(x = minOf(maxWidth, maxHeight) / 2 - 12.5.dp)
                .size(21.dp, 132.dp).pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        pressed = true
                        scope.launch { latestStop() }
                        try {
                            var lastY = down.position.y
                            do {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                val dy = change.position.y - lastY
                                if (dy != 0f) latestScroll(dy / size.height * latestRange.contentPixels)
                                change.consume()
                                lastY = change.position.y
                            } while (change.pressed)
                        } finally { pressed = false }
                    }
                })
        }
    }
}
