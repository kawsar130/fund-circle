# Redesign PR 2: Home and Your circles — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the bottom tab bar with a simple stack, rebuild Home and Your circles in direction C, and add "new since your last visit" to Home.

**Architecture:** Navigation becomes Your circles → Home → (Activity, Members, Settings), with system Back going one level up. Home's view model combines the circle document, the five most recent entries, entries changed since the member's last visit (two new Firestore queries per entry type), and the members list. All list-shaping logic (what is new, the "Since …" label, each row's text) lives in pure functions with unit tests; the screens only lay out PR 1's components.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (Material 3 1.3), Navigation Compose 2.8 (type-safe routes), Hilt, Firestore, JUnit 4 + Truth + MockK + Turbine, Robolectric 4.13 (offline, SDK 34) with Compose UI tests.

**Spec:** [`docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`](../specs/2026-11-30-redesign-direction-c-design.md), sections 5, 6.2 and 6.3, plus 4 (visual system) and 7 (wording). Components from PR 1: [`docs/Design_Tokens.md`](../../Design_Tokens.md) section 4. Visual reference: [`docs/design/mockups/direction-c.html`](../../design/mockups/direction-c.html) (the Home phone).

**Branch:** create `feat/redesign-home` from `main` after this plan's branch merges (or from `docs/redesign-pr2-plan`). PR 2 targets `main`.

## Global Constraints

- Everything in the PR 1 plan's Global Constraints still holds: Min SDK 26, target 36; strings in `strings.xml` (Invariant 6, `scripts/check_hardcoded_strings.py` passes); colours only from `MaterialTheme.colorScheme` or `FundCircleTheme.colors` (Invariant 7); touch targets ≥ 40dp, 48dp for primary actions; sentence case; no emoji; tabular figures; `./scripts/verify.sh` passes at the end of every task.
- Invariant 2 as clarified in PR 1: Home's balance and totals come from the circle document only. Lists for display (recent entries, changed-since entries, the members line) are allowed and are never summed.
- No changes to `firestore.rules` or `firestore.indexes.json`: the new queries filter and order on one field each, which Firestore indexes automatically, and the entry read rule does not depend on query shape.
- No data written to Firestore by this PR. The last-visit time is stored only on the device.
- Rebuilt screens use only PR 1 components and `FundCircleType` styles; no `TabularNum*`, `SectionHeaderStyle`, `BadgeTextStyle`, `AtomicBadges`, `Card` or `BorderStroke` in `screens/dashboard` or `screens/hub`.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **First visit ever, or after reinstalling:** nothing is marked new, Home shows one panel labelled "Recent", and the visit is stored when the member leaves Home. Pinned by `build_withoutLastVisit_marksNothingNew` (Task 4) and `firstOpen_storesVisitOnLeave` (Task 6).
2. **An old entry reversed since the last visit:** it appears under "Since …" even though it is not among the five most recent, and it does not also appear under "Earlier". Pinned by `build_reversalOfOldEntry_isNew` and `build_newEntriesNeverRepeatInEarlier` (Task 4).
3. **More than ten changes since the last visit:** ten show, the panel ends with "See all in Activity", and none of the hidden ones leak into "Earlier". Pinned by `build_moreThanTen_capsAndFlagsMore` (Task 4).
4. **Leaving Home for Members or Activity and coming back:** the same entries are still marked new; they stop being new only on the next fresh open. Pinned by `returningToHome_keepsTheSameNewEntries` (Task 6).
5. **Back from Home goes to Your circles; Back from Your circles leaves the app; no tab bar remains anywhere.** Pinned by the `CircleBackStackTest` cases in Task 5 and checked on the phone in Task 9.

---

### Task 1: Entry fields Home needs

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/domain/model/TransactionItem.kt`, `app/src/main/java/com/fundcircle/app/data/dto/DepositDto.kt`, `app/src/main/java/com/fundcircle/app/data/dto/ExpenseDto.kt`
- Test: `app/src/test/java/com/fundcircle/app/data/mapper/TransactionDtoMapperTest.kt`

**Interfaces:**
- Produces: `TransactionItem` gains `memberEmail: String? = null` (deposits only), `paidBy: String? = null` (expenses only, null when blank), `createdAt: Long = 0L` (when the entry was saved), `voidedAt: Long? = null` (set only when `isVoid`).

- [ ] **Step 1: Write the failing mapper tests**

```kotlin
@Test fun deposit_toTransactionItem_carriesMemberEmailAndTimes()
    // DepositDto(memberEmail = "nasrin@example.com", createdAt = 1_000L, isVoid = true, voidedAt = 2_000L, voidReason = "Dup", ...)
    // -> memberEmail == "nasrin@example.com", createdAt == 1_000L, voidedAt == 2_000L, paidBy == null
@Test fun deposit_notReversed_hasNoVoidedAt()      // isVoid = false, voidedAt = 2_000L (stray) -> voidedAt == null
@Test fun expense_toTransactionItem_carriesPaidByAndTimes()   // paidBy = "Rahim" -> "Rahim"; createdAt, voidedAt as above; memberEmail == null
@Test fun expense_blankPaidBy_isNull()             // paidBy = "  " -> null
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*TransactionDtoMapperTest'`
Expected: FAIL, unresolved references `memberEmail`, `paidBy`, `createdAt`, `voidedAt` on `TransactionItem`.

- [ ] **Step 3: Add the fields and map them in both `toTransactionItem()` functions**

- [ ] **Step 4: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/domain/model/TransactionItem.kt app/src/main/java/com/fundcircle/app/data/dto app/src/test/java/com/fundcircle/app/data/mapper/TransactionDtoMapperTest.kt
git commit -m "Carry who paid, when an entry was saved and when it was reversed"
```

---

### Task 2: Entries changed since a time

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/data/datasource/remote/TransactionRemoteDataSource.kt`, `TransactionRemoteDataSourceImpl.kt`, `app/src/main/java/com/fundcircle/app/domain/repository/TransactionRepository.kt`, `app/src/main/java/com/fundcircle/app/data/repository/TransactionRepositoryImpl.kt`
- Create: `app/src/main/java/com/fundcircle/app/domain/usecase/ObserveEntriesChangedSinceUseCase.kt`
- Test: `app/src/test/java/com/fundcircle/app/data/repository/TransactionRepositoryImplTest.kt`, `app/src/test/java/com/fundcircle/app/domain/usecase/ObserveEntriesChangedSinceUseCaseTest.kt`

**Interfaces:**
- Consumes: `TransactionItem.createdAt`, `voidedAt` (Task 1).
- Produces:
  - Data source: `fun observeDepositsChangedSince(fundId: String, field: String, since: Long, limit: Int): Flow<List<DepositDto>>` and the same for expenses, where `field` is `"createdAt"` or `"voidedAt"`. Query: `whereGreaterThan(field, since).orderBy(field, DESCENDING).limit(limit)`, with `MetadataChanges.INCLUDE` and `isPendingSync` set exactly as the existing recent-entry listeners do.
  - Repository: `fun observeEntriesChangedSince(fundId: String, since: Long, limit: Int): Flow<List<TransactionItem>>`. It combines the four queries, drops duplicates by `id` (an entry created and reversed since `since` comes back twice), sorts by `changedAt = max(createdAt, voidedAt ?: 0)` descending, then by `id`, and keeps `limit`.
  - Use case: `class ObserveEntriesChangedSinceUseCase { operator fun invoke(fundId: String, since: Long, limit: Int): Flow<List<TransactionItem>> }`.

- [ ] **Step 1: Write the failing repository tests** (fake data source with MockK, as the existing repository tests do)

```kotlin
@Test fun changedSince_mergesCreatedAndReversed_withoutDuplicates()
    // deposit d1 returned by both the createdAt and the voidedAt query -> appears once
@Test fun changedSince_sortsByLatestChange()
    // d1 created 100 reversed 900; e1 created 500 -> order [d1, e1]
@Test fun changedSince_keepsLimit()               // 4 queries return 15 distinct entries, limit 11 -> 11
@Test fun changedSince_queriesEachFieldWithSince()
    // verify observeDepositsChangedSince(fundId, "createdAt", 1_000L, limit) and (..., "voidedAt", ...), same for expenses
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*TransactionRepositoryImplTest'`
Expected: FAIL, unresolved reference `observeEntriesChangedSince`.

- [ ] **Step 3: Implement the data-source queries, the repository method and the use case**

Map failures with the existing `toDomainError()` and run on the existing `ioDispatcher`, like `observeRecentTransactions`.

- [ ] **Step 4: Write and run the use-case test**

`ObserveEntriesChangedSinceUseCaseTest.delegatesToRepository`: the use case returns the repository's flow for the same arguments.
Run: `./gradlew :app:testDebugUnitTest --tests '*TransactionRepositoryImplTest' --tests '*ObserveEntriesChangedSinceUseCaseTest'`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/data app/src/main/java/com/fundcircle/app/domain app/src/test/java/com/fundcircle/app/data/repository app/src/test/java/com/fundcircle/app/domain/usecase
git commit -m "Observe entries saved or reversed since a given time"
```

---

### Task 3: Remember each member's last visit, on the device

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/domain/repository/LastVisitRepository.kt`, `app/src/main/java/com/fundcircle/app/data/repository/LastVisitRepositoryImpl.kt`
- Modify: the Hilt module that binds repositories (`data/di/` or wherever `TransactionRepository` is bound; follow its pattern)
- Test: `app/src/test/java/com/fundcircle/app/data/repository/LastVisitRepositoryImplTest.kt`

**Interfaces:**
- Produces:
  - `interface LastVisitRepository { fun lastVisit(fundId: String, userId: String): Long?; fun markVisited(fundId: String, userId: String, at: Long) }`
  - `class LastVisitRepositoryImpl @Inject constructor(@AppPreferences prefs: SharedPreferences) : LastVisitRepository`, storing a `Long` under the key `"last_visit_<userId>_<fundId>"`. Plain app preferences are fine: a timestamp is not sensitive.

- [ ] **Step 1: Write the failing tests** (reuse the fake `SharedPreferences` pattern from `ThemePreferenceManagerTest`, extended with `putLong`/`getLong`)

```kotlin
@Test fun lastVisit_isNull_beforeAnyVisit()
@Test fun markVisited_isReadBack_acrossInstances()       // markVisited("f1", "u1", 5_000L); new instance -> 5_000L
@Test fun visits_areSeparatePerCircleAndPerUser()         // ("f1","u1") and ("f2","u1") and ("f1","u2") do not overwrite each other
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*LastVisitRepositoryImplTest'`
Expected: FAIL, unresolved reference `LastVisitRepositoryImpl`.

- [ ] **Step 3: Implement the interface, the class and the binding**

- [ ] **Step 4: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/domain/repository/LastVisitRepository.kt app/src/main/java/com/fundcircle/app/data app/src/test/java/com/fundcircle/app/data/repository/LastVisitRepositoryImplTest.kt
git commit -m "Remember when each member last opened each circle"
```

---

### Task 4: Home's list logic and row text

**Files:**
- Create in `app/src/main/java/com/fundcircle/app/presentation/screens/dashboard/`: `HomeEntries.kt`, `SinceLabel.kt`, `MembersLine.kt`
- Create: `app/src/main/java/com/fundcircle/app/presentation/common/EntryRowContent.kt` (reused by Activity in PR 3)
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/dashboard/HomeEntriesTest.kt`, `SinceLabelTest.kt`, `MembersLineTest.kt`, `app/src/test/java/com/fundcircle/app/presentation/common/EntryRowContentTest.kt`

**Interfaces:**
- Consumes: `TransactionItem` (Task 1); `MoneyText`, `MoneyDirection`, `RelativeDate` (PR 1); `RowLeading` (PR 1).
- Produces:
  - `data class HomeEntries(val sinceLastVisit: List<TransactionItem>, val hasMoreSinceLastVisit: Boolean, val earlier: List<TransactionItem>)` and `object HomeEntriesBuilder { const val MAX_NEW = 10; fun build(recent: List<TransactionItem>, changed: List<TransactionItem>, lastVisit: Long?): HomeEntries }`
  - `object SinceLabel { fun format(lastVisit: Long, now: Long, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.getDefault()): UiText }`
  - `data class MembersLineContent(val initials: List<String>, val count: Int)` and `object MembersLine { fun build(members: List<CircleMember>, selfEmail: String?): MembersLineContent }`
  - `sealed interface EntryDetail { data class Method(val date: UiText, val method: PaymentMethod); data class PaidBy(val date: UiText, val paidBy: String); data class Reversed(val reason: String?) }`
  - `data class EntryRowContent(val title: UiText, val detail: EntryDetail, val amount: String, val direction: MoneyDirection, val leading: RowLeading, val isReversed: Boolean, val isPendingSync: Boolean)`
  - `fun TransactionItem.toEntryRowContent(currency: Currency, selfEmail: String?, now: Long, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.getDefault()): EntryRowContent`
  - `@Composable fun EntryDetail.asText(): String` (resolves the strings below; lives next to `EntryRowContent`)

Rules each function implements (from spec 6.3):
- `HomeEntriesBuilder.build`: with `lastVisit == null` nothing is new and `earlier = recent`. Otherwise an entry is new when `createdAt > lastVisit` or `voidedAt > lastVisit`; new entries sort by latest change, newest first; at most `MAX_NEW` show and `hasMoreSinceLastVisit` says whether more exist; `earlier` is `recent` minus every new entry's `id` (shown or not).
- `SinceLabel.format`: same calendar day → "Since earlier today"; the day before → "Since yesterday"; 2 to 6 days before → "Since Thursday" (full weekday); 7 or more days → "Since 21 Nov", or "Since 21 Nov 2025" in another year.
- `MembersLine.build`: active members only; `count` is their number; `initials` are the first four by `joinedAt`, leaving out the signed-in member when anyone else exists (the mockup shows others' faces).
- `toEntryRowContent`: a deposit whose `memberEmail` equals `selfEmail` (ignoring case) has title "You" and `RowLeading.Person(initials, isSelf = true)`; other deposits use the member's name and their initials; expenses use their description and `RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade)`. The detail is `Reversed(reason)` when reversed, `PaidBy` for an expense with `paidBy`, else `Method`. The date is `RelativeDate.format(timestamp, now, …)`. The amount is `MoneyText.signed(amount, currency, In or Out)`.

New strings (exact copy):

| Name | Text |
|---|---|
| `entry_title_you` | You |
| `entry_detail_method` | %1$s, %2$s |
| `entry_detail_paid_by` | %1$s, paid by %2$s |
| `entry_detail_reversed` | Reversed: %1$s |
| `entry_method_cash` / `_bank_transfer` / `_mobile_banking` | cash / bank transfer / mobile banking |
| `home_since_today` | Since earlier today |
| `home_since_yesterday` | Since yesterday |
| `home_since_day` | Since %1$s |

`Reversed(reason = null)` shows the existing `entry_reversed` ("Reversed").

- [ ] **Step 1: Write the failing tests**

```kotlin
// HomeEntriesTest (lastVisit = 1_000)
@Test fun build_withoutLastVisit_marksNothingNew()            // lastVisit null -> sinceLastVisit empty, earlier == recent
@Test fun build_entryCreatedAfterVisit_isNew()
@Test fun build_reversalOfOldEntry_isNew()                     // createdAt 10, voidedAt 2_000, not in recent -> in sinceLastVisit
@Test fun build_newEntriesNeverRepeatInEarlier()               // an entry both recent and new appears only in sinceLastVisit
@Test fun build_moreThanTen_capsAndFlagsMore()                 // 12 new -> 10 shown, hasMore true, the other 2 absent from earlier
@Test fun build_sortsNewByLatestChange()

// SinceLabelTest (zone Asia/Dhaka, locale US, now = Mon 2026-11-30 10:00)
// same day -> home_since_today; Sun 29 -> home_since_yesterday; Thu 26 -> StringResource(home_since_day, "Thursday");
// Mon 23 -> StringResource(home_since_day, "23 Nov"); 2025-11-21 -> StringResource(home_since_day, "21 Nov 2025")

// MembersLineTest
@Test fun build_countsActiveMembersOnly()                      // 5 active + 1 LEFT -> count 5
@Test fun build_showsFourOthersFirst_byJoinDate()              // self + 5 others -> 4 others' initials, oldest first
@Test fun build_aloneInCircle_showsSelf()

// EntryRowContentTest (now 2026-11-30 10:00 Asia/Dhaka, BDT)
@Test fun ownDeposit_isYou_withSelfAvatar()                    // memberEmail "KA@x.com", selfEmail "ka@x.com"
@Test fun othersDeposit_usesNameAndInitials()
@Test fun expense_usesDescriptionAndIcon_andPaidBy()
@Test fun reversed_showsReason_andIsReversed()
@Test fun amounts_areSignedByDirection()                       // deposit "+৳5,000", expense "−৳8,500"
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*HomeEntriesTest' --tests '*SinceLabelTest' --tests '*MembersLineTest' --tests '*EntryRowContentTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 3: Implement the four files and add the strings**

`SinceLabel` passes the weekday or date to `home_since_day` as a `String` argument (`UiText.StringResource(R.string.home_since_day, "Thursday")`), formatted with `SimpleDateFormat("EEEE" / "d MMM" / "d MMM yyyy", locale)` in `zone`.

- [ ] **Step 4: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/presentation app/src/main/res/values/strings.xml app/src/test/java/com/fundcircle/app/presentation
git commit -m "Work out what is new on Home and how each entry reads"
```

---

### Task 5: Navigation without the tab bar

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/navigation/CircleNavigation.kt`, `FundCircleNavHost.kt`; `app/src/main/java/com/fundcircle/app/presentation/screens/ledger/LedgerScreen.kt` (temporary Reports action); `app/src/main/res/values/strings.xml`
- Delete: `presentation/navigation/CircleNavTab.kt`, `presentation/components/FundCircleNavigationBar.kt`, `app/src/test/java/com/fundcircle/app/presentation/navigation/CircleNavigationTest.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/navigation/CircleBackStackTest.kt`

**Interfaces:**
- Produces: `CircleNavigation` keeps `openRememberedCircle(navController, fundId)` and `returnToHub(navController)`; `openCircle(navController, fundId, builder)` becomes a plain navigate to `ScreenRoute.Dashboard` (no saved tab state to forget); `openCircleTab` is removed. Screens inside a circle are pushed with plain `navController.navigate(route)` and left with `popBackStack()`.
- Produces: `TransactionsLedgerRoute` gains `onNavigateToReports: (String) -> Unit = {}`, shown as a plain Material `IconButton` (the old screen's style) with `Icons.Outlined.IosShare` and content description `ledger_export_cd` "Export", next to search. It is removed in PR 3 when Export moves into Activity.

- [ ] **Step 1: Rewrite the back-stack tests for a stack without tabs (they fail)**

Remove the tab tests (`backFromATab_*`, `homeTab_*`, `withinOneCircle_*`, `afterSwitchFundCircle_tabsOpenForTheNewCircle`, `afterBackToTheHub_*`) and add:

```kotlin
@Test fun fromHome_membersThenBack_returnsHome_thenHub()
    // openRememberedCircle; navigate(MembersRoster(fundId)) -> stack [Hub, Dashboard, MembersRoster]; pop -> Dashboard; pop -> Hub
@Test fun fromHome_settingsThenSwitchCircle_leavesASingleHub()
@Test fun openingAnotherCircleFromTheHub_putsOnlyItsHomeAboveTheHub()
    // openRemembered(f1); pop to Hub; openCircle(f2) -> stack [Hub, Dashboard(f2)]
@Test fun circleNavigation_hasNoTabHelpers()
    // CircleNavigation::class.java.declaredMethods.none { it.name == "openCircleTab" } (Java reflection; kotlin-reflect is not on the classpath)
```

Run: `./gradlew :app:testDebugUnitTest --tests '*CircleBackStackTest'`
Expected: FAIL (`circleNavigation_hasNoTabHelpers` fails while `openCircleTab` exists).

- [ ] **Step 2: Remove the tab bar**

In `FundCircleNavHost`: drop every `bottomBar = { FundCircleNavigationBar(...) }`; Home's callbacks push routes with `navController.navigate(...)`; Settings' existing `onNavigateToHub` keeps `returnToHub`; the Ledger gets `onNavigateToReports`. Delete `CircleNavTab.kt`, `FundCircleNavigationBar.kt` and `CircleNavigationTest.kt` (it only tested `CircleNavTab`). Old screens keep their `bottomBar` parameter's default; they are rebuilt in PRs 3 to 5. They have no back arrow; system Back works (see the ruling at the end).

- [ ] **Step 3: Run the tests, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*CircleBackStackTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 4: Commit**

```bash
git add -A app/src/main/java/com/fundcircle/app/presentation app/src/main/res/values/strings.xml app/src/test/java/com/fundcircle/app/presentation/navigation
git commit -m "Replace the circle tab bar with a simple stack"
```

---

### Task 6: Home view model

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/dashboard/DashboardContract.kt`, `DashboardViewModel.kt`
- Create: `app/src/main/java/com/fundcircle/app/core/common/Clock.kt` and its Hilt binding (next to `DispatchersModule`)
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/dashboard/DashboardViewModelTest.kt`

**Interfaces:**
- Consumes: `ObserveCircleUseCase`, `ObserveRecentTransactionsUseCase` (existing), `ObserveEntriesChangedSinceUseCase` (Task 2), `ObserveCircleMembersUseCase` (existing), `LastVisitRepository` (Task 3), `HomeEntriesBuilder`, `MembersLine` (Task 4), `NetworkMonitor`, `AuthRepository`; a new `fun interface Clock { fun now(): Long }` in `core/common/Clock.kt`, bound in Hilt to `Clock { System.currentTimeMillis() }` (no time provider exists yet; tests pass a fixed `Clock`).
- Produces:
  - `DashboardUiState`: `isLoading`, `circle: FundCircle?`, `entries: HomeEntries`, `lastVisit: Long?`, `membersLine: MembersLineContent?`, `selfEmail: String?`, `isOffline`, `isAdmin`, `errorMessage: UiText?`; `val canAddEntries: Boolean get() = isAdmin && circle?.isLocked == false`.
  - `DashboardUiAction`: `Refresh`, `LeftHome`, `OpenEntry(txId: String, isExpense: Boolean)`, `AddEntry`, `OpenAllActivity`, `OpenMembers`, `OpenSettings`, `GoBack`, `DismissError`. `OpenNotifications`, `NavigateToReports` and the deposit/expense quick actions are removed.
  - `DashboardUiEffect`: `NavigateToActivity(fundId)`, `NavigateToEntry(fundId, txId, isExpense)`, `OpenAddEntry(fundId)`, `NavigateToMembers(fundId)`, `NavigateToSettings(fundId)`, `NavigateBack`, `ShowSnackbar(message)`.
- Behaviour: on init read `lastVisit = lastVisitRepository.lastVisit(fundId, uid)` once and keep it in state for the view model's life; observe changed-since entries only when `lastVisit != null`, with `limit = HomeEntriesBuilder.MAX_NEW + 1`; `LeftHome` calls `markVisited(fundId, uid, clock.now())` and does not change `state.lastVisit`.

- [ ] **Step 1: Update the tests to the new contract (they fail)**

Keep the existing admin, offline, error and empty cases, renamed to the new actions and effects, and add:

```kotlin
@Test fun firstOpen_showsNothingNew()                     // lastVisit null -> entries.sinceLastVisit empty; changed-since use case never called
@Test fun firstOpen_storesVisitOnLeave()                  // LeftHome -> markVisited(fundId, uid, clock.now())
@Test fun withLastVisit_marksChangedEntriesNew()          // lastVisit 1_000, changed-since returns an entry -> in sinceLastVisit
@Test fun returningToHome_keepsTheSameNewEntries()        // LeftHome then state.lastVisit unchanged and the entry still new
@Test fun canAddEntries_onlyForAdminOfUnlockedCircle()    // admin+unlocked true; admin+locked false; member false
@Test fun membersLine_comesFromActiveMembers()
@Test fun addEntry_emitsOpenAddEntry_onlyWhenAllowed()    // member or locked circle -> no effect
```

Run: `./gradlew :app:testDebugUnitTest --tests '*DashboardViewModelTest'`
Expected: FAIL, unresolved references to the new state, actions and effects.

- [ ] **Step 2: Implement the contract and the view model**

Combine circle, recent entries, changed-since entries (or `flowOf(emptyList())` without a last visit), members and the session; build `HomeEntries` and `MembersLineContent` inside the combine. Keep the existing error mapping.

- [ ] **Step 3: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/fundcircle/app app/src/test/java/com/fundcircle/app/presentation/screens/dashboard/DashboardViewModelTest.kt
git commit -m "Give Home what it needs to show what is new since the last visit"
```

---

### Task 7: Home screen

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/dashboard/DashboardScreen.kt`
- Modify: `FundCircleNavHost.kt` (Home's new callbacks), `app/src/main/res/values/strings.xml` (add Home strings; delete the `dashboard_*` strings nothing uses any more)
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/dashboard/DashboardScreenTest.kt`

**Interfaces:**
- Consumes: state and actions from Task 6; `EntryRowContent` (Task 4); PR 1 components `TopBar`, `RoundIconButton`, `HeroAmount`, `AvatarStack`, `PanelLabel`, `Panel`, `EntryRow`, `LinkRow`, `FloatingPrimaryButton`, `StatusLine`, `EmptyState`.
- Produces: `@Composable fun DashboardRoute(onNavigateToActivity: (String) -> Unit, onNavigateToEntry: (String, String, Boolean) -> Unit, onNavigateToMembers: (String) -> Unit, onNavigateToSettings: (String) -> Unit, onNavigateBack: () -> Unit, modifier: Modifier = Modifier, viewModel: DashboardViewModel = hiltViewModel())` and a stateless `DashboardScreen(state, onAction, modifier)`. The route shows the existing `RecordTransactionSheet` on `OpenAddEntry` (moved here from the nav host) and sends `LeftHome` from `LifecycleEventEffect(Lifecycle.Event.ON_STOP)`.

Layout, top to bottom (spec 6.3 and the mockup):
1. `TopBar`: back `RoundIconButton` (`home_back_cd` "Your circles"), title = circle name, more `RoundIconButton` with `Icons.Outlined.MoreHoriz` (`home_more_cd` "Circle settings").
2. `HeroAmount("Balance", symbol, amount, summary = "৳95,000 paid in, ৳8,500 spent")` from `recordedBalance`, `totalDeposits`, `totalExpenses`.
3. `StatusLine` under the hero when offline (`Icons.Outlined.CloudOff`, "Offline. Showing saved data.") and/or when locked (`Icons.Outlined.Lock`, "This circle is locked. No new entries.").
4. Members line: `AvatarStack` + "5 members" + chevron, the whole line one 48dp tappable row, centred → `OpenMembers`.
5. Entries: with new entries, `PanelLabel(SinceLabel)` + `Panel` of new `EntryRow`s (+ `LinkRow` "See all in Activity" when `hasMoreSinceLastVisit`), then `PanelLabel("Earlier")` + `Panel` of `earlier` rows + `LinkRow("All activity")`. Without new entries, one `PanelLabel("Recent")` + `Panel` of `earlier` + `LinkRow("All activity")`. Rows after the first in a panel get `showDivider = true`.
6. Empty circle (no entries at all): `EmptyState("No entries yet", message, actionLabel = "Add the first entry" for admins who can add)`.
7. `FloatingPrimaryButton("Add entry", Icons.Outlined.Add)` centred above the navigation-bar insets when `canAddEntries`; the list gets bottom padding so the last row clears it.
8. Error: `EmptyState(title, message = errorMessage, actionLabel = "Try again")` → `Refresh`.

New strings (exact copy): `home_back_cd` Your circles · `home_more_cd` Circle settings · `home_balance` Balance · `home_summary` %1$s paid in, %2$s spent · `home_members` (plurals) %d member / %d members · `home_earlier` Earlier · `home_recent` Recent · `home_all_activity` All activity · `home_see_all_new` See all in Activity · `home_add_entry` Add entry · `home_offline` Offline. Showing saved data. · `home_locked` This circle is locked. No new entries. · `home_empty_title` No entries yet · `home_empty_message_admin` Record the first deposit or expense. · `home_empty_message_member` Entries appear here once the admin adds them. · `home_empty_action` Add the first entry · `home_error_title` Could not load this circle · `home_retry` Try again.

- [ ] **Step 1: Write the failing screen tests** (Robolectric, native graphics, `w411dp-h891dp-xxhdpi`, stateless `DashboardScreen` with hand-built states)

```kotlin
@Test fun balanceAndSummary_comeFromTheCircle()           // "86,500" and "৳95,000 paid in, ৳8,500 spent"
@Test fun newEntries_appearUnderTheSinceLabel_thenEarlier()  // "Since Thursday" above "You"; "Earlier" above "Nasrin Akter"
@Test fun withoutNewEntries_showsOneRecentPanel()          // "Recent" shown, no "Since", no "Earlier"
@Test fun addEntry_showsForAdminOfUnlockedCircle_only()   // three states
@Test fun offlineAndLocked_showStatusLines()
@Test fun emptyCircle_showsEmptyState_withActionForAdmin()
@Test fun tappingMembersLine_sendsOpenMembers()           // and back -> GoBack, more -> OpenSettings, row -> OpenEntry
@Test fun noOldChrome()                                   // no node with text "LIVE", "RECORDED POOL BALANCE", "Record Transaction" or content description "Notifications"
```

Run: `./gradlew :app:testDebugUnitTest --tests '*DashboardScreenTest'`
Expected: FAIL, the old screen does not match.

- [ ] **Step 2: Rewrite the screen and wire the route in the nav host**

- [ ] **Step 3: Run the tests, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*DashboardScreenTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 4: Commit**

```bash
git add -A app/src/main app/src/test/java/com/fundcircle/app/presentation/screens/dashboard
git commit -m "Rebuild Home: the balance first, then what is new, then earlier entries"
```

---

### Task 8: Your circles

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/hub/CircleHubContract.kt`, `CircleHubViewModel.kt`
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/hub/CircleHubScreen.kt`
- Modify: `FundCircleNavHost.kt` (Hub opens circles with `CircleNavigation.openCircle`), `app/src/main/res/values/strings.xml` (add; delete unused `hub_*` strings)
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/hub/CircleHubViewModelTest.kt`, `CircleHubScreenTest.kt`

**Interfaces:**
- Produces:
  - `data class CircleListItem(val id: String, val name: String, val memberCount: Int, val isManagedByMe: Boolean, val isLocked: Boolean, val balance: String)`.
  - `CircleHubUiState`: `circles: List<CircleListItem>` (managed first, then joined, each by name), `accountEmail: String?`, `showAccountSheet: Boolean`, plus the existing loading, offline, error, sign-out fields; `canCreateMoreCircles` unchanged (`totalCircleCount < 5`).
  - `CircleHubUiAction` adds `OpenAccount` and `DismissAccount`; `SignOutClicked` now comes from the account sheet.
- Layout (spec 6.2): `TopBar(title = "Your circles", actions = account Avatar 40dp tappable → OpenAccount)`; one `Panel` with one row per circle: name (`rowTitle`), detail "5 members", "5 members, you manage it", "…, locked" (`rowDetail`), balance on the right in Ink (`rowAmount`); the panel ends with `LinkRow("New circle")` when `canCreateMoreCircles`, else a line under the panel "You can be in up to five circles."; empty state "No circles yet" with a "New circle" button; the account `ModalBottomSheet` (shape `DesignTokens.SheetShape`) shows the email and a Danger `LinkRow("Sign out")` → existing sign-out confirmation dialog.

New strings (exact copy): `hub_title` Your circles · `hub_account_cd` Account · `hub_circle_members` (plurals) %d member / %d members · `hub_circle_managed` %1$s, you manage it · `hub_circle_locked` %1$s, locked · `hub_new_circle` New circle · `hub_limit_line` You can be in up to five circles. · `hub_empty_title` No circles yet · `hub_empty_message` Create a circle, or ask a circle's admin to add you. · `hub_sign_out` Sign out (keep the existing confirmation dialog strings).

- [ ] **Step 1: Update and add the failing tests**

```kotlin
// CircleHubViewModelTest
@Test fun circles_areOneList_managedFirst_thenByName()
@Test fun circleItem_carriesCountRoleLockAndBalance()      // "৳250,009"
@Test fun openAccount_showsSheet_dismissHidesIt()
// CircleHubScreenTest (native graphics)
@Test fun row_detailSaysManagedAndLocked()                  // "1 member, you manage it", "2 members, locked"
@Test fun newCircle_hiddenAtFive_withLimitLine()
@Test fun emptyList_showsEmptyState()
@Test fun accountSheet_signOut_asksForConfirmation()
@Test fun noOldChrome()                                     // no "ADMIN", "STAKEHOLDER", "LIVE", "CIRCLES I MANAGE"
```

Run: `./gradlew :app:testDebugUnitTest --tests '*CircleHubViewModelTest' --tests '*CircleHubScreenTest'`
Expected: FAIL.

- [ ] **Step 2: Implement the contract, view model and screen; wire the nav host**

- [ ] **Step 3: Run the tests, then the gate**

Same command, then `./scripts/verify.sh`. Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 4: Commit**

```bash
git add -A app/src/main app/src/test/java/com/fundcircle/app/presentation/screens/hub
git commit -m "Rebuild Your circles as one list with an account sheet"
```

---

### Task 9: Screenshots, phone check, PR

**Files:**
- Create: `app/src/test/java/com/fundcircle/app/presentation/screens/HomeScreenshotTest.kt` (Home with new entries, Home empty for an admin, Your circles; light and dark)

- [ ] **Step 1: Record and review the screenshots**

Run: `./gradlew :app:recordRoborazziDebug --tests '*HomeScreenshotTest'`
Expected: images in `app/build/outputs/roborazzi/`. Compare with the mockup's Home phone; fix and re-test any component or screen that differs.

- [ ] **Step 2: Release build**

Run: `./gradlew :app:assembleRelease`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Walk it on a phone in light and dark**

Install with `./gradlew :app:installDebug`. Check: cold start into the remembered circle; Back → Your circles → Back leaves the app; Members, Activity and Settings open from Home and Back returns to Home; no tab bar anywhere; Add entry shows only for the admin and saves a deposit that appears at once; record an entry from a second device or account, reopen the circle, and see it under "Since …"; reverse an old entry and see it there too; offline line in airplane mode; Your circles row text, New circle link, and the account sheet's Sign out (Cancel only).

- [ ] **Step 4: Open the PR**

Push `feat/redesign-home` and open a PR to `main` following `.github/pull_request_template.md`, listing what is temporary (old screens without a back arrow; Reports reached from the old Ledger's Export icon until PR 3).

---

## Rulings made while planning

- **Old screens get no back arrow in this PR.** Members, Activity, Reports and Settings never had one (they were tabs). System Back works and they are rebuilt in PRs 3 to 5 with `TopBar`. Cost if wrong: people who don't use the Back gesture or button have no visible way back for a few weeks.
- **Reports stays reachable through a temporary Export icon on the old Ledger.** Home has no Reports link in the spec, and the Export sheet arrives with Activity in PR 3. Cost if wrong: one icon removed again in PR 3.
- **"Since earlier today"** is used when the last visit was earlier the same day; the spec only names yesterday, weekdays and dates. Cost if wrong: one string.
- **The members line leaves the signed-in member out of the avatars** when anyone else is in the circle, matching the mockup; the count includes them. Cost if wrong: one filter.
- **An entry the admin records from Home's own sheet counts as new** (it was saved after the last visit was read). Deposits store no recorder, so they can't be told apart. Cost if wrong: an admin sees their own fresh entry under "Since …" until they next reopen the circle.
- **The comparison uses each device's own clock** (`createdAt` and `voidedAt` are client times, as today). A device whose clock is far off can mark entries new too early or too late. Cost if wrong: an entry is occasionally highlighted once more or once less.
