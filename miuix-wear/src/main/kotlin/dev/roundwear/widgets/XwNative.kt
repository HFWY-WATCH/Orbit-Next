package dev.roundwear.widgets

import android.app.Dialog
import android.content.Context
import android.graphics.drawable.Drawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckedTextView
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextClock
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.viewpager2.widget.ViewPager2
import dev.roundwear.widgets.nativeview.ArcScrollIndicator
import dev.roundwear.widgets.nativeview.BlurLayout
import dev.roundwear.widgets.nativeview.CardView
import dev.roundwear.widgets.nativeview.EdgeLayout
import dev.roundwear.widgets.nativeview.ExpandableRow
import dev.roundwear.widgets.nativeview.Ink
import dev.roundwear.widgets.nativeview.ListStyle
import dev.roundwear.widgets.nativeview.MarkStyle
import dev.roundwear.widgets.nativeview.MessageView
import dev.roundwear.widgets.nativeview.NumericPad
import dev.roundwear.widgets.nativeview.PageIndicatorView
import dev.roundwear.widgets.nativeview.PinSlots
import dev.roundwear.widgets.nativeview.ProgressStyle
import dev.roundwear.widgets.nativeview.RippleLayout
import dev.roundwear.widgets.nativeview.SelectionStyle
import dev.roundwear.widgets.nativeview.SelectionView
import dev.roundwear.widgets.nativeview.SmoothLayout
import dev.roundwear.widgets.nativeview.StatusRow
import dev.roundwear.widgets.nativeview.StepProgressRow
import dev.roundwear.widgets.nativeview.SurfaceStyle
import dev.roundwear.widgets.nativeview.SwipeRow
import dev.roundwear.widgets.nativeview.TimeWheel
import dev.roundwear.widgets.nativeview.TitleView
import dev.roundwear.widgets.nativeview.WearDialog
import dev.roundwear.widgets.nativeview.WearImageButton
import dev.roundwear.widgets.nativeview.WearMarkDrawable
import dev.roundwear.widgets.nativeview.WearNestedScrollView
import dev.roundwear.widgets.nativeview.WearPageDrawable
import dev.roundwear.widgets.nativeview.WearProgressDrawable
import dev.roundwear.widgets.nativeview.WearProgressView
import dev.roundwear.widgets.nativeview.WearRecyclerView
import dev.roundwear.widgets.nativeview.WearRow
import dev.roundwear.widgets.nativeview.WearScrollView
import dev.roundwear.widgets.nativeview.WearSurfaceDrawable
import dev.roundwear.widgets.nativeview.WearTextButton
import dev.roundwear.widgets.nativeview.WearWheel
import dev.roundwear.widgets.nativeview.style

