# Redesign PR 3: Activity, Entry and Reverse entry — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild Activity as one merged list grouped by month, with filters, search and an export sheet; rebuild Entry and Reverse entry in direction C; delete the Reports screen.

**Architecture:** Activity keeps its route and view model (`TransactionsLedger`, `LedgerViewModel`) but its state becomes a list of month groups built by a pure function from the deposits and expenses it already observes. Export moves from the Reports screen into an Activity sheet that calls the same use cases and file manager. Entry keeps `TransactionDetailViewModel`; the facts it shows are built by a pure function, and the reverse dialog becomes a sheet. All list-shaping and fact-building logic has plain unit tests; screens only lay out PR 1 components and get Robolectric Compose tests.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (Material 3 1.3), Navigation Compose 2.8 (type-safe routes), Hilt, Firestore, JUnit 4 + Truth + MockK + Turbine, Robolectric 4.13 (offline, SDK 34) with Compose UI tests.

**Spec:** [`docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`](../specs/2026-11-30-redesign-direction-c-design.md), sections 6.4, 6.5 and 6.6, plus 4 (visual system), 5 (navigation) and 7 (wording). Components from PR 1: [`docs/Design_Tokens.md`](../../Design_Tokens.md) section 4. Visual reference: [`docs/design/mockups/direction-c.html`](../../design/mockups/direction-c.html) (the Activity phone).

**Branch:** create `feat/redesign-activity` from `main` after this plan's branch merges (or from `docs/redesign-pr3-plan`). PR 3 targets `main`.

## Global Constraints

- Everything in the PR 1 and PR 2 plans' Global Constraints still holds: Min SDK 26, target 36; strings in `strings.xml` (Invariant 6, `scripts/check_hardcoded_strings.py` passes); colours only from `MaterialTheme.colorScheme` or `FundCircleTheme.colors` (Invariant 7); touch targets ≥ 40dp, 48dp for primary actions; `Modifier.animateItem()` on every lazy item; sentence case; no emoji; `./scripts/verify.sh` passes at the end of every task.
- Invariant 2 as clarified: month totals are summed only over entries Activity has already loaded for the list, never shown as the circle's balance, and reversed entries are left out. The balance itself is not shown on Activity or Entry.
- Invariant 4: reversing stays `VoidTransactionUseCase` (sets `isVoid`, reason, time, who; increments the totals back). No change to how it writes.
- No changes to `firestore.rules`, `firestore.indexes.json`, any DTO field, or anything written to Firestore.
- Export stays on-device: `GenerateMonthlyReportUseCase`, `GenerateReportCsvUseCase`, `ReportFileManager` and the `FileProvider` share intent, unchanged.
- The reason rule stays 5 to 250 characters after trimming (`VoidTransactionUseCase`).
- Rebuilt screens use only PR 1 components and `FundCircleType` styles; no `TabularNum*`, `SectionHeaderStyle`, `BadgeTextStyle`, `AtomicBadges`, `Card`, `FilterChip`, `OutlinedTextField` or `BorderStroke` in `screens/ledger` or `screens/detail`.
- Wording (spec 7): "Activity", "Entry", "Reverse entry", "Reversed", "Money in", "Money out", "Export", "Export CSV". Amounts `৳5,000` with `+` or `−` (U+2212) in lists. Dates through `RelativeDate`.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **A reversed entry inside a month:** it is listed, struck through, and left out of that month's totals; a month whose entries are all reversed shows no totals at all. Pinned by `build_reversedEntries_areListedButNotCounted` and `monthTotals_allReversed_isBlank` (Task 2).
2. **Choosing a category while All or Money in is selected:** the list switches to Money out; choosing All or Money in afterwards clears the category; choosing Money out keeps it. Pinned by `filterByCategory_switchesToMoneyOut`, `selectAll_clearsCategory`, `selectMoneyOut_keepsCategory` (Task 4).
3. **Filters or search that match nothing, in a circle that has entries:** "No matching entries" with a "Clear filters" action, never "No entries yet". Pinned by `noMatches_showsNoResults_notEmptyCircle` (Task 5).
4. **Old entries saved before `createdAt` existed, and expenses with no recorder:** no "Recorded on" row and no "Recorded by" row rather than "1 Jan 1970" or a blank value. Pinned by `facts_withoutCreatedAt_hideRecordedOn` and `facts_expenseWithoutRecorder_hidesRecordedBy` (Task 7).
5. **The reason field at its edges:** 4 characters after trimming keep "Reverse entry" disabled; a 251st character is refused; a failure from the server (already reversed, offline error) shows its message and leaves the sheet open with the reason kept. Pinned by `reverseButton_needsFiveCharacters`, `reason_stopsAt250`, `failedReversal_keepsSheetAndReason` (Task 8).

---

