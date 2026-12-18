package com.qx.orbit.bili.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.wear.compose.material3.ColorScheme

/**
 * miuix-wear 重构版的全局色板，取自 miuix-wear 库里的常量：
 * 纯黑底、#222222 卡片、#404040 轨道、#999999 次级文字、#277AF7 高亮蓝。
 */
val MiuixBlue = Color(0xFF277AF7)
val MiuixCard = Color(0xFF222222)
val MiuixTrack = Color(0xFF404040)
val MiuixSecondary = Color(0xFF999999)

val wearColorScheme: ColorScheme =
    ColorScheme(
        primary = MiuixBlue,
        primaryDim = MiuixBlue,
        onPrimary = Color(0xFFFFFFFF),
        // 选中态 / 高亮按钮：miuix 的整行高亮是纯蓝底 + 白字（XwListItem highlighted）
        primaryContainer = MiuixBlue,
        onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFFB8B8B8),
        secondaryDim = Color(0xFFB8B8B8),
        onSecondary = Color(0xFF111111),
        secondaryContainer = Color(0xFF2C2C2C),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF7FB2FF),
        tertiaryDim = Color(0xFF7FB2FF),
        onTertiary = Color(0xFF0B1E3A),
        tertiaryContainer = Color(0xFF24354F),
        onTertiaryContainer = Color(0xFFDCE8FF),
        error = Color(0xFFFF5C5C),
        onError = Color(0xFF3A0000),
        errorContainer = Color(0xFF5C1B1B),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF000000),
        onBackground = Color(0xFFFFFFFF),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = MiuixSecondary,
        outline = Color(0xFF5A5A5A),
        outlineVariant = Color(0xFF333333),
        surfaceContainerLow = Color(0xFF121212),
        surfaceContainer = MiuixCard,
        surfaceContainerHigh = Color(0xFF2C2C2C),
    )

// 原来的 B 站粉在 miuix 色板里统一成高亮蓝，点赞、UP 标、VIP 名都跟着变成 miuix 蓝
val BiliPink = MiuixBlue
