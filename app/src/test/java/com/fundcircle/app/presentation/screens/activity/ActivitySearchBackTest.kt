package com.fundcircle.app.presentation.screens.activity

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** System Back while searching closes the search, one level up (spec 5), instead of leaving Activity. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ActivitySearchBackTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<ActivityUiAction>()

    private fun show(isSearchActive: Boolean) {
        val state = ActivityUiState(isLoading = false, hasAnyEntries = true, currency = Currency.BDT, isSearchActive = isSearchActive)
        rule.setContent { FundCircleTheme(darkTheme = false) { ActivityScreen(state = state, onAction = { actions += it }) } }
        rule.waitForIdle()
    }

    @Test
    fun backWhileSearching_closesSearch() {
        show(isSearchActive = true)
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        assertThat(actions).containsExactly(ActivityUiAction.ToggleSearch)
    }

    @Test
    fun backWithoutSearch_isNotCaught() {
        show(isSearchActive = false)
        rule.runOnUiThread { assertThat(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse() }
    }
}