### Task 1: Entry data the new screens need

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/domain/model/Deposit.kt`, `.../domain/model/Expense.kt`, `.../data/dto/DepositDto.kt`, `.../data/dto/ExpenseDto.kt`
- Create: `app/src/main/java/com/fundcircle/app/domain/model/TransactionItemMapping.kt`
- Test: `app/src/test/java/com/fundcircle/app/data/mapper/TransactionDtoMapperTest.kt` (extend), `app/src/test/java/com/fundcircle/app/domain/model/TransactionItemMappingTest.kt`

**Interfaces:**
- Produces: `Deposit.createdAt: Long = 0L` and `Expense.createdAt: Long = 0L`, mapped from the DTO's `createdAt` in `toDomain()`. `toDto()` keeps writing `createdAt = depositDate`/`expenseDate` (the data source overwrites it with the save time; do not change the write path).
- Produces: `TransactionItem.note: String? = null` (deposits only, null when blank), so Activity's search can match it.
- Produces: `fun Deposit.toTransactionItem(): TransactionItem` and `fun Expense.toTransactionItem(): TransactionItem` (pure Kotlin, domain layer). Deposit: `title = memberName`, `timestamp = depositDate`, `memberEmail`, `note = note?.takeIf { it.isNotBlank() }`, `isExpense = false`. Expense: `title = description`, `timestamp = expenseDate`, `category`, `paidBy = paidBy.takeIf { it.isNotBlank() }`, `isExpense = true`. Both: `voidReason = voidMetadata?.reason` only when `isVoid`, `voidedAt = voidMetadata?.voidedAt` only when `isVoid`, `createdAt`, `isPendingSync`, `paymentMethod`, `amount`, `id`, `fundId`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// TransactionDtoMapperTest
@Test fun depositDto_toDomain_carriesCreatedAt()   // DepositDto(createdAt = 1_000L, ...) -> Deposit.createdAt == 1_000L
@Test fun expenseDto_toDomain_carriesCreatedAt()   // same for ExpenseDto

// TransactionItemMappingTest
@Test fun deposit_toTransactionItem()       // memberName "Nasrin Akter" -> title; depositDate -> timestamp; memberEmail and note kept; isExpense false
@Test fun expense_toTransactionItem()       // description -> title; category kept; paidBy "Rahim" kept; isExpense true
@Test fun expense_blankPaidBy_isNull()      // paidBy "  " -> null
@Test fun reversed_carriesReasonAndTime()   // isVoid true, VoidMetadata("Entered twice", 5_000L, "a@x.com") -> voidReason "Entered twice", voidedAt 5_000L
@Test fun notReversed_dropsStrayVoidData()  // isVoid false with voidMetadata set -> voidReason null, voidedAt null
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*TransactionDtoMapperTest' --tests '*TransactionItemMappingTest'`
Expected: FAIL, unresolved reference `createdAt` on `Deposit`/`Expense` and `toTransactionItem` on `Deposit`.

- [ ] **Step 3: Add the fields, map them in both `toDomain()` functions, and write the two mapping functions**

- [ ] **Step 4: Run them and see them pass**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Map createdAt into deposits and expenses, and turn them into list items"`

---

### Task 2: The Activity list, grouped by month

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/ActivityList.kt`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/LedgerContract.kt` (move `LedgerDateRange` out unchanged if it helps; keep its tests passing)
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/ledger/ActivityListTest.kt`

**Interfaces:**
- Consumes: `TransactionItem` from Task 1; `LedgerDateRange` (existing, `contains(epochMs)`); `MoneyText.signed(amount, currency, direction)`.
- Produces:

```kotlin
enum class ActivityKind { ALL, MONEY_IN, MONEY_OUT }

data class ActivityFilters(
    val method: PaymentMethod? = null,
    val category: ExpenseCategory? = null,   // expenses only
    val dateRange: LedgerDateRange? = null
) { val isAnyOn: Boolean }

data class ActivityMonth(
    val year: Int,
    val month: Int,          // 1..12
    val moneyIn: Long,       // not reversed only
    val moneyOut: Long,      // not reversed only
    val entries: List<TransactionItem>
)

object ActivityList {
    fun build(
        deposits: List<TransactionItem>,
        expenses: List<TransactionItem>,
        kind: ActivityKind,
        filters: ActivityFilters,
        query: String,
        zone: TimeZone
    ): List<ActivityMonth>

    /** "+৳30,000 −৳8,500"; one side when the other is 0; "" when both are 0. */
    fun monthTotals(month: ActivityMonth, currency: Currency): String

    /** "November 2026", from the locale's standalone month name. */
    fun monthLabel(month: ActivityMonth, locale: Locale): String
}
```

Rules `build` follows: `kind` keeps deposits, expenses or both; a non-null `filters.category` drops every deposit and keeps only expenses with that category; `method` and `dateRange` (on `timestamp`) apply to both; `query` (trimmed, ignore case, blank means all) matches a deposit's title, `memberEmail` or `note`, and an expense's title, `paidBy` or category wire value, the same fields `LedgerViewModel` matches today. Sort newest first by `timestamp`, then `createdAt`, then `id`, all descending. Group by calendar month of `timestamp` in `zone`, newest month first.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun build_mergesDepositsAndExpenses_newestFirst()
@Test fun build_groupsByMonth_newestMonthFirst()
@Test fun build_groupsByMonthInTheGivenZone()           // 30 Nov 23:30 in Asia/Dhaka is November, though it is 30 Nov 17:30 UTC; 1 Dec 00:30 Dhaka is December
@Test fun build_moneyIn_keepsDepositsOnly()
@Test fun build_moneyOut_keepsExpensesOnly()
@Test fun build_category_dropsDeposits()                // kind ALL + category -> expenses of that category only
@Test fun build_methodAndDate_applyToBoth()
@Test fun build_query_matchesTheSameFieldsAsToday()     // member name, email, note; description, paidBy, category wire value; case-insensitive
@Test fun build_reversedEntries_areListedButNotCounted() // Nov: +10,000 deposit, −8,500 expense, −2,000 reversed expense -> moneyIn 10_000, moneyOut 8_500, 3 entries
@Test fun monthTotals_bothSides()                       // "+৳30,000 −৳8,500"
@Test fun monthTotals_oneSide()                         // moneyOut 0 -> "+৳30,000"
@Test fun monthTotals_allReversed_isBlank()             // ""
@Test fun monthLabel_readsMonthAndYear()                // "November 2026" for Locale.UK
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*ActivityListTest'`
Expected: FAIL, unresolved reference `ActivityList`.

