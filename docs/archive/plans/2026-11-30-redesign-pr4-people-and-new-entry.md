# Redesign PR 4: New entry, Members, Member and Add member — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild New entry, Members, Member and Add member in direction C, so every screen a member reaches from Home is in the new design except Settings and My details (PR 5).

**Architecture:** Every screen keeps its route and view model (`RecordTransactionViewModel`, `MembersRosterViewModel`, `MemberDetailViewModel`; `AddStakeholderViewModel` is renamed `AddMemberViewModel`). What each screen shows is built by a pure function with plain unit tests (`MembersList`, `MemberPage`, `MemberNames`); screens only lay out PR 1 components and get Robolectric Compose tests. New entry's member, method and category pickers are pages inside the sheet, the way Export's month picker is. Three pieces that more than one screen needs move into `presentation/components`: `CheckRow`, `SearchField` and `ConfirmDialog`.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (Material 3 1.3; `ModalBottomSheet` runs in its own window), Navigation Compose 2.8 (type-safe routes), Hilt, Firestore, JUnit 4 + Truth + MockK + Turbine, Robolectric 4.13 (offline, SDK 34) with Compose UI tests and Roborazzi.

**Spec:** [`docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`](../specs/2026-11-30-redesign-direction-c-design.md), sections 6.7 to 6.10 and 6.14, plus 4 (visual system), 5 (navigation) and 7 (wording). Components from PR 1: [`docs/Design_Tokens.md`](../../Design_Tokens.md) section 4. Visual reference: [`docs/design/mockups/direction-c.html`](../../design/mockups/direction-c.html) (the New entry phone).

**Branch:** `feat/redesign-members` from `main`. PR 4 targets `main`.

## Global Constraints

- Everything in the PR 1 to PR 3 plans' Global Constraints still holds: Min SDK 26, target 36; strings in `strings.xml` (Invariant 6, `scripts/check_hardcoded_strings.py` passes); view models emit `UiText`; colours only from `MaterialTheme.colorScheme` or `FundCircleTheme.colors` (Invariant 7); touch targets ≥ 40dp, 48dp for primary actions; `Modifier.animateItem()` on every lazy item; sentence case; no emoji; `./scripts/verify.sh` passes at the end of every task.
- Invariant 1: the amount stays whole digits only (`AmountInput.accept`), saved as `Long ≥ 1`. Invariant 2: member totals on Members and Member come from `CircleMember.totalContributed` and `depositCount`, never from adding up deposits; the Member deposit list is display only.
- Writes are unchanged: `RecordDepositUseCase`, `RecordExpenseUseCase`, `AddMemberUseCase`, `ToggleMemberStatusUseCase`. The one change in what gets written is that a new deposit's `memberName` is the member's plain name, without " (FC-001)" (Task 1 ruling). No changes to `firestore.rules`, `firestore.indexes.json` or any DTO field.
- Today's validation rules stay: date not in the future; expense "What for" 3 to 250 characters after trimming; note 250, paid by 100; member name 2 to 100 characters; phone 11 digits; email pattern as today.
- National ID stays masked until "Show" (admin only), as today.
- Rebuilt screens use only PR 1 components, the three moved in Task 2 and `FundCircleType` styles: no `Card`, `OutlinedTextField`, `ExposedDropdownMenuBox`, `SegmentedControl`, `AtomicBadges`, `BorderStroke`, `TabularNum*` or emoji helpers in `screens/transaction` or `screens/members`.
- Wording (spec 7): "New entry", "Money in", "Money out", "Save deposit", "Save expense", "Members", "Member", "Add member", "Admin", "Invited", "No longer active". Required fields carry no asterisk; optional ones show "Optional". Errors appear only after a save is attempted.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **Switching Money in and Money out on New entry:** the amount and date stay; errors from the other side disappear; "What for" typed before switching to Money in and back is still there. Pinned by `selectMode_keepsAmountDateAndText_clearsErrors` (Task 3).
2. **Tapping Save twice, or swiping the sheet away while it saves:** one write, and the sheet stays until the save returns. Pinned by `submit_twice_writesOnce` (Task 3) and `sheet_staysOpenWhileSaving` (Task 4).
3. **Members in every state:** a member with no deposits reads "No deposits yet", a pending one reads "Invited" in the first panel, inactive and left members sit under "No longer active", and the signed-in member reads "You". Pinned by `build_zeroDeposits_saysNoDepositsYet`, `build_pending_isInvited_inFirstPanel`, `build_inactiveAndLeft_goToSecondPanel`, `build_self_isYou` (Task 5).
4. **Status actions offered to the wrong person:** none for yourself, none for the circle's admin, none in a locked circle, none for a member who is not the admin viewing; and a plain member never loads anyone's National ID. Pinned by `actions_noneForSelf`, `actions_noneForCircleAdmin`, `actions_noneWhenLocked`, `actions_noneForMembers`, `kyc_notLoadedForMembers` (Task 8).
5. **Names saved before this PR:** "Kawsar Ahmed (FC-001)" shows as "Kawsar Ahmed" everywhere it is displayed, while a real name with brackets such as "Rahim (Dhaka)" is kept whole, and the CSV keeps what is stored. Pinned by `display_dropsMemberIdSuffix`, `display_keepsOtherBrackets` (Task 1).

