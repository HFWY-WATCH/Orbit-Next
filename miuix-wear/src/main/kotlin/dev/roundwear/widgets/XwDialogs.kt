package dev.roundwear.widgets

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun XwAcceptDenyDialog(title: String, message: String, acceptLabel: String, denyLabel: String,
                       onAccept: () -> Unit, onDismiss: () -> Unit,
                       checkLabel: String? = null, checked: Boolean = false, onCheckedChange: ((Boolean) -> Unit)? = null,
                       icon: (@Composable () -> Unit)? = null) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val scroll = rememberScrollState()
        XwScrollFrame(scroll, Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)
                .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 74.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                icon?.invoke()
                XwLabel(title, 20.sp, align = TextAlign.Center)
                XwLabel(message, 16.sp, color = XwSecondary, align = TextAlign.Center)
                if (checkLabel != null && onCheckedChange != null) {
                    Row(Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        XwCheckBox(checked, null)
                        Spacer(Modifier.width(6.dp))
                        XwLabel(checkLabel, 14.sp)
                    }
                }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.fillMaxWidth().height(18.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
                Row(Modifier.fillMaxWidth().background(Color.Black).padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)) {
                    XwIconButton(denyLabel, onDismiss) { ActionGlyph(false) }
                    XwIconButton(acceptLabel, onAccept, material = XwGlass.Highlight) { ActionGlyph(true) }
                }
            }
        }
    }
}

@Composable
internal fun ActionGlyph(accept: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val width = 2.dp.toPx()
        if (accept) {
            val tick = Path().apply { moveTo(size.width * .1f, size.height * .5f); lineTo(size.width * .39f, size.height * .78f); lineTo(size.width * .91f, size.height * .20f) }
            drawPath(tick, Color.White, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            val pad = size.width * .19f
            drawLine(Color.White, Offset(pad, pad), Offset(size.width - pad, size.height - pad), width, StrokeCap.Round)
            drawLine(Color.White, Offset(pad, size.height - pad), Offset(size.width - pad, pad), width, StrokeCap.Round)
        }
    }
}

@Composable
fun XwNotifyDialog(title: String, message: String, onDismiss: () -> Unit,
                   icon: @Composable BoxScope.() -> Unit, actions: @Composable () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        val scroll = rememberScrollState()
        XwScrollFrame(scroll, Modifier.fillMaxSize().background(Color.Black)) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center, content = icon)
                XwLabel(title, 20.sp, align = TextAlign.Center)
                XwLabel(message, 16.sp, color = XwSecondary, align = TextAlign.Center)
                actions()
            }
        }
    }
}

@Composable
fun XwTipDialog(title: String?, message: String?, onDismiss: () -> Unit, icon: (@Composable BoxScope.() -> Unit)? = null) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            XwEmptyState(title, message, icon = icon)
        }
    }
}
