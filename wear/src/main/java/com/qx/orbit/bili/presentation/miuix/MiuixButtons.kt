package com.qx.orbit.bili.presentation.miuix

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ButtonColors
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.EdgeButtonSize
import androidx.wear.compose.material3.IconButtonColors
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.IconButtonShapes
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.SurfaceTransformation
import dev.roundwear.widgets.EdgeButton as XwEdgeButton
import dev.roundwear.widgets.EdgeButtonMaterial
import dev.roundwear.widgets.EdgeButtonMotion
import dev.roundwear.widgets.EdgeButtonSize as XwEdgeButtonSize

/**
 * miuix-wear 重构版的按钮兼容层。
 *
 * 函数名、参数名与 Wear Material 3 保持一致，页面只需要把 `import androidx.wear.compose.material3.Button`
 * 换成本包，就能整页切成 miuix 的胶囊按钮：纯色填充、无 M3 水波纹、按下时 0.92 倍回弹。
 */

/** 当前页面骨架给出的底键显现进度 0..1；不在骨架里时为 null，表示常显。 */
val LocalMiuixEdgeButtonReveal = compositionLocalOf<Float?> { null }

/** 列表到底后继续上拉产生的拉伸高度（miuix-wear 的 EdgeButtonMotion.stretch）。 */
val LocalMiuixEdgeButtonStretch = compositionLocalOf<Dp> { 0.dp }

/** miuix 按压反馈：0.92 倍缩放，按下 90ms、松开 150ms，不画水波纹。 */
fun Modifier.miuixPress(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = composed {
    val fallback = remember { MutableInteractionSource() }
    val interactions = interactionSource ?: fallback
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 90 else 150),
        label = "miuixPress"
    )
    this
        .clickable(
            interactionSource = interactions,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/** 带长按的按压反馈。 */
fun Modifier.miuixPress(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)?,
    interactionSource: MutableInteractionSource? = null,
    onClick: () -> Unit
): Modifier = composed {
    val fallback = remember { MutableInteractionSource() }
    val interactions = interactionSource ?: fallback
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = if (pressed) 90 else 150),
        label = "miuixPress"
    )
    val click = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interactions,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interactions,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick
        )
    }
    this.then(click).graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    label: (@Composable RowScope.() -> Unit)? = null,
    icon: (@Composable BoxScope.() -> Unit)? = null,
    secondaryLabel: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(24.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    interactionSource: MutableInteractionSource? = null,
    transformation: SurfaceTransformation? = null,
    content: @Composable RowScope.() -> Unit = {}
) {
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    val iconColor = if (enabled) colors.iconColor else colors.disabledIconColor
    val secondaryColor = if (enabled) colors.secondaryContentColor else colors.disabledSecondaryContentColor
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = if (secondaryLabel != null) 56.dp else 48.dp)
            .miuixPress(enabled = enabled, onLongClick = onLongClick, interactionSource = interactionSource, onClick = onClick)
            .clip(shape)
            .background(container)
            .then(
                if (border != null) Modifier.border(border, shape) else Modifier
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            when {
                // 带副标题的按钮按 miuix 列表行排版：左图标 + 左对齐标题/副标题（参考标准应用卡片）
                secondaryLabel != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (icon != null) {
                            Box(contentAlignment = Alignment.Center) {
                                CompositionLocalProvider(LocalContentColor provides iconColor) { icon() }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (label != null) label() else content()
                            }
                            Spacer(Modifier.height(2.dp))
                            CompositionLocalProvider(LocalContentColor provides secondaryColor) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Start
                                ) { secondaryLabel() }
                            }
                        }
                    }
                }
                label != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (icon != null) {
                                Box(contentAlignment = Alignment.Center) {
                                    CompositionLocalProvider(LocalContentColor provides iconColor) { icon() }
                                }
                            }
                            label()
                        }
                    }
                }
                else -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (icon != null) {
                            Box(contentAlignment = Alignment.Center) {
                                CompositionLocalProvider(LocalContentColor provides iconColor) { icon() }
                            }
                        }
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun CompactButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    label: (@Composable RowScope.() -> Unit)? = null,
    icon: (@Composable BoxScope.() -> Unit)? = null,
    secondaryLabel: (@Composable RowScope.() -> Unit)? = null,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(24.dp),
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
    interactionSource: MutableInteractionSource? = null,
    transformation: SurfaceTransformation? = null,
    content: @Composable RowScope.() -> Unit = {}
) {
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 32.dp)
            .miuixPress(enabled = enabled, onLongClick = onLongClick, interactionSource = interactionSource, onClick = onClick)
            .clip(shape)
            .background(container)
            .then(
                if (border != null) Modifier.border(border, shape) else Modifier
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            if (label != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (icon != null) {
                        Box(contentAlignment = Alignment.Center) { icon() }
                    }
                    label()
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (icon != null) {
                        Box(contentAlignment = Alignment.Center) { icon() }
                    }
                    content()
                }
            }
        }
    }
}

