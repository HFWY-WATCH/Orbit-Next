package com.qx.orbit.bili.presentation.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.wear.compose.foundation.CurvedTextStyle
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.tokens.TypographyVariableFontsTokens
import com.qx.orbit.bili.R

/**
 * Wear Compose Material 3 的官方字体是 Roboto Flex（可变字体）。
 *
 * 官方 [Typography] 默认通过系统字体名 "roboto-flex" 引用，只有 Wear OS 4+ 自带；
 * 在 Wear OS 3 或国内定制系统上会回退成系统默认字体。这里把 Roboto Flex 打进包内，
 * 并沿用 Wear M3 各排版角色的 wdth / wght 轴参数，保证任何设备上都是官方字形。
 */
internal val OrbitTypography: Typography = run {
    val base = Typography()
    val tokens = TypographyVariableFontsTokens
    base.copy(
        arcLarge = base.arcLarge.withRobotoFlex(tokens.ArcLargeVariationSettings),
        arcMedium = base.arcMedium.withRobotoFlex(tokens.ArcMediumVariationSettings),
        arcSmall = base.arcSmall.withRobotoFlex(tokens.ArcSmallVariationSettings),
        displayLarge = base.displayLarge.withRobotoFlex(tokens.DisplayLargeVariationSettings),
        displayMedium = base.displayMedium.withRobotoFlex(tokens.DisplayMediumVariationSettings),
        displaySmall = base.displaySmall.withRobotoFlex(tokens.DisplaySmallVariationSettings),
        titleLarge = base.titleLarge.withRobotoFlex(tokens.TitleLargeVariationSettings),
        titleMedium = base.titleMedium.withRobotoFlex(tokens.TitleMediumVariationSettings),
        titleSmall = base.titleSmall.withRobotoFlex(tokens.TitleSmallVariationSettings),
        labelLarge = base.labelLarge.withRobotoFlex(tokens.LabelLargeVariationSettings),
        labelMedium = base.labelMedium.withRobotoFlex(tokens.LabelMediumVariationSettings),
        labelSmall = base.labelSmall.withRobotoFlex(tokens.LabelSmallVariationSettings),
        bodyLarge = base.bodyLarge.withRobotoFlex(tokens.BodyLargeVariationSettings),
        bodyMedium = base.bodyMedium.withRobotoFlex(tokens.BodyMediumVariationSettings),
        bodySmall = base.bodySmall.withRobotoFlex(tokens.BodySmallVariationSettings),
        bodyExtraSmall = base.bodyExtraSmall.withRobotoFlex(tokens.BodyExtraSmallVariationSettings),
        numeralExtraLarge = base.numeralExtraLarge.withRobotoFlex(tokens.NumeralExtraLargeVariationSettings),
        numeralLarge = base.numeralLarge.withRobotoFlex(tokens.NumeralLargeVariationSettings),
        numeralMedium = base.numeralMedium.withRobotoFlex(tokens.NumeralMediumVariationSettings),
        numeralSmall = base.numeralSmall.withRobotoFlex(tokens.NumeralSmallVariationSettings),
        numeralExtraSmall = base.numeralExtraSmall.withRobotoFlex(tokens.NumeralExtraSmallVariationSettings),
    )
}

/**
 * 手机版 Material 3 的 [androidx.compose.material3.Typography]。
 * 输入框、滑块、开关等少数手机版组件不读 Wear 的排版，单独提供一份同样使用 Roboto Flex 的排版。
 */
internal val PhoneTypography: androidx.compose.material3.Typography = run {
    val base = androidx.compose.material3.Typography()
    base.copy(
        displayLarge = base.displayLarge.withRobotoFlex(),
        displayMedium = base.displayMedium.withRobotoFlex(),
        displaySmall = base.displaySmall.withRobotoFlex(),
        headlineLarge = base.headlineLarge.withRobotoFlex(),
        headlineMedium = base.headlineMedium.withRobotoFlex(),
        headlineSmall = base.headlineSmall.withRobotoFlex(),
        titleLarge = base.titleLarge.withRobotoFlex(),
        titleMedium = base.titleMedium.withRobotoFlex(),
        titleSmall = base.titleSmall.withRobotoFlex(),
        bodyLarge = base.bodyLarge.withRobotoFlex(),
        bodyMedium = base.bodyMedium.withRobotoFlex(),
        bodySmall = base.bodySmall.withRobotoFlex(),
        labelLarge = base.labelLarge.withRobotoFlex(),
        labelMedium = base.labelMedium.withRobotoFlex(),
        labelSmall = base.labelSmall.withRobotoFlex(),
    )
}

private fun TextStyle.withRobotoFlex(settings: FontVariation.Settings): TextStyle =
    copy(fontFamily = robotoFlexFamily(fontWeight ?: FontWeight.Normal, settings))

private fun TextStyle.withRobotoFlex(): TextStyle =
    copy(fontFamily = robotoFlexFamily(fontWeight ?: FontWeight.Normal))

private fun CurvedTextStyle.withRobotoFlex(settings: FontVariation.Settings): CurvedTextStyle =
    copy(fontFamily = robotoFlexFamily(fontWeight ?: FontWeight.Normal, settings))

private fun robotoFlexFamily(
    weight: FontWeight,
    settings: FontVariation.Settings? = null
): FontFamily = FontFamily(
    if (settings == null) {
        Font(R.font.roboto_flex, weight = weight)
    } else {
        Font(R.font.roboto_flex, weight = weight, variationSettings = settings)
    }
)
