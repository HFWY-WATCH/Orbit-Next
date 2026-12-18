package dev.roundwear.widgets.nativeview

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.StateListAnimator
import android.animation.ValueAnimator
import android.content.Context
import androidx.core.graphics.ColorUtils
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import android.widget.Button
import android.widget.CompoundButton
import android.widget.ImageButton
import kotlin.math.min

enum class SelectionStyle { Switch, Checkbox, Radio }

/** Native checked state, keyboard input and accessibility come from CompoundButton. */
class SelectionView(context: Context, val selectionStyle: SelectionStyle) : CompoundButton(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val track = RectF()
    private val checkmark = Path()
    private var animation: ValueAnimator? = null
    private var position = if (isChecked) 1f else 0f
    private var silent = false

    var checkedTrackColor = Accent
        set(value) { field = value; invalidate() }
    var uncheckedTrackColor = Track
        set(value) { field = value; invalidate() }
    var checkedThumbColor = Surface
        set(value) { field = value; invalidate() }
    var uncheckedThumbColor = Ink
        set(value) { field = value; invalidate() }
    var toggleOnClick = true

    init {
        buttonDrawable = null
        isClickable = true
        isFocusable = true
        background = null
        minimumWidth = dp(if (selectionStyle == SelectionStyle.Switch) 40 else 36)
        minimumHeight = dp(36)
        style()
    }

    override fun setChecked(checked: Boolean) {
        val changed = checked != isChecked
        super.setChecked(checked)
        if (!changed) return
        val target = if (isChecked) 1f else 0f
        animation?.cancel()
        if (isAttachedToWindow && selectionStyle == SelectionStyle.Switch) {
            animation = ValueAnimator.ofFloat(position, target).apply {
                duration = 180
                addUpdateListener {
                    position = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else {
            position = target
            invalidate()
        }
    }

    override fun toggle() {
        if (toggleOnClick && (selectionStyle != SelectionStyle.Radio || !isChecked)) super.toggle()
    }

    fun setCheckedSilently(checked: Boolean) {
        val previous = silent
        silent = true
        try {
            isChecked = checked
        } finally {
            silent = previous
        }
    }

    override fun setOnCheckedChangeListener(listener: OnCheckedChangeListener?) {
        super.setOnCheckedChangeListener(listener?.let { callback ->
            OnCheckedChangeListener { button, checked ->
                if (!silent) callback.onCheckedChanged(button, checked)
            }
        })
    }

    override fun getAccessibilityClassName(): CharSequence = when (selectionStyle) {
        SelectionStyle.Switch -> "android.widget.Switch"
        SelectionStyle.Checkbox -> "android.widget.CheckBox"
        SelectionStyle.Radio -> "android.widget.RadioButton"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = min(width, height).coerceAtMost(dp(24)).toFloat()
        if (side <= 0f) return
        val x = if (text.isNullOrEmpty()) width / 2f else width - side / 2f
        val y = height / 2f
        val radius = side * .39f
        paint.color = if (isChecked) Accent else Muted
        paint.style = Paint.Style.FILL
        when (selectionStyle) {
            SelectionStyle.Switch -> {
                val halfWidth = min(width * .48f, side * .8f)
                track.set(x - halfWidth, y - radius, x + halfWidth, y + radius)
                paint.color = ColorUtils.blendARGB(uncheckedTrackColor, checkedTrackColor, position)
                canvas.drawRoundRect(track, radius, radius, paint)
                paint.color = ColorUtils.blendARGB(uncheckedThumbColor, checkedThumbColor, position)
                val edge = radius * .96f
                val fraction = if (layoutDirection == LAYOUT_DIRECTION_RTL) 1f - position else position
                val thumbX = track.left + edge + (track.width() - 2 * edge).coerceAtLeast(0f) * fraction
                canvas.drawCircle(thumbX, y, radius * .68f, paint)
                paint.color = ColorUtils.blendARGB(paint.color, checkedTrackColor, .3f)
                canvas.drawCircle(thumbX, y, radius * .22f, paint)
            }
            SelectionStyle.Checkbox -> {
                track.set(x - radius, y - radius, x + radius, y + radius)
                if (!isChecked) paint.style = Paint.Style.STROKE
                paint.strokeWidth = dp(1.5).toFloat()
                canvas.drawRoundRect(track, radius * .32f, radius * .32f, paint)
                if (isChecked) {
                    checkmark.reset()
                    checkmark.moveTo(x - radius * .52f, y)
                    checkmark.lineTo(x - radius * .12f, y + radius * .38f)
                    checkmark.lineTo(x + radius * .58f, y - radius * .38f)
                    paint.color = Surface
                    paint.style = Paint.Style.STROKE
                    paint.strokeCap = Paint.Cap.ROUND
                    paint.strokeJoin = Paint.Join.ROUND
                    canvas.drawPath(checkmark, paint)
                }
            }
            SelectionStyle.Radio -> {
                paint.strokeWidth = dp(1.5).toFloat()
                paint.style = Paint.Style.STROKE
                canvas.drawCircle(x, y, radius, paint)
                if (isChecked) {
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(x, y, radius * .56f, paint)
                }
            }
        }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        alpha = if (enabled) 1f else .45f
    }

    override fun onDetachedFromWindow() {
        animation?.cancel()
        position = if (isChecked) 1f else 0f
        super.onDetachedFromWindow()
    }
}

class WearTextButton(context: Context) : Button(context) {
    init {
        isAllCaps = false
        setTextColor(Ink)
        background = WearSurfaceDrawable(context, SurfaceStyle.Bloom)
        usePressScale()
        setSingleLine()
        ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
        marqueeRepeatLimit = 1
        minHeight = dp(44)
    }
}

class WearImageButton(context: Context) : ImageButton(context) {
    init {
        background = WearSurfaceDrawable(context, SurfaceStyle.Bevel)
        usePressScale()
        minimumHeight = dp(44)
        minimumWidth = dp(44)
        imageTintList = android.content.res.ColorStateList.valueOf(Accent)
    }
}

private fun View.usePressScale() {
    fun scaleTo(scale: Float, durationMillis: Long) = ObjectAnimator.ofPropertyValuesHolder(
        this,
        PropertyValuesHolder.ofFloat(View.SCALE_X, scale),
        PropertyValuesHolder.ofFloat(View.SCALE_Y, scale)
    ).apply { duration = durationMillis }

    stateListAnimator = StateListAnimator().apply {
        addState(intArrayOf(android.R.attr.state_enabled, android.R.attr.state_pressed), scaleTo(.9f, 90))
        addState(intArrayOf(), scaleTo(1f, 150))
    }
}
