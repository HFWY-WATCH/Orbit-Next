package dev.roundwear.widgets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

internal val XwBlue = Color(0xFF277AF7)
internal val XwTrack = Color(0xFF404040)
internal val XwSecondary = Color(0xFF999999)

@Composable
internal fun XwLabel(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Color.White,
                     maxLines: Int = Int.MAX_VALUE, align: TextAlign = TextAlign.Start) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size, textAlign = align),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun XwSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 1f), label = "switch")
    val action = if (onCheckedChange == null) Modifier else Modifier.toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange)
    Canvas(modifier.then(action).size(40.dp, 24.dp).alpha(if (enabled) 1f else .45f).clip(RoundedCornerShape(50))) {
        drawRect(XwTrack)
        drawCircle(XwBlue, 56.dp.toPx() * t, Offset(size.width + 3.dp.toPx(), center.y))
        drawCircle(Color.White, size.height * .375f, Offset(center.y + (size.width - size.height) * t, center.y))
    }
}

@Composable
fun XwRadioButton(selected: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 1f), label = "radio")
    val action = if (onClick == null) Modifier else Modifier.selectable(selected, enabled, Role.RadioButton, onClick = onClick)
    Canvas(modifier.then(action).size(24.dp).alpha(if (enabled) 1f else .45f)) {
        val r = size.minDimension / 2
        drawCircle(XwTrack, r)
        val stroke = r / 2 * t
        if (stroke > 0) {
            drawCircle(XwBlue, r - stroke / 2, alpha = t, style = Stroke(stroke))
            drawCircle(Color.White, r / 2 * t, alpha = t)
        }
    }
}

private const val CheckContour = "M35.1725,15.3676 C35.52,15.6403 35.5808,16.1431 35.3081,16.4907 L22.3007,33.0759 C21.8004,33.7138 20.8246,33.6823 20.3664,33.0134 L13.4971,22.9843 C13.2474,22.6198 13.3405,22.1218 13.7051,21.8722 L14.6955,21.1941 C15.06,20.9445 15.5578,21.0376 15.8075,21.4021 L21.2893,29.4059 C21.3656,29.5174 21.5283,29.5226 21.6116,29.4163 L33.1048,14.7624 C33.3775,14.4147 33.8805,14.3539 34.2281,14.6267 Z"

@Composable
fun XwCheckBox(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 1f), label = "check")
    val shape = remember { PathParser().parsePathString(CheckContour).toPath() }
    val action = if (onCheckedChange == null) Modifier else Modifier.toggleable(checked, enabled, Role.Checkbox, onValueChange = onCheckedChange)
    Canvas(modifier.then(action).size(24.dp).alpha(if (enabled) 1f else .45f)) {
        drawCircle(XwTrack)
        if (t > 0f) {
            drawCircle(XwBlue, size.minDimension / 2 * t, alpha = t)
            withTransform({ scale(size.width / 48, size.height / 48, Offset.Zero) }) {
                clipRect(right = 12f + 25f * t, bottom = 48f) {
                    drawPath(shape, Color.White, alpha = t)
                    drawPath(shape, Color.White, alpha = t, style = Stroke(1f))
                }
            }
        }
    }
}

@Composable
fun XwListItem(title: String, modifier: Modifier = Modifier, subtitle: String? = null,
               leading: (@Composable () -> Unit)? = null, trailing: (@Composable () -> Unit)? = null,
               highlighted: Boolean = false, onClick: (() -> Unit)? = null) {
    val click = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(modifier.fillMaxWidth().heightIn(min = if (subtitle.isNullOrEmpty()) 48.dp else 56.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(if (highlighted) XwBlue else Color(0xFF222222)).then(click)
        .padding(start = 16.dp, end = if (trailing == null) 16.dp else 12.dp,
            top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { leading(); Spacer(Modifier.width(8.dp)) }
        Column(Modifier.weight(1f)) {
            XwLabel(title, 16.sp)
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                XwLabel(subtitle, 12.sp, color = XwSecondary)
            }
        }
        if (trailing != null) { Spacer(Modifier.width(6.dp)); trailing() }
    }
}

@Composable
fun XwTitleBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    val click = if (onBack == null) Modifier else Modifier.xwButtonPress(onClick = onBack)
    Row(modifier.fillMaxWidth().then(click), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Image(androidx.compose.ui.res.painterResource(R.drawable.miuix_wear_common_svg_icon_back),
                contentDescription = null, modifier = Modifier.size(12.dp, 21.dp))
            Spacer(Modifier.width(4.dp))
        }
        XwLabel(title, 18.sp, Modifier.widthIn(max = 144.dp), maxLines = 1, align = TextAlign.Center)
    }
}