---

### Task 1: Plain member names

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/domain/model/MemberNames.kt`
- Modify: `app/src/main/java/com/fundcircle/app/domain/model/TransactionItemMapping.kt`, `app/src/main/java/com/fundcircle/app/presentation/screens/detail/EntryFacts.kt`, `app/src/main/java/com/fundcircle/app/data/dto/DepositDto.kt` (`DepositDto.toTransactionItem`)
- Test: `app/src/test/java/com/fundcircle/app/domain/model/MemberNamesTest.kt`, extend `TransactionItemMappingTest`, `EntryFactsTest`, `TransactionDtoMapperTest`

**Interfaces:**
- Produces: `object MemberNames { fun display(stored: String): String }`. It removes one trailing ` (XX-123)` (regex `\s*\([A-Z]{2,}-\d+\)$`) and trims. Nothing else changes.
- `Deposit.toTransactionItem()` and `DepositDto.toTransactionItem()` set `title = MemberNames.display(memberName)`. `EntryFacts` uses it for From and the summary when it falls back to the stored name.
- `LedgerCsvGenerator` is not touched: exports keep the stored name.

Ruling carried into Task 3: New entry writes `member.name.ifBlank { member.email }` with no ID suffix. The CSV's Member ID column already comes from the members list.

- [ ] **Step 1: Write the failing tests**

```kotlin
// MemberNamesTest
@Test fun display_dropsMemberIdSuffix()     // "Kawsar Ahmed (FC-001)" -> "Kawsar Ahmed"
@Test fun display_keepsOtherBrackets()      // "Rahim (Dhaka)" -> "Rahim (Dhaka)"; "Rahim (FC)" unchanged
@Test fun display_plainNameUnchanged()      // "Nasrin Akter" -> "Nasrin Akter"
// TransactionItemMappingTest
@Test fun deposit_titleDropsMemberIdSuffix()
// TransactionDtoMapperTest
@Test fun depositDto_toTransactionItem_titleDropsMemberIdSuffix()
// EntryFactsTest
@Test fun facts_fromDropsMemberIdSuffix()   // deposit memberName "Nasrin Akter (FC-004)", no member match -> From "Nasrin Akter", summary "Deposit from Nasrin Akter"
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MemberNamesTest' --tests '*TransactionItemMappingTest' --tests '*EntryFactsTest' --tests '*TransactionDtoMapperTest'`
Expected: FAIL, unresolved reference `MemberNames`.

- [ ] **Step 3: Write `MemberNames.display` and use it in the three places above**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Show member names without the member number"`

---

### Task 2: Shared pieces: CheckRow, SearchField, ConfirmDialog

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/Rows.kt` (add `CheckRow`), `.../screens/ledger/ExportSheet.kt` (use it, delete its private copy), `.../screens/ledger/LedgerScreen.kt` (use `SearchField`, delete its private `SearchBar`), `.../screens/hub/CircleHubScreen.kt` (`SignOutConfirmDialog` becomes a `ConfirmDialog` call)
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/SearchField.kt`, `.../components/ConfirmDialog.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/SharedRowsTest.kt`; `ActivityScreenTest`, `ActivitySheetsTest`, `ActivitySearchBackTest`, `CircleHubScreenTest` must keep passing unchanged

**Interfaces:**

```kotlin
/** A choice in a list of choices: text, and a check when selected. Role.RadioButton, selected state. */
@Composable fun CheckRow(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, showDivider: Boolean = false)

/** The search pill with Cancel, as Activity has it: Search IME action hides the keyboard; it asks for focus when shown. */
@Composable fun SearchField(query: String, onQueryChange: (String) -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier, placeholder: String = stringResource(R.string.activity_search_placeholder))

/** Spec 6.14: a question, one sentence, a plain Cancel and an action named for what it does. */
@Composable fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDanger: Boolean = false,
    isBusy: Boolean = false            // both buttons disabled, outside taps ignored
)
```

