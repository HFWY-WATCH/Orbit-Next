package dev.roundwear.widgets.nativeview

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.TextView
import kotlin.math.roundToInt

internal fun Context.dp(value: Number): Int =
    (value.toFloat() * resources.displayMetrics.density).roundToInt()

internal fun View.dp(value: Number): Int = context.dp(value)

internal val Ink = Color.rgb(238, 245, 242)
internal val Muted = Color.rgb(167, 187, 180)
internal val Surface = Color.rgb(30, 41, 40)
internal val Track = Color.rgb(53, 70, 68)
internal val Accent = Color.rgb(142, 235, 211)

internal fun capsule(context: Context, color: Int, radius: Int, strokeColor: Int? = null) =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(radius).toFloat()
        strokeColor?.let { setStroke(context.dp(1), it) }
    }

internal fun touchSurface(context: Context, radius: Int) = RippleDrawable(
    ColorStateList.valueOf(0x33DDF7EF), capsule(context, Surface, radius, Track),
    capsule(context, Color.WHITE, radius)
)

internal fun TextView.style(size: Float = 15f, color: Int = Ink) {
    textSize = size
    setTextColor(color)
    gravity = Gravity.CENTER_VERTICAL
}