@Composable
fun XwEmptyState(title: String?, description: String?, modifier: Modifier = Modifier,
                 iconToTitle: Dp = 4.dp, iconToDescription: Dp = 4.dp, icon: (@Composable BoxScope.() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center, content = icon)
            if (!title.isNullOrEmpty() || !description.isNullOrEmpty()) Spacer(Modifier.height(if (title.isNullOrEmpty()) iconToDescription else iconToTitle))
        }
        if (!title.isNullOrEmpty()) XwLabel(title, 18.sp, align = TextAlign.Center)
        if (!description.isNullOrEmpty()) {
            if (!title.isNullOrEmpty()) Spacer(Modifier.height(2.dp))
            XwLabel(description, 14.sp, color = XwSecondary, align = TextAlign.Center)
        }
    }
}

/** Progress runs from an expanded card at 0 to a closed card at 1. */
@Composable
fun XwFoldingCard(
    fold: Float,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val progress = if (fold.isNaN()) 0f else fold.coerceIn(0f, 1f)
    BoxWithConstraints(modifier, contentAlignment = Alignment.TopCenter) {
        val expandedWidth = if (constraints.hasFixedWidth) maxWidth else minOf(maxWidth, 212.dp)
        val defaultHeight = if (compact) 110.dp else 131.dp
        val expandedHeight = minOf(maxHeight, defaultHeight)
        val foldedWidth = expandedWidth * (120f / 212f)
        val foldedHeight = expandedHeight * (32.dp / defaultHeight)
        val tipWidth = expandedWidth * (10f / 212f)
        val tipHeight = expandedHeight * (10.dp / defaultHeight)
        val width: Dp
        val height: Dp
        val radius: Dp

        when {
            progress < .5f -> {
                val fraction = progress / .5f
                width = lerp(expandedWidth, foldedWidth, fraction)
                height = lerp(expandedHeight, foldedHeight, fraction)
                radius = lerp(24.dp, 16.dp, fraction)
            }
            progress < .96f -> {
                val fraction = (progress - .5f) / .46f
                width = lerp(foldedWidth, tipWidth, fraction)
                height = lerp(foldedHeight, tipHeight, fraction)
                radius = lerp(16.dp, 10.dp, fraction)
            }
            else -> {
                val remaining = (1f - progress) / .04f
                width = tipWidth * remaining
                height = tipHeight * remaining
                radius = 10.dp
            }
        }

        val shape = RoundedCornerShape(radius.coerceAtMost(minOf(width, height) / 2))
        val surface = Modifier
            .size(width, height)
            .clip(shape)
            .xwBloomStroke(XwGlass.Card, radius)

        Layout(
            content = { Box(content = content) },
            modifier = surface
        ) { children, viewport ->
            val child = children.single().measure(
                Constraints.fixed(expandedWidth.roundToPx(), expandedHeight.roundToPx())
            )
            val visibleWidth = viewport.maxWidth
            val visibleHeight = viewport.maxHeight
            layout(visibleWidth, visibleHeight) {
                if (progress < .5f && visibleWidth > 0 && visibleHeight > 0 &&
                    child.width > 0 && child.height > 0
                ) {
                    val scale = minOf(visibleWidth.toFloat() / child.width, visibleHeight.toFloat() / child.height)
                    child.placeWithLayer(
                        (visibleWidth - child.width) / 2,
                        (visibleHeight - child.height) / 2
                    ) {
                        scaleX = scale
                        scaleY = scale
                        alpha = ((.5f - progress) / .2f).coerceIn(0f, 1f)
                    }
                }
            }
        }
    }
}

@Composable
fun XwHorizontalCard(
    title: String,
    description: String?,
    modifier: Modifier = Modifier,
    leading: (@Composable BoxScope.() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    material: XwGlass? = null
) {
    BoxWithConstraints(
        modifier.fillMaxWidth()
            .clip(CircleShape)
            .xwBloomStroke(material ?: XwGlass.Card, Dp.Infinity)
    ) {
        val inset = minOf(12.dp, maxWidth * .075f)
        val gap = minOf(8.dp, maxWidth * .04f)
        val contentWidth = (maxWidth - inset * 2).coerceAtLeast(0.dp)

        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = inset, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leading != null) {
                Box(Modifier.size(minOf(32.dp, contentWidth * .22f)), contentAlignment = Alignment.Center, content = leading)
                Spacer(Modifier.width(gap))
            }
            Column(Modifier.weight(1f)) {
                XwLabel(title, 18.sp, maxLines = 2)
                if (!description.isNullOrEmpty()) {
                    XwLabel(description, 14.sp, color = XwSecondary, maxLines = 2)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(gap))
                Box(Modifier.widthIn(max = minOf(64.dp, contentWidth * .35f)), contentAlignment = Alignment.CenterEnd) {
                    trailing()
                }
            }
        }
    }
}
