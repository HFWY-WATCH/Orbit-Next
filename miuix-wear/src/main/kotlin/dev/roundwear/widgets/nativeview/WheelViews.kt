package dev.roundwear.widgets.nativeview

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.format.DateFormat
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.view.Gravity
import java.text.DateFormatSymbols
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Three visible slots with a continuous offset while the wheel is moving. */
class WearWheel(context: Context) : View(context) {
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Accent
        strokeCap = Paint.Cap.ROUND
    }
    private val configuration = ViewConfiguration.get(context)
    private var formatter: NumberPicker.Formatter? = null
    private var velocity: VelocityTracker? = null
    private var animator: ValueAnimator? = null
    private var offset = 0f
    private var lastY = 0f
    private var downY = 0f
    private var dragging = false
    private val rowHeight: Float get() = height / 3f

    var minValue = 0
        set(next) {
            require(next >= 0)
            field = next
            if (next > maxValue) maxValue = next
            value = value
        }
    var maxValue = 9
        set(next) {
            require(next >= minValue)
            field = next
            value = value
        }
    var value = 0
        set(next) {
            field = next.coerceIn(minValue, maxValue)
            stateDescription = label(field)
            invalidate()
        }
    var wrapSelectorWheel = true
    var onSelectionChanged: ((Int) -> Unit)? = null

    init {
        minimumWidth = dp(52)
        minimumHeight = dp(132)
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        stateDescription = label(value)
    }

    fun setFormatter(formatter: NumberPicker.Formatter?) {
        this.formatter = formatter
        stateDescription = label(value)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (rowHeight <= 0f) return
        val centerY = height / 2f
        val centerX = width / 2f
        for (delta in -2..2) {
            val candidate = value + delta
            if (!wrapSelectorWheel && candidate !in minValue..maxValue) continue
            if (delta != 0 && minValue == maxValue) continue
            val y = centerY + delta * rowHeight + offset
            val emphasis = (1f - abs(y - centerY) / rowHeight).coerceIn(0f, 1f)
            labelPaint.textSize = (20 + 12 * emphasis) * resources.displayMetrics.scaledDensity
            labelPaint.typeface = if (emphasis > .5f) Typeface.create("sans-serif-medium", Typeface.NORMAL)
                else Typeface.create("sans-serif", Typeface.NORMAL)
            labelPaint.color = if (emphasis > .5f && hasFocus()) Accent else Ink
            labelPaint.alpha = (100 + emphasis * 155).roundToInt()
            val baseline = y - (labelPaint.ascent() + labelPaint.descent()) / 2f
            canvas.drawText(label(normalize(candidate)), centerX, baseline, labelPaint)
        }
        if (hasFocus()) {
            markerPaint.strokeWidth = dp(1.3).toFloat()
            val lineY = centerY + rowHeight * .43f
            canvas.drawLine(centerX - dp(8), lineY, centerX + dp(8), lineY, markerPaint)
        }
    }

    override fun onFocusChanged(gainFocus: Boolean, direction: Int, previouslyFocusedRect: android.graphics.Rect?) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect)
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || rowHeight <= 0f) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                requestFocus()
                animator?.cancel()
                velocity?.recycle()
                velocity = VelocityTracker.obtain().apply { addMovement(event) }
                downY = event.y
                lastY = event.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                if (!dragging && abs(event.y - downY) > configuration.scaledTouchSlop) {
                    dragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) moveBy(event.y - lastY)
                lastY = event.y
            }
            MotionEvent.ACTION_UP -> {
                velocity?.addMovement(event)
                velocity?.computeCurrentVelocity(1000, configuration.scaledMaximumFlingVelocity.toFloat())
                val speed = velocity?.yVelocity ?: 0f
                if (dragging) {
                    val fling = if (abs(speed) > configuration.scaledMinimumFlingVelocity)
                        (speed * .075f / rowHeight).roundToInt().coerceIn(-3, 3) else 0
                    finishTouch(fling)
                } else {
                    val slot = ((event.y - height / 2f) / rowHeight).roundToInt().coerceIn(-1, 1)
                    if (slot != 0) select(value + slot)
                    performClick()
                    finishTouch(0)
                }
            }
            MotionEvent.ACTION_CANCEL -> finishTouch(0)
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL && event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            val steps = event.getAxisValue(MotionEvent.AXIS_SCROLL)
            if (steps != 0f) return select(value + if (steps > 0) -1 else 1)
        }
        return super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> select(value - 1) || super.onKeyDown(keyCode, event)
        KeyEvent.KEYCODE_DPAD_DOWN -> select(value + 1) || super.onKeyDown(keyCode, event)
        else -> super.onKeyDown(keyCode, event)
    }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = NumberPicker::class.java.name
        info.isScrollable = isEnabled && minValue < maxValue
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, minValue.toFloat(), maxValue.toFloat(), value.toFloat()
        )
        if (info.isScrollable) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
        }
    }

    override fun performAccessibilityAction(action: Int, arguments: android.os.Bundle?): Boolean {
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) return select(value + 1)
        if (isEnabled && action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return select(value - 1)
        return super.performAccessibilityAction(action, arguments)
    }

    public override fun onSaveInstanceState(): android.os.Parcelable = android.os.Bundle().apply {
        putParcelable("super", super.onSaveInstanceState())
        putInt("value", value)
    }

    public override fun onRestoreInstanceState(state: android.os.Parcelable?) {
        if (state is android.os.Bundle) {
            super.onRestoreInstanceState(state.getParcelable("super", android.os.Parcelable::class.java))
            value = state.getInt("value")
        } else super.onRestoreInstanceState(state)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        velocity?.recycle()
        velocity = null
        offset = 0f
        super.onDetachedFromWindow()
    }

    private fun select(candidate: Int): Boolean {
        val next = normalize(candidate)
        if (next == value) return false
        value = next
        onSelectionChanged?.invoke(next)
        return true
    }

    private fun moveBy(distance: Float) {
        if (rowHeight <= 0f) return
        offset += distance
        while (abs(offset) >= rowHeight / 2f) {
            val direction = if (offset > 0f) 1 else -1
            if (!select(value - direction)) {
                offset = offset.coerceIn(-rowHeight * .28f, rowHeight * .28f)
                break
            }
            offset -= rowHeight * direction
            if (abs(offset) <= rowHeight / 2f) break
        }
        invalidate()
    }

    private fun finishTouch(fling: Int) {
        velocity?.recycle()
        velocity = null
        dragging = false
        parent?.requestDisallowInterceptTouchEvent(false)
        val distance = fling * rowHeight - offset
        var previous = 0f
        animator = ValueAnimator.ofFloat(0f, distance).apply {
            duration = if (fling == 0) 130 else 240
            addUpdateListener {
                val next = it.animatedValue as Float
                moveBy(next - previous)
                previous = next
                if (it.animatedFraction == 1f) {
                    offset = 0f
                    sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_SELECTED)
                    invalidate()
                }
            }
            start()
        }
    }

    private fun normalize(candidate: Int) = if (wrapSelectorWheel)
        minValue + Math.floorMod(candidate - minValue, maxValue - minValue + 1)
    else candidate.coerceIn(minValue, maxValue)

    private fun label(option: Int): String = formatter?.format(option) ?: option.toString()
}

