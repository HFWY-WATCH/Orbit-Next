package dev.roundwear.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.wear.compose.foundation.hierarchicalFocusGroup
import androidx.wear.compose.material.Picker
import androidx.wear.compose.material.PickerState
import androidx.wear.compose.material.rememberPickerState
import java.text.DateFormatSymbols
import java.util.Locale

/** A three-slot OS4 wheel. The state owns touch, focus, snapping and crown scrolling. */
@Composable
fun XwWheelPicker(state: PickerState, description: String, modifier: Modifier = Modifier,
                  active: Boolean = true, onSelected: () -> Unit = {}, label: (Int) -> String) {
    val select by rememberUpdatedState(onSelected)
    val activate = if (active) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); select() }
    }
    Picker(
        state = state,
        contentDescription = description,
        modifier = modifier
            .then(activate)
            .hierarchicalFocusGroup(active)
            .size(56.dp, 141.dp),
        readOnly = !active,
        onSelected = onSelected,
        separation = 0.dp,
        gradientRatio = 0f,
        gradientColor = Color.Black
    ) { index ->
        val selected = index == selectedOption
        Box(Modifier.fillMaxWidth().height(47.dp), contentAlignment = Alignment.Center) {
            XwLabel(label(index), if (selected) 36.sp else 22.sp, maxLines = 1,
                color = if (!selected) Color.White.copy(alpha = .5f) else if (active) XwBlue else Color.White)
        }
    }
}

class XwTimePickerState internal constructor(val hour: PickerState, val minute: PickerState, val period: PickerState?) {
    val hourOfDay: Int get() = if (period == null) hour.selectedOption else (hour.selectedOption + 1) % 12 + period.selectedOption * 12
    val minuteOfHour: Int get() = minute.selectedOption
}

@Composable
fun rememberXwTimePickerState(initialHour: Int, initialMinute: Int, use24Hour: Boolean = true): XwTimePickerState {
    require(initialHour in 0..23 && initialMinute in 0..59)
    return key(use24Hour) {
        val hour = rememberPickerState(if (use24Hour) 24 else 12, if (use24Hour) initialHour else (initialHour + 11) % 12)
        val minute = rememberPickerState(60, initialMinute)
        val period = if (use24Hour) null else rememberPickerState(2, initialHour / 12, repeatItems = false)
        remember(hour, minute, period) { XwTimePickerState(hour, minute, period) }
    }
}

/** Labels for accessibility can be localized by the consuming app. */
@Composable
fun XwTimePicker(state: XwTimePickerState, hourLabel: String, minuteLabel: String,
                 modifier: Modifier = Modifier, periodLabel: String = "AM/PM", locale: Locale = Locale.getDefault()) {
    var active by rememberSaveable(state.period != null) { mutableIntStateOf(0) }
    val periods = remember(locale) { DateFormatSymbols.getInstance(locale).amPmStrings }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        val period = state.period
        @Composable fun Period() {
            if (period != null) XwWheelPicker(period, periodLabel, Modifier.width(54.dp), active == 2, { active = 2 }) { periods[it] }
        }
        val periodFirst = android.text.format.DateFormat.getBestDateTimePattern(locale, "hm").trimStart().startsWith('a')
        if (periodFirst) Period()
        XwWheelPicker(state.hour, hourLabel, active = active == 0, onSelected = { active = 0 }) {
            if (period == null) String.format(locale, "%02d", it) else String.format(locale, "%d", it + 1)
        }
        XwLabel(":", 22.sp)
        XwWheelPicker(state.minute, minuteLabel, active = active == 1, onSelected = { active = 1 }) {
            String.format(locale, "%02d", it)
        }
        if (!periodFirst) Period()
    }
}
