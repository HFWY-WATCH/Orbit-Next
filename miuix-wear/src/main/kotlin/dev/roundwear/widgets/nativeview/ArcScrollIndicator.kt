package dev.roundwear.widgets.nativeview

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.min
import kotlin.math.roundToInt

/** An overlay for the right edge of a round viewport. */
class ArcScrollIndicator(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val circle = RectF()
    private var target: RecyclerView? = null
    private var dragging = false
    private var lastY = 0f
    private var rotary = false
    private var opacity = 1f
    private var fade: ValueAnimator? = null
    private var scrollRemainder = 0f
    private val endRotary = Runnable { rotary = false; invalidate() }
    private val hide = Runnable {
        if (autoHide && !dragging) {
            fade?.cancel()
            fade = ValueAnimator.ofFloat(opacity, 0f).apply {
                duration = 260
                addUpdateListener { opacity = it.animatedValue as Float; invalidate() }
                start()
            }
        }
    }
    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
            val total = recyclerView.computeVerticalScrollRange()
            val extent = recyclerView.computeVerticalScrollExtent()
            val range = total - extent
            visibleFraction = if (range > 0) extent.toFloat() / total else 1f
            scrollFraction = if (range > 0) recyclerView.computeVerticalScrollOffset().toFloat() / range else 0f
            if (dy != 0) showTemporarily()
        }

        override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
            if (newState != RecyclerView.SCROLL_STATE_IDLE) showTemporarily()
        }
    }

    var visibleFraction = 1f
        set(value) {
            val next = value.coerceIn(0f, 1f)
            if (next != field) {
                field = next
                showTemporarily()
            }
        }
    var scrollFraction = 0f
        set(value) { field = value.coerceIn(0f, 1f); invalidate() }
    var autoHide = true
        set(value) { field = value; showTemporarily() }
    var onScrollFractionChanged: ((Float) -> Unit)? = null

    /** Binds the thumb and drag to one vertical RecyclerView. */
    fun bindTo(list: RecyclerView?) {
        if (target === list) return
        target?.removeOnScrollListener(scrollListener)
        target = list
        if (isAttachedToWindow) target?.addOnScrollListener(scrollListener)
        if (list != null) scrollListener.onScrolled(list, 0, 0)
    }

    fun onRotaryInput() {
        rotary = true
        removeCallbacks(endRotary)
        postDelayed(endRotary, 200)
        showTemporarily()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        target?.addOnScrollListener(scrollListener)
    }

    override fun onDetachedFromWindow() {
        target?.removeOnScrollListener(scrollListener)
        removeCallbacks(endRotary)
        removeCallbacks(hide)
        fade?.cancel()
        dragging = false
        rotary = false
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        if (visibleFraction >= 1f || opacity <= 0f) return
        val radius = radius()
        if (radius <= 0f) return
        circle.set(width / 2f - radius, height / 2f - radius, width / 2f + radius, height / 2f + radius)
        val chord = dp(if (dragging) 132 else 60)
        val sweep = Math.toDegrees(2 * asin((chord / (2f * radius)).coerceIn(0f, 1f).toDouble())).toFloat()
        paint.strokeWidth = dp(if (dragging) 4 else 3).toFloat()
        paint.color = Track
        paint.alpha = (opacity * 255).roundToInt()
        canvas.drawArc(circle, -sweep / 2, sweep, false, paint)
        val thumb = (sweep * visibleFraction).coerceIn(sweep * .09f, sweep)
        paint.color = when {
            dragging -> Ink
            rotary -> Accent
            else -> Muted
        }
        paint.alpha = (opacity * 255).roundToInt()
        canvas.drawArc(circle, -sweep / 2 + (sweep - thumb) * scrollFraction, thumb, false, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (target == null && onScrollFractionChanged == null) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (visibleFraction >= 1f || opacity <= .01f || !hitTrack(event)) return false
                lastY = event.y
                scrollRemainder = 0f
                dragging = true
                rotary = false
                target?.stopScroll()
                parent?.requestDisallowInterceptTouchEvent(true)
                showTemporarily()
            }
            MotionEvent.ACTION_MOVE -> if (dragging) {
                val distance = (event.y - lastY) / dp(132).coerceAtLeast(1)
                lastY = event.y
                val list = target
                if (list != null) {
                    val pixels = distance * list.computeVerticalScrollRange() + scrollRemainder
                    val whole = pixels.toInt()
                    scrollRemainder = pixels - whole
                    list.scrollBy(0, whole)
                } else {
                    scrollFraction += distance / (1f - visibleFraction).coerceAtLeast(.01f)
                }
                onScrollFractionChanged?.invoke(scrollFraction)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                parent?.requestDisallowInterceptTouchEvent(false)
                showTemporarily()
            }
        }
        return true
    }

    private fun hitTrack(event: MotionEvent): Boolean {
        val x = event.x - width / 2
        val y = event.y - height / 2
        return x > 0f && abs(y) <= dp(34) && abs(kotlin.math.hypot(x, y) - radius()) <= dp(13)
    }

    private fun radius() = min(width, height) / 2f - dp(5)

    private fun showTemporarily() {
        fade?.cancel()
        removeCallbacks(hide)
        opacity = 1f
        invalidate()
        if (autoHide && !dragging) postDelayed(hide, 1000)
    }
}
