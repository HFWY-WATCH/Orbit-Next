package com.qx.orbit.bili.presentation.miuix

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.wear.compose.foundation.pager.PagerState
import androidx.wear.compose.material3.CardColors
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.LocalTextStyle
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ProgressIndicatorColors
import androidx.wear.compose.material3.ProgressIndicatorDefaults
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Dialog as WearDialog
import dev.roundwear.widgets.XwSwitch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.TextFieldColors

/** 胶囊卡片：圆角 32dp、#222222 底，按下回弹。 */
@Composable
fun Card(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(32.dp),
    colors: CardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    interactionSource: MutableInteractionSource? = null,
    transformation: SurfaceTransformation? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val container = colors.containerColor
    Column(
        modifier = modifier
            .miuixPress(enabled, onLongClick, onClick)
            .clip(shape)
            .background(container)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .padding(contentPadding)
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            content()
        }
    }
}

@Composable
fun TitleCard(
    onClick: () -> Unit,
    title: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    time: (@Composable () -> Unit)? = null,
    subtitle: (@Composable ColumnScope.() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(32.dp),
    colors: CardColors = CardDefaults.cardColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    interactionSource: MutableInteractionSource? = null,
    transformation: SurfaceTransformation? = null,
    content: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .miuixPress(enabled, onLongClick, onClick)
            .clip(shape)
            .background(colors.containerColor)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .padding(contentPadding),
        horizontalAlignment = Alignment.Start
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            if (time != null) time()
            // miuix 列表卡片：标题与正文统一左对齐，不再居中
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
                modifier = Modifier.fillMaxWidth()
            ) { title() }
            if (subtitle != null) subtitle()
            if (content != null) content()
        }
    }
}

/** miuix 设置开关行：胶囊底 + 标题/副标题 + 右侧开关。 */
@Composable
fun SwitchButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(32.dp),
    colors: Any? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    interactionSource: MutableInteractionSource? = null,
    transformation: SurfaceTransformation? = null,
    icon: (@Composable BoxScope.() -> Unit)? = null,
    secondaryLabel: (@Composable RowScope.() -> Unit)? = null,
    label: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .miuixPress(enabled) { onCheckedChange(!checked) }
            .clip(shape)
            .background(Color(0xFF222222))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalContentColor provides Color.White,
                LocalTextStyle provides MaterialTheme.typography.bodyLarge
            ) {
                Row { label() }
            }
            if (secondaryLabel != null) {
                CompositionLocalProvider(
                    LocalContentColor provides Color(0xFF999999),
                    LocalTextStyle provides MaterialTheme.typography.bodySmall
                ) {
                    Row { secondaryLabel() }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        XwSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** miuix 页面标题：居中、18sp 白色（不再用 M3 的蓝色标题色）。 */
@Composable
fun ListHeader(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.Transparent,
    contentColor: Color = Color.White,
    contentPadding: PaddingValues = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 8.dp),
    transformation: SurfaceTransformation? = null,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(RoundedCornerShape(50))
            .background(backgroundColor)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalTextStyle provides MaterialTheme.typography.titleMedium
        ) { content() }
    }
}

/** miuix 对话框：黑底、居中标题与说明、底部一对胶囊按钮（或单个 EdgeButton）。 */
@Composable
fun AlertDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
    text: (@Composable () -> Unit)? = null,
    confirmButton: (@Composable RowScope.() -> Unit)? = null,
    dismissButton: (@Composable RowScope.() -> Unit)? = null,
    edgeButton: (@Composable () -> Unit)? = null,
    content: (TransformingLazyColumnScope.() -> Unit)? = null
) {
    if (!visible) return
    WearDialog(
        visible = true,
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .then(modifier)
        ) {
            val listState = rememberTransformingLazyColumnState()
            TransformingLazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 22.dp,
                    end = 22.dp,
                    top = 30.dp,
                    bottom = if (edgeButton != null) 88.dp else 84.dp
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CompositionLocalProvider(
                            LocalContentColor provides Color.White,
                            LocalTextStyle provides MaterialTheme.typography.titleMedium
                        ) { title() }
                        if (text != null) {
                            Spacer(Modifier.height(6.dp))
                            CompositionLocalProvider(
                                LocalContentColor provides Color(0xFF999999),
                                LocalTextStyle provides MaterialTheme.typography.bodySmall
                            ) { text() }
                        }
                    }
                }
                content?.invoke(this)
            }
            if (confirmButton != null || dismissButton != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    dismissButton?.invoke(this)
                    confirmButton?.invoke(this)
                }
            }
            if (edgeButton != null) {
                Box(Modifier.align(Alignment.BottomCenter)) { edgeButton() }
            }
        }
    }
}