Move the code as it is, without changing what it does. `ConfirmDialog`'s Cancel uses a new string `common_cancel` ("Cancel"). Delete `hub_sign_out_dialog_cancel` if nothing else uses it.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun checkRow_selected_isSelectedRadio()        // assertIsSelected; role RadioButton
@Test fun checkRow_click_callsOnClick()
@Test fun confirmDialog_showsTitleMessageAndBothButtons()
@Test fun confirmDialog_busy_disablesBothButtons()
@Test fun searchField_cancel_callsOnCancel()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*SharedRowsTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 3: Move the three pieces into `components` and update their three callers**

- [ ] **Step 4: Run the new tests and the callers' tests**

Run: `./gradlew :app:testDebugUnitTest --tests '*SharedRowsTest' --tests '*Activity*' --tests '*CircleHub*'`
Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Share CheckRow, SearchField and ConfirmDialog"`

---

### Task 3: New entry view model

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/transaction/RecordTransactionViewModel.kt`, `.../RecordTransactionContract.kt`, `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/transaction/RecordTransactionViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1's ruling that a new deposit stores the plain name.
- Produces (state, unchanged names unless listed): `RecordTransactionUiState` keeps every field. New getters: `val amount: Long?` (`AmountInput.toAmount(amountInput)`), `val saveLabel: Int` (`R.string.new_entry_save_deposit` or `R.string.new_entry_save_expense`).
- Produces (behaviour):
  - `UpdateAmount` goes through `AmountInput.accept(previous, raw)` (same rule as `AmountField`), keeping the 15-digit cap.
  - `UpdateDate` clears `dateError` and sets no error. A future date is caught on Submit (the picker also refuses it).
  - Every edit clears its own row's error. `SelectMode` keeps `amountInput`, `dateEpochMs`, `description`, `note`, `paidBy`, `selectedMember` and `category`, and clears all errors.
  - The deposit is written with `memberName = member.name.ifBlank { member.email }` (no ID suffix).
  - The saved message goes out as before through `ShowSnackbar`, then `TransactionSaved`.
- Strings (new; delete the old ones once nothing uses them):

| Name | Text |
|---|---|
| `new_entry_error_amount` | Enter an amount of 1 or more |
| `new_entry_error_future_date` | Pick today or an earlier date |
| `new_entry_error_member` | Choose who paid |
| `new_entry_error_what_for_short` | Write at least 3 characters |
| `new_entry_error_what_for_long` | Keep it under 250 characters |
| `new_entry_error_save` | Could not save. Check your connection and try again. |
| `new_entry_saved_deposit` | Deposit saved. |
| `new_entry_saved_expense` | Expense saved. |
| `new_entry_saved_pending` | Saved. Waiting to sync. |

  Errors map as: `CircleLocked` → `home_locked`; `Authorization` → `error_not_authorized`; the validation errors → the rows above; `Network` and anything else → `new_entry_error_save`. Never a raw exception message.

- [ ] **Step 1: Write the failing tests (and update the ones whose strings change)**

```kotlin
@Test fun selectMode_keepsAmountDateAndText_clearsErrors()   // amount "5000", date yesterday, description "Survey fee", amountError set -> SelectMode(DEPOSIT) then (EXPENSE): all kept, every error null
@Test fun updateDate_future_setsNoErrorUntilSave()           // UpdateDate(tomorrow) -> dateError null; Submit -> dateError new_entry_error_future_date
@Test fun submit_emptyAmount_showsAmountError()              // new_entry_error_amount; no write
@Test fun submit_shortWhatFor_showsWhatForError()            // "ab" -> new_entry_error_what_for_short
@Test fun submit_twice_writesOnce()                          // second Submit while isSubmitting -> RecordDepositUseCase called once
@Test fun deposit_isSavedWithPlainName()                     // member name "Nasrin Akter", memberId "FC-004" -> Deposit.memberName == "Nasrin Akter"
@Test fun saved_pending_saysWaitingToSync()                  // WriteStatus.PENDING_SYNC -> ShowSnackbar(new_entry_saved_pending)
@Test fun failure_network_saysCouldNotSave()                 // FundCircleError.Network -> generalError new_entry_error_save
@Test fun failure_unknown_neverShowsRawMessage()             // RuntimeException("boom") -> new_entry_error_save
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*RecordTransactionViewModelTest'`
Expected: FAIL on the new expectations (old strings, the ID suffix, the immediate date error).