- [ ] **Step 3: Implement `ActivityList.kt`**

`monthTotals` builds each side with `MoneyText.signed` and joins them with one plain space, money in first (spec 6.4); no string resource, since two numbers carry no words to translate. `monthLabel` uses `SimpleDateFormat("LLLL yyyy", locale)`.

- [ ] **Step 4: Run them and see them pass**

Run: the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Build the Activity list: one list, grouped by month, with month totals"`

---

### Task 3: Export choices

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/ExportChoices.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/ledger/ExportChoicesTest.kt`

**Interfaces:**
- Consumes: `ReportType` (`MONTHLY_SUMMARY`, `MEMBER_STATEMENT`, `DEPOSIT_HISTORY`, `EXPENSE_HISTORY`), `ReportPeriod` (`MonthYear(month, year)`, `AllTime`).
- Produces:

```kotlin
sealed interface ExportPeriod {
    data object ThisMonth : ExportPeriod
    data class PickedMonth(val month: YearMonth) : ExportPeriod
    data object AllTime : ExportPeriod
}

data class ExportSheetState(
    val type: ReportType = ReportType.MONTHLY_SUMMARY,
    val period: ExportPeriod = ExportPeriod.ThisMonth,
    val isPickingMonth: Boolean = false,
    val isExporting: Boolean = false
) { val showsPeriod: Boolean get() = type == ReportType.MONTHLY_SUMMARY }

object ExportChoices {
    /** The order shown in the sheet: Monthly summary, Totals by member, Deposits, Expenses. */
    val types: List<ReportType>
    fun label(type: ReportType): Int                      // R.string.export_type_*
    fun toReportPeriod(period: ExportPeriod, now: Long, zone: TimeZone): ReportPeriod
    /** Months that can be picked: from the month of the earliest entry to this month, newest first. No entries -> this month only. */
    fun pickableMonths(earliestEntry: Long?, now: Long, zone: TimeZone): List<YearMonth>
    fun monthLabel(month: YearMonth, locale: Locale): String   // "November 2026"
}
```

Strings: `export_type_monthly_summary` "Monthly summary", `export_type_member_totals` "Totals by member", `export_type_deposits` "Deposits", `export_type_expenses` "Expenses".

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun types_inSheetOrder()
@Test fun thisMonth_isTheCurrentMonthInTheZone()     // now = 1 Dec 00:30 Dhaka -> MonthYear(12, 2026)
@Test fun pickedMonth_passesThrough()                // PickedMonth(2026-03) -> MonthYear(3, 2026)
@Test fun allTime_isAllTime()
@Test fun pickableMonths_spanEarliestToNow_newestFirst()   // earliest 14 Sep 2026, now 30 Nov 2026 -> [2026-11, 2026-10, 2026-09]
@Test fun pickableMonths_withoutEntries_isThisMonth()
@Test fun period_showsOnlyForMonthlySummary()        // ExportSheetState(type = DEPOSIT_HISTORY).showsPeriod == false
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*ExportChoicesTest'`
Expected: FAIL, unresolved reference `ExportChoices`.

- [ ] **Step 3: Implement `ExportChoices.kt`** with `java.time.YearMonth` and `ZoneId.of(zone.id)`.

- [ ] **Step 4: Run them and see them pass.** Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Add the export sheet's choices"`

---

### Task 4: Activity view model

**Files:**
- Modify (rewrite): `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/LedgerContract.kt`, `.../ledger/LedgerViewModel.kt`
- Test (rewrite): `app/src/test/java/com/fundcircle/app/presentation/screens/ledger/LedgerViewModelTest.kt`; delete `LedgerTabTest.kt` and `LedgerFilterChipColorsTest.kt` with the code they test.

**Interfaces:**
- Consumes: Tasks 1–3; `ObserveCircleUseCase`, `ObserveDepositsUseCase`, `ObserveExpensesUseCase` (existing); add `ObserveCircleMembersUseCase`, `GenerateMonthlyReportUseCase`, `GenerateReportCsvUseCase`, `ReportFileManager`, `Clock`, `NetworkMonitor`, `AuthRepository` (as today).
- Produces:

