package com.qx.orbit.bili.presentation.miuix

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.basic.Slider as LibrarySlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as LibrarySliderDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

/**
 * 设置页用的滑块：直接用官方 Miuix 组件库的 [LibrarySlider]，
 * 这里只负责套上和应用一致的深色主题，不再自己画轨道和滑块。
 */
@Composable
fun MiuixSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    height: Dp = LibrarySliderDefaults.MinHeight
) {
    val colors = remember {
        darkColorScheme(
            primary = Color(0xFF277AF7),
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color(0xFF222222)
        )
    }
    MiuixTheme(colors = colors) {
        LibrarySlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
            height = height
        )
    }
}
