package dev.roundwear.widgets.nativeview

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.roundwear.widgets.XwNativeDialogType

/** A round-screen dialog with a scrollable body and fixed actions. */
class WearDialog(context: Context, val dialogType: XwNativeDialogType) : Dialog(context) {
    private val heading = TextView(context).apply {
        style(18f)
        gravity = Gravity.CENTER
        visibility = View.GONE
    }
    private val body = TextView(context).apply {
        style(14f, Muted)
        gravity = Gravity.CENTER
        visibility = View.GONE
    }

    private val iconView = ImageView(context).apply { visibility = View.GONE }
    val content = FrameLayout(context)
    val optIn = SelectionView(context, SelectionStyle.Checkbox).apply { visibility = View.GONE }
    val primary = WearTextButton(context).apply { setText(android.R.string.ok) }
    val secondary = WearTextButton(context).apply { setText(android.R.string.cancel) }

    var autoDismiss = true
    var onConfirm: (() -> Unit)? = null
    var onDecline: (() -> Unit)? = null

    var icon: Drawable?
        get() = iconView.drawable
        set(value) {
            iconView.setImageDrawable(value)
            iconView.visibility = if (value == null) View.GONE else View.VISIBLE
        }

    var optInLabel: CharSequence
        get() = optIn.text
        set(value) {
            optIn.text = value
            optIn.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
        }

    var message: CharSequence
        get() = body.text
        set(value) {
            body.text = value
            body.visibility = if (value.isEmpty()) View.GONE else View.VISIBLE
        }

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        primary.setOnClickListener {
            onConfirm?.invoke()
            if (autoDismiss) dismiss()
        }
        secondary.visibility = if (dialogType == XwNativeDialogType.AcceptDenyDialog) View.VISIBLE else View.GONE
        secondary.setOnClickListener {
            onDecline?.invoke()
            if (autoDismiss) cancel()
        }
    }

    override fun setTitle(title: CharSequence?) {
        heading.text = title
        heading.visibility = if (title.isNullOrEmpty()) View.GONE else View.VISIBLE
    }

    override fun setTitle(titleId: Int) = setTitle(context.getText(titleId))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val form = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = capsule(context, Surface, 26, Track)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val labels = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            addView(iconView, LinearLayout.LayoutParams(dp(38), dp(38)).apply { bottomMargin = dp(4) })
            addView(heading)
            addView(body)
            addView(content)
            addView(optIn)
        }
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(labels)
        }
        form.addView(scroll, LinearLayout.LayoutParams(-1, -2, 1f))
        if (dialogType == XwNativeDialogType.AcceptDenyDialog || dialogType == XwNativeDialogType.NotifyDialog) {
            val actions = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, 0)
                addView(secondary, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
                addView(primary, LinearLayout.LayoutParams(0, -2, 1f))
            }
            form.addView(actions, LinearLayout.LayoutParams(-1, -2))
        }
        if (dialogType == XwNativeDialogType.TipDialog) {
            form.gravity = Gravity.CENTER
            form.setOnClickListener { dismiss() }
            scroll.setOnClickListener { dismiss() }
        }
        setContentView(form)
        window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(.62f)
            if (dialogType == XwNativeDialogType.BaseAnimationDialog) {
                setWindowAnimations(android.R.style.Animation_Dialog)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val screen = window?.windowManager?.currentWindowMetrics?.bounds ?: return
        val width = minOf(context.dp(208), (screen.width() * .78f).toInt())
        val maxHeight = if (dialogType == XwNativeDialogType.TipDialog) 128 else 180
        val height = minOf(context.dp(maxHeight), (screen.height() * .69f).toInt())
        window?.setLayout(width, height)
    }

    private fun dp(value: Int) = context.dp(value)
}
