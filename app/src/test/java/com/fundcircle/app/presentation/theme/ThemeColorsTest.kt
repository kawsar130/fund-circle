package com.fundcircle.app.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import kotlin.math.pow

/**
 * Direction C's colour roles (spec section 4.1) and their Material 3 mapping
 * (docs/Design_Tokens.md). Actions are ink; green is reserved for money coming in.
 */
class ThemeColorsTest {

    private data class Roles(
        val ground: Long, val panel: Long, val ink: Long, val ink2: Long, val ink3: Long,
        val line: Long, val avatar: Long, val moneyIn: Long, val danger: Long
    )

    private val light = Roles(
        ground = 0xFFF0F0F2, panel = 0xFFFFFFFF, ink = 0xFF111315, ink2 = 0xFF63676D, ink3 = 0xFFA9ACB1,
        line = 0xFFEAEAED, avatar = 0xFFD9DADF, moneyIn = 0xFF0A7A4E, danger = 0xFFB3261E
    )

    private val dark = Roles(
        ground = 0xFF0E0F11, panel = 0xFF1B1D20, ink = 0xFFF2F3F5, ink2 = 0xFFA3A7AE, ink3 = 0xFF666A71,
        line = 0xFF2B2E32, avatar = 0xFF34373C, moneyIn = 0xFF3FCF8E, danger = 0xFFFF6B60
    )

    private fun assertMapsRoles(scheme: ColorScheme, extra: FundCircleColors, r: Roles) {
        with(scheme) {
            assertThat(background).isEqualTo(Color(r.ground))
            assertThat(surface).isEqualTo(Color(r.panel))
            assertThat(surfaceContainerLowest).isEqualTo(Color(r.panel))
            assertThat(surfaceContainerLow).isEqualTo(Color(r.panel))
            assertThat(surfaceContainer).isEqualTo(Color(r.panel))
            assertThat(surfaceContainerHigh).isEqualTo(Color(r.panel))
            assertThat(surfaceContainerHighest).isEqualTo(Color(r.panel))
            assertThat(surfaceVariant).isEqualTo(Color(r.ground))
            assertThat(onSurface).isEqualTo(Color(r.ink))
            assertThat(onBackground).isEqualTo(Color(r.ink))
            assertThat(primary).isEqualTo(Color(r.ink))
            assertThat(onPrimary).isEqualTo(Color(r.panel))
            assertThat(primaryContainer).isEqualTo(Color(r.ground))
            assertThat(onPrimaryContainer).isEqualTo(Color(r.ink))
            assertThat(secondary).isEqualTo(Color(r.ink2))
            assertThat(tertiary).isEqualTo(Color(r.ink2))
            assertThat(onSurfaceVariant).isEqualTo(Color(r.ink2))
            assertThat(outline).isEqualTo(Color(r.ink3))
            assertThat(outlineVariant).isEqualTo(Color(r.line))
            assertThat(error).isEqualTo(Color(r.danger))
            assertThat(errorContainer).isEqualTo(Color(r.ground))
            assertThat(onErrorContainer).isEqualTo(Color(r.danger))
        }
        assertThat(extra.moneyIn).isEqualTo(Color(r.moneyIn))
        assertThat(extra.avatar).isEqualTo(Color(r.avatar))
    }

    @Test
    fun light_mapsSpecRoles() {
        assertMapsRoles(LightColorScheme, LightFundCircleColors, light)
        assertThat(LightColorScheme.onError).isEqualTo(Color(light.panel))
    }

    @Test
    fun dark_mapsSpecRoles() {
        assertMapsRoles(DarkColorScheme, DarkFundCircleColors, dark)
        assertThat(DarkColorScheme.onError).isEqualTo(Color(dark.ground))
    }

    /** WCAG 2.x contrast ratio between two opaque colours. */
    private fun contrast(a: Color, b: Color): Double {
        fun channel(c: Float): Double = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertReadable(scheme: ColorScheme, extra: FundCircleColors) {
        with(scheme) {
            assertThat(contrast(onSurfaceVariant, background)).isAtLeast(4.5)
            assertThat(contrast(onSurfaceVariant, surface)).isAtLeast(4.5)
            assertThat(contrast(extra.moneyIn, surface)).isAtLeast(4.5)
            assertThat(contrast(error, surface)).isAtLeast(4.5)
            assertThat(contrast(onPrimary, primary)).isAtLeast(4.5)
            assertThat(contrast(onError, error)).isAtLeast(4.5)
        }
    }

    @Test
    fun textColours_passWcagAA_onGroundAndPanel_inBothModes() {
        assertReadable(LightColorScheme, LightFundCircleColors)
        assertReadable(DarkColorScheme, DarkFundCircleColors)
    }
}
