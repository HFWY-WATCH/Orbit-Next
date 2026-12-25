package com.qx.orbit.bili.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.MaterialTheme as PhoneMaterialTheme
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.dynamicColorScheme
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.ScreenMode

val LocalScreenRound = staticCompositionLocalOf { false }

@Composable
fun OrbitTheme(
    colorScheme: ColorScheme = dynamicColorScheme(LocalContext.current) ?: wearColorScheme,
    content: @Composable () -> Unit
) {
    val isRound = when (AppConfig.screenMode) {
        ScreenMode.AUTO -> LocalConfiguration.current.isScreenRound
        ScreenMode.ROUND -> true
        ScreenMode.SQUARE -> false
    }
    // 用户在「界面设置 → 主题取色」里选的种子色；彩蛋模式（4/1）临时覆盖成绿色。
    // AppConfig.themeSeed / easterEggActive 都是 Compose state，改完立即全局重组。
    val seed = if (AppConfig.easterEggActive) AppConfig.EASTER_EGG_SEED else AppConfig.themeSeed
    val resolvedScheme = remember(seed, colorScheme) {
        if (seed == 0) colorScheme else generateWearColorSchemeFromSeed(seed, colorScheme)
    }
    // 设了自定义背景时，把 background 换成透明：
    // Wear M3 的 ScreenScaffold / AppScaffold 内部都用 colorScheme.background 画整屏底色，
    // 各页也常用 background(MaterialTheme.colorScheme.background)。这些地方只要有一处不透明，
    // 底层的图就会被整块盖住 —— 只在预测性返回、页面被推开的那一瞬露出来（看起来就是「闪一下」）。
    // 统一置透明后，背景图才能稳定透出来；沉浸页写死的纯黑 / 视频画面不受影响。
    val hasCustomBackground = AppConfig.customBackgroundPath.isNotBlank()
    val finalScheme = remember(resolvedScheme, hasCustomBackground) {
        if (hasCustomBackground) {
            resolvedScheme.copy(background = Color.Transparent)
        } else {
            resolvedScheme
        }
    }
    val dpiScale = AppConfig.dpiScale
    val originalDensity = LocalDensity.current
    val scaledDensity = remember(originalDensity, dpiScale) {
        Density(
            density = originalDensity.density * dpiScale,
            fontScale = originalDensity.fontScale * dpiScale
        )
    }
    CompositionLocalProvider(
        LocalScreenRound provides isRound,
        LocalDensity provides scaledDensity
    ) {
        // 输入框、滑块、开关等少数手机版 M3 组件读的是手机版 MaterialTheme 的排版，
        // 这里补一份 Roboto Flex 的手机版排版（配色保持默认，不覆盖 Wear 配色）。
        PhoneMaterialTheme(typography = PhoneTypography) {
            MaterialTheme(
                colorScheme = finalScheme,
                typography = OrbitTypography,
                content = content
            )
        }
    }
}
