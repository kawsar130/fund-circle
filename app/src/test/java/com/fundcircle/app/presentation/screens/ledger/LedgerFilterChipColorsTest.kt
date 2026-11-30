package com.fundcircle.app.presentation.screens.ledger

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.LightColorScheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Under the new theme, stock filter chips fill a selected chip with the ground colour, the same as
 * the screen behind it. The Ledger's chips must show which filter is on.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class LedgerFilterChipColorsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectedChip_isFilledWithInk_onTheGround() {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                Box(Modifier.background(MaterialTheme.colorScheme.background).padding(8.dp)) {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = { Text("Cash") },
                        colors = ledgerFilterChipColors(),
                        modifier = Modifier.testTag("chip")
                    )
                }
            }
        }
        val composeView = rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        val bitmap = Bitmap.createBitmap(composeView.width, composeView.height, Bitmap.Config.ARGB_8888)
        composeView.draw(Canvas(bitmap))
        val chip = rule.onNodeWithTag("chip").fetchSemanticsNode().boundsInRoot
        // Just inside the left edge, at mid height: chip fill, clear of the label and the rounded corner.
        val fill = Color(bitmap.getPixel((chip.left + chip.width / 10).toInt(), chip.center.y.toInt()))
        assertThat(fill).isEqualTo(LightColorScheme.onSurface)
        assertThat(fill).isNotEqualTo(LightColorScheme.background)
    }
}
