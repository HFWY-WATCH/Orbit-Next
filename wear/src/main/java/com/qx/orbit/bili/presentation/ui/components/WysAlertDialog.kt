package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material3.Dialog
import androidx.wear.compose.material3.Text
import dev.roundwear.widgets.XwGlass
import dev.roundwear.widgets.XwIconButton
import dev.roundwear.widgets.XwScrollFrame

/**
 * 全应用统一的确认弹窗（miuix 版）。
 *
 * 照 miuix-wear 的 `XwAcceptDenyDialog` 排版：纯黑底，中间是标题 + 可选正文，
 * 正文区域可滚动（右侧带 miuix 圆弧滚动条），底部左右各一颗胶囊键 ——
 * 左「取消」用中性材质，右「确认」用高亮材质，两颗键都带 miuix 的按压回弹。
 * 原来那套「整屏 M3 图标 + 巨型 FilledIconButton」在圆表上会被裁掉一圈，这里彻底换掉。
 */
@Composable
fun WysAlertDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    content: @Composable (() -> Unit)? = null,
    onConfirm: () -> Unit
) {
    Dialog(
        visible = show,
        onDismissRequest = onDismissRequest
    ) {
        val scroll = rememberScrollState()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            XwScrollFrame(scroll, Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 100.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 23.sp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (content != null) {
                        // 用 Column 竖向排布：调用方常在 content 里直接并列多个元素
                        // （比如捐赠页的说明、二维码、提示），放进 Box 会全部叠在中心。
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            content()
                        }
                    }
                }
            }

            // 和 miuix-wear 的 XwAcceptDenyDialog 一致：底部先铺一层黑→透明的渐变，
            // 再垫一整条黑底按钮栏，滚动中的正文从按钮下方淡出，而不是和按钮叠在一起。
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(18.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black)
                        .padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XwIconButton(
                        description = "取消",
                        onClick = onDismissRequest,
                        material = XwGlass.Regular
                    ) { DialogGlyph(accept = false) }
                    XwIconButton(
                        description = "确认",
                        onClick = onConfirm,
                        material = XwGlass.Highlight
                    ) { DialogGlyph(accept = true) }
                }
            }
        }
    }
}

/** 弹窗底部两颗键里的勾 / 叉，线条粗细与 miuix-wear 的 ActionGlyph 对齐。 */
@Composable
private fun DialogGlyph(accept: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path()
        if (accept) {
            path.moveTo(size.width * .18f, size.height * .52f)
            path.lineTo(size.width * .42f, size.height * .76f)
            path.lineTo(size.width * .84f, size.height * .24f)
        } else {
            path.moveTo(size.width * .24f, size.height * .24f)
            path.lineTo(size.width * .76f, size.height * .76f)
            path.moveTo(size.width * .76f, size.height * .24f)
            path.lineTo(size.width * .24f, size.height * .76f)
        }
        drawPath(path, Color.White, style = stroke)
        if (accept) {
            // 端点补两个小圆点，避免圆头在斜线端点处被裁掉
            drawCircle(Color.White, stroke.width / 2f, Offset(size.width * .18f, size.height * .52f))
        }
    }
}