/** Creates source-built Android widgets using the calling app's UI context. */
object XwNative {
    fun view(context: Context, type: XwNativeViewType): View = when (type) {
        XwNativeViewType.AppCompatCheckedTextView, XwNativeViewType.CheckedTextView -> CheckedTextView(context).apply {
            style()
            setCheckMarkDrawable(android.R.drawable.checkbox_on_background)
            setOnClickListener { toggle() }
        }
        XwNativeViewType.ArcProgressView -> WearProgressView(context, ProgressStyle.Arc)
        XwNativeViewType.BlurView -> BlurLayout(context)
        XwNativeViewType.BounceEdgeLayout -> EdgeLayout(context)
        XwNativeViewType.BounceMenuView, XwNativeViewType.SwipeMenuView,
        XwNativeViewType.SwipeMenuLayout -> SwipeRow(context)
        XwNativeViewType.CheckBox -> SelectionView(context, SelectionStyle.Checkbox)
        XwNativeViewType.CircleProgressBar, XwNativeViewType.CircleProgressView,
        XwNativeViewType.MiuixCircleProgressBar, XwNativeViewType.RingCircleProgressView ->
            WearProgressView(context, ProgressStyle.Ring)
        XwNativeViewType.EmptyView -> MessageView(context, withSurface = false)
        XwNativeViewType.FadingRecyclerView -> WearRecyclerView(context, ListStyle.Fading)
        XwNativeViewType.FadingScrollView -> WearScrollView(context)
        XwNativeViewType.HCardView -> CardView(context, vertical = false)
        XwNativeViewType.HyperCardView, XwNativeViewType.VCardView -> CardView(context, vertical = true)
        XwNativeViewType.ImageButton -> WearImageButton(context)
        XwNativeViewType.InfiniteIndicator -> ArcScrollIndicator(context)
        XwNativeViewType.InputView -> input(context, password = false)
        XwNativeViewType.LineProgressView, XwNativeViewType.MiuixProgressBar, XwNativeViewType.ProgressBar ->
            WearProgressView(context, ProgressStyle.Line)
        XwNativeViewType.ListItemBluetoothSignal -> StatusRow(context, wifi = false)
        XwNativeViewType.ListItemDefault, XwNativeViewType.ListItemLayout -> WearRow(context)
        XwNativeViewType.ListItemExpandLayout -> ExpandableRow(context)
        XwNativeViewType.ListItemRightButton -> row(context, WearTextButton(context))
        XwNativeViewType.ListItemRightCheckBox -> row(context, SelectionView(context, SelectionStyle.Checkbox))
        XwNativeViewType.ListItemRightImage -> row(context, ImageView(context))
        XwNativeViewType.ListItemRightRadio -> row(context, SelectionView(context, SelectionStyle.Radio))
        XwNativeViewType.ListItemRightSwitch -> row(context, SelectionView(context, SelectionStyle.Switch))
        XwNativeViewType.ListItemRightText -> row(context, TextView(context).apply { style(13f) })
        XwNativeViewType.ListItemRightView -> row(context, FrameLayout(context))
        XwNativeViewType.ListItemStepProgressBar -> StepProgressRow(context)
        XwNativeViewType.ListItemWifiSignal -> StatusRow(context, wifi = true)
        XwNativeViewType.NumericInputLayout -> NumericPad(context)
        XwNativeViewType.OverScrollNestedScrollView -> WearNestedScrollView(context, rotaryInput = false)
        XwNativeViewType.OverScrollRecyclerView -> WearRecyclerView(context, ListStyle.Overscroll)
        XwNativeViewType.PageArcIndicator -> PageIndicatorView(context, curved = true)
        XwNativeViewType.PageIndicator -> PageIndicatorView(context, curved = false)
        XwNativeViewType.PasswordTextView -> input(context, password = true)
        XwNativeViewType.PickerView -> WearWheel(context)
        XwNativeViewType.PickerViewContainer -> FrameLayout(context).apply {
            addView(WearWheel(context), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        }
        XwNativeViewType.PinPadDot -> PinSlots(context, showEmptySlots = true, square = false)
        XwNativeViewType.PinPadNonHintingDot -> PinSlots(context, showEmptySlots = false, square = false)
        XwNativeViewType.PinShapeHintingView -> PinSlots(context, showEmptySlots = true, square = true)
        XwNativeViewType.PinShapeNonHintingView -> PinSlots(context, showEmptySlots = false, square = true)
        XwNativeViewType.PreferenceCategoryLayout -> TitleView(context, showClock = false).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }
        XwNativeViewType.RadioButton -> SelectionView(context, SelectionStyle.Radio)
        XwNativeViewType.RateProgressView -> WearProgressView(context, ProgressStyle.Orbit)
        XwNativeViewType.RectProgressView -> WearProgressView(context, ProgressStyle.Meter)
        XwNativeViewType.RippleView -> RippleLayout(context)
        XwNativeViewType.RotaryNestedScrollView -> WearNestedScrollView(context, rotaryInput = true)
        XwNativeViewType.RotarySmoothRecyclerView -> WearRecyclerView(context, ListStyle.Rotary)
        XwNativeViewType.SeekBar -> SeekBar(context)
        XwNativeViewType.SingleCenterTextView -> TextView(context).apply {
            style()
            gravity = Gravity.CENTER
            maxLines = 1
        }
        XwNativeViewType.SmoothFrameLayout -> SmoothLayout(context)
        XwNativeViewType.SnapSpeedRecyclerView -> WearRecyclerView(context, ListStyle.Snap)
        XwNativeViewType.SwipeRecyclerView -> WearRecyclerView(context, ListStyle.Swipe)
        XwNativeViewType.SwitchButton -> SelectionView(context, SelectionStyle.Switch)
        XwNativeViewType.TextButton -> WearTextButton(context)
        XwNativeViewType.TextMeasureView -> TextView(context).apply {
            style()
            maxLines = 1
            setAutoSizeTextTypeUniformWithConfiguration(11, 18, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        XwNativeViewType.TextView -> TextView(context).apply { style() }
        XwNativeViewType.TimePickerView -> TimeWheel(context)
        XwNativeViewType.TimeTitleBar -> TitleView(context, showClock = true)
        XwNativeViewType.TimeView -> TextClock(context).apply { style(14f) }
        XwNativeViewType.TipView -> MessageView(context, withSurface = true)
        XwNativeViewType.TitleBar -> TitleView(context, showClock = false)
        XwNativeViewType.ViewPager2 -> ViewPager2(context)
    }

    fun drawable(context: Context, type: XwNativeDrawableType): Drawable = when (type) {
        XwNativeDrawableType.ActionIconDrawable -> WearMarkDrawable()
        XwNativeDrawableType.BevelStrokeDrawable -> WearSurfaceDrawable(context, SurfaceStyle.Bevel)
        XwNativeDrawableType.BloomStrokeDrawable -> WearSurfaceDrawable(context, SurfaceStyle.Bloom)
        XwNativeDrawableType.CircularProgressDrawable -> WearProgressDrawable(context, ProgressStyle.Ring)
        XwNativeDrawableType.EdgeButtonDrawable -> WearSurfaceDrawable(context, SurfaceStyle.Edge)
        XwNativeDrawableType.PageArcIndicatorDrawable -> WearPageDrawable(context, curved = true)
        XwNativeDrawableType.PageIndicatorDrawable -> WearPageDrawable(context, curved = false)
        XwNativeDrawableType.SmoothContainerDrawable -> WearSurfaceDrawable(context, SurfaceStyle.Container)
        XwNativeDrawableType.SmoothGradientDrawable -> WearSurfaceDrawable(context, SurfaceStyle.Gradient)
        XwNativeDrawableType.SymbolDrawable -> WearMarkDrawable(MarkStyle.Close)
    }

    fun dialog(context: Context, type: XwNativeDialogType): Dialog = WearDialog(context, type)

    private fun row(context: Context, trailing: View): WearRow =
        WearRow(context).apply { setTrailing(trailing) }

    private fun input(context: Context, password: Boolean) = EditText(context).apply {
        setSingleLine()
        setTextColor(Ink)
        inputType = if (password) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else InputType.TYPE_CLASS_TEXT
    }
}

@Composable
fun XwNativeView(type: XwNativeViewType, modifier: Modifier = Modifier, update: (View) -> Unit = {}) {
    key(type) {
        AndroidView(factory = { XwNative.view(it, type) }, modifier = modifier, update = update)
    }
}
