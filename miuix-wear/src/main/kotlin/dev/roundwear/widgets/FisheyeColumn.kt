package dev.roundwear.widgets

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScrollProgress
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnState
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A virtualized round-screen list. Each row can have a different height.
 * The optional edge slot is anchored to the viewport and follows the list's bottom overscroll.
 */
@Composable
fun FisheyeColumn(
    count: Int,
    modifier: Modifier = Modifier,
    state: TransformingLazyColumnState = rememberTransformingLazyColumnState(),
    key: ((Int) -> Any)? = null,
    horizontalPadding: Dp = 12.dp,
    topPadding: Dp = 16.dp,
    bottomPadding: Dp = 16.dp,
    spacing: Dp = 4.dp,
    edgeSize: EdgeButtonSize = EdgeButtonSize.Normal,
    fixedEdgeButton: Boolean = false,
    edgeButton: (@Composable (EdgeButtonMotion) -> Unit)? = null,
    itemContent: @Composable (Int) -> Unit
) {
    FisheyeColumn(count, { false }, modifier, state, key, horizontalPadding, topPadding,
        bottomPadding, spacing, edgeSize, fixedEdgeButton, edgeButton, itemContent)
}

/** A title or other fixed-scale row can opt out of the firmware's fisheye curve. */
@Composable
fun FisheyeColumn(
    count: Int,
    excludeFromFisheye: (Int) -> Boolean,
    modifier: Modifier = Modifier,
    state: TransformingLazyColumnState = rememberTransformingLazyColumnState(),
    key: ((Int) -> Any)? = null,
    horizontalPadding: Dp = 12.dp,
    topPadding: Dp = 16.dp,
    bottomPadding: Dp = 16.dp,
    spacing: Dp = 4.dp,
    edgeSize: EdgeButtonSize = EdgeButtonSize.Normal,
    fixedEdgeButton: Boolean = false,
    edgeButton: (@Composable (EdgeButtonMotion) -> Unit)? = null,
    itemContent: @Composable (Int) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val hasEdge = edgeButton != null
    val heightPx = with(density) { edgeSize.height.toPx() }
    val maxStretch = with(density) { (90.dp - edgeSize.height).toPx() }
    val pull = remember(state, maxStretch, hasEdge) { BottomPull(state, maxStretch, scope) }
    DisposableEffect(pull) { onDispose { pull.cancel() } }
    val reserved = if (hasEdge) edgeSize.height + bottomPadding else bottomPadding
    val reveal by remember(state, hasEdge, fixedEdgeButton, heightPx) {
        derivedStateOf {
            when {
                !hasEdge -> 0f
                fixedEdgeButton -> 1f
                else -> (1f - remainingAtEnd(state) / heightPx).coerceIn(0f, 1f)
            }
        }
    }

    if (hasEdge && !fixedEdgeButton) {
        LaunchedEffect(state, heightPx) {
            var wasMoving = false
            var pendingSnap: Job? = null
            snapshotFlow { state.isScrollInProgress }.collect { moving ->
                if (moving) {
                    wasMoving = true
                    pendingSnap?.cancel()
                } else if (wasMoving) {
                    wasMoving = false
                    pendingSnap = launch {
                        // A new scroll cancels the wait for the edge button to settle.
                        delay(150)
                        pendingSnap = null
                        if (!state.isScrollInProgress) {
                            val left = remainingAtEnd(state)
                            if (left > 1f && left < heightPx - 1f) {
                                val delta = if (left <= heightPx / 2) left else left - heightPx
                                state.animateScrollBy(delta)
                            }
                        }
                    }
                }
            }
        }
    }
    // Crown and accessibility scrolling can also arrive as UserInput. Stretch only during a touch.
    val gestures = if (!hasEdge) Modifier else Modifier.nestedScroll(pull).pointerInput(pull) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            pull.beginTouch()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                pull.endTouch()
            }
        }
    }
    val rotaryBehavior = RotaryScrollableDefaults.behavior(state)
    val rotary = if (hasEdge) {
        val focusRequester = remember { FocusRequester() }
        // The button is a sibling of the list and can hold focus.
        Modifier.requestFocusOnHierarchyActive().rotaryScrollable(rotaryBehavior, focusRequester)
    } else Modifier
    Box(modifier.clipToBounds().then(gestures).then(rotary)) {
        TransformingLazyColumn(
            modifier = Modifier.fillMaxSize().graphicsLayer { translationY = -pull.distance },
            state = state,
            rotaryScrollableBehavior = if (hasEdge) null else rotaryBehavior,
            overscrollEffect = null,
            contentPadding = PaddingValues(
                start = horizontalPadding, end = horizontalPadding,
                top = topPadding, bottom = reserved
            ),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            items(count = count, key = key) { index ->
                val rowModifier = if (excludeFromFisheye(index)) Modifier else Modifier
                        .transformedHeight { height, progress -> (height * progress.fisheyeScale()).roundToInt() }
                        .graphicsLayer {
                            val scale = scrollProgress.fisheyeScale()
                            // The list places the already-compensated top; draw into that same span.
                            transformOrigin = TransformOrigin(.5f, 0f)
                            scaleX = scale
                            scaleY = scale
                        }
                Box(Modifier.fillMaxWidth().then(rowModifier), contentAlignment = Alignment.Center) { itemContent(index) }
            }
        }
        if (hasEdge && fixedEdgeButton) {
            val normal = edgeSize == EdgeButtonSize.Normal
            val maskHeight = if (normal) 60.dp else 45.dp
            val solidStart = if (normal) 37f / 60f else 26f / 45f
            Spacer(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maskHeight)
                    .background(Brush.verticalGradient(0f to Color.Transparent, solidStart to Color.Black, 1f to Color.Black))
            )
        }
        if (edgeButton != null && reveal > 0f) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)) {
                edgeButton(EdgeButtonMotion(edgeSize, reveal, with(density) { pull.distance.toDp() }))
            }
        }
    }
}

