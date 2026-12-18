package dev.roundwear.widgets.nativeview

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.min

class SmoothLayout(context: Context) : FrameLayout(context) {
    init {
        background = capsule(context, Surface, 20, Track)
        clipToOutline = true
    }
}

class RippleLayout(context: Context) : FrameLayout(context) {
    init {
        foreground = RippleDrawable(
            ColorStateList.valueOf(0x50B3F2E5), null, capsule(context, Ink, 20)
        )
        isClickable = true
    }
}

/** Applies a blur to its children, using Android's public render pipeline. */
class BlurLayout(context: Context) : FrameLayout(context) {
    var blurRadiusDp = 6f
        set(value) {
            field = value.coerceAtLeast(0f)
            updateEffect()
        }

    init { updateEffect() }

    private fun updateEffect() {
        val radius = dp(blurRadiusDp).toFloat()
        setRenderEffect(if (radius > 0f) RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP) else null)
    }
}

/** Content stays in the foreground and reveals the action slot after a horizontal swipe. */
class SwipeRow(context: Context) : FrameLayout(context) {
    val actions = FrameLayout(context)
    val content = FrameLayout(context).apply {
        background = capsule(context, Surface, 19)
        isClickable = true
    }
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var initialOffset = 0f
    var isOpen = false
        set(value) {
            field = value
            content.animate().translationX(if (value) revealOffset() else 0f).setDuration(160).start()
        }

    init {
        addView(actions, LayoutParams(dp(64), LayoutParams.MATCH_PARENT, Gravity.END))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        minimumHeight = dp(48)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                initialOffset = content.translationX
            }
            MotionEvent.ACTION_MOVE -> {
                val delta = abs(event.x - downX)
                if (delta > slop && delta > abs(event.y - downY)) {
                    content.animate().cancel()
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val limit = revealOffset()
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> content.translationX =
                (initialOffset + event.x - downX).coerceIn(minOf(0f, limit), maxOf(0f, limit))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isOpen = if (event.actionMasked == MotionEvent.ACTION_CANCEL) isOpen
                    else abs(content.translationX) > abs(limit) / 2
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun revealOffset(): Float = dp(64).toFloat() * if (layoutDirection == LAYOUT_DIRECTION_RTL) 1 else -1
}

/** Adds a short elastic pull at either boundary of the wrapped scroll view. */
class EdgeLayout(context: Context) : FrameLayout(context) {
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var downX = 0f
    private var direction = 0

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            downY = event.y
            downX = event.x
        }
        if (event.actionMasked != MotionEvent.ACTION_MOVE) return false
        val child = getChildAt(0) ?: return false
        val delta = event.y - downY
        val scrollDirection = if (delta > 0) -1 else 1
        if (abs(delta) <= touchSlop || abs(delta) <= abs(event.x - downX) ||
            child.canScrollVertically(scrollDirection)
        ) return false
        direction = -scrollDirection
        child.animate().cancel()
        parent?.requestDisallowInterceptTouchEvent(true)
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val child = getChildAt(0) ?: return false
        if (direction == 0) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val distance = ((event.y - downY) * direction - touchSlop).coerceIn(0f, dp(96).toFloat())
                child.translationY = distance * .3f * direction
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                direction = 0
                child.animate().translationY(0f).setDuration(190).start()
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }
}

class TitleView(context: Context, showClock: Boolean) : LinearLayout(context) {
    val title = TextView(context).apply {
        style(17f)
        gravity = Gravity.CENTER
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
    }
    val clock: TextClock? = if (showClock) TextClock(context).apply { style(11f, Muted) } else null

    init {
        orientation = VERTICAL
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(4), dp(16), dp(4))
        clock?.let { addView(it) }
        addView(title)
    }
}

/** Displays a fixed number of PIN slots without storing the entered digits. */
class PinSlots(context: Context, val showEmptySlots: Boolean, val square: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    var slots = 4
        set(value) {
            field = value.coerceIn(1, 12)
            entered = entered.coerceAtMost(field)
            requestLayout()
        }
    var entered = 0
        set(value) {
            field = value.coerceIn(0, slots)
            contentDescription = "$field / $slots"
            invalidate()
        }

    init {
        minimumWidth = dp(64)
        minimumHeight = dp(24)
        entered = 0
    }

    override fun onDraw(canvas: Canvas) {
        val spacing = min((width - paddingLeft - paddingRight).toFloat() / slots, dp(16).toFloat())
        if (spacing <= 0f) return
        val radius = spacing * .24f
        val y = height / 2f
        val visible = if (showEmptySlots) slots else entered
        for (index in 0 until visible) {
            val x = width / 2f + (index - (slots - 1) / 2f) * spacing
            paint.color = if (index < entered) Accent else Track
            if (square) {
                canvas.drawRoundRect(x - radius, y - radius, x + radius, y + radius, radius * .35f, radius * .35f, paint)
            } else {
                canvas.drawCircle(x, y, radius, paint)
            }
        }
    }
}
