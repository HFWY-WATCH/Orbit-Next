package dev.roundwear.widgets.nativeview

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class SurfaceStyle { Bloom, Bevel, Edge, Container, Gradient }

class WearSurfaceDrawable(
    private val context: Context,
    val surfaceStyle: SurfaceStyle
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val area = RectF()
    private val outline = Path()

    var fillColor: Int = Surface
        set(value) { field = value; invalidateSelf() }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        area.set(bounds)
        val inset = context.dp(1).toFloat() / 2
        area.inset(inset, inset)
        val radius = min(area.width(), area.height()) *
            if (surfaceStyle == SurfaceStyle.Edge) .44f else .31f
        outline.reset()
        if (surfaceStyle == SurfaceStyle.Bevel) {
            val cut = radius * .85f
            outline.moveTo(area.left + cut, area.top)
            outline.lineTo(area.right - cut, area.top)
            outline.lineTo(area.right, area.top + cut)
            outline.lineTo(area.right, area.bottom - cut)
            outline.lineTo(area.right - cut, area.bottom)
            outline.lineTo(area.left, area.bottom)
            outline.lineTo(area.left, area.top + cut)
            outline.close()
        } else if (surfaceStyle == SurfaceStyle.Edge) {
            val insetX = area.width() * .055f
            val shoulderY = area.top + area.height() * .32f
            outline.moveTo(area.left + radius, area.top)
            outline.lineTo(area.right - radius, area.top)
            outline.quadTo(area.right, area.top, area.right - insetX, shoulderY)
            outline.cubicTo(area.right - insetX * 2, area.bottom, area.centerX() + radius, area.bottom,
                area.centerX(), area.bottom)
            outline.cubicTo(area.centerX() - radius, area.bottom, area.left + insetX * 2, area.bottom,
                area.left + insetX, shoulderY)
            outline.quadTo(area.left, area.top, area.left + radius, area.top)
            outline.close()
        } else {
            outline.addRoundRect(area, radius, radius, Path.Direction.CW)
        }
        paint.style = Paint.Style.FILL
        paint.color = fillColor
        paint.alpha = opacity
        if (surfaceStyle != SurfaceStyle.Container) {
            paint.shader = LinearGradient(
                area.left, area.top, area.right, area.bottom,
                intArrayOf(Track, fillColor, Color.rgb(20, 34, 33)), null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(outline, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = inset * 2
        paint.color = if (surfaceStyle == SurfaceStyle.Bloom) Muted else Track
        paint.alpha = opacity
        canvas.drawPath(outline, paint)
    }

    private var opacity = 255
    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Android no longer uses Drawable.getOpacity for rendering")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

enum class MarkStyle { Accept, Close }

/** A scalable icon. Supply semantics on the View that displays it. */
class WearMarkDrawable(markStyle: MarkStyle = MarkStyle.Accept) : Drawable() {
    var markStyle: MarkStyle = markStyle
        set(value) { field = value; invalidateSelf() }

    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Accent
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun draw(canvas: Canvas) {
        val size = min(bounds.width(), bounds.height()).toFloat()
        if (size <= 0f) return
        val left = bounds.exactCenterX() - size / 2f
        val top = bounds.exactCenterY() - size / 2f
        paint.strokeWidth = size * .085f
        path.reset()
        if (markStyle == MarkStyle.Accept) {
            path.moveTo(left + size * .22f, top + size * .51f)
            path.lineTo(left + size * .43f, top + size * .71f)
            path.lineTo(left + size * .79f, top + size * .30f)
        } else {
            path.moveTo(left + size * .28f, top + size * .28f)
            path.lineTo(left + size * .72f, top + size * .72f)
            path.moveTo(left + size * .72f, top + size * .28f)
            path.lineTo(left + size * .28f, top + size * .72f)
        }
        canvas.drawPath(path, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Android no longer uses Drawable.getOpacity for rendering")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

class WearPageDrawable(private val context: Context, val curved: Boolean) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var opacity = 255

    var pageCount = 1
        set(value) {
            field = value.coerceAtLeast(0)
            invalidateSelf()
        }
    var position = 0f
        set(value) { field = value; invalidateSelf() }

    override fun draw(canvas: Canvas) {
        if (pageCount < 2 || bounds.isEmpty) return
        val current = position.coerceIn(0f, (pageCount - 1).toFloat())
        val slots = min(pageCount, 5)
        val first = (current.toInt() - slots / 2).coerceIn(0, pageCount - slots)
        val spacing = min(bounds.width().toFloat() / slots, context.dp(12).toFloat())
        val radius = spacing * .19f
        for (index in first until first + slots) {
            val offset = (index - first - (slots - 1) / 2f)
            val weight = (1f - kotlin.math.abs(current - index)).coerceIn(0f, 1f)
            paint.color = if (weight > .5f) Accent else Muted
            paint.alpha = opacity
            val ring = min(bounds.width(), bounds.height()) / 2f - context.dp(5)
            val angle = PI / 2 - offset * .15
            val x = if (curved) bounds.exactCenterX() + ring * cos(angle).toFloat()
                else bounds.exactCenterX() + offset * spacing
            val y = if (curved) bounds.exactCenterY() + ring * sin(angle).toFloat()
                else bounds.exactCenterY()
            canvas.drawCircle(x, y, radius * (1 + .42f * weight), paint)
        }
    }

    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Android no longer uses Drawable.getOpacity for rendering")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
