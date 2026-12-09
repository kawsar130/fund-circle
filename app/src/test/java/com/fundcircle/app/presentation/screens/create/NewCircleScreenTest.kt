package com.fundcircle.app.presentation.screens.create

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class NewCircleScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<CreateCircleUiAction>()

    private fun show(state: CreateCircleUiState = CreateCircleUiState()) {
        rule.setContent { FundCircleTheme(darkTheme = false) { NewCircleScreen(state = state, onAction = { actions += it }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    @Test
    fun showsNameCurrencyWhatFor_andTheCurrencySentence() {
        show()
        listOf(R.string.new_circle_title, R.string.new_circle_name, R.string.new_circle_currency, R.string.new_circle_what_for,
            R.string.new_circle_currency_note, R.string.currency_bdt).forEach { rule.onNodeWithText(text(it)).assertExists() }
        rule.onNode(hasText(text(R.string.new_circle_create)) and hasClickAction()).performClick()
        assertThat(actions).contains(CreateCircleUiAction.CreateClicked)
    }

    @Test
    fun currencyRow_opensTheSheet() {
        show()
        rule.onNodeWithText(text(R.string.new_circle_currency)).performClick()
        assertThat(actions).contains(CreateCircleUiAction.OpenCurrencySheet)
    }

    @Test
    fun currencySheet_choosingEuro_sendsIt() {
        show(CreateCircleUiState(showCurrencySheet = true))
        rule.onNodeWithText(text(R.string.currency_eur)).performClick()
        assertThat(actions).contains(CreateCircleUiAction.CurrencySelected(Currency.EUR))
    }

    @Test
    fun creating_disablesTheButton() {
        show(CreateCircleUiState(name = "Land fund", isLoading = true))
        rule.onNodeWithText(text(R.string.new_circle_creating)).assertIsNotEnabled()
    }

    @Test
    fun error_showsOnScreen() {
        show(CreateCircleUiState(generalError = UiText.StringResource(R.string.new_circle_error_create),
            nameError = UiText.StringResource(R.string.new_circle_error_name)))
        rule.onNodeWithText(text(R.string.new_circle_error_create)).assertExists()
        rule.onNodeWithText(text(R.string.new_circle_error_name)).assertExists()
    }

    @Test
    fun whileCreating_theFieldsAndCurrencyCantChange() {
        show(CreateCircleUiState(name = "Land fund", isLoading = true))

        rule.onNode(hasContentDescription(text(R.string.new_circle_name)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
            .assertIsNotEnabled()
        rule.onNodeWithText(text(R.string.new_circle_currency)).assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun offline_showsTheOfflineLine() {
        show(CreateCircleUiState(isOffline = true))

        rule.onNodeWithText(text(R.string.common_offline)).assertExists()
    }

    @Test
    fun aLongName_showsCharactersLeft() {
        show(CreateCircleUiState(name = "x".repeat(40)))

        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.common_characters_left, 10, 10)).assertExists()
    }

    @Test
    fun whileCreating_bothTextFieldsAreOff() {
        show(CreateCircleUiState(name = "Land fund", description = "For the plot", isLoading = true))

        // A disabled text field drops its SetText action, so it is found by its label and Disabled.
        listOf(R.string.new_circle_name, R.string.new_circle_what_for).forEach { label ->
            rule.onNode(hasContentDescription(text(label)) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
                .assertIsNotEnabled()
        }
    }

    @Test
    fun beforeCreating_bothTextFieldsCanBeEdited() {
        show(CreateCircleUiState(name = "Land fund"))

        listOf(R.string.new_circle_name, R.string.new_circle_what_for).forEach { label ->
            rule.onNode(hasContentDescription(text(label)) and hasSetTextAction()).assertIsEnabled()
        }
    }
}