- [ ] **Step 3: Change the view model and strings as listed**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "New entry view model: new wording, errors only after save, plain member name"`

---

### Task 4: The New entry sheet

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/transaction/RecordTransactionSheet.kt`
- Modify: `.../screens/dashboard/DashboardScreen.kt` and `.../screens/ledger/LedgerScreen.kt` (pass `onSaved` to their snackbar hosts), `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/transaction/NewEntrySheetTest.kt`

**Interfaces:**
- Consumes: Task 2's `CheckRow`; Task 3's state and actions; `AmountField`, `ChipRow(centered = true)`, `FieldRow`, `FieldInputRow`, `Panel`, `PrimaryButton`, `SheetBar`, `TopBarTextAction`.
- Produces:

```kotlin
@Composable fun RecordTransactionSheet(
    fundId: String,
    onDismiss: () -> Unit,
    onSaved: (UiText) -> Unit,            // the host shows it in its snackbar; replaces the Toast fallback
    modifier: Modifier = Modifier,
    initialMode: RecordTransactionMode = RecordTransactionMode.DEPOSIT,
    viewModel: RecordTransactionViewModel = hiltViewModel()
)

internal enum class NewEntryPage { FORM, FROM, METHOD, CATEGORY }

/** Stateless; [page] is the sheet's own rememberSaveable state. */
@Composable internal fun NewEntryContent(state: RecordTransactionUiState, page: NewEntryPage, onPage: (NewEntryPage) -> Unit, onAction: (RecordTransactionUiAction) -> Unit, onCancel: () -> Unit)
```

Layout of the form page, top to bottom:
1. `SheetBar`: "Cancel" on the left (`new_entry_cancel`), title "New entry".
2. Centred chips "Money in", "Money out".
3. `AmountField`. It gets focus when the sheet opens, so the number keyboard comes up (`KeyboardType.Number`).
4. One panel:
   - **Money in:** From (member name or placeholder, chevron → FROM page), Date (`RelativeDate`, chevron → `DatePickerDialog` with future days not selectable), Method (chevron → METHOD page), Note (`FieldInputRow`, placeholder "Optional").
   - **Money out:** What for (`FieldInputRow`), Category (chevron → CATEGORY page), Date, Method, Paid by (`FieldInputRow`, placeholder "Optional").
   - Each row's error string, when set, replaces its value in Danger (the `error` parameter).
5. `generalError` in Danger under the panel, with a polite live region.
6. `PrimaryButton(stringResource(state.saveLabel))`, disabled while `isSubmitting`.

The picker pages have a `SheetBar` with a back arrow and the page title ("From", "Method", "Category"), then one panel of `CheckRow`s. Choosing one sends the action and returns to FORM. Opening a page hides the keyboard. System Back on a page returns to FORM (`BackHandler`). The sheet cannot be dismissed while `isSubmitting` (`confirmValueChange`, and `onDismissRequest` ignored), as Export does.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun moneyIn_showsFromDateMethodNote()                   // labels in this order; Note shows "Optional"; no "*" anywhere
@Test fun moneyOut_showsWhatForCategoryDateMethodPaidBy()
@Test fun saveButton_saysSaveDepositOrSaveExpense()
@Test fun errors_showInTheirRows()                            // state.amountError and memberError set -> both texts shown
@Test fun fromPage_choosingAMember_sendsSelectMember_andReturns()
@Test fun methodPage_choosingBankTransfer_sendsSelectPaymentMethod_andReturns()
@Test fun categoryPage_showsAllEightCategories()
@Test fun back_onAPage_returnsToTheForm()                     // createAndroidComposeRule<ComponentActivity>
@Test fun sheet_staysOpenWhileSaving()                        // isSubmitting -> Save disabled; Cancel disabled; dismiss request ignored
@Test fun generalError_showsUnderThePanel()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*NewEntrySheetTest'`
Expected: FAIL, unresolved `NewEntryContent`.

- [ ] **Step 3: Rewrite the sheet; pass `onSaved` from Home and Activity to their snackbar hosts; delete the emoji category icons, `SegmentedControl` use and unused strings**

- [ ] **Step 4: Run it and the callers' tests**

