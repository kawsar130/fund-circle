package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.SCREENSHOTS
import com.fundcircle.app.testutil.SCREENSHOT_OPTIONS
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every redesign component in its main states, with the mockup's content, in light and dark.
 * Record with `./gradlew :app:recordRoborazziDebug --tests '*ComponentGalleryScreenshotTest'` and
 * compare the images with docs/design/mockups/direction-c.html.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1800dp-xxhdpi")
class ComponentGalleryScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    @Composable
    private fun Gallery() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(bottom = 24.dp)
        ) {
            TopBar(
                title = "Uttara land fund",
                navigation = { RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = {}) },
                actions = { RoundIconButton(Icons.Outlined.MoreHoriz, "More", onClick = {}) }
            )
            HeroAmount(label = "Balance", currencySymbol = "৳", amount = "86,500", summary = "৳95,000 paid in, ৳8,500 spent")
            Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
                AvatarStack(listOf("NA", "RU", "TH", "FI", "KA"))
            }

            PanelLabel(text = "Since Thursday")
            Panel {
                EntryRow(
                    title = "You", detail = "Today, cash", amount = "+৳5,000", direction = MoneyDirection.In,
                    leading = RowLeading.Person("KA", isSelf = true), onClick = {}
                )
                EntryRow(
                    title = "Land survey fee", detail = "Yesterday, paid by Rahim", amount = "−৳8,500",
                    direction = MoneyDirection.Out, leading = RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade),
                    showDivider = true, onClick = {}
                )
            }
            PanelLabel(text = "Earlier", trailing = "+৳30,000 −৳8,500")
            Panel {
                EntryRow(
                    title = "Registration fee", detail = "Reversed, entered twice", amount = "−৳2,000",
                    direction = MoneyDirection.Out, leading = RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade),
                    isReversed = true, onClick = {}
                )
                EntryRow(
                    title = "Nasrin Akter", detail = "24 Nov, bank transfer", amount = "+৳10,000",
                    direction = MoneyDirection.In, leading = RowLeading.Person("NA"), isPendingSync = true,
                    showDivider = true, onClick = {}
                )
                LinkRow(text = "All activity", onClick = {}, showDivider = true)
            }

            Spacer(Modifier.height(16.dp))
            ChipRow(options = listOf("All", "Money in", "Money out"), selectedIndex = 0, onSelect = {})

            PanelLabel(text = "New entry")
            AmountField(contentDescription = "Amount", digits = "5000", onDigitsChange = {}, currencySymbol = "৳")
            Panel {
                FieldRow(label = "From", value = "Nasrin Akter", onClick = {})
                FieldRow(label = "Date", value = "Today", onClick = {}, showDivider = true)
                FieldRow(label = "Method", value = "Cash", onClick = {}, showDivider = true)
                FieldRow(label = "Amount", value = null, error = "Enter an amount of 1 or more", showDivider = true)
                FieldInputRow(label = "Note", value = "", onValueChange = {}, placeholder = "Optional", showDivider = true)
            }

            Spacer(Modifier.height(16.dp))
            StatusLine(icon = Icons.Outlined.CloudOff, text = "Offline. Showing saved data.", modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge))
            Spacer(Modifier.height(16.dp))
            PrimaryButton(text = "Save deposit", onClick = {}, modifier = Modifier.padding(horizontal = DesignTokens.PanelInset))
            Spacer(Modifier.height(12.dp))
            PrimaryButton(text = "Reverse entry", onClick = {}, tone = ButtonTone.Danger, modifier = Modifier.padding(horizontal = DesignTokens.PanelInset))
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FloatingPrimaryButton(text = "Add entry", icon = Icons.Outlined.Add, onClick = {})
            }
            EmptyState(title = "No entries yet", message = "Entries appear here once they are added.", actionLabel = "Add the first entry", onAction = {})
        }
    }

    private fun capture(dark: Boolean, name: String) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { Gallery() } }
        rule.onRoot().captureRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    @Test
    fun gallery_light() = capture(dark = false, name = "component_gallery_light")

    @Test
    fun gallery_dark() = capture(dark = true, name = "component_gallery_dark")
}