```kotlin
data class LedgerUiState(
    val isLoading: Boolean = true,
    val kind: ActivityKind = ActivityKind.ALL,
    val filters: ActivityFilters = ActivityFilters(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val months: List<ActivityMonth> = emptyList(),
    val hasAnyEntries: Boolean = false,          // before kind, filters and search
    val currency: Currency = Currency.BDT,
    val selfEmail: String? = null,
    val now: Long = 0L,
    val isOffline: Boolean = false,
    val isAdmin: Boolean = false,
    val isLocked: Boolean = false,
    val showFilters: Boolean = false,
    val export: ExportSheetState? = null,        // null = sheet closed
    val pickableMonths: List<YearMonth> = emptyList(),
    val errorMessage: UiText? = null
) : UiState {
    val canAddEntries: Boolean get() = isAdmin && !isLocked
    val isFiltering: Boolean get() = filters.isAnyOn || searchQuery.isNotBlank()
}

sealed interface LedgerUiAction : UiAction {
    data class SelectKind(val kind: ActivityKind)
    data object OpenFilters; data object CloseFilters; data object ClearFilters
    data class FilterByPaymentMethod(val method: PaymentMethod?)
    data class FilterByCategory(val category: ExpenseCategory?)
    data class FilterByDateRange(val range: LedgerDateRange?)
    data object ToggleSearch; data class UpdateSearchQuery(val query: String)
    data class OpenEntry(val txId: String, val isExpense: Boolean)
    data object AddEntry
    data object OpenExport; data object DismissExport
    data class SelectExportType(val type: ReportType)
    data class SelectExportPeriod(val period: ExportPeriod)
    data object StartPickingMonth; data object StopPickingMonth
    data object Export
    data object ReturnedToActivity      // refreshes `now`, as on Home
    data object NavigateBack; data object DismissError
}

sealed interface LedgerUiEffect : UiEffect {
    data class NavigateToEntry(val fundId: String, val txId: String, val isExpense: Boolean)
    data class OpenAddEntry(val fundId: String)
    data class ShareCsv(val fileUri: Uri, val fileName: String)
    data class ShowSnackbar(val message: UiText)
    data object NavigateBack
}
```

Behaviour: `FilterByCategory(nonNull)` also sets `kind = MONEY_OUT`; `SelectKind(ALL or MONEY_IN)` also clears `filters.category`; `ToggleSearch` off clears the query; `ClearFilters` clears filters and the query. `SelectExportPeriod(PickedMonth)` also ends picking. `Export` runs `generateMonthlyReportUseCase(circle, deposits, expenses, ExportChoices.toReportPeriod(...))` only for Monthly summary, then `generateReportCsvUseCase(type, circle, monthlyReport, members, deposits, expenses)`, `reportFileManager.saveCsvToCache`, `getShareUri`, closes the sheet and sends `ShareCsv`; a failure keeps the sheet open, clears `isExporting` and sets `errorMessage` to `export_error` "Could not create the file. Try again.". `AddEntry` does nothing unless `canAddEntries`. `pickableMonths` comes from the earliest `timestamp` across loaded deposits and expenses. Load errors map as Home's `toUiText()` does.

- [ ] **Step 1: Write the failing tests** (Turbine on `uiState`, MockK for use cases, a fixed `Clock`)

```kotlin
@Test fun loads_mergedMonths_andCurrencyFromTheCircle()
@Test fun selectMoneyIn_showsDepositsOnly()
@Test fun filterByCategory_switchesToMoneyOut()
@Test fun selectAll_clearsCategory()
@Test fun selectMoneyIn_clearsCategory()
@Test fun selectMoneyOut_keepsCategory()
@Test fun clearFilters_clearsFiltersAndSearch()
@Test fun closingSearch_clearsTheQuery()
@Test fun hasAnyEntries_ignoresFiltersAndSearch()
@Test fun addEntry_onlyForAdminOfUnlockedCircle()
@Test fun export_monthlySummary_usesThePickedPeriod()      // verify generateMonthlyReportUseCase(..., MonthYear(3, 2026))
@Test fun export_deposits_skipsTheMonthlyReport()          // generateMonthlyReportUseCase not called; csv use case gets DEPOSIT_HISTORY
@Test fun export_success_closesTheSheet_andShares()
@Test fun export_failure_keepsTheSheet_andShowsTheError()
@Test fun pickedMonth_endsPicking()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*LedgerViewModelTest'`
Expected: FAIL to compile on the new contract.

- [ ] **Step 3: Rewrite the contract and view model.** Keep `KEY_FUND_ID` and the `toRoute<ScreenRoute.TransactionsLedger>()` fallback. The old screen cannot compile against the new contract, so in this task replace `LedgerScreen.kt`'s body with the Task 5 signatures rendering an empty `Box`; Task 5 fills it in. Drop `onNavigateToReports` from the nav host call here.

- [ ] **Step 4: Run them and see them pass.** Expected: PASS. Then `./gradlew :app:testDebugUnitTest`. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Activity view model: merged list, filters and export"`

---

### Task 5: Activity screen

**Files:**
- Modify (rewrite): `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/LedgerScreen.kt`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/navigation/FundCircleNavHost.kt` (Activity's composable no longer passes `onNavigateToReports` or holds the add-entry sheet; the route does, as Home does)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/ledger/ActivityScreenTest.kt`

**Interfaces:**
- Consumes: Task 4's contract; PR 1 components; `toEntryRowContent(currency, selfEmail, now)` and `EntryDetail.asText()`.
- Produces: `TransactionsLedgerRoute(onNavigateBack: () -> Unit, onNavigateToEntry: (fundId: String, txId: String, isExpense: Boolean) -> Unit, modifier: Modifier = Modifier, viewModel: LedgerViewModel = hiltViewModel())` and `TransactionsLedgerScreen(state: LedgerUiState, onAction: (LedgerUiAction) -> Unit, modifier: Modifier = Modifier)`. Sheets (Task 6) are called from `TransactionsLedgerScreen`.

