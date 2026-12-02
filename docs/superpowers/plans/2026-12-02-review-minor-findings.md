# Review Minor Findings Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the 32 minor findings that the five reviews of the deferred-fixes work left for later (kawsar130/fund-circle#37–#41). Two of them are the same problem, so there are 31 fixes.

**Architecture:** Four PRs, each on its own branch from `main`, each phone-checked before it is opened:
- **F:** shared components and screen readers.
- **G:** app start, theme and Home.
- **H:** Activity and Entry, plus one shared helper for text limits.
- **I:** Members, Member, New entry, Settings and New circle.

F comes first because H and I use its component changes. H's text-limit helper is used by I. Everything stays in the presentation layer, except one manifest attribute (Task G1). No data, rules or Firestore changes.

**Tech Stack:** Kotlin 2.0.21, Compose BOM 2024.10.01 (Material 3 1.3), Hilt, MVI on `BaseViewModel`, JUnit4 + Truth + MockK + Turbine. Compose tests run on Robolectric 4.13 (SDK 34). For what TalkBack receives, read `AccessibilityNodeInfo` from the `AndroidComposeView`'s node provider, as `ChipsSemanticsTest` and `FieldRowsTest` already do.

**Spec:** [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](../specs/2026-11-30-redesign-direction-c-design.md) under [AGENTS.md](../../../AGENTS.md). The findings are listed under "minor" in the Verification section of each PR description (#37–#41). The previous plan is [2026-12-01-deferred-minor-fixes.md](2026-12-01-deferred-minor-fixes.md).

## Global Constraints

- The AGENTS.md invariants and the previous plan's Global Constraints apply unchanged:
  - Strings live in `strings.xml`, and view models emit `UiText` with no `Context`.
  - Colours come from the theme only.
  - Touch targets are ≥ 40dp.
  - Every lazy item uses `animateItem()`.
  - Spec §6.7: no helper text before a save, except the near-limit counter.
  - Spec §6.14: dialogs only for confirmations.
  - Spec §10: quiet loading.
- **Quality gate per PR:**
  - `./scripts/verify.sh` passes.
  - The phone check (Motorola edge 50 fusion, Android 16) covers what the PR changes on screen.
  - A fresh reviewer checks each branch.
- **Process:**
  - One branch per PR.
  - Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  - Don't push, open a PR or merge without the owner's word.
  - Lock and unlock circles over the Firestore REST API with `gcloud` when a check needs it.

## Decisions to confirm

| # | Finding | Default |
|---|---|---|
| 1 | Android 12+ restarts the screen when Appearance changes | Declare `android:configChanges="uiMode"` on MainActivity, so the change recomposes instead of restarting the screen. The window background and bar colours then follow in the theme's `SideEffect`. |
| 2 | The snackbar jumps up when the first entry makes the floating button appear | Animate the lift over 200 ms, so the snackbar glides up rather than jumps. |
| 3 | Home counts member documents rather than the stored total | Home shows the circle's stored `memberCount`, as Your circles does; the faces still come from the member list. That matches Invariant 2's "totals from stored totals". |
| 4 | Typing in the middle of a full field drops its last character | Refuse an edit that would go past the limit when the old text was already at it. A paste over the limit still keeps its first N characters, never splitting an emoji. |
| 5 | A disabled Export gives no reason | Under the Export button: "Export is ready once every entry has loaded.", shown only while it's off. |
| 6 | Try again on a member's details gives no feedback | While reloading, the row reads "Loading these details…" and can't be tapped. |
| 7 | A field error may be read twice | The row keeps its `error()` property and live region. The visible error text is cleared from the merged semantics, so TalkBack reads "Relationship, error: Choose one" once. |

## Review Focus

1. **Theme switching without a restart (G1):** switching Light, Dark and System must still recolour every screen, the status and navigation bar icons, and the window background, on Android 8–16.
2. **The text-limit helper (H3):** pasting at the limit, inserting mid-text, deleting, and emoji pairs at the edge must never leave a half emoji or lose text the person kept.
3. **Locked sentence once (I1):** after an unlock, the stale error line must clear and Save must work.
4. **Stored member count (G4):** Home's members line must still show faces when `memberCount` and the list disagree, and must never show "0 members" while faces show.
5. **Node-info tests:** they must read the real node TalkBack gets, not just Compose semantics.

---

## PR F: shared components and screen readers (branch `fix/review-minors-components`)

### Task F1: FieldRow reads its error once; FieldInputRow looks disabled, and focuses and shows the keyboard once

**Files:** `presentation/components/Rows.kt` (`FieldRow`, `FieldInputRow`). Test: `FieldRowsTest.kt`.

**Interfaces:**
- **FieldRow:** when `error != null`, the visible error `Text` gets `Modifier.clearAndSetSemantics {}`. The row keeps `error(error)` and `liveRegion`.
- **FieldInputRow, disabled:** label and value use `colorScheme.onSurfaceVariant` while `enabled = false`.
- **FieldInputRow, auto-focus:**
  - `autoFocus` runs once, from `LaunchedEffect(Unit)` guarded by `rememberSaveable { mutableStateOf(false) }`.
  - It calls `focusRequester.requestFocus()` and then `LocalSoftwareKeyboardController.current?.show()`, so the keyboard opens on Android 8–10 too.
  - Turning `enabled` off and on again must not re-focus.

- [ ] **Step 1: Write the failing tests**:
  - `fieldRow_error_isReadOnce`: the node info's text holds the label once and the error once.
  - `fieldInputRow_disabled_looksDisabled`: the value text colour equals `onSurfaceVariant`; read it with `GetTextLayoutResult`.
  - `fieldInputRow_autoFocus_doesNotRefocusAfterReEnabling`: toggle `enabled` through `mutableStateOf`, clear focus, re-enable, and assert not focused.
  - `fieldInputRow_autoFocus_opensTheKeyboard`: provide a fake `LocalSoftwareKeyboardController` and assert `show()` was called once. This replaces `MyDetailsScreenTest.theNationalIdSheet_focusesItsField`, which passes on `main` and so pins nothing; delete it.
- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*FieldRowsTest' --tests '*MyDetailsScreenTest' --tests '*NewCircleScreenTest'`. **Step 5: Commit.**

### Task F2: CheckRow takes a choice-or-action flag; FieldRow can be shown but not tapped

**Files:** `Rows.kt` (`CheckRow`, `FieldRow`), `ChoiceSheet.kt`, `CreateCircleScreen.kt:132`. Test: `ChoiceSheetTest.kt`, `NewCircleScreenTest.kt`.

**Interfaces:**
- `CheckRow(..., asAction: Boolean = false)` replaces `role: Role`. With `asAction` it is `clickable(role = Role.Button)`; otherwise it is `selectable(role = Role.RadioButton)`. `ChoiceSheetContent` passes `asAction = asActions`.
- `FieldRow(..., enabled: Boolean = true)`: when false, it keeps the chevron (if `onClick != null`), takes no clicks, and uses `onSurfaceVariant` for the label. New circle's Currency row passes `enabled = !state.isLoading` instead of dropping `onClick`.

- [ ] **Step 1: Write the failing tests**:
  - `ChoiceSheetTest.actionList_rowsAreButtons` adapts to the new flag.
  - `NewCircleScreenTest.whileCreating_currencyKeepsItsChevron_butCantBeTapped`: the row has no OnClick action, and an image node with the chevron's test tag exists. Add `testTag("chevron")` to `Chevron()`.
- [ ] **Steps 2–5** as above. Run `--tests '*ChoiceSheetTest' --tests '*NewCircleScreenTest' --tests '*CircleSettingsScreenTest'`.

### Task F3: The loading placeholder is announced; its numbers become tokens

**Files:** `LoadingPlaceholder.kt`, `DesignTokens.kt`. Test: `LoadingPlaceholderTest.kt`.

**Interfaces:**
- The placeholder `Panel` gets `liveRegion = LiveRegionMode.Polite` with its "Loading" description.
- New tokens `PlaceholderLineHeight = 18.dp` and `PlaceholderLineRadius = 4.dp` replace the literals. The vertical 15dp uses `RowPaddingVertical` if that token is within 2dp; otherwise add a token.

- [ ] **Step 1: Write the failing test.** `placeholder_isAnnouncedWhenItAppears`: after 600 ms, the node info for the tag reports `liveRegion == ACCESSIBILITY_LIVE_REGION_POLITE` and `contentDescription == "Loading"`.
- [ ] **Steps 2–5.** Run `--tests '*LoadingPlaceholderTest'`.

### Task F4: Stronger avatar tests, a wider wording sample, sorted imports

**Files:**
- Tests: `BasicComponentsTest.kt`, `HeaderComponentsTest.kt`, `WordingTest.kt`.
- Imports: `Rows.kt`, `MemberDetailScreen.kt`, `CreateCircleScreen.kt` and the test files the earlier PRs touched.

**Interfaces:** tests only, plus import order.
- `avatarStack_showsAtMostFour` also checks, with `useUnmergedTree = true`, that "AA".."DD" exist and "EE"/"FF" don't.
- `avatar_initialsScaleWithSize` also checks the rendered 11sp/22sp through `layout()` on unmerged nodes.
- `WordingTest`'s allowed sample adds − (U+2212) and ’ (U+2019).

- [ ] **Step 1:** Make the test edits. They pass now. To show they can fail, swap the order of the first two initials once and run.
- [ ] **Step 2:** Sort the imports (Android Studio order: android, androidx, com, java, kotlin), then run `./gradlew compileDebugUnitTestKotlin`.
- [ ] **Step 3:** Commit.

**PR F phone check:** with TalkBack on, the My details Relationship error reads once. New circle while creating shows the Currency chevron dimmed. The National ID sheet opens the keyboard.

---

## PR G: app start, theme and Home (branch `fix/review-minors-theme-home`)

### Task G1: Appearance changes recompose instead of restarting; the window follows

**Files:** `AndroidManifest.xml` (MainActivity), `presentation/theme/Theme.kt:133-143` (`SideEffect`), `MainActivity.kt` (`applySavedAppearanceToWindow`). Test: `FundCircleThemeTest.kt` (new, Robolectric).

**Interfaces:**
- **Manifest:** MainActivity declares `android:configChanges="uiMode"`.
- **Theme `SideEffect`:**
  - also sets `window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))`;
  - on API < 29, also sets `window.navigationBarColor`: light `0xE6FFFFFF` (90% white), dark `0x801B1B1B` (50% dark). These are the system's default scrims, written as named constants in `Theme.kt`, not inline.
- **MainActivity:** `applySavedAppearanceToWindow` uses the same scrims for its `navigationBarStyle` on API < 29.

- [ ] **Step 1: Write the failing tests**:
  - `@Config(sdk = [28])`: compose `FundCircleTheme(darkTheme = true)`, then flip to false. The activity window background becomes `LightColorScheme.background`, and `window.navigationBarColor` equals the light scrim.
  - A manifest test: `PackageManager.getActivityInfo(MainActivity).configChanges and ActivityInfo.CONFIG_UI_MODE != 0`.
- [ ] **Steps 2–5.** Run `--tests '*FundCircleThemeTest' --tests '*ThemePreferenceManagerTest'`.

### Task G2: Test the system night-mode mapping

**Files:** test only, `core/theme/SystemAppNightModeTest.kt` (new, Robolectric `@Config(sdk = [34])`).

**Interfaces:** consumes `SystemAppNightMode(context).apply(mode)`.

- [ ] **Step 1:** Write the test. For each mode, check the `UiModeManager` shadow's application night mode: SYSTEM→`MODE_NIGHT_AUTO`, LIGHT→`MODE_NIGHT_NO`, DARK→`MODE_NIGHT_YES`. If Robolectric 4.13's `ShadowUIModeManager` has no getter for it, record a ruling and test through a small `UiModeSetter` seam instead.
- [ ] **Step 2:** Break the mapping once (swap NO and YES), watch the test fail, then restore it. **Step 3:** Commit.

### Task G3: The snackbar glides up when the floating button appears

**Files:** `DashboardScreen.kt`, `LedgerScreen.kt`, `MembersRosterScreen.kt` (the `SnackbarHost` lift). Test: `HomeLayoutTest.kt`.

**Interfaces:**
- `@Composable fun animatedSnackbarLift(showsFloatingButton: Boolean): Dp` in `HomeLayout.kt`, using `animateDpAsState(HomeLayout.snackbarLift(showsFloatingButton), tween(200))`.
- The three hosts use it in `padding(bottom = …)`.

- [ ] **Step 1:** Write a Compose test. Host `animatedSnackbarLift` in a box with `mainClock.autoAdvance = false`. Flip the flag; after 100 ms the lift is strictly between 0 and 84dp, and after 300 ms it is 84dp.
- [ ] **Steps 2–5.** Run `--tests '*HomeLayoutTest' --tests '*DashboardScreenTest' --tests '*ActivityScreenTest' --tests '*MembersScreenTest'`.

### Task G4: Home's member count comes from the stored total

**Files:** `MembersLine.kt`, `DashboardViewModel.kt` (call site), `MembersLineTest.kt`.

**Interfaces:**
- `MembersLine.build(members, selfEmail, storedCount: Int): MembersLineContent`, with `count = storedCount.coerceAtLeast(faces.size)`. So it never shows fewer than the faces drawn (Review Focus 4).
- Home passes `circle.memberCount`.

- [ ] **Step 1: Write the failing tests.** `count_isTheStoredTotal`: stored 7 with 3 member documents gives 7. `count_neverBelowTheFacesShown`: stored 0 with 2 active members gives 2.
- [ ] **Steps 2–5.** Run `--tests '*MembersLineTest' --tests '*DashboardViewModelTest'`.

**PR G phone check:**
- Switch Appearance while on Circle settings: no screen restart (no blink), and the bars and window recolour.
- Save the first entry in an empty circle: the snackbar glides up.
- Home's member count matches Your circles.

---

## PR H: Activity, Entry and text limits (branch `fix/review-minors-activity-entry`)

### Task H1: Entry's Try again after a later failure; its doc comment; blank circle id

**Files:** `TransactionDetailContract.kt` (`loadProblem` KDoc), `TransactionDetailScreen.kt` (the snackbar `LaunchedEffect`), `LedgerViewModel.kt` (init with blank `fundId`). Tests: `EntryScreenTest`/`TransactionDetailViewModelTest`, `LedgerViewModelTest`.

**Interfaces:**
- **Entry, failure after content shows:** the snackbar shows `entry_error_loading` with action label `home_retry` ("Try again"). `SnackbarResult.ActionPerformed` sends `TransactionDetailUiAction.Retry`.
- **Entry's KDoc:** `loadProblem` reads "Why loading the entry failed. While the entry is on screen, a later failure leaves it showing, and Retry is offered in a snackbar."
- **Activity with a blank `fundId`:** the view model sets `loadError = UiText.StringResource(R.string.circle_error_not_found)` at once and never subscribes. `ReturnedToActivity` and `OpenExport` don't call `withMonths()` while `fundId` is blank.

- [ ] **Step 1: Write the failing tests**:
  - The route's snackbar effect is hard to drive, so give `TransactionDetailUiEffect.ShowSnackbar` a new `retry: Boolean`. The view model sends it with `retry = true` when a load fails after content was shown. Assert that effect in `TransactionDetailViewModelTest`. The screen maps `retry` to the action label.
  - `LedgerViewModelTest.blankCircleId_showsNotFound_neverLoading`.
- [ ] **Steps 2–5.** Run `--tests '*TransactionDetailViewModelTest' --tests '*EntryScreenTest' --tests '*LedgerViewModelTest'`.

### Task H2: Search falls back to the stored category only without a label; labels are built by a tested function; Export says why it's off

**Files:** `ActivityList.kt` (`matches`), `LedgerScreen.kt` (label building), `ExportSheet.kt`, `strings.xml`. Tests: `ActivityListTest`, new `SearchLabelsTest`, `ActivitySheetsTest`.

**Interfaces:**
- **Search:** matches `category?.wireValue` only when `labels.categories[category] == null`.
- **Labels:** a new `fun searchLabels(text: (UiText) -> String): SearchLabels` holds the label building that is now inline in the screen's `LaunchedEffect`. The screen calls it with `{ it.asString(context) }`.
- **Export:** a new string `export_waiting` ("Export is ready once every entry has loaded.") shows under the Export button while `!canExport`, in Ink 2, as a live region.

- [ ] **Step 1: Write the failing tests**:
  - `search_withALabel_doesNotMatchTheStoredName`: labelled "Paperwork", the query "legal" finds nothing.
  - `searchLabels_coversEveryMethodAndCategory`: the maps' keys equal `PaymentMethod.entries` and `ExpenseCategory.entries`.
  - `exportSheet_whenOff_saysWhy`.
- [ ] **Steps 2–5.** Run `--tests '*ActivityListTest' --tests '*SearchLabelsTest' --tests '*ActivitySheetsTest'`.

### Task H3: One text-limit rule: never split an emoji; refuse typing past a full field

**Files:**
- Create `presentation/common/TextLimit.kt`.
- Use it in `ReverseEntrySheet.kt:123`, `RecordTransactionViewModel.kt` (Note, What for, Paid by) and `CreateCircleViewModel.kt` (name, description).
- Test: `TextLimitTest.kt` (new).

**Interfaces:** `fun limitedEdit(previous: String, proposed: String, max: Int): String`.
- When `proposed.length <= max`, it returns `proposed`.
- When `previous.length >= max`, it returns `previous`, refusing a keystroke into a full field.
- Otherwise it returns `proposed.take(max)`, dropping a trailing high surrogate.

- [ ] **Step 1: Write the failing tests**:

```kotlin
@Test fun underTheLimit_keepsTheEdit() { assertThat(limitedEdit("ab", "abc", 5)).isEqualTo("abc") }
@Test fun typingIntoAFullField_isRefused() { assertThat(limitedEdit("abcde", "abXcde", 5)).isEqualTo("abcde") }
@Test fun aPasteOverTheLimit_keepsTheFirstMax() { assertThat(limitedEdit("ab", "ab" + "x".repeat(10), 5)).isEqualTo("abxxx") }
@Test fun aCutNeverSplitsAnEmoji() { assertThat(limitedEdit("", "abcd😀", 5)).isEqualTo("abcd") }
@Test fun deletingInAFullField_isKept() { assertThat(limitedEdit("abcde", "abde", 5)).isEqualTo("abde") }
```

- [ ] **Step 2:** Run and watch them fail.
- [ ] **Step 3:** Implement, then switch the five call sites. The view models need the previous value from state.
- [ ] **Step 4:** Run `--tests '*TextLimitTest' --tests '*ReverseEntrySheetTest' --tests '*RecordTransactionViewModelTest' --tests '*CreateCircleViewModelTest'`. Update the existing take-based tests where they asserted the old mid-text behaviour, and record a ruling for each.
- [ ] **Step 5:** Commit.

**PR H phone check:**
- An entry open while offline, then a failure: the snackbar offers Try again.
- Export's line shows while it's off.
- Note at 250 characters: typing in the middle is refused.

---

## PR I: Members, Member, New entry, Settings and New circle (branch `fix/review-minors-people-settings`)

### Task I1: The locked sentence shows once, and is announced

**Files:** `RecordTransactionViewModel.kt` (circle listener), `RecordTransactionSheet.kt` (the general `ErrorLine` and the locked `StatusLine`). Test: `RecordTransactionViewModelTest`, `NewEntrySheetTest`.

**Interfaces:**
- When the circle listener reports a lock change, `generalError` is cleared if it equals `UiText.StringResource(R.string.home_locked)`.
- The locked `StatusLine`'s box gets `liveRegion = LiveRegionMode.Polite`.

- [ ] **Step 1: Write the failing tests**:
  - `lockChange_clearsTheLockedError`: a submit refused with `CircleLocked` while unlocked, then the listener reports locked and later unlocked; `generalError` is null after each change.
  - `lockedNotice_isALiveRegion`: read from node info.
- [ ] **Steps 2–5.** Run `--tests '*RecordTransactionViewModelTest' --tests '*NewEntrySheetTest'`.

### Task I2: Member details: retry feedback, reset on member change, a typed "not in the circle"

**Files:** `MemberDetailContract.kt`, `MemberDetailViewModel.kt`, `MemberDetailScreen.kt`, `MemberPage.kt`, `strings.xml`. Tests: `MemberDetailViewModelTest`, `MemberScreenTest`.

**Interfaces:**
- **State:**
  - `MemberDetailUiState.kycLoading: Boolean`, true while `RetryDetails` runs.
  - `memberMissing: Boolean` replaces `isMemberMissing`'s string match; the view model sets it on null.
- **Retry feedback:** while `kycLoading`, the failed row reads the new string `member_details_loading` ("Loading these details…") with no click.
- **Member change:** `loadMember` with a different `userId` resets `kyc = null, kycFailed = false, kycLoading = false`.

- [ ] **Step 1: Write the failing tests**:
  - `retryDetails_showsLoadingUntilItEnds`: use a suspending `CompletableDeferred` for the use case.
  - `switchingMember_clearsTheOldDetails`.
  - `aNullMember_setsMemberMissing`.
  - The gaps: failed details keep the number and phone and hide the National ID and nominee rows; `NotFound` keeps `kycFailed` false.
- [ ] **Steps 2–5.** Run `--tests '*MemberDetailViewModelTest' --tests '*MemberScreenTest' --tests '*MemberPageTest'`.

### Task I3: The Lock row agrees with an open dialog; New circle and New entry tests pin every field

**Files:** `SettingsScreen.kt:~161`. Tests: `CircleSettingsScreenTest`, `NewCircleScreenTest`, `NewEntrySheetTest`.

**Interfaces:**
- While `lockDialog != null`, the Lock row's label comes from `lockDialog`: LOCK reads "Lock circle", UNLOCK reads "Unlock circle".
- **Tests:**
  - New circle: both Name and "What it is for" are disabled while creating. Use `onNode(hasSetTextAction() …)` where the field is enabled, and the label + Disabled match only for the disabled case, with a comment saying why.
  - New entry: the What for and Paid by counters each have a test; Paid by's is at 100.

- [ ] **Step 1: Write the failing test.** `lockRow_keepsItsLabel_whileTheDialogIsOpen`: `isCircleLocked = true` with `lockDialog = LOCK` gives a "Lock circle" row. Add the test-gap cases too; they pass, so record them as coverage.
- [ ] **Steps 2–5.** Run `--tests '*CircleSettingsScreenTest' --tests '*NewCircleScreenTest' --tests '*NewEntrySheetTest'`.

**PR I phone check:**
- Lock the circle over REST while New entry is open, and save: the sentence shows once. Unlock: it clears and Save works.
- A member's failed details while offline: Try again shows "Loading these details…".
- Lock dialog: the row behind keeps "Lock circle" while saving.

---

## Order and hand-off

F → G → H → I, each merged before the next branch is cut. G and H only depend on F, and I depends on F and H (`limitedEdit`).