/** miuix 圆弧进度：圆头、粗线条。 */
@Composable
fun CircularProgressIndicator(
    modifier: Modifier = Modifier,
    colors: ProgressIndicatorColors = ProgressIndicatorDefaults.colors(),
    strokeWidth: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "miuixSpinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "miuixSpinnerRotation"
    )
    val sweep by transition.animateFloat(
        initialValue = 40f,
        targetValue = 300f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "miuixSpinnerSweep"
    )
    Canvas(modifier.size(28.dp)) {
        val stroke = strokeWidth.toPx().coerceAtMost(size.minDimension / 2)
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val area = Size(diameter, diameter)
        val track = (colors.trackBrush as? SolidColor)?.value ?: Color(0xFF333333)
        val indicator = (colors.indicatorBrush as? SolidColor)?.value ?: Color.White
        drawArc(track, 0f, 360f, false, topLeft, area, style = Stroke(stroke))
        drawArc(
            indicator,
            rotation,
            sweep,
            false,
            topLeft,
            area,
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun CircularProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    colors: ProgressIndicatorColors = ProgressIndicatorDefaults.colors(),
    strokeWidth: Dp = 6.dp,
    startAngle: Float = 270f,
    endAngle: Float = 270f + 360f
) {
    val value = progress().coerceIn(0f, 1f)
    Canvas(modifier.size(28.dp)) {
        val stroke = strokeWidth.toPx().coerceAtMost(size.minDimension / 2)
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val area = Size(diameter, diameter)
        val track = (colors.trackBrush as? SolidColor)?.value ?: Color(0xFF333333)
        val indicator = (colors.indicatorBrush as? SolidColor)?.value ?: Color.White
        var sweep = (endAngle - startAngle) % 360f
        if (sweep <= 0f) sweep += 360f
        drawArc(track, 0f, 360f, false, topLeft, area, style = Stroke(stroke))
        drawArc(
            indicator,
            startAngle,
            sweep * value,
            false,
            topLeft,
            area,
            style = Stroke(stroke, cap = StrokeCap.Round)
        )
    }
}

/** miuix 页码条：当前页是白色短胶囊，其余是 #404040 圆点。 */
@Composable
fun HorizontalPageIndicator(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    selectedColor: Color = Color.White,
    unselectedColor: Color = Color(0xFF404040),
    backgroundColor: Color = Color.Transparent
) {
    val count = pagerState.pageCount
    if (count <= 0) return
    val page = pagerState.currentPage + pagerState.currentPageOffsetFraction
    Canvas(modifier.width(80.dp).height(14.dp)) {
        val dot = 3.dp.toPx()
        val activeWidth = 14.dp.toPx()
        val gap = 4.dp.toPx()
        val total = (count - 1) * (dot * 2 + gap) + activeWidth
        var x = (size.width - total) / 2f
        val cy = size.height / 2f
        for (i in 0 until count) {
            val weight = (1f - kotlin.math.abs(i - page)).coerceIn(0f, 1f)
            val width = dot * 2 + (activeWidth - dot * 2) * weight
            drawRoundRect(
                color = androidx.compose.ui.graphics.lerp(unselectedColor, selectedColor, weight),
                topLeft = Offset(x, cy - dot),
                size = Size(width, dot * 2),
                cornerRadius = CornerRadius(dot, dot)
            )
            x += width + gap
        }
    }
}

@Composable
fun HorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 1.dp,
    color: Color = Color(0xFF333333)
) {
    Box(modifier.fillMaxWidth().height(thickness).background(color))
}

/** miuix 滑动条：8dp 粗圆角轨道 + 白色圆点滑块。 */
@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource? = null
) {
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val setter by rememberUpdatedState(onValueChange)
    val finished by rememberUpdatedState(onValueChangeFinished)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                fun update(x: Float) {
                    val raw = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val stepped = if (steps > 0) {
                        val stepCount = steps + 1
                        (raw * stepCount).roundToInt() / stepCount.toFloat()
                    } else raw
                    setter((valueRange.start + stepped * span).coerceIn(valueRange.start, valueRange.endInclusive))
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    update(down.position.x)
                    drag(down.id) { change ->
                        update(change.position.x)
                        change.consume()
                    }
                    finished?.invoke()
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val trackHeight = 8.dp.toPx()
            val radius = trackHeight / 2f
            val trackColor = Color(0xFF404040)
            val activeColor = if (enabled) Color(0xFF277AF7) else Color(0xFF404040)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - radius),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(radius, radius)
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, cy - radius),
                    size = Size(size.width * fraction, trackHeight),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }
            drawCircle(
                color = if (enabled) Color.White else Color(0xFF888888),
                radius = 9.dp.toPx(),
                center = Offset((size.width * fraction).coerceIn(9.dp.toPx(), size.width - 9.dp.toPx()), cy)
            )
        }
    }
}

/** miuix 输入框：#222222 圆角底、无描边、白色 16sp 文字、灰色占位。 */
@Composable
fun OutlinedTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholder: (@Composable () -> Unit)? = null,
    label: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    shape: Shape = RoundedCornerShape(20.dp),
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors()
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle.copy(color = Color.White, fontSize = 16.sp),
        cursorBrush = SolidColor(Color(0xFF277AF7)),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF222222))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) leadingIcon()
                Box(Modifier.weight(1f)) {
                    if (value.text.isEmpty() && placeholder != null) {
                        CompositionLocalProvider(LocalContentColor provides Color(0xFF999999)) {
                            placeholder()
                        }
                    }
                    inner()
                }
                if (trailingIcon != null) trailingIcon()
            }
        }
    )
}

@Composable
fun OutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    placeholder: (@Composable () -> Unit)? = null,
    label: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    shape: Shape = RoundedCornerShape(20.dp),
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors()
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle.copy(color = Color.White, fontSize = 16.sp),
        cursorBrush = SolidColor(Color(0xFF277AF7)),
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF222222))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) leadingIcon()
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder != null) {
                        CompositionLocalProvider(LocalContentColor provides Color(0xFF999999)) {
                            placeholder()
                        }
                    }
                    inner()
                }
                if (trailingIcon != null) trailingIcon()
            }
        }
    )
}
