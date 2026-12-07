package com.fundcircle.app.presentation.screens.activity

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.navigation.testing.invoke
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.files.ReportFileManager
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.MonthlyFinancialReport
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.ReportPeriod
import com.fundcircle.app.domain.model.ReportType
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GenerateMonthlyReportUseCase
import com.fundcircle.app.domain.usecase.GenerateReportCsvUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveDepositsUseCase
import com.fundcircle.app.domain.usecase.ObserveExpensesUseCase
import com.fundcircle.app.presentation.navigation.ScreenRoute
import com.fundcircle.app.testutil.FakeNetworkMonitor
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aSession
import com.fundcircle.app.testutil.anExpense
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import java.time.YearMonth
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Activity (spec 6.4): one merged list, chips, filters, search and the export sheet. */
@OptIn(ExperimentalCoroutinesApi::class)
/** Robolectric: the ViewModel reads its route with toRoute, which needs a real Bundle. */
@RunWith(RobolectricTestRunner::class)
class ActivityViewModelTest {

    private val observeDepositsUseCase: ObserveDepositsUseCase = mockk()
    private val observeExpensesUseCase: ObserveExpensesUseCase = mockk()
    private val observeCircleUseCase: ObserveCircleUseCase = mockk()
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase = mockk()
    private val generateMonthlyReportUseCase: GenerateMonthlyReportUseCase = mockk()
    private val generateReportCsvUseCase: GenerateReportCsvUseCase = mockk()
    private val reportFileManager: ReportFileManager = mockk()
    private val networkMonitor = FakeNetworkMonitor()
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val testDispatcher = StandardTestDispatcher()
    private val fundId = "fund-1"

    private fun at(month: Int, day: Int): Long =
        Calendar.getInstance().apply { clear(); set(2026, month - 1, day, 12, 0) }.timeInMillis

    // A var so a test can move the calendar on while Activity is open.
    private var now = at(11, 30)
    private val clock = Clock { now }

    private val admin = aSession(uid = "admin-1", email = "admin@x.com", displayName = "Admin", photoUrl = null, idToken = "t", activeCircleId = fundId)
    private val member = admin.copy(uid = "member-1", email = "na@x.com")

    private val circle = aCircle(
        id = fundId, name = "Uttara land fund", description = null, currency = Currency.BDT,
        adminId = "admin-1", adminEmail = "admin@x.com", memberEmails = emptyList(), memberCount = 2,
        totalDeposits = 15_000L, totalExpenses = 8_500L, recordedBalance = 6_500L, isLocked = false, createdAt = 1L
    )

    private val deposit = aDeposit(
        id = "d1", fundId = fundId, memberDocId = "m1", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.CASH, note = null
    )
    private val olderDeposit = deposit.copy(id = "d2", amount = 5_000L, depositDate = at(9, 14))
    private val expense = anExpense(
        id = "e1", fundId = fundId, amount = 8_500L, expenseDate = at(11, 28), category = ExpenseCategory.OTHERS,
        description = "Land survey fee", paymentMethod = PaymentMethod.CASH, paidBy = "Rahim",
        createdBy = "admin-1", creatorEmail = "admin@x.com"
    )
    private val members = listOf(mockk<CircleMember>(relaxed = true))
    private val report = mockk<MonthlyFinancialReport>(relaxed = true)

    private val circleFlow = MutableStateFlow(circle)
    private val session = MutableStateFlow<UserSession?>(admin)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { observeCircleUseCase(fundId) } returns circleFlow
        every { observeDepositsUseCase(fundId) } returns flowOf(listOf(deposit, olderDeposit))
        every { observeExpensesUseCase(fundId) } returns flowOf(listOf(expense))
        every { observeCircleMembersUseCase(fundId) } returns flowOf(members)
        every { authRepository.userSession } returns session
        every { generateMonthlyReportUseCase(any(), any(), any(), any()) } returns report
        every { generateReportCsvUseCase(any(), any(), any(), any(), any(), any()) } returns "csv"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(circleId: String = fundId) = ActivityViewModel(
        savedStateHandle = SavedStateHandle(route = ScreenRoute.Activity(fundId = circleId)),
        observeDepositsUseCase = observeDepositsUseCase,
        observeExpensesUseCase = observeExpensesUseCase,
        observeCircleUseCase = observeCircleUseCase,
        observeCircleMembersUseCase = observeCircleMembersUseCase,
        generateMonthlyReportUseCase = generateMonthlyReportUseCase,
        generateReportCsvUseCase = generateReportCsvUseCase,
        reportFileManager = reportFileManager,
        networkMonitor = networkMonitor,
        authRepository = authRepository,
        clock = clock
    )

    private fun ActivityViewModel.ids() = uiState.value.months.flatMap { m -> m.entries.map { it.id } }

