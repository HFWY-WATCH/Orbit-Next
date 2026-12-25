package com.qx.orbit.bili.presentation.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.wear.compose.material3.Typography
import androidx.wear.compose.material3.tokens.TypographyVariableFontsTokens
import com.qx.orbit.bili.R
import org.junit.Assert.assertEquals
import org.junit.Test

class OrbitTypographyTest {
    private fun bundledFamily(
        weight: FontWeight?,
        settings: FontVariation.Settings? = null
    ): FontFamily {
        val w = weight ?: FontWeight.Normal
        return if (settings == null) {
            FontFamily(Font(R.font.roboto_flex, weight = w))
        } else {
            FontFamily(Font(R.font.roboto_flex, weight = w, variationSettings = settings))
        }
    }

    @Test
    fun wearTypographyUsesBundledRobotoFlexWithOfficialAxes() {
        val base = Typography()
        val tokens = TypographyVariableFontsTokens
        val expected = base.copy(
            arcLarge = base.arcLarge.copy(
                fontFamily = bundledFamily(base.arcLarge.fontWeight, tokens.ArcLargeVariationSettings)
            ),
            arcMedium = base.arcMedium.copy(
                fontFamily = bundledFamily(base.arcMedium.fontWeight, tokens.ArcMediumVariationSettings)
            ),
            arcSmall = base.arcSmall.copy(
                fontFamily = bundledFamily(base.arcSmall.fontWeight, tokens.ArcSmallVariationSettings)
            ),
            displayLarge = base.displayLarge.copy(
                fontFamily = bundledFamily(base.displayLarge.fontWeight, tokens.DisplayLargeVariationSettings)
            ),
            displayMedium = base.displayMedium.copy(
                fontFamily = bundledFamily(base.displayMedium.fontWeight, tokens.DisplayMediumVariationSettings)
            ),
            displaySmall = base.displaySmall.copy(
                fontFamily = bundledFamily(base.displaySmall.fontWeight, tokens.DisplaySmallVariationSettings)
            ),
            titleLarge = base.titleLarge.copy(
                fontFamily = bundledFamily(base.titleLarge.fontWeight, tokens.TitleLargeVariationSettings)
            ),
            titleMedium = base.titleMedium.copy(
                fontFamily = bundledFamily(base.titleMedium.fontWeight, tokens.TitleMediumVariationSettings)
            ),
            titleSmall = base.titleSmall.copy(
                fontFamily = bundledFamily(base.titleSmall.fontWeight, tokens.TitleSmallVariationSettings)
            ),
            labelLarge = base.labelLarge.copy(
                fontFamily = bundledFamily(base.labelLarge.fontWeight, tokens.LabelLargeVariationSettings)
            ),
            labelMedium = base.labelMedium.copy(
                fontFamily = bundledFamily(base.labelMedium.fontWeight, tokens.LabelMediumVariationSettings)
            ),
            labelSmall = base.labelSmall.copy(
                fontFamily = bundledFamily(base.labelSmall.fontWeight, tokens.LabelSmallVariationSettings)
            ),
            bodyLarge = base.bodyLarge.copy(
                fontFamily = bundledFamily(base.bodyLarge.fontWeight, tokens.BodyLargeVariationSettings)
            ),
            bodyMedium = base.bodyMedium.copy(
                fontFamily = bundledFamily(base.bodyMedium.fontWeight, tokens.BodyMediumVariationSettings)
            ),
            bodySmall = base.bodySmall.copy(
                fontFamily = bundledFamily(base.bodySmall.fontWeight, tokens.BodySmallVariationSettings)
            ),
            bodyExtraSmall = base.bodyExtraSmall.copy(
                fontFamily = bundledFamily(base.bodyExtraSmall.fontWeight, tokens.BodyExtraSmallVariationSettings)
            ),
            numeralExtraLarge = base.numeralExtraLarge.copy(
                fontFamily = bundledFamily(base.numeralExtraLarge.fontWeight, tokens.NumeralExtraLargeVariationSettings)
            ),
            numeralLarge = base.numeralLarge.copy(
                fontFamily = bundledFamily(base.numeralLarge.fontWeight, tokens.NumeralLargeVariationSettings)
            ),
            numeralMedium = base.numeralMedium.copy(
                fontFamily = bundledFamily(base.numeralMedium.fontWeight, tokens.NumeralMediumVariationSettings)
            ),
            numeralSmall = base.numeralSmall.copy(
                fontFamily = bundledFamily(base.numeralSmall.fontWeight, tokens.NumeralSmallVariationSettings)
            ),
            numeralExtraSmall = base.numeralExtraSmall.copy(
                fontFamily = bundledFamily(base.numeralExtraSmall.fontWeight, tokens.NumeralExtraSmallVariationSettings)
            ),
        )
        assertEquals(expected, OrbitTypography)
    }

    @Test
    fun phoneTypographyUsesBundledRobotoFlex() {
        val base = androidx.compose.material3.Typography()
        val expected = base.copy(
            displayLarge = base.displayLarge.copy(fontFamily = bundledFamily(base.displayLarge.fontWeight)),
            displayMedium = base.displayMedium.copy(fontFamily = bundledFamily(base.displayMedium.fontWeight)),
            displaySmall = base.displaySmall.copy(fontFamily = bundledFamily(base.displaySmall.fontWeight)),
            headlineLarge = base.headlineLarge.copy(fontFamily = bundledFamily(base.headlineLarge.fontWeight)),
            headlineMedium = base.headlineMedium.copy(fontFamily = bundledFamily(base.headlineMedium.fontWeight)),
            headlineSmall = base.headlineSmall.copy(fontFamily = bundledFamily(base.headlineSmall.fontWeight)),
            titleLarge = base.titleLarge.copy(fontFamily = bundledFamily(base.titleLarge.fontWeight)),
            titleMedium = base.titleMedium.copy(fontFamily = bundledFamily(base.titleMedium.fontWeight)),
            titleSmall = base.titleSmall.copy(fontFamily = bundledFamily(base.titleSmall.fontWeight)),
            bodyLarge = base.bodyLarge.copy(fontFamily = bundledFamily(base.bodyLarge.fontWeight)),
            bodyMedium = base.bodyMedium.copy(fontFamily = bundledFamily(base.bodyMedium.fontWeight)),
            bodySmall = base.bodySmall.copy(fontFamily = bundledFamily(base.bodySmall.fontWeight)),
            labelLarge = base.labelLarge.copy(fontFamily = bundledFamily(base.labelLarge.fontWeight)),
            labelMedium = base.labelMedium.copy(fontFamily = bundledFamily(base.labelMedium.fontWeight)),
            labelSmall = base.labelSmall.copy(fontFamily = bundledFamily(base.labelSmall.fontWeight)),
        )
        assertEquals(expected, PhoneTypography)
    }
}
