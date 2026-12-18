package dev.roundwear.widgets.nativeview

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.EdgeEffect
import android.widget.FrameLayout
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

/** A native fish-eye list and its scroll and bottom-action overlays. */
class NativeListFrame(context: Context) : FrameLayout(context) {
    val list = WearRecyclerView(context, ListStyle.Fading)
    val indicator = ArcScrollIndicator(context)
    val bottomAction = WearTextButton(context).apply {
        background = WearSurfaceDrawable(context, SurfaceStyle.Edge).apply { fillColor = Track }
        visibility = GONE
    }
    private val baseHeight = dp(46)
    private val maxExtraHeight = dp(30)
    private var stretch = 0f
    private var returnAnimation: ValueAnimator? = null

    init {
        addView(list, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(bottomAction, LayoutParams(dp(122), baseHeight, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(5)
        })
        addView(indicator, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        indicator.bindTo(list)
        list.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        list.edgeEffectFactory = object : RecyclerView.EdgeEffectFactory() {
            override fun createEdgeEffect(view: RecyclerView, direction: Int): EdgeEffect =
                if (direction == DIRECTION_BOTTOM) BottomPullEffect(context) else super.createEdgeEffect(view, direction)
        }
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = syncAction()
        })
    }

    /** Set a label and callback to reserve space for the action at the list's end. */
    fun setBottomAction(label: CharSequence?, onClick: View.OnClickListener?) {
        bottomAction.text = label
        bottomAction.setOnClickListener(onClick)
        list.setPadding(list.paddingLeft, list.paddingTop, list.paddingRight,
            if (label.isNullOrEmpty()) 0 else baseHeight + dp(10))
        syncAction()
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        syncAction()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_SCROLL && event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            indicator.onRotaryInput()
        }
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onDetachedFromWindow() {
        returnAnimation?.cancel()
        applyStretch(0f)
        super.onDetachedFromWindow()
    }

    private fun syncAction() {
        val show = !bottomAction.text.isNullOrEmpty() && list.childCount > 0 && !list.canScrollVertically(1)
        val next = if (show) VISIBLE else GONE
        if (bottomAction.visibility != next) bottomAction.visibility = next
    }

    private fun applyStretch(fraction: Float) {
        stretch = fraction.coerceIn(0f, 1f)
        val extra = (stretch * maxExtraHeight).roundToInt()
        val actionHeight = baseHeight + extra
        if (bottomAction.layoutParams.height != actionHeight) {
            bottomAction.layoutParams = bottomAction.layoutParams.apply { height = actionHeight }
            list.translationY = -extra.toFloat() * .55f
        }
    }

    private inner class BottomPullEffect(context: Context) : EdgeEffect(context) {
        private val fullStretchDistance = .21f

        override fun getDistance(): Float = stretch * fullStretchDistance
        override fun isFinished(): Boolean = stretch <= 0f

        override fun onPullDistance(deltaDistance: Float, displacement: Float): Float {
            if (bottomAction.visibility != VISIBLE) return super.onPullDistance(deltaDistance, displacement)
            returnAnimation?.cancel()
            val previous = getDistance()
            applyStretch((previous + deltaDistance) / fullStretchDistance)
            return getDistance() - previous
        }

        override fun onRelease() {
            if (stretch == 0f) {
                super.onRelease()
                return
            }
            returnAnimation?.cancel()
            returnAnimation = ValueAnimator.ofFloat(stretch, 0f).apply {
                duration = 240
                addUpdateListener { applyStretch(it.animatedValue as Float) }
                start()
            }
        }

        override fun onAbsorb(velocity: Int) {
            if (bottomAction.visibility != VISIBLE) {
                super.onAbsorb(velocity)
                return
            }
            applyStretch((velocity / 8500f).coerceIn(.1f, .5f))
            onRelease()
        }

        override fun finish() {
            returnAnimation?.cancel()
            applyStretch(0f)
            super.finish()
        }

        override fun draw(canvas: Canvas): Boolean =
            if (bottomAction.visibility == VISIBLE) !isFinished else super.draw(canvas)
    }
}
