package dev.roundwear.widgets

import android.graphics.drawable.Animatable
import android.graphics.drawable.LayerDrawable
import android.widget.ImageView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

enum class XwConnectionState { Disconnected, Connecting, Connected }

/** Three animated vector layers from the watch preference SDK. */
@Composable
fun XwWifiGlyph(secured: Boolean, connected: Boolean, modifier: Modifier = Modifier) {
    val resource = if (secured) R.drawable.miuix_wear_wifi_lock_signal else R.drawable.miuix_wear_wifi_signal
    key(resource, connected) {
        AndroidView(factory = { context ->
            ImageView(context).apply {
                setImageResource(resource)
                if (connected) {
                    val layers = drawable.mutate() as LayerDrawable
                    for (i in 0 until layers.numberOfLayers) (layers.getDrawable(i) as? Animatable)?.start()
                }
            }
        }, modifier = modifier.size(32.dp))
    }
}

@Composable
fun XwConnectionItem(title: String, state: XwConnectionState, modifier: Modifier = Modifier,
                     subtitle: String? = null, onClick: (() -> Unit)? = null,
                     connectedIcon: @Composable () -> Unit = { ActionGlyph(true) }, leading: @Composable () -> Unit) {
    val trailing: (@Composable () -> Unit)? = when (state) {
        XwConnectionState.Disconnected -> null
        XwConnectionState.Connected -> connectedIcon
        XwConnectionState.Connecting -> { {
            val phase by rememberInfiniteTransition(label = "connecting").animateFloat(0f, 360f,
                infiniteRepeatable(tween(850, easing = LinearEasing)), label = "rotation")
            Canvas(Modifier.size(20.dp)) {
                drawArc(Color.White, phase, 240f, false, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            }
        } }
    }
    XwListItem(title, modifier, subtitle, leading, trailing, onClick = onClick)
}

@Composable
fun XwWifiItem(title: String, secured: Boolean, state: XwConnectionState, modifier: Modifier = Modifier,
               subtitle: String? = null, onClick: (() -> Unit)? = null) {
    XwConnectionItem(title, state, modifier, subtitle, onClick) {
        XwWifiGlyph(secured, state == XwConnectionState.Connected)
    }
}