Run: `./gradlew :app:testDebugUnitTest --tests '*NewEntrySheetTest' --tests '*Dashboard*' --tests '*Activity*'`
Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild New entry as in the mockup"`

---

### Task 5: The Members list

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/members/MembersList.kt`
- Modify: `.../screens/members/MembersRosterContract.kt`, `.../MembersRosterViewModel.kt`, `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/members/MembersListTest.kt`, `MembersRosterViewModelTest.kt`

**Interfaces:**

```kotlin
sealed interface MemberLine {
    data class Totals(val amount: Long, val deposits: Long) : MemberLine   // "৳25,000 paid in, 3 deposits"
    data object NoDeposits : MemberLine                                     // "No deposits yet"
    data object Invited : MemberLine                                        // "Invited"
}

data class MemberRowContent(
    val userId: String,
    val name: UiText,          // "You" for the signed-in member, else MemberNames.display(name.ifBlank { email })
    val initials: String,
    val line: MemberLine,
    val isSelf: Boolean,
    val isAdmin: Boolean       // role ADMIN or userId == circle.adminId
)

data class MembersContent(val active: List<MemberRowContent>, val noLongerActive: List<MemberRowContent>)

object MembersList {
    fun build(members: List<CircleMember>, selfUid: String?, selfEmail: String?, adminId: String, query: String): MembersContent
}
```

Rules: ACTIVE and PENDING go to `active`, INACTIVE and LEFT to `noLongerActive`. The stored order is kept (by member number). PENDING always reads `Invited`, a zero `totalContributed` reads `NoDeposits`, anything else `Totals`. `query` filters on name, phone, email and member number, as today.

- `MembersRosterUiState` replaces `filteredMembers` with `content: MembersContent` and adds `isLocked`, `loadError: UiText?`. Getters: `showSearch = members.size > 8`, `canAddMembers = isAdmin && !isLocked`.
- `NavigateToProfileEdit` (action and effect) is removed: spec 6.8 has no such link.
- `Refresh` restarts loading after `loadError` (`members_error_loading`: "Could not load members").
- Plurals `members_deposits`: "%d deposit" / "%d deposits". String `members_paid_in`: "%1$s paid in, %2$s".

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun build_self_isYou()
@Test fun build_zeroDeposits_saysNoDepositsYet()
@Test fun build_pending_isInvited_inFirstPanel()
@Test fun build_inactiveAndLeft_goToSecondPanel()
@Test fun build_admin_isMarked()                    // by role, and by circle.adminId when the role field is stale
@Test fun build_keepsStoredOrder()
@Test fun build_query_matchesNamePhoneEmailNumber()
@Test fun build_namesDropMemberIdSuffix()
// MembersRosterViewModelTest
@Test fun search_showsOnlyAboveEightMembers()
@Test fun locked_hidesAddMember()
@Test fun loadFailure_setsLoadError_andRefreshRetries()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MembersListTest' --tests '*MembersRosterViewModelTest'`
Expected: FAIL, unresolved `MembersList`.

- [ ] **Step 3: Write `MembersList` and change the contract and view model**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Members list: who is active, who has left, and what each has paid in"`

---

### Task 6: The Members screen

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/members/MembersRosterScreen.kt`
- Modify: `.../navigation/FundCircleNavHost.kt` (drop `onNavigateToProfileEdit` from Members), `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/members/MembersScreenTest.kt`, extend `CircleBackStackTest`

**Interfaces:**
- Consumes: Task 5's state; Task 2's `SearchField`; `Avatar`, `Panel`, `PanelLabel`, `ScreenTitle`, `TopBar`, `RoundIconButton`, `EmptyState`, `StatusLine`, `FloatingPrimaryButton`.
- Produces: `MembersRosterRoute(fundId, onNavigateBack, onNavigateToMemberDetail, modifier, viewModel)` and a stateless `MembersRosterScreen(state, onAction, modifier)`. Also `@Composable internal fun MemberRow(row: MemberRowContent, currency: Currency, onClick: () -> Unit, showDivider: Boolean)`: avatar, name, the line in Ink 2, "Admin" in Ink 2 on the right, at least 48dp tall, one merged semantics node.

Layout: TopBar (back; search icon only when `showSearch`); `SearchField` replaces the bar while searching, and Back closes it. LazyColumn with `imePadding()`: ScreenTitle "Members", an offline `StatusLine`, the first panel, `PanelLabel` "No longer active" and the second panel when it has rows. States: nothing while loading; `loadError` → `EmptyState` with "Try again"; a search with no match → `EmptyState` "No matching members". An admin of an unlocked circle gets the floating "Add member", which opens Task 7's sheet.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun rows_showNameLineAndAdmin()                  // "You", "৳25,000 paid in, 3 deposits", "Admin" on one row only
@Test fun noLongerActive_hasItsOwnPanel()
@Test fun search_hiddenAtEightMembers_shownAtNine()
@Test fun back_whileSearching_closesSearch()           // createAndroidComposeRule<ComponentActivity>
@Test fun loadError_showsTryAgain_andSendsRefresh()
@Test fun addMember_onlyForAdminOfUnlockedCircle()
@Test fun row_click_opensMember()
// CircleBackStackTest
@Test fun fromMembers_memberThenBack_returnsToMembers_thenHome()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MembersScreenTest' --tests '*CircleBackStackTest'`
Expected: FAIL.