Layout (spec 6.4, mockup): a `Column` with the `TopBar` outside the `LazyColumn` (PR 2 lesson). `TopBar`: back `RoundIconButton` (Home's back icon, content description `common_back` "Back"; add the string if no "Back" string exists), actions search (`Icons.Outlined.Search`, `activity_search_cd` "Search") and export (`Icons.Outlined.IosShare`, `activity_export_cd` "Export"). While searching, the bar is a search field instead: a 48dp Panel-coloured pill with a search icon, `BasicTextField` focused on open, placeholder `activity_search_placeholder` "Search", and `TopBarTextAction` `activity_search_cancel` "Cancel" on the right, which sends `ToggleSearch`. List items: `ScreenTitle` "Activity" (`activity_title`); `ChipRow` with "All", "Money in", "Money out" (`activity_chip_all`, `activity_chip_money_in`, `activity_chip_money_out`) and a trailing `Chip` "Filters" (`activity_chip_filters`) shown selected when `filters.isAnyOn`; `StatusLine`s for offline (`home_offline`) and locked (`home_locked`); then for each month a `PanelLabel(monthLabel, trailing = monthTotals)` and a `Panel` of `EntryRow`s. Item keys: `"month-$year-$month"` and entry ids; every item `animateItem()`. Loading shows nothing under the chips. Empty: when `!hasAnyEntries`, `EmptyState` with Home's strings (`home_empty_title`; `home_empty_message_admin`/`_member`/`_locked`; action `home_empty_action` for `canAddEntries`); when `hasAnyEntries` and `months` is empty, `EmptyState` `activity_no_results_title` "No matching entries", `activity_no_results_message` "Try another search or clear the filters.", action `activity_clear_filters` "Clear filters" sending `ClearFilters`. `FloatingPrimaryButton` `home_add_entry` when `canAddEntries && hasAnyEntries`, with `HomeLayout.listBottomPadding` for the list. Lifecycle ON_START sends `ReturnedToActivity`. The route shows `RecordTransactionSheet` on `OpenAddEntry`, the share chooser on `ShareCsv` (same intent as `ReportsRoute` today, chooser title `export_share_title` "Share CSV"), snackbars on `ShowSnackbar` and `errorMessage`.

- [ ] **Step 1: Write the failing tests** (`@GraphicsMode(NATIVE)`, `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`, as `DashboardScreenTest`)

```kotlin
@Test fun showsMonthsWithTotals()                     // "November 2026" and "+৳30,000 −৳8,500" exist
@Test fun reversedEntry_readsReversed_andIsNotInTotals()
@Test fun chips_sendSelectKind()
@Test fun filtersChip_looksSelected_whenAFilterIsOn()  // the Filters chip node isSelected()
@Test fun noMatches_showsNoResults_notEmptyCircle()
@Test fun emptyCircle_forAdmin_offersTheFirstEntry()
@Test fun addEntry_hiddenForMembers_andWhenLocked()
@Test fun search_opensAField_andCancelCloses()
@Test fun tappingARow_opensTheEntry()                 // OpenEntry(txId = "d2", isExpense = false)
@Test fun topBar_staysOnScreen_whenTheListScrolls()
@Test fun noOldChrome()                               // no "Transactions Ledger", "Deposits" tab, "Expenses" tab, "Export Ledger"
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*ActivityScreenTest'`
Expected: FAIL.

- [ ] **Step 3: Rewrite the screen, update the nav host, add the strings**

- [ ] **Step 4: Run them and see them pass**, then `./scripts/verify.sh`. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild Activity: one list by month, chips and search"`

---

### Task 6: Filters and Export sheets

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/FiltersSheet.kt`, `.../ledger/ExportSheet.kt`
- Modify: `.../ledger/LedgerScreen.kt` (show the sheets), `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/ledger/ActivitySheetsTest.kt`

**Interfaces:**
- Consumes: Task 4's actions; `ExportChoices` from Task 3; the existing `LedgerDateRangePickerDialog` (keep it, restyled only through the theme).
- Produces: `FiltersSheet(filters: ActivityFilters, onAction: (LedgerUiAction) -> Unit)` and `ExportSheet(state: ExportSheetState, pickableMonths: List<YearMonth>, onAction: (LedgerUiAction) -> Unit)`, both `ModalBottomSheet` with `DesignTokens.SheetShape` and `colorScheme.background`, as the account sheet on Your circles.

Filters sheet: a centred title `filters_title` "Filters" with `TopBarTextAction` `filters_done` "Done" on the right (sends `CloseFilters`). Panel 1: `FieldRow` `filters_date` "Date", value `filters_date_any` "Any time" or the range (`filters_date_range` "%1$s – %2$s", each day "d MMM yyyy"; one day alone when `isSingleDay`), opens the date range picker. `PanelLabel` `filters_method` "Method" then a wrapping row (`FlowRow`) of `Chip`s: `filters_any` "Any", then the three methods via `PaymentMethod.asUiText()`. `PanelLabel` `filters_category` "Category" then a `FlowRow` of `Chip`s: "Any" and the eight categories via `ExpenseCategory.asUiText()`. When `filters.isAnyOn`, a `LinkRow` `activity_clear_filters` "Clear filters" at the end. Selecting a chip applies at once; the list updates behind the sheet.

Export sheet: title `export_title` "Export". `PanelLabel` `export_what` "What to export" and a `Panel` of four rows, one per `ExportChoices.types`, the selected one with a check icon (`Icons.Outlined.Check`) on the right; each row is `Role.RadioButton` with `selected` semantics. When `showsPeriod`: `PanelLabel` `export_period` "Period" and a `ChipRow` of `export_period_this_month` "This month", `export_period_pick` "Pick a month", `export_period_all_time` "All time"; when Pick a month is chosen, a `FieldRow` `export_month` "Month" showing the picked month (default: this month) that sends `StartPickingMonth`. While `isPickingMonth` the sheet's content is a list of `pickableMonths` rows (same check-row style) under a top bar with back to `StopPickingMonth`. At the bottom, `PrimaryButton` `export_button` "Export CSV", disabled while `isExporting`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun filters_chooseCategory_sendsFilterByCategory()
@Test fun filters_dateRowReadsAnyTime_byDefault()
@Test fun filters_clearShowsOnlyWhenAFilterIsOn()
@Test fun export_listsTheFourTypesInPlainWords()      // "Monthly summary", "Totals by member", "Deposits", "Expenses"
@Test fun export_periodOnlyForMonthlySummary()        // type DEPOSIT_HISTORY -> no "This month"
@Test fun export_pickAMonth_showsTheMonthRow()
@Test fun export_monthList_sendsThePickedMonth()
@Test fun export_buttonSendsExport_andIsDisabledWhileExporting()
@Test fun noOldReportsWording()                       // no "Financial Reports", "Live Preview", "Export Ledger"
```

- [ ] **Step 2: Run them and see them fail.** Run: `./gradlew :app:testDebugUnitTest --tests '*ActivitySheetsTest'`. Expected: FAIL.

- [ ] **Step 3: Build both sheets and add the strings**

- [ ] **Step 4: Run them and see them pass**, then `./scripts/verify.sh`. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Add the Filters and Export sheets to Activity"`

---

### Task 7: Entry facts and view model

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/detail/EntryFacts.kt`
- Modify: `.../detail/TransactionDetailContract.kt`, `.../detail/TransactionDetailViewModel.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/detail/EntryFactsTest.kt`, `.../detail/TransactionDetailViewModelTest.kt` (extend)

**Interfaces:**
- Consumes: `Deposit`, `Expense` (with `createdAt` from Task 1), `CircleMember`, `RelativeDate.format`, `MoneyText.signed`, `PaymentMethod.asUiText()`, `ExpenseCategory.asUiText()`.
- Produces:

```kotlin
data class EntryFact(@StringRes val label: Int, val value: UiText)

data class EntryFactsContent(
    val amount: String,               // "+৳5,000" / "−৳8,500"
    val direction: MoneyDirection,
    val isReversed: Boolean,
    val isPendingSync: Boolean,
    val summary: UiText,              // "Deposit from Nasrin Akter" / "Expense: Land survey fee"
    val facts: List<EntryFact>,
    val reversal: List<EntryFact>,    // empty unless reversed
    val entryId: String
)

object EntryFacts {
    fun build(deposit: Deposit, members: List<CircleMember>, currency: Currency, now: Long, zone: TimeZone, locale: Locale): EntryFactsContent
    fun build(expense: Expense, members: List<CircleMember>, currency: Currency, now: Long, zone: TimeZone, locale: Locale): EntryFactsContent
}
```

Rows, in order. Deposit: `entry_fact_from` "From" (member name), `entry_fact_date` "Date", `entry_fact_method` "Method", `entry_fact_note` "Note" (only when not blank), `entry_fact_recorded_on` "Recorded on" (only when `createdAt > 0`). Expense: `entry_fact_what_for` "What for", `entry_fact_category` "Category", "Date", "Method", `entry_fact_paid_by` "Paid by" (only when not blank), `entry_fact_recorded_by` "Recorded by" (only when `creatorEmail` is not blank), "Recorded on" (as above). Reversal: `entry_fact_reason` "Reason", `entry_fact_reversed_by` "Reversed by", `entry_fact_reversed_on` "Reversed on" (only when `voidedAt > 0`). Dates use `RelativeDate.format`; "Recorded on" and "Reversed on" add the time through `entry_fact_date_time` "%1$s at %2$s" with `DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)`. A person is shown by name: the member whose email matches (ignoring case), otherwise the email as stored. Summary strings: `entry_summary_deposit` "Deposit from %1$s", `entry_summary_expense` "Expense: %1$s" (the description as typed).

View model: state gains `members: List<CircleMember>`, `now: Long`, `facts: EntryFactsContent?` (rebuilt whenever the entry, members or currency change), `showReverseSheet` (renamed from `showReverseDialog`), `reverseError: UiText?`; `canReverse: Boolean get() = isAdmin && !isVoid && !isCircleLocked && facts != null`. Actions renamed `OpenReverseSheet`, `DismissReverseSheet`; `ConfirmReversal(reason)` unchanged; add `CopiedEntryId`, which sends `ShowSnackbar(entry_id_copied "Entry ID copied")` (the screen sends it only below API 33, see Task 8). On `VoidReasonRequired` set `reverseError` to `reverse_reason_error` "Write a reason of 5 to 250 characters." and keep the sheet open; every other failure keeps the sheet open, leaves `reverseError` null and sets `errorMessage` as today. Success closes the sheet and shows `reverse_done` "Entry reversed." or `reverse_done_pending` "Entry reversed. Waiting to sync.". Add `ObserveCircleMembersUseCase` and `Clock` to the constructor.

- [ ] **Step 1: Write the failing tests**

```kotlin
// EntryFactsTest
@Test fun deposit_factsInOrder()                       // From, Date, Method, Note, Recorded on
@Test fun deposit_withoutNote_hidesNote()
@Test fun expense_factsInOrder()                       // What for, Category, Date, Method, Paid by, Recorded by, Recorded on
@Test fun facts_withoutCreatedAt_hideRecordedOn()
@Test fun facts_expenseWithoutRecorder_hidesRecordedBy()
@Test fun recordedBy_showsTheMembersName_elseTheEmail()
@Test fun recordedOn_readsDateAndTime()                // "Today at 3:45 pm" for Locale.UK
@Test fun reversed_hasReasonByAndOn()
@Test fun notReversed_hasNoReversalFacts()
@Test fun summary_andSignedAmount()                    // "Deposit from Nasrin Akter", "+৳10,000"; "Expense: Land survey fee", "−৳8,500"

