package com.fundcircle.app.presentation.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import com.fundcircle.app.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * The app draws all text with one variable typeface. Each family pins the width axis; each font in
 * it pins the weight axis to its declared weight, so Compose picks the right instance.
 */
class FontsTest {

    private fun fontsOf(family: FontFamily): List<ResourceFont> =
        (family as FontListFontFamily).fonts.map { it as ResourceFont }

    private fun ResourceFont.axis(name: String): Float =
        variationSettings.settings.single { it.axisName == name }.toVariationValue(null)

    private fun assertFamily(family: FontFamily, width: Float, vararg weights: FontWeight) {
        val fonts = fontsOf(family)
        assertThat(fonts.map { it.weight }).containsExactlyElementsIn(weights.toList())
        fonts.forEach { font ->
            assertThat(font.resId).isEqualTo(R.font.anek_bangla_variable)
            assertThat(font.axis("wdth")).isEqualTo(width)
            assertThat(font.axis("wght")).isEqualTo(font.weight.weight.toFloat())
        }
    }

    @Test
    fun anekBangla_isFullWidth_atBodyWeights() {
        assertFamily(AnekBangla, 100f, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
    }

    @Test
    fun anekBanglaNarrow_is86PercentWide() {
        assertFamily(AnekBanglaNarrow, 86f, FontWeight.Normal, FontWeight.SemiBold)
    }

    @Test
    fun anekBanglaTitle_is90PercentWide() {
        assertFamily(AnekBanglaTitle, 90f, FontWeight.SemiBold)
    }
}