    @Test
    fun blankCircleId_showsNotFound_neverLoading() = runTest(testDispatcher) {
        val vm = createViewModel(circleId = "")
        advanceUntilIdle()

        vm.onAction(ActivityUiAction.ReturnedToActivity)
        vm.onAction(ActivityUiAction.OpenExport)
        advanceUntilIdle()

        assertThat(vm.uiState.value.isLoading).isFalse()
        assertThat(vm.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.error_circle_not_found))
        verify(exactly = 0) { observeDepositsUseCase(any()) }
    }

    @Test
    fun openingExport_inANewMonth_offersThatMonth() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        now = Calendar.getInstance().apply { clear(); set(2026, 11, 1, 9, 0) }.timeInMillis // 1 Dec 2026
        vm.onAction(ActivityUiAction.OpenExport)

        assertThat(vm.uiState.value.pickableMonths.first()).isEqualTo(YearMonth.of(2026, 12))
    }

    @Test
    fun returningToActivity_inANewMonth_refreshesTheExportMonths() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        now = Calendar.getInstance().apply { clear(); set(2026, 11, 1, 9, 0) }.timeInMillis
        vm.onAction(ActivityUiAction.ReturnedToActivity)

        assertThat(vm.uiState.value.pickableMonths.first()).isEqualTo(YearMonth.of(2026, 12))
    }

    @Test
    fun loads_mergedMonths_andCurrencyFromTheCircle() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.currency).isEqualTo(Currency.BDT)
        assertThat(state.now).isEqualTo(now)
        assertThat(state.selfEmail).isEqualTo("admin@x.com")
        assertThat(state.months.map { it.month }).containsExactly(11, 9).inOrder()
        assertThat(vm.ids()).containsExactly("e1", "d1", "d2").inOrder()
        assertThat(state.months.first().moneyIn).isEqualTo(10_000L)
        assertThat(state.months.first().moneyOut).isEqualTo(8_500L)
        assertThat(state.pickableMonths).containsExactly(YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9)).inOrder()
    }

    @Test
    fun selectMoneyIn_showsDepositsOnly() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.SelectKind(ActivityKind.MONEY_IN))
        advanceUntilIdle()
        assertThat(vm.ids()).containsExactly("d1", "d2").inOrder()
    }

    @Test
    fun filterByCategory_switchesToMoneyOut() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
        advanceUntilIdle()
        assertThat(vm.uiState.value.kind).isEqualTo(ActivityKind.MONEY_OUT)
        assertThat(vm.ids()).containsExactly("e1")
    }

    @Test
    fun selectAll_clearsCategory() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
        vm.onAction(ActivityUiAction.SelectKind(ActivityKind.ALL))
        advanceUntilIdle()
        assertThat(vm.uiState.value.filters.category).isNull()
        assertThat(vm.ids()).hasSize(3)
    }

    @Test
    fun selectMoneyIn_clearsCategory() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
        vm.onAction(ActivityUiAction.SelectKind(ActivityKind.MONEY_IN))
        advanceUntilIdle()
        assertThat(vm.uiState.value.filters.category).isNull()
        assertThat(vm.ids()).containsExactly("d1", "d2").inOrder()
    }

    @Test
    fun selectMoneyOut_keepsCategory() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
        vm.onAction(ActivityUiAction.SelectKind(ActivityKind.MONEY_OUT))
        advanceUntilIdle()
        assertThat(vm.uiState.value.filters.category).isEqualTo(ExpenseCategory.OTHERS)
    }

    @Test
    fun clearingCategory_keepsMoneyOut() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByCategory(ExpenseCategory.OTHERS))
        vm.onAction(ActivityUiAction.FilterByCategory(null))
        advanceUntilIdle()
        assertThat(vm.uiState.value.kind).isEqualTo(ActivityKind.MONEY_OUT)
        assertThat(vm.uiState.value.filters.isAnyOn).isFalse()
    }

    @Test
    fun clearFilters_clearsFiltersAndSearch() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.FilterByPaymentMethod(PaymentMethod.BANK_TRANSFER))
        vm.onAction(ActivityUiAction.ToggleSearch)
        vm.onAction(ActivityUiAction.UpdateSearchQuery("zzz"))
        advanceUntilIdle()
        assertThat(vm.uiState.value.months).isEmpty()
        assertThat(vm.uiState.value.isFiltering).isTrue()

        vm.onAction(ActivityUiAction.ClearFilters)
        advanceUntilIdle()
        assertThat(vm.uiState.value.filters.isAnyOn).isFalse()
        assertThat(vm.uiState.value.searchQuery).isEmpty()
        assertThat(vm.ids()).hasSize(3)
    }

    @Test
    fun closingSearch_clearsTheQuery() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.ToggleSearch)
        vm.onAction(ActivityUiAction.UpdateSearchQuery("rahim"))
        advanceUntilIdle()
        assertThat(vm.ids()).containsExactly("e1")

        vm.onAction(ActivityUiAction.ToggleSearch)
        advanceUntilIdle()
        assertThat(vm.uiState.value.isSearchActive).isFalse()
        assertThat(vm.uiState.value.searchQuery).isEmpty()
        assertThat(vm.ids()).hasSize(3)
    }

    @Test
    fun hasAnyEntries_ignoresFiltersAndSearch() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.UpdateSearchQuery("nothing matches this"))
        advanceUntilIdle()
        assertThat(vm.uiState.value.months).isEmpty()
        assertThat(vm.uiState.value.hasAnyEntries).isTrue()
    }

    @Test
    fun emptyCircle_hasNoEntries() = runTest {
        every { observeDepositsUseCase(fundId) } returns flowOf(emptyList())
        every { observeExpensesUseCase(fundId) } returns flowOf(emptyList())
        val vm = createViewModel()
        advanceUntilIdle()
        assertThat(vm.uiState.value.hasAnyEntries).isFalse()
        assertThat(vm.uiState.value.isLoading).isFalse()
    }

    @Test
    fun addEntry_onlyForAdminOfUnlockedCircle() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.uiEffect.test {
            vm.onAction(ActivityUiAction.AddEntry)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(ActivityUiEffect.OpenAddEntry(fundId))

            circleFlow.value = circle.copy(isLocked = true)
            advanceUntilIdle()
            vm.onAction(ActivityUiAction.AddEntry)
            advanceUntilIdle()
            expectNoEvents()

            circleFlow.value = circle
            session.value = member
            advanceUntilIdle()
            assertThat(vm.uiState.value.isAdmin).isFalse()
            vm.onAction(ActivityUiAction.AddEntry)
            advanceUntilIdle()
            expectNoEvents()
        }
    }

    @Test
    fun openEntry_navigates() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.uiEffect.test {
            vm.onAction(ActivityUiAction.OpenEntry("d1", isExpense = false))
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(ActivityUiEffect.NavigateToEntry(fundId, "d1", false))
        }
    }

    private fun stubFile(): Uri {
        val file = mockk<File> { every { name } returns "report.csv" }
        val uri = mockk<Uri>()
        every { reportFileManager.saveCsvToCache(any(), any(), any()) } returns file
        every { reportFileManager.getShareUri(file) } returns uri
        return uri
    }

    @Test
    fun export_monthlySummary_usesThePickedPeriod() = runTest {
        stubFile()
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 3))))
        vm.onAction(ActivityUiAction.Export)
        advanceUntilIdle()

        verify { generateMonthlyReportUseCase(circle, listOf(deposit, olderDeposit), listOf(expense), ReportPeriod.MonthYear(3, 2026)) }
        verify { generateReportCsvUseCase(ReportType.MONTHLY_SUMMARY, circle, report, members, listOf(deposit, olderDeposit), listOf(expense)) }
    }

    @Test
    fun export_deposits_skipsTheMonthlyReport() = runTest {
        stubFile()
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.SelectExportType(ReportType.DEPOSIT_HISTORY))
        vm.onAction(ActivityUiAction.Export)
        advanceUntilIdle()

        verify(exactly = 0) { generateMonthlyReportUseCase(any(), any(), any(), any()) }
        verify { generateReportCsvUseCase(ReportType.DEPOSIT_HISTORY, circle, null, members, listOf(deposit, olderDeposit), listOf(expense)) }
    }

    @Test
    fun export_success_closesTheSheet_andShares() = runTest {
        val uri = stubFile()
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        assertThat(vm.uiState.value.export).isEqualTo(ExportSheetState())
        vm.uiEffect.test {
            vm.onAction(ActivityUiAction.Export)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(ActivityUiEffect.ShareCsv(uri, "report.csv"))
        }
        assertThat(vm.uiState.value.export).isNull()
    }

    @Test
    fun export_failure_keepsTheSheet_andShowsTheError() = runTest {
        every { reportFileManager.saveCsvToCache(any(), any(), any()) } throws java.io.IOException("disk full")
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.Export)
        advanceUntilIdle()

        assertThat(vm.uiState.value.export).isEqualTo(ExportSheetState(isExporting = false, error = UiText.StringResource(R.string.export_error)))
        assertThat(vm.uiState.value.errorMessage).isNull()

        // A new choice clears the message.
        vm.onAction(ActivityUiAction.SelectExportType(ReportType.DEPOSIT_HISTORY))
        assertThat(vm.uiState.value.export?.error).isNull()
    }

    @Test
    fun pickedMonth_endsPicking() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 11))))
        vm.onAction(ActivityUiAction.StartPickingMonth)
        assertThat(vm.uiState.value.export?.isPickingMonth).isTrue()
        vm.onAction(ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 10))))
        assertThat(vm.uiState.value.export).isEqualTo(ExportSheetState(period = ExportPeriod.PickedMonth(YearMonth.of(2026, 10))))
        vm.onAction(ActivityUiAction.DismissExport)
        assertThat(vm.uiState.value.export).isNull()
    }

    @Test
    fun returnedToActivity_refreshesToday() = runTest {
        var time = now
        val vm = ActivityViewModel(
            SavedStateHandle(route = ScreenRoute.Activity(fundId = fundId)), observeDepositsUseCase, observeExpensesUseCase,
            observeCircleUseCase, observeCircleMembersUseCase, generateMonthlyReportUseCase, generateReportCsvUseCase,
            reportFileManager, networkMonitor, authRepository, Clock { time }
        )
        advanceUntilIdle()
        time = now + 86_400_000L
        vm.onAction(ActivityUiAction.ReturnedToActivity)
        assertThat(vm.uiState.value.now).isEqualTo(time)
    }

    @Test
    fun depositsFailure_staysOutOfLoading_afterAChipTap() = runTest {
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("Could not reach the server") }
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.SelectKind(ActivityKind.MONEY_OUT))
        advanceUntilIdle()

        assertThat(vm.uiState.value.isLoading).isFalse()
        // B4: an SDK message never reaches the screen; the screen's own words do.
        assertThat(vm.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.activity_error_loading))
    }

    @Test
    fun retry_loadsAgain_andClearsTheError() = runTest {
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("offline") }
        val vm = createViewModel()
        advanceUntilIdle()
        every { observeDepositsUseCase(fundId) } returns flowOf(listOf(deposit))
        vm.onAction(ActivityUiAction.Retry)
        advanceUntilIdle()

        assertThat(vm.uiState.value.loadError).isNull()
        assertThat(vm.ids()).containsExactly("e1", "d1").inOrder()
    }

    @Test
    fun export_whileEntriesAreStillLoading_doesNothing() = runTest {
        stubFile()
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { kotlinx.coroutines.awaitCancellation() }
        val vm = createViewModel()
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.Export)
        advanceUntilIdle()

        // A file made now would quietly leave out the deposits that haven't arrived yet.
        assertThat(vm.uiState.value.canExport).isFalse()
        verify(exactly = 0) { generateReportCsvUseCase(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun export_afterALoadErrorAndRetry_works() = runTest {
        stubFile()
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("offline") }
        val vm = createViewModel()
        advanceUntilIdle()
        assertThat(vm.uiState.value.canExport).isFalse()

        every { observeDepositsUseCase(fundId) } returns flowOf(listOf(deposit))
        vm.onAction(ActivityUiAction.Retry)
        advanceUntilIdle()
        vm.onAction(ActivityUiAction.OpenExport)
        vm.onAction(ActivityUiAction.Export)
        advanceUntilIdle()

        verify(exactly = 1) { generateReportCsvUseCase(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun search_usesTheLabelsTheScreenSends() = runTest {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onAction(ActivityUiAction.SetSearchLabels(SearchLabels(methods = mapOf(PaymentMethod.CASH to listOf("Cash in hand")))))
        vm.onAction(ActivityUiAction.ToggleSearch)
        vm.onAction(ActivityUiAction.UpdateSearchQuery("in hand"))

        assertThat(vm.ids()).containsExactly("e1", "d1", "d2").inOrder()
    }

    @Test
    fun aListenerFailingWhileEntriesShow_doesNotLeaveExportStuckOff() = runTest {
        stubFile()
        // The list loads, then the deposits listener fails: the list stays and Retry's empty state never shows.
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow {
            emit(listOf(deposit))
            throw IllegalStateException("listener failed")
        }
        val vm = createViewModel()
        advanceUntilIdle()
        assertThat(vm.uiState.value.hasAnyEntries).isTrue()
        assertThat(vm.uiState.value.canExport).isFalse()

        every { observeDepositsUseCase(fundId) } returns flowOf(listOf(deposit))
        vm.onAction(ActivityUiAction.OpenExport)
        advanceUntilIdle()

        // Opening Export loads again, so Export comes back without leaving Activity.
        assertThat(vm.uiState.value.canExport).isTrue()
    }

    @Test
    fun retryAfterAFailedFirstLoad_keepsExportOffUntilEntriesArrive() = runTest {
        stubFile()
        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("offline") }
        val vm = createViewModel()
        advanceUntilIdle()

        every { observeDepositsUseCase(fundId) } returns kotlinx.coroutines.flow.flow { kotlinx.coroutines.awaitCancellation() }
        vm.onAction(ActivityUiAction.Retry)

        assertThat(vm.uiState.value.isLoading).isTrue()
        assertThat(vm.uiState.value.canExport).isFalse()
    }
}
