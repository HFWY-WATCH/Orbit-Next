package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AlertDialog
import androidx.wear.compose.material3.AlertDialogDefaults
import androidx.wear.compose.material3.ButtonGroup
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import com.qx.orbit.bili.presentation.theme.LocalScreenRound
import com.qx.orbit.bili.presentation.util.rememberSafeRotaryScrollableBehavior

/**
 * 通用提示弹窗（公告、Shizuku 说明等）。
 *
 * 背景铺用户设置的自定义图片，遮罩强度跟随实验室里的「背景遮罩」；
 * 没设图时 [OrbitBackground] 自己铺纯黑，所以任何情况下文字都有底。
 * 标题与正文额外带一层柔和阴影，亮色图片上也能读清。
 *
 * ✕ / ✓ 语义由调用方决定（公告里 ✕ 只是关闭，✓ 才是已读）。
 */
@Composable
fun WysAlertDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable (() -> Unit)? = null,
    /**
     * 正文段落。每段单独占一个 item：长公告如果整段塞进一个 item，item 会高过屏幕，
     * [adaptiveTransformedHeight] 的变形高度就会和滚动位置互相打架，滑动时内容被顶回去。
     */
    paragraphs: List<String>? = null,
    onConfirm: () -> Unit
) {
    Dialog(
        visible = show,
        onDismissRequest = onDismissRequest
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 弹窗自身的背景：和全应用同一层遮罩；没设图时 OrbitBackground 自己铺纯黑
            OrbitBackground()

            val listState = rememberTransformingLazyColumnState()
            val transformationSpec = rememberTransformationSpec()
            val isRound = LocalScreenRound.current

            ScreenScaffold(
                scrollState = listState,
                timeText = { WysTimeText() },
                modifier = Modifier.fillMaxSize()
            ) { contentPadding ->
                TransformingLazyColumn(
                    state = listState,
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(listState),
                    overscrollEffect = null,
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                                .adaptiveTransformedHeight(this, transformationSpec),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer {
                                        with(transformationSpec) {
                                            applyContentTransformation(scrollProgress)
                                        }
                                    },
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = title,
                                textAlign = TextAlign.Center,
                                // 背景图直出，加一层柔和阴影保证亮图上也能读清
                                style = MaterialTheme.typography.titleMedium.copy(
                                    shadow = Shadow(color = Color.Black, blurRadius = 12f)
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        with(transformationSpec) {
                                            applyContentTransformation(scrollProgress)
                                        }
                                    }
                            )
                        }
                    }

                    if (content != null) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                contentAlignment = Alignment.Center
                            ) {
                                content()
                            }
                        }
                    }

                    // 正文按段拆成独立 item，每段都小于一屏，圆屏滚动才顺
                    paragraphs?.forEach { line ->
                        item {
                            Text(
                                text = line,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp)
                                    .graphicsLayer {
                                        if (isRound) {
                                            with(transformationSpec) {
                                                applyContainerTransformation(scrollProgress)
                                            }
                                        }
                                    }
                                    .adaptiveTransformedHeight(this, transformationSpec),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    shadow = Shadow(color = Color.Black, blurRadius = 10f)
                                ),
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    item {
                        val dismissInteractionSource = remember { MutableInteractionSource() }
                        val confirmInteractionSource = remember { MutableInteractionSource() }
                        ButtonGroup(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 20.dp,
                                    vertical = 20.dp
                                )
                                .graphicsLayer { if (isRound) { with(transformationSpec) { applyContainerTransformation(scrollProgress) } } }
                                .adaptiveTransformedHeight(this, transformationSpec),
                            spacing = 8.dp
                        ) {
                            FilledIconButton(
                                onClick = { onDismissRequest() },
                                shapes = IconButtonDefaults.animatedShapes(),
                                interactionSource = dismissInteractionSource,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.animateWidth(dismissInteractionSource)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .graphicsLayer {
                                            with(transformationSpec) {
                                                applyContentTransformation(scrollProgress)
                                            }
                                        }
                                )
                            }
                            FilledIconButton(
                                onClick = { onConfirm() },
                                shapes = IconButtonDefaults.animatedShapes(),
                                interactionSource = confirmInteractionSource,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.animateWidth(confirmInteractionSource)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .graphicsLayer {
                                            with(transformationSpec) {
                                                applyContentTransformation(scrollProgress)
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