- [ ] **Step 3: Rewrite the screen; remove the old cards and the unused strings**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild Members"`

---

### Task 7: Add member

**Files:**
- Rename: `screens/members/components/AddStakeholder{Contract,ViewModel,Sheet}.kt` → `screens/members/AddMember{Contract,ViewModel,Sheet}.kt` (classes renamed to match; the test file `AddStakeholderViewModelTest` → `AddMemberViewModelTest`)
- Modify: `strings.xml`, `MembersRosterScreen.kt` (open the renamed sheet; show its snackbar)
- Test: `AddMemberViewModelTest.kt`, `app/src/test/java/com/fundcircle/app/presentation/screens/members/AddMemberSheetTest.kt`

**Interfaces:**
- Produces: `AddMemberSheet(fundId: String, onDismiss: () -> Unit, onAdded: (UiText) -> Unit, viewModel: AddMemberViewModel = hiltViewModel())` and a stateless `AddMemberContent(state, onAction, onCancel)`.
- `allocatedMemberId` and its preview text are removed from what the sheet shows. The use case still allocates the number.
- Success: the sheet closes and the host's snackbar shows `add_member_done` ("%1$s added."). Errors show only after Add member is tapped: on the Name, Gmail address or Phone row; a duplicate email on the Gmail row (`add_member_error_duplicate`: "This Google account is already in the circle."); anything else in Danger under the panel (`new_entry_error_save` wording is reused). The sheet cannot be dismissed while adding.

Layout: `SheetBar` with Cancel and the title "Add member"; one panel of three `FieldInputRow`s:
- Name (`KeyboardCapitalization.Words`);
- Gmail address (`KeyboardType.Email`). While it has focus, one sentence shows under the panel: "They sign in with this Google account.";
- Phone (`KeyboardType.Phone`, placeholder "11 digits").

Then the "Add member" `PrimaryButton`.

Strings: `add_member_error_name` "Enter a name of 2 to 100 characters", `add_member_error_email` "Enter a Gmail address", `add_member_error_phone` "Enter an 11-digit phone number". Delete every `add_member_sheet_*` string.

- [ ] **Step 1: Write the failing tests**

```kotlin
// AddMemberViewModelTest (renamed; existing cases keep their behaviour)
@Test fun success_sendsAddedWithPlainName()          // MemberAdded/ShowSnackbar text is add_member_done("Nasrin Akter"), no member number
@Test fun duplicate_showsOnTheGmailRow()             // Conflict.DuplicateEntry -> emailError add_member_error_duplicate, generalError null
@Test fun unknownFailure_neverShowsRawMessage()
// AddMemberSheetTest
@Test fun showsThreeRowsAndTheButton()               // Name, Gmail address, Phone; no "*"
@Test fun gmailHint_showsOnlyWhileFocused()
@Test fun errors_showInTheirRows()
@Test fun cannotDismissWhileAdding()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*AddMember*'`
Expected: FAIL, unresolved `AddMemberViewModel`.

- [ ] **Step 3: Rename, rewrite the sheet, map the errors, swap the strings**

- [ ] **Step 4: Run them and the Members tests**

Run: `./gradlew :app:testDebugUnitTest --tests '*AddMember*' --tests '*Members*'`
Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild Add member"`

---

### Task 8: The Member page, built

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/screens/members/detail/MemberPage.kt`
- Modify: `.../detail/MemberDetailContract.kt`, `.../detail/MemberDetailViewModel.kt`, `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/members/detail/MemberPageTest.kt`, `MemberDetailViewModelTest.kt`

**Interfaces:**

```kotlin
enum class MemberAction(val target: MemberStatus) { DEACTIVATE(MemberStatus.INACTIVE), MARK_LEFT(MemberStatus.LEFT), REACTIVATE(MemberStatus.ACTIVE) }