@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = Color.Transparent,
        contentColor = Color(0xFF277AF7)
    ),
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
    content: @Composable RowScope.() -> Unit
) {
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 32.dp)
            .miuixPress(enabled = enabled, onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) colors.containerColor else Color.Transparent)
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) { content() }
        }
    }
}

@Composable
fun IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(),
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    Box(
        modifier = modifier
            .defaultMinSize(48.dp, 48.dp)
            .miuixPress(enabled = enabled, onLongClick = onLongClick, interactionSource = interactionSource, onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(container)
            .then(
                if (border != null) Modifier.border(border, RoundedCornerShape(50)) else Modifier
            )
            .alpha(if (enabled) 1f else 0.6f),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

@Composable
fun FilledIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(),
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    Box(
        modifier = modifier
            .defaultMinSize(48.dp, 48.dp)
            .miuixPress(enabled = enabled, onLongClick = onLongClick, interactionSource = interactionSource, onClick = onClick)
            .clip(RoundedCornerShape(50))
            .background(container)
            .then(
                if (border != null) Modifier.border(border, RoundedCornerShape(50)) else Modifier
            )
            .alpha(if (enabled) 1f else 0.6f),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * miuix 底缘按钮：保留 Wear M3 的 [EdgeButtonSize] / 颜色参数，内部直接用 miuix-wear 的
 * [XwEdgeButton] 绘制胶囊底键：
 * - 在 [MiuixScaffold] 的 edgeButton 槽位里，按骨架给的 [LocalMiuixEdgeButtonReveal] 从底边缩放显现；
 *   外层固定占 45dp / 36dp 固有高度，即使 reveal=0 未绘制也能量到高度，骨架底部留白不会塌成 0；
 * - 列表到底后继续上拉时，按 [LocalMiuixEdgeButtonStretch] 向上拉伸（最多到 90dp），和 miuix-wear
 *   的 FisheyeColumn 一样；
 * - 独立使用（对话框、播放器浮层等）时保持 miuix-wear 原始尺寸，不随容器撑满。
 */
@Composable
fun EdgeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: EdgeButtonSize = EdgeButtonSize.Small,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit
) {
    val extraSmall = buttonSize == EdgeButtonSize.ExtraSmall
    val baseHeight = if (extraSmall) 36.dp else 45.dp
    val revealLocal = LocalMiuixEdgeButtonReveal.current
    val inScaffold = revealLocal != null
    val reveal = (revealLocal ?: 1f).coerceIn(0f, 1f)
    val stretch = LocalMiuixEdgeButtonStretch.current
        .coerceIn(0.dp, (90.dp - baseHeight).coerceAtLeast(0.dp))
    val container = if (enabled) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    // 深色容器用 Regular 玻璃，高亮蓝用 Highlight；两者都是 miuix 的胶囊底键材质
    val material = if (
        container.red < 0.28f && container.green < 0.28f && container.blue < 0.36f
    ) EdgeButtonMaterial.Regular else EdgeButtonMaterial.Highlight
    val motion = EdgeButtonMotion(
        size = if (extraSmall) XwEdgeButtonSize.Mid else XwEdgeButtonSize.Normal,
        reveal = reveal,
        stretch = stretch
    )
    val body: @Composable BoxScope.() -> Unit = {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                content()
            }
        }
    }
    if (!inScaffold) {
        XwEdgeButton(
            onClick = onClick,
            modifier = modifier,
            motion = motion,
            material = material,
            enabled = enabled,
            content = body
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(modifier)
                .height(baseHeight),
            contentAlignment = Alignment.BottomCenter
        ) {
            XwEdgeButton(
                onClick = onClick,
                // 拉伸时按钮高于外层 45dp，用 unbounded 允许它向上溢出，底边仍贴在屏幕底部
                modifier = Modifier.wrapContentSize(Alignment.BottomCenter, unbounded = true),
                motion = motion,
                material = material,
                enabled = enabled,
                content = body
            )
        }
    }
}
