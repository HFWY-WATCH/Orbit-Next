package dev.roundwear.widgets.nativeview

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.ScrollView
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView

class PageIndicatorView(context: Context, curved: Boolean) : View(context) {
    val indicator = WearPageDrawable(context, curved).also { it.callback = this }

    init {
        minimumWidth = dp(54)
        minimumHeight = dp(if (curved) 54 else 16)
    }

    override fun verifyDrawable(who: Drawable): Boolean = who === indicator || super.verifyDrawable(who)

    override fun onDraw(canvas: Canvas) {
        indicator.setBounds(0, 0, width, height)
        indicator.draw(canvas)
    }
}

class WearScrollView(context: Context) : ScrollView(context) {
    init {
        isVerticalFadingEdgeEnabled = true
        setFadingEdgeLength(dp(16))
        isFillViewport = true
    }
}

class WearNestedScrollView(context: Context, private val rotaryInput: Boolean) : NestedScrollView(context) {
    init {
        isFillViewport = true
        isNestedScrollingEnabled = true
        isFocusable = rotaryInput
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (rotaryInput && event.action == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            val pixels = (event.getAxisValue(MotionEvent.AXIS_SCROLL) * dp(44)).toInt()
            if (pixels == 0 || !canScrollVertically(if (pixels > 0) -1 else 1)) return false
            smoothScrollBy(0, -pixels)
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}

enum class ListStyle { Fading, Overscroll, Rotary, Snap, Swipe }

class WearRecyclerView(context: Context, val listStyle: ListStyle) : RecyclerView(context) {
    /** Assign to handle a completed swipe and update the backing list. */
    var onItemSwiped: ((Int) -> Unit)? = null

    init {
        layoutManager = LinearLayoutManager(context)
        clipToPadding = listStyle != ListStyle.Fading
        if (listStyle == ListStyle.Snap || listStyle == ListStyle.Rotary) {
            LinearSnapHelper().attachToRecyclerView(this)
        }
        if (listStyle == ListStyle.Swipe) {
            ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.START) {
                override fun isItemViewSwipeEnabled() = onItemSwiped != null

                override fun onMove(view: RecyclerView, from: ViewHolder, to: ViewHolder) = false

                override fun onSwiped(holder: ViewHolder, direction: Int) {
                    val position = holder.bindingAdapterPosition
                    if (position != NO_POSITION) onItemSwiped?.invoke(position)
                }
            }).attachToRecyclerView(this)
        }
    }

    /** Return false for rows such as a title that should keep their original size. */
    var scaleItem: (Int) -> Boolean = { true }

    override fun dispatchDraw(canvas: Canvas) {
        if (listStyle == ListStyle.Fading && height > 0) {
            for (index in 0 until childCount) {
                val child = getChildAt(index)
                val position = getChildAdapterPosition(child)
                val center = (child.top + child.bottom) / (2f * height)
                val scale = if (position != NO_POSITION && scaleItem(position))
                    dev.roundwear.widgets.fisheyeScaleAt(center) else 1f
                child.scaleX = scale
                child.scaleY = scale
            }
        }
        super.dispatchDraw(canvas)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (listStyle == ListStyle.Rotary && event.action == MotionEvent.ACTION_SCROLL &&
            event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) {
            val list = layoutManager as? LinearLayoutManager ?: return false
            val anchor = list.findFirstVisibleItemPosition()
            val amount = event.getAxisValue(MotionEvent.AXIS_SCROLL)
            val count = list.itemCount
            if (anchor == NO_POSITION || count == 0 || amount == 0f) return false
            val target = if (amount < 0f) anchor + 1 else anchor - 1
            if (target !in 0 until count) return false
            smoothScrollToPosition(target)
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}