data class MemberDetailFact(@StringRes val label: Int, val value: UiText?)   // null value reads "Not provided yet"

data class MemberPageContent(
    val name: UiText,                 // "You" is NOT used here: the page shows the real name (MemberNames.display)
    val initials: String,
    val isSelf: Boolean,
    val subtitle: UiText,             // "Joined 21 Nov 2026", "Joined 21 Nov 2026, admin", or "Invited"
    val paidIn: Long,                 // totalContributed
    val depositsLine: UiText,         // plural "3 deposits", or "No deposits yet"
    val deposits: List<EntryRowContent>,
    val details: List<MemberDetailFact>?,   // admin only: Phone, National ID, Nominee, Relationship, Nominee phone; null otherwise
    val actions: List<MemberAction>
)

object MemberPage {
    fun build(member: CircleMember, circle: FundCircle, deposits: List<Deposit>, kyc: MemberKyc?, isNidRevealed: Boolean,
              isAdmin: Boolean, isSelf: Boolean, selfEmail: String?, now: Long, zone: TimeZone, locale: Locale): MemberPageContent
}
```

Rules:
- **Actions:** empty unless `isAdmin && !isSelf && member.userId != circle.adminId && !circle.isLocked`. Then by status, as today:
  - ACTIVE → DEACTIVATE, MARK_LEFT;
  - INACTIVE → REACTIVATE, MARK_LEFT;
  - LEFT and PENDING → REACTIVATE.
- **National ID** shows `maskedNid`, or `nidNumber` when revealed. A blank value reads "Not provided yet".
- **Joined date:** "d MMM yyyy" in `zone`, with no relative wording.
- **Deposits:** each goes through `toTransactionItem().toEntryRowContent(circle.currency, selfEmail, now, zone, locale)`.

View model changes:
- inject `Clock`; add state `selfEmail`, `now`, `page: MemberPageContent?`; rebuild `page` whenever its inputs change;
- load KYC only when `isAdmin` (today it also loads for the member themselves, who never sees it on this page);
- `RequestStatusChange` takes a `MemberAction`;
- success sends `ShowSnackbar` with the per-action text:

| Action | Text |
|---|---|
| DEACTIVATE | "Member deactivated." |
| MARK_LEFT | "Marked as left." |
| REACTIVATE | "Member reactivated." |

- a failed status change closes the dialog and sends `ShowSnackbar` with `member_error_update` ("Could not update this member. Try again."), or `home_locked` for a locked circle, never the raw message;
- `loadError` replaces `errorMessage` for a page that cannot load: `member_error_loading` "Could not load this member", or `member_error_not_found` "This member is not in the circle".

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun actions_active_deactivateAndMarkLeft()
@Test fun actions_inactive_reactivateAndMarkLeft()
@Test fun actions_left_reactivateOnly()
@Test fun actions_noneForSelf()
@Test fun actions_noneForCircleAdmin()
@Test fun actions_noneWhenLocked()
@Test fun actions_noneForMembers()
@Test fun subtitle_joinedWithAdmin()             // "Joined 21 Nov 2026, admin"
@Test fun subtitle_pending_isInvited()
@Test fun details_nullForMembers_listedForAdmin()
@Test fun details_blankNominee_readsNotProvidedYet()
@Test fun details_nid_maskedUntilRevealed()
@Test fun depositsLine_zero_isNoDepositsYet()
// MemberDetailViewModelTest
@Test fun kyc_notLoadedForMembers()              // isSelf, not admin -> GetMemberKycUseCase never called
@Test fun statusChange_success_saysWhatHappened()
@Test fun statusChange_failure_neverShowsRawMessage()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MemberPageTest' --tests '*MemberDetailViewModelTest'`
Expected: FAIL, unresolved `MemberPage`.

- [ ] **Step 3: Write `MemberPage` and change the contract and view model**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Member page: totals, deposits, details and the actions that apply"`

---