// TransactionDetailViewModelTest
@Test fun facts_buildFromEntryMembersAndCircle()
@Test fun canReverse_onlyForAdmin_notReversed_notLocked()
@Test fun reasonTooShort_setsReverseError_andKeepsSheet()
@Test fun alreadyReversed_keepsSheet_andShowsMessage()
@Test fun success_closesSheet_andConfirms()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*EntryFactsTest' --tests '*TransactionDetailViewModelTest'`
Expected: FAIL.

- [ ] **Step 3: Implement `EntryFacts.kt` and update the contract and view model.** Keep the old screen compiling against the renamed actions.

- [ ] **Step 4: Run them and see them pass.** Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Build Entry's facts and move reversal onto a sheet in the view model"`

---

### Task 8: Entry screen and Reverse entry sheet

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/HeroAmount.kt`
- Modify (rewrite): `app/src/main/java/com/fundcircle/app/presentation/screens/detail/TransactionDetailScreen.kt`
- Create: `.../detail/ReverseEntrySheet.kt`
- Delete: `.../detail/components/ReverseTransactionDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/HeroAmountTest.kt` (extend), `.../screens/detail/EntryScreenTest.kt`, `.../screens/detail/ReverseEntrySheetTest.kt`

**Interfaces:**
- Consumes: Task 7's state and actions.
- Produces: `HeroAmount(label: String?, currencySymbol: String, amount: String, modifier: Modifier = Modifier, summary: String? = null, isNegative: Boolean = false, direction: MoneyDirection? = null, isStruckThrough: Boolean = false)`. `label` becomes nullable (no label row when null). With `direction`, the amount is prefixed `+` (In) or `−` (Out) before the symbol and coloured `FundCircleTheme.colors.moneyIn` for In, `onSurface` for Out; `isStruckThrough` draws it in `onSurfaceVariant` with `TextDecoration.LineThrough`. Existing callers are unchanged. `ReverseEntrySheet(isReversing: Boolean, error: UiText?, onConfirm: (String) -> Unit, onDismiss: () -> Unit)`.

Entry screen (spec 6.5): `TopBar` with back only. `HeroAmount(label = null, …, summary = facts.summary, direction, isStruckThrough = isReversed)`. A `StatusLine` `entry_waiting_to_sync` when `isPendingSync`; `home_offline` when offline. `Panel` of `FieldRow`s (no `onClick`, so no chevron) from `facts.facts`, then a last row: label `entry_fact_id` "Entry ID", the id in `rowDetail`/`onSurfaceVariant`, middle-ellipsised to one line, and a 48dp icon button (`Icons.Outlined.ContentCopy`, `entry_copy_id_cd` "Copy entry ID") that puts the id on the clipboard and, below API 33 only (Android 13+ shows its own confirmation), sends `CopiedEntryId`. When reversed: `PanelLabel` `entry_reversed` "Reversed" and a `Panel` of `facts.reversal`. When `canReverse`: a separate `Panel` with one `LinkRow(text = reverse_entry "Reverse entry", isDanger = true)` sending `OpenReverseSheet`. Loading shows nothing below the top bar.

Reverse entry sheet (spec 6.6): `ModalBottomSheet`, not dismissable while `isReversing`. A bar with `TopBarTextAction` `reverse_cancel` "Cancel" on the left and no title. Title text `reverse_title` "Reverse this entry?" in `screenTitle`, one sentence `reverse_body` "The entry stays in the record, marked as reversed, and the balance is corrected." A `Panel` holding a `BasicTextField` (3 to 6 lines, `rememberSaveable` text, refuses input past 250 characters, content description `reverse_reason` "Reason", placeholder `reverse_reason_placeholder` "Reason, for example entered twice"). When `error` is set, it shows under the panel in `colorScheme.error` with `error()` semantics. `PrimaryButton(reverse_entry "Reverse entry", tone = ButtonTone.Danger, enabled = text.trim().length >= 5 && !isReversing)`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// HeroAmountTest
@Test fun direction_in_prefixesPlus()            // "+৳5,000" text exists
@Test fun direction_out_prefixesMinus()          // "−৳8,500"
@Test fun withoutLabel_showsNoLabelRow()

// EntryScreenTest
@Test fun deposit_showsSummaryAndFacts_withoutChevrons()   // "Deposit from Nasrin Akter", "From", "Recorded on"; no CHEVRON_TEST_TAG
@Test fun reversed_showsReversedPanel_andNoReverseAction()
@Test fun admin_seesReverseEntry_inDanger()
@Test fun member_andLockedCircle_haveNoReverseEntry()
@Test fun copyButton_hasAName_andIs48dp()
@Test fun noOldChrome()                                    // no "Completed & Posted", "Verified", "REVERSED", "Transparency"

// ReverseEntrySheetTest
@Test fun reverseButton_needsFiveCharacters()              // "  abcd " disabled; "abcde" enabled
@Test fun reason_stopsAt250()
@Test fun failedReversal_keepsSheetAndReason()             // error shown; typed text still there
@Test fun cancel_dismisses()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*HeroAmountTest' --tests '*EntryScreenTest' --tests '*ReverseEntrySheetTest'`
Expected: FAIL.

