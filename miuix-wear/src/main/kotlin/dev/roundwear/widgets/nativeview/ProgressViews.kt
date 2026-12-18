package dev.roundwear.widgets.nativeview

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class ProgressStyle { Line, Arc, Ring, Meter, Orbit }

class WearProgressDrawable(private val context: Context, val progressStyle: ProgressStyle) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val area = RectF()
    private var opacity = 255

    override fun onLevelChange(level: Int): Boolean {
        invalidateSelf()
        return true
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        val fraction = (level / 10_000f).coerceIn(0f, 1f)
        val stroke = min(min(bounds.width(), bounds.height()) * .14f, context.dp(5).toFloat())
        val centerX = bounds.exactCenterX()
        val centerY = bounds.exactCenterY()
        paint.strokeWidth = stroke
        fun color(value: Int) {
            paint.color = value
            paint.alpha = opacity
        }
        color(Track)
        when (progressStyle) {
            ProgressStyle.Line -> {
                val start = bounds.left + stroke
                val end = bounds.right - stroke
                canvas.drawLine(start, centerY, end, centerY, paint)
                if (fraction > 0f) {
                    color(Accent)
                    canvas.drawLine(start, centerY, start + (end - start) * fraction, centerY, paint)
                }
            }
            ProgressStyle.Meter -> {
                val radius = min(bounds.width() * .3f, context.dp(12).toFloat())
                paint.style = Paint.Style.FILL
                area.set(bounds)
                canvas.drawRoundRect(area, radius, radius, paint)
                if (fraction > 0f) {
                    val clip = canvas.save()
                    canvas.clipRect(area.left, area.bottom - area.height() * fraction, area.right, area.bottom)
                    color(Accent)
                    canvas.drawRoundRect(area, radius, radius, paint)
                    canvas.restoreToCount(clip)
                }
            }
            else -> {
                val radius = min(bounds.width(), bounds.height()) * .5f - stroke
                area.set(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
                paint.style = Paint.Style.STROKE
                val start = if (progressStyle == ProgressStyle.Arc) 137f else -90f
                val sweep = if (progressStyle == ProgressStyle.Arc) 266f else 360f
                canvas.drawArc(area, start, sweep, false, paint)
                color(Accent)
                if (progressStyle == ProgressStyle.Orbit) {
                    val angle = Math.toRadians((start + sweep * fraction).toDouble())
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(centerX + radius * cos(angle).toFloat(),
                        centerY + radius * sin(angle).toFloat(), stroke, paint)
                } else if (fraction > 0f) {
                    canvas.drawArc(area, start, sweep * fraction, false, paint)
                }
                paint.style = Paint.Style.FILL
            }
        }
    }

    override fun setAlpha(alpha: Int) { opacity = alpha; invalidateSelf() }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Android no longer uses Drawable.getOpacity for rendering")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

class WearProgressView(context: Context, val progressStyle: ProgressStyle) : View(context) {
    private val progress = WearProgressDrawable(context, progressStyle).also { it.callback = this }

    var fraction: Float
        get() = progress.level / 10_000f
        set(value) { progress.level = (value.coerceIn(0f, 1f) * 10_000).toInt() }

    var onFractionChanged: ((Float) -> Unit)? = null
        set(value) {
            field = value
            isClickable = value != null
        }

    init {
        minimumWidth = dp(if (progressStyle == ProgressStyle.Line) 86 else 36)
        minimumHeight = dp(when (progressStyle) {
            ProgressStyle.Line -> 14
            ProgressStyle.Meter -> 100
            else -> 36
        })
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    override fun verifyDrawable(who: Drawable): Boolean = who === progress || super.verifyDrawable(who)

    override fun onDraw(canvas: Canvas) {
        progress.setBounds(paddingLeft, paddingTop, width - paddingRight, height - paddingBottom)
        progress.draw(canvas)
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = if (isClickable) "android.widget.SeekBar" else "android.widget.ProgressBar"
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0f, 1f, fraction
        )
        if (isClickable && isEnabled) info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS)
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        if (action == android.R.id.accessibilityActionSetProgress && isClickable && isEnabled && arguments != null) {
            updateFromUser(arguments.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE))
            return true
        }
        return super.performAccessibilityAction(action, arguments)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isClickable || !isEnabled) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(event.actionMasked != MotionEvent.ACTION_UP)
                val value = if (progressStyle == ProgressStyle.Meter) 1f - event.y / height.coerceAtLeast(1)
                    else event.x / width.coerceAtLeast(1)
                updateFromUser(value)
                if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
            }
            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    private fun updateFromUser(value: Float) {
        fraction = value
        onFractionChanged?.invoke(fraction)
    }
}

class StepProgressRow(context: Context) : WearRow(context) {
    val progress = WearProgressView(context, ProgressStyle.Line)
    val decrease = WearTextButton(context).apply { text = "−" }
    val increase = WearTextButton(context).apply { text = "+" }
    var step = .1f
    var onStep: ((Float) -> Unit)? = null

    init {
        leading.addView(decrease)
        setTrailing(increase)
        addView(progress, 2, LayoutParams(0, dp(18), 1f))
        decrease.setOnClickListener { change(-step) }
        increase.setOnClickListener { change(step) }
    }

    private fun change(delta: Float) {
        progress.fraction += delta
        onStep?.invoke(progress.fraction)
    }
}