class TimeWheel(context: Context) : LinearLayout(context) {
    private val digits = NumberFormat.getIntegerInstance(Locale.getDefault()).apply { minimumIntegerDigits = 2 }
    private val periods = DateFormatSymbols.getInstance(Locale.getDefault()).amPmStrings
    private val periodFirst = DateFormat.getBestDateTimePattern(Locale.getDefault(), "hm").trimStart().startsWith('a')
    val hour = WearWheel(context)
    val minute = WearWheel(context).apply {
        maxValue = 59
        setFormatter { digits.format(it) }
    }
    val period = WearWheel(context).apply {
        maxValue = 1
        wrapSelectorWheel = false
        setFormatter { periods[it] }
    }

    var is24Hour = true
        set(value) {
            if (field == value) return
            val previousHour = hourOfDay
            field = value
            configureHour(previousHour)
        }
    val hourOfDay: Int get() = if (is24Hour) hour.value else hour.value % 12 + 12 * period.value
    var onTimeChanged: ((Int, Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        val separator = TextView(context).apply { style(24f, Muted) }
        separator.text = ":"
        if (periodFirst) addColumn(period)
        addColumn(hour)
        addView(separator)
        addColumn(minute)
        if (!periodFirst) addColumn(period)
        hour.onSelectionChanged = { dispatchTime() }
        minute.onSelectionChanged = { dispatchTime() }
        period.onSelectionChanged = { dispatchTime() }
        configureHour(0)
    }

    fun setTime(hour: Int, minute: Int) {
        require(hour in 0..23 && minute in 0..59)
        configureHour(hour)
        this.minute.value = minute
    }

    private fun addColumn(wheel: WearWheel) {
        addView(wheel, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
    }

    private fun configureHour(hourOfDay: Int) {
        if (is24Hour) {
            hour.minValue = 0
            hour.maxValue = 23
            hour.setFormatter { digits.format(it) }
            hour.value = hourOfDay
            period.visibility = GONE
        } else {
            hour.minValue = 1
            hour.maxValue = 12
            hour.setFormatter(null)
            hour.value = (hourOfDay + 11) % 12 + 1
            period.value = hourOfDay / 12
            period.visibility = VISIBLE
        }
    }

    private fun dispatchTime() {
        onTimeChanged?.invoke(hourOfDay, minute.value)
    }
}