private fun TransformingLazyColumnItemScrollProgress.fisheyeScale(): Float {
    if (isUnspecified) return 1f
    return fisheyeScaleAt((topOffsetFraction + bottomOffsetFraction) * .5f)
}

internal fun fisheyeScaleAt(centerFraction: Float): Float {
    val distance = abs(centerFraction - .5f)
    return when {
        distance <= .14166667f -> 1f
        distance <= .39583334f -> 1f - .2f * (distance - .14166667f) / (.39583334f - .14166667f)
        distance < .5833333f -> .8f - .3f * (distance - .39583334f) / (.5833333f - .39583334f)
        else -> .5f
    }
}

private fun remainingAtEnd(state: TransformingLazyColumnState): Float {
    val layout = state.layoutInfo
    if (layout.viewportSize.height == 0) return Float.POSITIVE_INFINITY
    if (!state.canScrollForward) return 0f
    val last = layout.visibleItems.lastOrNull() ?: return Float.POSITIVE_INFINITY
    if (last.index != layout.totalItemsCount - 1) return Float.POSITIVE_INFINITY
    return (last.offset + last.transformedHeight + layout.afterContentPadding - layout.viewportSize.height)
        .coerceAtLeast(0).toFloat()
}

private class BottomPull(
    val state: TransformingLazyColumnState,
    val limit: Float,
    val scope: CoroutineScope
) : NestedScrollConnection {
    var distance by mutableFloatStateOf(0f)
        private set
    private var settling: Job? = null
    private var touching = false

    fun beginTouch() {
        touching = true
    }

    fun endTouch() {
        touching = false
        release()
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!touching || source != NestedScrollSource.UserInput || distance == 0f) return Offset.Zero
        settling?.cancel()
        if (available.y <= 0f) return Offset.Zero
        val consumed = available.y.coerceAtMost(distance)
        distance = (distance - consumed).coerceAtLeast(0f)
        return Offset(0f, consumed)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!touching || source != NestedScrollSource.UserInput || available.y >= 0f || state.canScrollForward) {
            return Offset.Zero
        }
        settling?.cancel()
        distance = (distance - available.y / 2f).coerceAtMost(limit)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (distance == 0f) return Velocity.Zero
        release()
        return Velocity(0f, available.y)
    }

    fun release() {
        if (distance == 0f || settling?.isActive == true) return
        settling = scope.launch {
            animate(distance, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 420f)) { value, _ ->
                distance = value.coerceAtLeast(0f)
            }
        }
    }

    fun cancel() { settling?.cancel() }
}
