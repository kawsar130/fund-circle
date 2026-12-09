package com.fundcircle.app.presentation.screens.activity

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.ReportType
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

/** The Filters and Export sheets on Activity (spec 6.4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ActivitySheetsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<ActivityUiAction>()
    private val months = listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9))

    private fun showFilters(filters: ActivityFilters = ActivityFilters()) {
        rule.setContent { FundCircleTheme(darkTheme = false) { FiltersSheet(filters = filters, onAction = { actions += it }) } }
    }

    private fun showExport(state: ExportSheetState = ExportSheetState(), canExport: Boolean = true, loadFailed: Boolean = false) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                ExportSheet(state = state, pickableMonths = months, onAction = { actions += it }, canExport = canExport, loadFailed = loadFailed)
            }
        }
    }

    @Test
    fun filters_chooseCategory_sendsFilterByCategory() {
        showFilters()
        rule.onNodeWithText("Others").performScrollTo().performClick()
        assertThat(actions).contains(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
    }

    @Test
    fun filters_chooseMethod_andAny() {
        showFilters(ActivityFilters(method = PaymentMethod.CASH))
        rule.onNodeWithText("Cash").assertIsSelected()
        rule.onNodeWithText("Bank transfer").performClick()
        rule.onAllNodesWithText("Any")[0].performClick()
        assertThat(actions).containsExactly(
            ActivityUiAction.FilterByPaymentMethod(PaymentMethod.BANK_TRANSFER),
            ActivityUiAction.FilterByPaymentMethod(null)
        ).inOrder()
    }

    @Test
    fun filters_dateRowReadsAnyTime_byDefault() {
        showFilters()
        rule.onNodeWithText("Date").assertExists()
        rule.onNodeWithText("Any time").assertExists()
    }

    @Test
    fun filters_clearShowsOnlyWhenAFilterIsOn() {
        showFilters()
        rule.onAllNodesWithText("Clear filters").assertCountEquals(0)
    }

    @Test
    fun filters_clearAndDone() {
        showFilters(ActivityFilters(category = ExpenseCategory.OTHERS))
        rule.onNodeWithText("Clear filters").performScrollTo().performClick()
        rule.onNodeWithText("Done").performClick()
        assertThat(actions).containsExactly(ActivityUiAction.ClearFilters, ActivityUiAction.CloseFilters).inOrder()
    }

    @Test
    fun export_listsTheFourTypesInPlainWords() {
        showExport()
        listOf("Monthly summary", "Totals by member", "Deposits", "Expenses").forEach { rule.onNodeWithText(it).assertExists() }
        rule.onNodeWithText("Monthly summary").assertIsSelected()
        rule.onNodeWithText("Deposits").performClick()
        assertThat(actions).contains(ActivityUiAction.SelectExportType(ReportType.DEPOSIT_HISTORY))
    }

    @Test
    fun export_periodOnlyForMonthlySummary() {
        showExport(ExportSheetState(type = ReportType.DEPOSIT_HISTORY))
        rule.onAllNodesWithText("This month").assertCountEquals(0)
        rule.onAllNodesWithText("Period").assertCountEquals(0)
    }

    @Test
    fun export_periodChips_sendThePeriod() {
        showExport()
        rule.onNodeWithText("This month").assertIsSelected()
        rule.onNodeWithText("All time").performClick()
        rule.onNodeWithText("Pick a month").performClick()
        assertThat(actions).containsExactly(
            ActivityUiAction.SelectExportPeriod(ExportPeriod.AllTime),
            ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 10)))
        ).inOrder()
    }

    @Test
    fun export_pickAMonth_showsTheMonthRow() {
        showExport(ExportSheetState(period = ExportPeriod.PickedMonth(YearMonth.of(2026, 10))))
        rule.onNodeWithText("Month").assertExists()
        rule.onNodeWithText("October 2026").performClick()
        assertThat(actions).contains(ActivityUiAction.StartPickingMonth)
    }

    @Test
    fun export_monthList_sendsThePickedMonth() {
        showExport(ExportSheetState(period = ExportPeriod.PickedMonth(YearMonth.of(2026, 11)), isPickingMonth = true))
        rule.onAllNodesWithText("Export CSV").assertCountEquals(0)
        rule.onNodeWithText("November 2026").assertIsSelected()
        rule.onNodeWithText("September 2026").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        assertThat(actions).containsExactly(
            ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 9))),
            ActivityUiAction.StopPickingMonth
        ).inOrder()
    }

    @Test
    fun export_buttonSendsExport() {
        showExport()
        rule.onNodeWithText("Export CSV").performScrollTo().assertIsEnabled().performClick()
        assertThat(actions).contains(ActivityUiAction.Export)
    }

    @Test
    fun export_buttonDisabledWhileExporting() {
        showExport(ExportSheetState(isExporting = true))
        rule.onNodeWithText("Export CSV").assertIsNotEnabled()
    }

    @Test
    fun noOldReportsWording() {
        showExport()
        listOf("Financial Reports", "Live Preview", "Export Ledger", "Report Type").forEach {
            rule.onAllNodesWithText(it, substring = true).assertCountEquals(0)
        }
    }

    @Test
    fun export_failure_showsInTheSheet() {
        showExport(ExportSheetState(error = com.fundcircle.app.core.common.UiText.DynamicString("Could not create the file. Try again.")))
        rule.onNodeWithText("Could not create the file. Try again.").performScrollTo().assertExists()
    }

    @Test
    fun pickAMonth_defaultsToThePreviousMonth() {
        showExport()
        rule.onNodeWithText("Pick a month").performClick()
        assertThat(actions).containsExactly(ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 10))))
    }

    private fun showExportContent(state: ExportSheetState) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) { ExportSheetContent(state = state, pickableMonths = months, onAction = { actions += it }) }
        }
    }

    private fun pressBack() {
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
    }

    @Test
    fun export_back_onTheMonthPage_returnsToTheChoices() {
        showExportContent(ExportSheetState(period = ExportPeriod.PickedMonth(YearMonth.of(2026, 10)), isPickingMonth = true))
        pressBack()
        assertThat(actions).containsExactly(ActivityUiAction.StopPickingMonth)
    }

    @Test
    fun export_back_onTheChoices_closesTheSheet() {
        showExportContent(ExportSheetState())
        pressBack()
        assertThat(actions).containsExactly(ActivityUiAction.DismissExport)
    }

    @Test
    fun export_back_whileExporting_doesNothing() {
        // The sheet must not hide mid-export: a hidden sheet left composed blocks the screen.
        showExportContent(ExportSheetState(isExporting = true))
        pressBack()
        assertThat(actions).isEmpty()
        rule.onNodeWithText("Export CSV").assertExists()
    }

    @Test
    fun export_hideRequest_onTheMonthPage_goesBackToTheChoices() {
        // Back, a tap outside and a swipe all ask the sheet to hide; on the month page that means "back to the choices".
        val month = ExportPeriod.PickedMonth(YearMonth.of(2026, 10))
        assertThat(Export.onHideRequest(ExportSheetState(period = month, isPickingMonth = true))).isEqualTo(Export.HideRequest.BackToChoices)
        assertThat(Export.onHideRequest(ExportSheetState())).isEqualTo(Export.HideRequest.Close)
        assertThat(Export.onHideRequest(ExportSheetState(isExporting = true))).isEqualTo(Export.HideRequest.Stay)
    }

    @Test
    fun exportButton_isOffUntilEntriesHaveLoaded() {
        showExport(canExport = false)

        rule.onNodeWithText(rule.activity.getString(R.string.export_button)).assertIsNotEnabled()
    }

    @Test
    fun exportSheet_whenOff_saysWhy() {
        showExport(canExport = false)

        rule.onNodeWithText(rule.activity.getString(R.string.export_waiting))
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun exportSheet_whenOn_saysNothingExtra() {
        showExport(canExport = true)

        rule.onAllNodesWithText(rule.activity.getString(R.string.export_waiting)).assertCountEquals(0)
    }

    @Test
    fun exportSheet_afterALoadFailure_offersTryAgain() {
        showExport(canExport = false, loadFailed = true)

        rule.onNodeWithText(rule.activity.getString(R.string.export_load_failed)).performScrollTo().assertIsDisplayed()
        rule.onAllNodesWithText(rule.activity.getString(R.string.export_waiting)).assertCountEquals(0)
        rule.onNodeWithText(rule.activity.getString(R.string.common_try_again)).performScrollTo().performClick()
        assertThat(actions).contains(ActivityUiAction.Retry)
    }

    @Test
    fun exportSheet_line_isAKnownLiveRegion() {
        var canExport by mutableStateOf(true)
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                ExportSheet(state = ExportSheetState(), pickableMonths = months, onAction = { actions += it }, canExport = canExport, loadFailed = !canExport)
            }
        }
        rule.waitForIdle()
        // The sheet draws in its own window, so this checks what makes a node known to TalkBack: it is
        // there before the change, and not zero-size (zero-size nodes are left out).
        val node = rule.onNodeWithTag(EXPORT_LINE_TAG).fetchSemanticsNode()
        assertThat(node.size.height).isGreaterThan(0)
        val before = node.id

        canExport = false
        rule.waitForIdle()

        // The same node, already known, gains the words, so they are read out.
        val id = rule.onNodeWithTag(EXPORT_LINE_TAG).fetchSemanticsNode().id
        assertThat(id).isEqualTo(before)
        rule.onNodeWithTag(EXPORT_LINE_TAG).assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}