### Task 9: The Member screen

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/members/detail/MemberDetailScreen.kt`
- Modify: `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/members/detail/MemberScreenTest.kt`

**Interfaces:**
- Consumes: Task 8's `page`; Task 2's `ConfirmDialog`; `Avatar(size = 64.dp)`, `HeroAmount`, `EntryRow`, `LinkRow`, `FieldRow`, `Panel`, `PanelLabel`, `StatusLine`, `EmptyState`, `TopBar`.
- Produces: `MemberDetailRoute(fundId, userId, onNavigateBack, onNavigateToTransactionDetail, onNavigateToProfileEdit, modifier, viewModel)`. The signature is unchanged, so the nav host is untouched. Also a stateless `MemberDetailScreen(state, onAction, modifier)`.

Layout, scrolling, top to bottom:
1. TopBar with back.
2. The 64dp avatar (Ink when `isSelf`), the name in `FundCircleType.screenTitle`, and the subtitle in Ink 2, all centred.
3. `HeroAmount(label = "Paid in", amount, summary = depositsLine)`.
4. An offline `StatusLine`.
5. `PanelLabel` "Deposits", and a panel of `EntryRow`s that open Entry. With none, a single row reads "No deposits yet".
6. For `isSelf`: a panel with the `LinkRow` "My details".
7. For the admin: `PanelLabel` "Details" and a panel of `FieldRow`s. The National ID row ends with a 48dp "Show"/"Hide" text action (`ToggleRevealNid`).
8. When `actions` is not empty: a panel of `LinkRow`s, "Deactivate member" and "Mark as left" in Danger, "Reactivate member" in Ink. Each opens a `ConfirmDialog`:

| Action | Title | Sentence | Button |
|---|---|---|---|
| Deactivate | "Deactivate this member?" | "They stay in the record, but no new deposits can be added for them." | "Deactivate", Danger |
| Mark as left | "Mark this member as left?" | "They stay in the record with everything they paid in." | "Mark as left", Danger |
| Reactivate | "Reactivate this member?" | "New deposits can be added for them again." | "Reactivate" |

While the update runs, `isUpdatingStatus` is passed to `isBusy`. When the page cannot load: `EmptyState` with `loadError` and "Try again" (`Refresh`).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun header_showsNameSubtitleAndPaidIn()
@Test fun deposits_listed_andOpenEntry()
@Test fun noDeposits_saysNoDepositsYet()
@Test fun myDetails_onlyForSelf()
@Test fun details_onlyForAdmin_withShowAction()
@Test fun deactivate_opensDialog_andConfirmSendsConfirm()
@Test fun dialog_busy_disablesButtons()
@Test fun loadError_showsTryAgain()
```

- [ ] **Step 2: Run them and see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MemberScreenTest'`
Expected: FAIL.

- [ ] **Step 3: Rewrite the screen; delete the old cards, badges and unused strings**

- [ ] **Step 4: Run them and see them pass** — the Step 2 command. Expected: PASS.

- [ ] **Step 5: Commit** — `git commit -m "Rebuild Member"`

---

### Task 10: Screenshots, clean-up and the full check

**Files:**
- Create: `app/src/test/java/com/fundcircle/app/presentation/screens/PeopleScreenshotTest.kt`
- Modify: `strings.xml`; delete `components/AtomicBadges.kt` and `components/SegmentedControl.kt` only if nothing uses them any more (grep first; Settings may still)

- [ ] **Step 1: Record screenshots** (same setup as `ActivityScreenshotTest`). Run `./gradlew :app:recordRoborazziDebug --tests '*PeopleScreenshotTest'` for:
  - New entry, Money in and Money out, light and dark;
  - New entry with errors after a save attempt;
  - the From page;
  - Members, light and dark, with one Invited and one under "No longer active";
  - Member as the admin views another member, light and dark;
  - Member viewing yourself;
  - the Deactivate dialog;
  - Add member.

  Expected: images in `app/build/outputs/roborazzi/`. Look at every one.
- [ ] **Step 2: Remove the strings nothing uses.** Expected: `./gradlew :app:lintDebug` reports 0 errors and no `UnusedResources`.
- [ ] **Step 3: Full check** — `./scripts/verify.sh`. Expected: passes.
- [ ] **Step 4: Phone check, light and dark.** Install the debug build and check, on a test circle:
  - New entry, both sides:
    - switching keeps the amount;
    - pick a member, method and category;
    - a future date can't be picked;
    - Save with no amount shows the error in the row;
    - save a deposit, and the row appears with the plain name.
  - Members: the rows, then "No longer active".
  - Member as admin: Show and Hide the ID; deactivate a test member, then reactivate them.
  - Member as yourself: "My details" opens.
  - Add member: the Gmail hint, and the errors.
  - Back from each screen.
- [ ] **Step 5: Commit** — `git commit -m "Add New entry, Members and Member screenshots; remove unused strings"`
