package com.qx.orbit.bili.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Shapes
import androidx.wear.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.dynamicColorScheme
import com.qx.orbit.bili.util.AppConfig
import com.qx.orbit.bili.util.ScreenMode

val LocalScreenRound = staticCompositionLocalOf { false }

/**
 * miuix 的圆角规格：卡片统一 32dp（和 miuix-wear 的 XwListItem 一致，64dp 行高正好是胶囊），
 * 其余层级沿用 Wear 默认值。
 */
private val MiuixShapes = Shapes(large = RoundedCornerShape(32.dp))

/**
 * miuix 的字号层级：标题 18~20sp、正文 14sp、辅助 12~13sp，
 * 和 miuix-wear 的 XwListItem（18sp 标题 / 14sp 副标题）以及 XwTitleBar（18sp）对齐。
 */
private val MiuixTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
    titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 12.sp, lineHeight = 15.sp)
)

@Composable
fun OrbitTheme(
    @Suppress("UNUSED_PARAMETER") colorScheme: ColorScheme = wearColorScheme,
    content: @Composable () -> Unit
) {
    val isRound = when (AppConfig.screenMode) {
        ScreenMode.AUTO -> LocalConfiguration.current.isScreenRound
        ScreenMode.ROUND -> true
        ScreenMode.SQUARE -> false
    }
    // miuix 重构版：全局固定使用 miuix-wear 的 HyperOS 深色色板（纯黑底 + #222222 卡片 + #277AF7 高亮），
    // 不再跟随动态取色 / 种子色 / 自定义背景，保证所有页面观感统一。
    val finalScheme = wearColorScheme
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
        MaterialTheme(
            colorScheme = finalScheme,
            typography = MiuixTypography,
            shapes = MiuixShapes,
            content = content
        )
    }
}