- [ ] **Step 3: Extend `HeroAmount`, rewrite the screen, add the sheet, delete the dialog, add the strings**

- [ ] **Step 4: Run them and see them pass**, then `./scripts/verify.sh`. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild Entry and replace the reverse dialog with a sheet"`

---

### Task 9: Remove Reports and dead code

**Files:**
- Delete: `app/src/main/java/com/fundcircle/app/presentation/screens/reports/` (all three files), `app/src/test/java/com/fundcircle/app/presentation/screens/reports/` (both tests; their cases now live in Tasks 3 and 4)
- Modify: `.../navigation/ScreenRoute.kt` (remove `Reports`), `.../navigation/FundCircleNavHost.kt` (remove its composable), `app/src/test/java/com/fundcircle/app/presentation/navigation/CircleBackStackTest.kt`, `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: nothing new. `GenerateMonthlyReportUseCase`, `GenerateReportCsvUseCase`, `LedgerCsvGenerator`, `ReportFileManager` and their tests stay.

- [ ] **Step 1: Update `CircleBackStackTest`**: drop `Reports` from the graph and the route list, add `TransactionDetail` to both; add

```kotlin
@Test fun fromActivity_entryThenBack_returnsToActivity_thenHome()
    // openRememberedCircle; navigate(TransactionsLedger); navigate(TransactionDetail(fundId, "d1", false))
    // stack == [CircleHub, Dashboard, TransactionsLedger, TransactionDetail]; pop -> TransactionsLedger; pop -> Dashboard
