package dev.roundwear.widgets.nativeview

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.drawable.RippleDrawable
import android.graphics.Paint
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

enum class WearRowState { Normal, Highlight, Disabled }

/** A list row with slots for application-provided text, images and controls. */
open class WearRow(context: Context) : LinearLayout(context) {
    val heading = TextView(context).apply { style() }
    val detail = TextView(context).apply {
        style(12f, Muted)
        visibility = GONE
    }
    val leading = FrameLayout(context)
    val trailing = FrameLayout(context)
    private var pressAnimation: ValueAnimator? = null
    private var pressProgress = 0f
    var rowState = WearRowState.Normal
        set(value) {
            if (field == value) return
            field = value
            refreshSurface()
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        refreshSurface()
        minimumHeight = dp(54)
        setPaddingRelative(dp(14), dp(8), dp(14), dp(8))
        heading.maxLines = 2
        detail.maxLines = 2
        heading.ellipsize = android.text.TextUtils.TruncateAt.END
        detail.ellipsize = android.text.TextUtils.TruncateAt.END
        val labels = LinearLayout(context).apply {
            orientation = VERTICAL
            addView(heading)
            addView(detail)
        }
        addView(leading, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(labels, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(trailing, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    var title: CharSequence
        get() = heading.text
        set(value) { heading.text = value }

    var description: CharSequence
        get() = detail.text
        set(value) {
            detail.text = value
            detail.visibility = if (value.isEmpty()) GONE else VISIBLE
        }

    fun setTrailing(view: View) {
        trailing.removeAllViews()
        trailing.addView(view)
    }

    override fun setPressed(pressed: Boolean) {
        val changed = isPressed != pressed
        super.setPressed(pressed)
        if (!changed || !isAttachedToWindow) return
        pressAnimation?.cancel()
        pressAnimation = ValueAnimator.ofFloat(pressProgress, if (pressed) 1f else 0f).apply {
            duration = if (pressed) 100 else 190
            addUpdateListener {
                pressProgress = it.animatedValue as Float
                alpha = rowOpacity() * (1f - .14f * pressProgress)
                invalidate()
            }
            start()
        }
    }

    override fun draw(canvas: Canvas) {
        val count = canvas.save()
        val scale = 1f - .045f * pressProgress
        canvas.scale(scale, scale, width / 2f, height / 2f)
        super.draw(canvas)
        canvas.restoreToCount(count)
    }

    override fun onDetachedFromWindow() {
        pressAnimation?.cancel()
        pressProgress = 0f
        alpha = rowOpacity()
        super.onDetachedFromWindow()
    }

    private fun rowOpacity() = if (rowState == WearRowState.Disabled) .57f else 1f

    private fun refreshSurface() {
        val selected = rowState == WearRowState.Highlight
        val color = if (selected) android.graphics.Color.rgb(29, 66, 60) else Surface
        val outline = if (selected) Accent else Track
        background = RippleDrawable(
            ColorStateList.valueOf(0x2ADAF9EE), capsule(context, color, 23, outline),
            capsule(context, Ink, 23)
        )
        isEnabled = rowState != WearRowState.Disabled
        isSelected = selected
        alpha = rowOpacity()
    }
}

class ExpandableRow(context: Context) : LinearLayout(context) {
    val header = WearRow(context)
    val content = FrameLayout(context)
    private val indicator = TextView(context).apply { style(19f, Accent) }

    var expanded: Boolean
        get() = content.visibility == VISIBLE
        set(value) {
            content.visibility = if (value) VISIBLE else GONE
            indicator.text = if (value) "−" else "+"
            header.isSelected = value
        }

    init {
        orientation = VERTICAL
        addView(header)
        addView(content)
        header.setTrailing(indicator)
        header.setOnClickListener { expanded = !expanded }
        expanded = false
    }
}

class StatusRow(context: Context, wifi: Boolean) : WearRow(context) {
    private val badge = SignalBadge(context, wifi)
    var connected: Boolean
        get() = badge.connected
        set(value) { badge.connected = value }

    init {
        leading.addView(badge, FrameLayout.LayoutParams(dp(28), dp(24)))
        leading.setPadding(0, 0, dp(7), 0)
    }
}

private class SignalBadge(context: Context, private val wifi: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val oval = RectF()

    var connected = false
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val unit = width.coerceAtMost(height) / 24f
        val x = width / 2f
        val y = height * .72f
        paint.color = if (connected) Accent else Muted
        paint.strokeWidth = unit * 1.6f
        if (wifi) {
            for (size in 5..15 step 5) {
                val radius = size * unit
                oval.set(x - radius, y - radius, x + radius, y + radius)
                canvas.drawArc(oval, 226f, 88f, false, paint)
            }
            canvas.drawPoint(x, y, paint)
        } else {
            canvas.drawLine(x, y - 14 * unit, x, y + 5 * unit, paint)
            canvas.drawLine(x, y - 14 * unit, x + 5 * unit, y - 9 * unit, paint)
            canvas.drawLine(x + 5 * unit, y - 9 * unit, x - 5 * unit, y + unit, paint)
            canvas.drawLine(x, y + 5 * unit, x + 5 * unit, y, paint)
            canvas.drawLine(x + 5 * unit, y, x - 5 * unit, y - 10 * unit, paint)
        }
    }
}

class CardView(context: Context, vertical: Boolean) : LinearLayout(context) {
    private val surface = capsule(context, Surface, 20, Track)

    init {
        orientation = if (vertical) VERTICAL else HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = surface
        clipToOutline = true
        setPaddingRelative(dp(12), dp(10), dp(12), dp(10))
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (orientation == HORIZONTAL) {
            surface.cornerRadius = minOf(width, height) / 2f
            invalidateOutline()
        }
    }
}

class MessageView(context: Context, withSurface: Boolean) : LinearLayout(context) {
    val icon = ImageView(context).apply { visibility = GONE }
    val title = TextView(context).apply {
        style(16f)
        gravity = Gravity.CENTER
    }
    val message = TextView(context).apply {
        style(13f, Muted)
        gravity = Gravity.CENTER
    }

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(12), dp(8), dp(12), dp(8))
        if (withSurface) background = capsule(context, Surface, 16, Track)
        addView(icon, LayoutParams(dp(32), dp(32)))
        addView(title)
        addView(message)
    }
}
