package com.fundcircle.app.presentation.screens.activity

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.files.ReportFileManager
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.ReportType
import com.fundcircle.app.domain.model.toTransactionItem
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GenerateMonthlyReportUseCase
import com.fundcircle.app.domain.usecase.GenerateReportCsvUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveDepositsUseCase
import com.fundcircle.app.domain.usecase.ObserveExpensesUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.common.toUiText
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Activity (spec 6.4): deposits and expenses in one list, grouped by month, with the chips,
 * filters, search and the export sheet. Month totals are sums over the loaded list for display
 * only; the balance is never computed here (Invariant 2).
 */
@HiltViewModel
class ActivityViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeDepositsUseCase: ObserveDepositsUseCase,
    private val observeExpensesUseCase: ObserveExpensesUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val generateMonthlyReportUseCase: GenerateMonthlyReportUseCase,
    private val generateReportCsvUseCase: GenerateReportCsvUseCase,
    private val reportFileManager: ReportFileManager,
    private val networkMonitor: NetworkMonitor,
    private val authRepository: AuthRepository,
    private val clock: Clock
) : BaseViewModel<ActivityUiState, ActivityUiAction, ActivityUiEffect>(ActivityUiState()) {

    val fundId: String = savedStateHandle.toRoute<ScreenRoute.Activity>().fundId

    private var circle: FundCircle? = null
    private var deposits: List<Deposit>? = null
    private var expenses: List<Expense>? = null
    private var members: List<CircleMember> = emptyList()

    private val zone: TimeZone get() = TimeZone.getDefault()

    private var loadJobs: List<Job> = emptyList()

    init {
        setState { copy(now = clock.now()) }
        observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }
        observeActivity()
    }

    override fun onAction(action: ActivityUiAction) {
        when (action) {
            is ActivityUiAction.SelectKind -> updateList {
                val keepsCategory = action.kind == ActivityKind.MONEY_OUT
                copy(kind = action.kind, filters = if (keepsCategory) filters else filters.copy(category = null))
            }
            is ActivityUiAction.FilterByCategory -> updateList {
                copy(
                    filters = filters.copy(category = action.category),
                    kind = if (action.category != null) ActivityKind.MONEY_OUT else kind
                )
            }
            is ActivityUiAction.FilterByPaymentMethod -> updateList { copy(filters = filters.copy(method = action.method)) }
            is ActivityUiAction.FilterByDateRange -> updateList { copy(filters = filters.copy(dateRange = action.range)) }
            ActivityUiAction.ClearFilters -> updateList { copy(filters = ActivityFilters(), searchQuery = "") }
            ActivityUiAction.OpenFilters -> setState { copy(showFilters = true) }
            ActivityUiAction.CloseFilters -> setState { copy(showFilters = false) }
            ActivityUiAction.ToggleSearch -> updateList {
                if (isSearchActive) copy(isSearchActive = false, searchQuery = "") else copy(isSearchActive = true)
            }
            is ActivityUiAction.UpdateSearchQuery -> updateList { copy(searchQuery = action.query) }
            is ActivityUiAction.SetSearchLabels -> updateList { copy(searchLabels = action.labels) }
            is ActivityUiAction.OpenEntry -> sendEffect(ActivityUiEffect.NavigateToEntry(fundId, action.txId, action.isExpense))
            ActivityUiAction.AddEntry -> if (uiState.value.canAddEntries) sendEffect(ActivityUiEffect.OpenAddEntry(fundId))
            // The month list follows the calendar: a month that began while Activity was open is offered.
            ActivityUiAction.OpenExport -> {
                setState { copy(now = clock.now(), export = ExportSheetState()).withMonths() }
                // A listener that failed while entries were on screen has no Retry of its own; opening
                // Export loads again, so Export is never left off for good.
                if (uiState.value.loadError != null) retryLoad()
            }
            ActivityUiAction.DismissExport -> setState { if (export?.isExporting == true) this else copy(export = null) }
            is ActivityUiAction.SelectExportType -> updateExport { copy(type = action.type, error = null) }
            is ActivityUiAction.SelectExportPeriod -> updateExport { copy(period = action.period, isPickingMonth = false, error = null) }
            ActivityUiAction.StartPickingMonth -> updateExport { copy(isPickingMonth = true) }
            ActivityUiAction.StopPickingMonth -> updateExport { copy(isPickingMonth = false) }
            ActivityUiAction.Export -> export()
            ActivityUiAction.ReturnedToActivity -> setState { copy(now = clock.now()).withMonths() }
            ActivityUiAction.Retry -> retryLoad()
            ActivityUiAction.NavigateBack -> sendEffect(ActivityUiEffect.NavigateBack)
            ActivityUiAction.DismissError -> setState { copy(errorMessage = null) }
        }
    }

    /** Loads the entries again. Loading is recomputed at once, so Export stays off until both lists arrive. */
    private fun retryLoad() {
        setState { copy(loadError = null).withMonths() }
        observeActivity()
    }

    private fun updateExport(change: ExportSheetState.() -> ExportSheetState) =
        setState { export?.let { copy(export = it.change()) } ?: this }

    /** Applies a change to what narrows the list, then rebuilds the months from the loaded entries. */
    private fun updateList(change: ActivityUiState.() -> ActivityUiState) = setState { change().withMonths() }

    private fun ActivityUiState.withMonths(): ActivityUiState {
        val depositItems = deposits.orEmpty().map { it.toTransactionItem() }
        val expenseItems = expenses.orEmpty().map { it.toTransactionItem() }
        val earliest = (depositItems + expenseItems).minOfOrNull { it.timestamp }
        return copy(
            months = ActivityList.build(depositItems, expenseItems, kind, filters, searchQuery, zone, searchLabels, selfEmail),
            hasAnyEntries = depositItems.isNotEmpty() || expenseItems.isNotEmpty(),
            pickableMonths = ExportChoices.pickableMonths(earliest, now, zone),
            isLoading = loadError == null && (deposits == null || expenses == null)
        )
    }

    private fun observeActivity() {
        if (fundId.isBlank()) {
            // As a load error, so returning to Activity or opening Export can't turn loading back on.
            setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.error_circle_not_found)) }
            return
        }

        loadJobs.forEach { it.cancel() }
        loadJobs = listOf(viewModelScope.launch {
            combine(observeCircleUseCase(fundId), authRepository.userSession) { circle, session -> circle to session }
                .catch { error -> showLoadError(error) }
                .collectLatest { (circle, session) ->
                    this@ActivityViewModel.circle = circle
                    val uid = session?.uid.orEmpty()
                    val email = session?.email.orEmpty()
                    val isAdmin = uid.isNotBlank() &&
                        (circle.adminId == uid || (email.isNotBlank() && circle.adminEmail.equals(email, ignoreCase = true)))
                    // A list rebuild, because search matches "You" by the signed-in email.
                    updateList {
                        copy(
                            currency = circle.currency,
                            isLocked = circle.isLocked,
                            isAdmin = isAdmin,
                            selfEmail = session?.email
                        )
                    }
                }
        }, viewModelScope.launch {
            observeDepositsUseCase(fundId)
                .catch { error -> showLoadError(error) }
                .collectLatest { list ->
                    deposits = list
                    updateList { this }
                }
        }, viewModelScope.launch {
            observeExpensesUseCase(fundId)
                .catch { error -> showLoadError(error) }
                .collectLatest { list ->
                    expenses = list
                    updateList { this }
                }
        }, viewModelScope.launch {
            // Members only feed "Totals by member" in the export; a failure here leaves the list alone.
            observeCircleMembersUseCase(fundId)
                .catch { }
                .collectLatest { list -> members = list }
        })
    }

    private fun export() {
        val sheet = uiState.value.export ?: return
        if (sheet.isExporting || !uiState.value.canExport) return
        val circle = circle ?: return
        val deposits = deposits.orEmpty()
        val expenses = expenses.orEmpty()

        setState { copy(export = sheet.copy(isExporting = true, error = null)) }
        viewModelScope.launch {
            try {
                val monthlyReport = if (sheet.type == ReportType.MONTHLY_SUMMARY) {
                    generateMonthlyReportUseCase(
                        circle, deposits, expenses, ExportChoices.toReportPeriod(sheet.period, clock.now(), zone)
                    )
                } else null
                val csv = generateReportCsvUseCase(sheet.type, circle, monthlyReport, members, deposits, expenses)
                val file = reportFileManager.saveCsvToCache(circle.name, sheet.type, csv)
                val uri = reportFileManager.getShareUri(file)
                setState { copy(export = null) }
                sendEffect(ActivityUiEffect.ShareCsv(uri, file.name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Shown inside the sheet: a snackbar would sit behind it.
                setState { copy(export = export?.copy(isExporting = false, error = UiText.StringResource(R.string.export_error))) }
            }
        }
    }

    private fun showLoadError(error: Throwable) {
        val message = error.toUiText(fallback = R.string.activity_error_loading)
        // With entries on screen the failure is a passing message; with none it replaces the list.
        setState { copy(isLoading = false, loadError = message, errorMessage = if (hasAnyEntries) message else null) }
    }

}