@Test fun screenRoute_hasNoReports()   // ScreenRoute::class.sealedSubclasses has no class named "Reports"
```

- [ ] **Step 2: Run it and see it fail.** Run: `./gradlew :app:testDebugUnitTest --tests '*CircleBackStackTest'`. Expected: FAIL on `screenRoute_hasNoReports` only; the Activity → Entry stack test already passes and pins today's behaviour.

- [ ] **Step 3: Delete the Reports screen and route; delete every string under `ledger_`, `reports_`, `tx_detail_`, `dialog_reverse_` and any other key that `grep -rn "R.string.<key>"` no longer finds in `app/src/main` (keep any that a not-yet-rebuilt screen still uses, such as the Member screen)**

- [ ] **Step 4: Run the whole check.** Run: `./scripts/verify.sh`. Expected: PASS, lint at 0 errors, no new warnings over the 75 in the baseline.

- [ ] **Step 5: Commit** — `git commit -m "Remove the Reports screen and the strings nothing uses"`

---

### Task 10: Check on the phone

- [ ] **Step 1:** Record Roborazzi screenshots of Activity (admin, with a reversed entry), the Filters sheet, the Export sheet, Entry (deposit, reversed expense) and the Reverse entry sheet, light and dark: `./gradlew :app:recordRoborazziDebug --tests '*ActivityScreenTest' --tests '*ActivitySheetsTest' --tests '*EntryScreenTest' --tests '*ReverseEntrySheetTest'`. Look at each image.
- [ ] **Step 2:** Install the debug build on the phone and walk: Home → All activity → each chip → Filters (category switches to Money out) → search → Export each type, share sheet opens with a CSV → an entry → Reverse entry (as admin, on a test circle) → back to Activity, the row reads Reversed and the month totals drop. Repeat in dark mode. Check the top bar stays put while scrolling and nothing sits under the status or navigation bars.
- [ ] **Step 3:** Fix anything found with a failing test first, then `./scripts/verify.sh`, and commit.

---

## Rulings made while planning

- **Names stay:** the route `TransactionsLedger`, `LedgerViewModel`, `TransactionDetail` and `TransactionDetailViewModel` keep their names; only what the member sees changes (spec 10 leaves names to the builder). Renaming would touch Home, Member and the back-stack tests for no visible gain.
- **Month totals with one side at zero** show that side alone; a month with only reversed entries shows no totals. Spec 6.4 shows only the two-sided case.
- **"Expense: Land survey fee"** keeps the description as the admin typed it. The spec's example is lower case, but changing the case of typed text breaks names such as "RAJUK fee".
- **"Recorded by" and "Reversed by"** show the member's name when the stored email matches a member, otherwise the email. Both are stored as emails today.
- **"Recorded on" and "Reversed on"** read "Today at 3:45 pm": `RelativeDate` plus the locale's short time.
- **An entry still waiting to sync** shows "Waiting to sync" under the hero on Entry, as it does on its row. Spec 6.5 is silent; Invariant 5 asks for it.
- **Copying the entry ID** confirms with a snackbar only below Android 13, where the system shows no confirmation of its own.
- **Empty Activity** reuses Home's empty-state strings, so the same situation reads the same on both screens.
- **No helper text under Category** in the Filters sheet: the list visibly switching to Money out says it.
