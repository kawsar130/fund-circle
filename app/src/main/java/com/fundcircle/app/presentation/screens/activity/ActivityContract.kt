package com.fundcircle.app.presentation.screens.activity

import android.net.Uri
import com.fundcircle.app.core.common.DateUtils
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.ReportType
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState
import java.time.YearMonth
import java.util.TimeZone

/**
 * An inclusive calendar-day range picked in the M3 DateRangePicker.
 *
 * Both bounds are the picker's own values: UTC midnight of the chosen calendar day. A transaction
 * matches when its timestamp falls on one of those calendar days in the device's time zone, so a
 * deposit made at 23:30 local time is never pushed into the next or previous day.
 */
data class ActivityDateRange(
    val startUtcDay: Long,
    val endUtcDay: Long
) {
    init {
        require(startUtcDay <= endUtcDay) { "startUtcDay must not be after endUtcDay" }
    }

    /** True when the user picked one day, so the chip shows that date once instead of "X – X". */
    val isSingleDay: Boolean
        get() = startUtcDay == endUtcDay

    fun contains(timestamp: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean {
        val day = DateUtils.localEpochToDatePickerUtc(timestamp, timeZone)
        return day in startUtcDay..endUtcDay
    }
}

/** Activity (spec 6.4). */
data class ActivityUiState(
    val isLoading: Boolean = true,
    val kind: ActivityKind = ActivityKind.ALL,
    val filters: ActivityFilters = ActivityFilters(),
    val searchQuery: String = "",
    /** The labels search matches against; sent once by the screen. */
    val searchLabels: SearchLabels = SearchLabels(),
    val isSearchActive: Boolean = false,
    val months: List<ActivityMonth> = emptyList(),
    /** True when the circle has any entry at all, before the chips, filters and search narrow the list. */
    val hasAnyEntries: Boolean = false,
    val currency: Currency = Currency.BDT,
    val selfEmail: String? = null,
    val now: Long = 0L,
    val isOffline: Boolean = false,
    val isAdmin: Boolean = false,
    val isLocked: Boolean = false,
    val showFilters: Boolean = false,
    /** The open Export sheet; null when it is closed. */
    val export: ExportSheetState? = null,
    val pickableMonths: List<YearMonth> = emptyList(),
    /** Why the entries could not be loaded; shown in place of the list when there is nothing to show. */
    val loadError: UiText? = null,
    val errorMessage: UiText? = null
) : UiState {
    /** The floating Add entry button shows once there is something to add to, for those who can add. */
    val showsFloatingAddEntry: Boolean get() = canAddEntries && hasAnyEntries

    /** Export needs every entry loaded; a file made earlier would quietly leave some out. */
    val canExport: Boolean get() = !isLoading && loadError == null

    val canAddEntries: Boolean get() = isAdmin && !isLocked
    val isFiltering: Boolean get() = filters.isAnyOn || searchQuery.isNotBlank()
}

sealed interface ActivityUiAction : UiAction {
    data class SelectKind(val kind: ActivityKind) : ActivityUiAction
    data object OpenFilters : ActivityUiAction
    data object CloseFilters : ActivityUiAction
    data object ClearFilters : ActivityUiAction
    data class FilterByPaymentMethod(val method: PaymentMethod?) : ActivityUiAction
    data class FilterByCategory(val category: ExpenseCategory?) : ActivityUiAction
    data class FilterByDateRange(val range: ActivityDateRange?) : ActivityUiAction
    data object ToggleSearch : ActivityUiAction
    data class UpdateSearchQuery(val query: String) : ActivityUiAction
    data class SetSearchLabels(val labels: SearchLabels) : ActivityUiAction
    data class OpenEntry(val txId: String, val isExpense: Boolean) : ActivityUiAction
    data object AddEntry : ActivityUiAction
    data object OpenExport : ActivityUiAction
    data object DismissExport : ActivityUiAction
    data class SelectExportType(val type: ReportType) : ActivityUiAction
    data class SelectExportPeriod(val period: ExportPeriod) : ActivityUiAction
    data object StartPickingMonth : ActivityUiAction
    data object StopPickingMonth : ActivityUiAction
    data object Export : ActivityUiAction
    /** Activity came back to the foreground: "Today" may have changed. */
    data object ReturnedToActivity : ActivityUiAction
    /** Load the entries again after a failure. */
    data object Retry : ActivityUiAction
    data object NavigateBack : ActivityUiAction
    data object DismissError : ActivityUiAction
}

sealed interface ActivityUiEffect : UiEffect {
    data class NavigateToEntry(val fundId: String, val txId: String, val isExpense: Boolean) : ActivityUiEffect
    data class OpenAddEntry(val fundId: String) : ActivityUiEffect
    data class ShareCsv(val fileUri: Uri, val fileName: String) : ActivityUiEffect
    data class ShowSnackbar(val message: UiText) : ActivityUiEffect
    data object NavigateBack : ActivityUiEffect
}
