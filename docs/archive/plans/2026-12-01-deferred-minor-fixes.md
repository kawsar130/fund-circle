# Deferred Minor Fixes Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the 30 small issues left open after redesign PRs 1–5 (kawsar130/fund-circle#24–#27, #29): 28 still open and 2 partly fixed, as found in the review of 2026-12-01.

**Architecture:** Five PRs, each on its own branch from `main`, each phone-checked before it is opened: (A) shared components and screen-reader fixes, (B) Home, Your circles and app start, (C) Activity and Entry, (D) New entry, Members and Member, (E) Settings, My details, New circle, Sign in and clean-up. Shared component changes come first (A) because B–E use them. Every fix stays in the presentation layer, except the release-test switch in `app/build.gradle.kts`. No data, rules or Firestore changes.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01, Material 3 1.3), Hilt, MVI on `BaseViewModel`, JUnit4 + Truth + MockK + Turbine, Compose tests on Robolectric (`createAndroidComposeRule<ComponentActivity>()`, `@GraphicsMode(NATIVE)`, `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`).

**Spec:** [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](../specs/2026-11-30-redesign-direction-c-design.md), with [AGENTS.md](../../../AGENTS.md) as the higher authority. The issue list is in the PR descriptions of #24–#27 and #29 ("Known … left for later") and in the 2026-12-01 status review.

## Global Constraints

- AGENTS.md invariants hold everywhere. Strings live in `res/values/strings.xml`; view models emit `UiText` and never touch `Context`; colours come from `MaterialTheme.colorScheme` or `FundCircleTheme.colors`; touch targets are ≥ 40dp (48dp for primary buttons); every `LazyColumn` item uses `Modifier.animateItem()`.
- Spec §6.7: "No helper text is shown until a save is attempted with something missing or wrong." The near-limit counter in Decision 3 is the only exception.
- Spec §6.14: use dialogs only to confirm something that cannot be undone.
- Spec §10: loading stays quiet: "a placeholder panel or nothing for the first half second".
- Wording follows spec §7 and must pass `WordingTest`: no emoji, and no "Fund Circle" outside `app_name`.
- Quality gate per PR: `./scripts/verify.sh` passes and `./gradlew lintDebug` reports 0 errors. Then a phone check in light and dark mode (Motorola edge 50 fusion, Android 16), of the screens the PR touches.
- Process: one branch per PR, named in each PR heading. Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Don't push, open a PR or merge without the owner's word.

## Decisions to confirm

These are the calls the issue list leaves open. Each task below implements the default shown here. Change any you disagree with before execution starts.

| # | Issue | Default |
|---|---|---|
| 1 | The member number (FC-002) is shown nowhere, though search matches it | Show it to the admin as the first row of a member's Details panel, labelled "Member number". Search keeps matching it. |
| 2 | The admin's own page shows both "My details" and the Details panel | On your own page, show only the "My details" link. The Details panel is for other members. |
| 3 | New entry and New circle lost their character counters | Show "12 left" in Ink 3 under a text field only once 20 or fewer characters remain. The limits are unchanged. |
| 4 | Home and Your circles stay blank while loading | Show nothing for the first 500 ms, then a placeholder panel (spec §10). This applies on Home, Your circles, Activity, Entry and Member. |
| 5 | A forced Light or Dark mode flashes the phone's own mode at start | Android 12+: tell the system the app's mode (`UiModeManager.setApplicationNightMode`), so the splash and window follow the saved choice. Android 8–11: set the window background and system bar style from the saved choice before the first frame; the splash itself still follows the phone there. |
| 6 | `testReleaseUnitTest` fails the Compose tests | Turn off the release unit-test variant. The debug unit tests are the gate in CI and in `verify.sh`. |
| 7 | Entry says "not available" for every load failure | "Not found" keeps today's title and message, with no Retry. Any other failure shows "Could not load this entry", "Check your connection and try again." and Retry. |
| 8 | "This member is not in the circle" still says to check your connection | "Not found" shows only its title, with no message and no Retry. Other load failures keep the connection message and Retry. |
| 9 | Search doesn't match the payment method, and matches categories by internal name | Match the labels shown on screen: the method ("Bank transfer") and the category label. The screen hands the labels to the view model once, so the view model stays free of `Context`. |
| 10 | The Transfer list reads as radio buttons | `ChoiceSheet` gains an action-list mode: rows are buttons, with no selectable group. Transfer uses it. |

## Review Focus

1. **Fast loads:** a screen that loads in under 500 ms must never flash the placeholder. Pinned in Task B4.
2. **Lock changed elsewhere:** if another device locks or unlocks the circle while the Lock dialog is open, the dialog keeps the title and button it opened with. Pinned in Task E1.
3. **Snackbar lift:** the snackbar lifts only while a floating button is on screen. A member who can't add entries, or a locked circle, gets no gap. Pinned in Task B5.
4. **Labels not sent yet:** search must still work, falling back to today's matching, before the screen has sent the labels or if it never does. Pinned in Task C5.
5. **Failed lists and Export:** if entries fail to load (`loadError`), Export must not stay disabled with no way out, because Retry clears it. Pinned in Task C3.

---

## PR A: shared components and screen readers (branch `fix/shared-components-a11y`)

### Task A1: Chips say their position; the amount keyboard is a plain number pad

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/Chips.kt`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/AmountField.kt:78`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/ChipsSemanticsTest.kt` (new, Robolectric), plus `amountField_opensAPlainNumberPad` added to `HeaderComponentsTest.kt` (it already tests `AmountField`)

**Interfaces:**
- Produces: `ChipRow` puts `Modifier.selectableGroup()` and `semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = options.size) }` on its row. Each option chip gets `collectionItemInfo = CollectionItemInfo(rowIndex = 0, rowSpan = 1, columnIndex = index, columnSpan = 1)`. The `trailing` chips are outside the collection. `Chip` gains `modifier`-only usage; its signature is unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun chipRow_tellsScreenReadersEachChipsPosition() {
    rule.setContent { FundCircleTheme { ChipRow(listOf("All", "Money in", "Money out"), selectedIndex = 1, onSelect = {}) } }
    val info = rule.onNodeWithText("Money in").fetchSemanticsNode().config[SemanticsProperties.CollectionItemInfo]
    assertThat(info.columnIndex).isEqualTo(1)
    rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo)).assertExists()
}
@Test fun amountField_opensAPlainNumberPad() { assertThat(AmountFieldKeyboard.keyboardType).isEqualTo(KeyboardType.Number) }
```

- [ ] **Step 2: Run the tests and watch them fail**: `./gradlew testDebugUnitTest --tests '*ChipsSemanticsTest' --tests '*HeaderComponentsTest'`. Expected: FAIL, no CollectionItemInfo, and NumberPassword.
- [ ] **Step 3: Implement.** Add the semantics to `ChipRow`/`Chip` (pass the index from `ChipRow`), and move AmountField.kt:78's options into `internal val AmountFieldKeyboard = KeyboardOptions(keyboardType = KeyboardType.Number)`, used by the field, since Compose semantics don't expose the keyboard type. Leave the National ID field (`ProfileEditScreen.kt:244`) on `NumberPassword`; that one is masked on purpose.
- [ ] **Step 4: Run the tests**: same command. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Chips say their position; the amount field opens a plain number pad"`

### Task A2: Avatars are silent to screen readers

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/Avatar.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/AvatarSemanticsTest.kt` (new)

**Interfaces:**
- Produces: `Avatar` and `AvatarStack` mark their content decorative with `Modifier.clearAndSetSemantics {}`. Rows that hold an avatar still read their own text, and the account button keeps `contentDescription = accountName` (CircleHubScreen.kt:124).

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun avatarInitials_areNotReadOut() {
    rule.setContent { FundCircleTheme { Avatar(initials = "KA") } }
    rule.onNodeWithText("KA").assertDoesNotExist() // text is cleared from the semantics tree
    rule.onNodeWithText("KA", useUnmergedTree = true).assertDoesNotExist()
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*AvatarSemanticsTest'`. Expected: FAIL, node "KA" found.
- [ ] **Step 3: Implement.** Apply `clearAndSetSemantics {}` on the avatar `Box` and on the `AvatarStack` `Row`. Check that `DashboardScreenTest`, `CircleHubScreenTest` and `MembersScreenTest` don't look nodes up by initials; if one does, change it to look up by name or by the row's label.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest --tests '*Avatar*' --tests '*DashboardScreenTest' --tests '*CircleHubScreenTest' --tests '*MembersScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Avatars are no longer read out by screen readers"`

### Task A3: Field errors are announced; field rows can be disabled and focused on open

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/Rows.kt` (`FieldRow` at :198, `FieldInputRow` at :238)
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/FieldRowsTest.kt` (new)

**Interfaces:**
- Produces:
  - `FieldRow(...)`: when `error != null`, the row's merged semantics carry `error(error)` and `liveRegion = LiveRegionMode.Polite`.
  - `FieldInputRow(..., enabled: Boolean = true, autoFocus: Boolean = false)`. When `enabled` is false, the `BasicTextField` is disabled and the row's click does nothing. When `autoFocus` is true, it requests focus in a `LaunchedEffect(Unit)`. Its error `Text` gets `liveRegion = LiveRegionMode.Polite`.
  - Task A3 also covers PR 4 item 21a: field errors after Save are announced through these shared rows, so Add member and New entry need no change of their own.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun fieldRow_error_isAnErrorAndAnnounced() {
    rule.setContent { FundCircleTheme { FieldRow(label = "Relationship", value = null, error = "Choose one") } }
    val config = rule.onNodeWithText("Relationship").fetchSemanticsNode().config
    assertThat(config[SemanticsProperties.Error]).isEqualTo("Choose one")
    assertThat(config[SemanticsProperties.LiveRegion]).isEqualTo(LiveRegionMode.Polite)
}
@Test fun fieldInputRow_error_isAnnounced() { /* error Text node has LiveRegion Polite */ }
@Test fun fieldInputRow_disabled_ignoresTypingAndTaps() { /* enabled = false: node assertIsNotEnabled(); performTextInput is ignored */ }
@Test fun fieldInputRow_autoFocus_focusesOnOpen() { /* autoFocus = true: field assertIsFocused() after waitForIdle */ }
```

- [ ] **Step 2: Run and watch them fail**: `--tests '*FieldRowsTest'`. Expected: compile failure on `enabled`/`autoFocus`, then FAIL on semantics.
- [ ] **Step 3: Implement** the parameters and semantics above.
- [ ] **Step 4: Run** `--tests '*FieldRowsTest' --tests '*AddMemberSheetTest' --tests '*NewEntrySheetTest' --tests '*MyDetailsScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Field errors are announced; field rows can be disabled or focus on open"`

### Task A4: Action lists in ChoiceSheet; member rows are buttons; the National ID row is one stop

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/ChoiceSheet.kt`, `Rows.kt` (`CheckRow` at :302)
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/settings/SettingsScreen.kt:194` (the Transfer sheet)
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/members/MembersRosterScreen.kt:255`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/members/detail/MemberDetailScreen.kt` (`NidRow`, :264)
- Test: extend `ChoiceSheetTest`, `MembersScreenTest`, `MemberScreenTest`

**Interfaces:**
- Produces:
  - `ChoiceSheet(..., asActions: Boolean = false)` and the same parameter on `ChoiceSheetContent`. With `asActions`, the column has no `selectableGroup()`, and each row is a `CheckRow(..., role = Role.Button)` with no selected state.
  - `CheckRow(..., role: Role = Role.RadioButton)`: with `Role.Button` it uses `clickable(role = Role.Button)` instead of `selectable`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ChoiceSheetTest
@Test fun actionList_rowsAreButtons_notRadioButtons() {
    rule.setContent { FundCircleTheme { ChoiceSheetContent("Transfer", listOf("Nasrin"), { it }, null, {}, {}, asActions = true) } }
    rule.onNodeWithText("Nasrin").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
}
// MembersScreenTest
@Test fun memberRow_isAButton() { /* row with the member's name has Role.Button */ }
// MemberScreenTest
@Test fun nationalIdRow_readsLabelAndValueTogether() { /* one merged node contains both "National ID" and the masked value; "Show" is a separate button */ }
```

- [ ] **Step 2: Run and watch them fail**: `--tests '*ChoiceSheetTest' --tests '*MembersScreenTest' --tests '*MemberScreenTest'`.
- [ ] **Step 3: Implement.**
  - Transfer passes `asActions = true`.
  - Change `.clickable(onClick = onClick)` to `.clickable(role = Role.Button, onClick = onClick)` at MembersRosterScreen.kt:255.
  - In `NidRow`, wrap the label and value `Text`s in a `Row(Modifier.weight(1f).semantics(mergeDescendants = true) {})`, and leave the `TopBarTextAction` outside it.
- [ ] **Step 4: Run**: same command. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Transfer reads as a list of choices; member rows are buttons; the ID row is one stop"`

**PR A phone check:** with TalkBack on, check that Activity's chips say "1 of 3", the Home members line doesn't spell initials, the Transfer list reads names as buttons, a Members row says "button", and Add member errors are spoken after Save. Check New entry's amount pad in light and dark.

---

## PR B: Home, Your circles and app start (branch `fix/home-and-start`)

### Task B1: The saved appearance applies before the first frame

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/core/theme/AppNightMode.kt`
- Modify: `core/theme/ThemePreferenceManager.kt`, `FundCircleApplication.kt`, `MainActivity.kt`
- Modify: `core/di/` (bind `AppNightMode`; find the module with `grep -rl "@Module" app/src/main/java`)
- Test: `app/src/test/java/com/fundcircle/app/core/theme/ThemePreferenceManagerTest.kt` (extend or create)

**Interfaces:**
- Produces:
  - `interface AppNightMode { fun apply(mode: AppearanceMode) }`, implemented by `SystemAppNightMode @Inject constructor(@ApplicationContext context)`. On API 31+ it calls `UiModeManager.setApplicationNightMode(MODE_NIGHT_AUTO | MODE_NIGHT_NO | MODE_NIGHT_YES)`; below 31 it does nothing.
  - `ThemePreferenceManager(prefs, nightMode: AppNightMode)`: `setAppearance` calls `nightMode.apply(mode)`. A new `fun applySaved()` calls it with the stored mode.
- `FundCircleApplication.onCreate` calls `themePreferenceManager.applySaved()`, using an `@Inject lateinit var`.
- `MainActivity.onCreate`, before `setContent`, resolves `appearance.isDark(systemIsDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES)` (minSdk 26, so not `isNightModeActive`). It then calls `enableEdgeToEdge(statusBarStyle = SystemBarStyle.auto(...)` or `.light/.dark` to match, and sets `window.setBackgroundDrawable(ColorDrawable(...))` to `LightColorScheme.background` or `DarkColorScheme.background` (Theme.kt:23 and :61), not a hex literal.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun choosingDark_tellsTheSystem() { manager.setAppearance(AppearanceMode.DARK); verify { nightMode.apply(AppearanceMode.DARK) } }
@Test fun applySaved_usesTheStoredChoice() { prefs stores LIGHT; manager.applySaved(); verify { nightMode.apply(AppearanceMode.LIGHT) } }
```

- [ ] **Step 2: Run and watch them fail**: `--tests '*ThemePreferenceManagerTest'`.
- [ ] **Step 3: Implement** as above.
- [ ] **Step 4: Run** the test, then `./gradlew assembleDebug`. Expected: PASS, and the build succeeds.
- [ ] **Step 5: Commit**: `git commit -m "Apply the saved light or dark choice before the first frame"`

### Task B2: Home keeps its listeners when the session refreshes

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/dashboard/DashboardViewModel.kt:101-118`
- Test: `DashboardViewModelTest.kt`

**Interfaces:**
- Consumes: `UserSession(uid, email, idToken, activeCircleId, …)` from `authRepository.userSession`.
- Produces: `sessions` maps each emission to `Session(user.uid, user.email, lastVisitFor(user.uid))` before `distinctUntilChanged()`, and drops the `UserSession` from the pair, which nothing reads.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun sessionRefresh_withTheSameUser_doesNotRestartHomesListeners() = runTest {
    createViewModel(); advanceUntilIdle()
    userSessionFlow.value = sampleUser.copy(idToken = "refreshed", activeCircleId = "other")
    advanceUntilIdle()
    verify(exactly = 1) { observeRecentTransactionsUseCase(fundId, any()) }
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*DashboardViewModelTest'`. Expected: called 2 times.
- [ ] **Step 3: Implement** the map-then-distinct change.
- [ ] **Step 4: Run**: Expected: PASS, and the existing Dashboard tests still pass.
- [ ] **Step 5: Commit**: `git commit -m "Home keeps its listeners when the sign-in session refreshes"`

### Task B3: Home's member count matches Your circles; the CircleNavigation comment

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/presentation/screens/dashboard/MembersLine.kt:19`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/navigation/CircleNavigation.kt:10`
- Test: `MembersLineTest.kt`

**Interfaces:**
- Consumes: `MemberStatus.countsAsMember` (ACTIVE or PENDING).
- Produces: `MembersLine.build` filters on `it.status.countsAsMember`. Its KDoc says "active and invited members".

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun invitedMembers_countOnHome_asOnYourCircles() {
    val line = MembersLine.build(listOf(active("a"), pending("b"), inactive("c"), left("d")), selfEmail = "a@x.com")
    assertThat(line.count).isEqualTo(2)
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*MembersLineTest'`. Expected: 1.
- [ ] **Step 3: Implement.** Also change the comment at CircleNavigation.kt:10 to `Hub -> Dashboard -> circle screens (Activity, Members, Settings) -> detail screens`.
- [ ] **Step 4: Run**: Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Home counts invited members, as Your circles does"`

### Task B4: A quiet placeholder after half a second of loading

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/LoadingPlaceholder.kt`
- Modify: `screens/hub/CircleHubScreen.kt:144`, `screens/dashboard/DashboardScreen.kt:182`, `screens/ledger/LedgerScreen.kt` (its loading branch), `screens/detail/TransactionDetailScreen.kt:127`, `screens/members/detail/MemberDetailScreen.kt` (its loading branch)
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/LoadingPlaceholderTest.kt` (new)

**Interfaces:**
- Produces: `@Composable fun LoadingPlaceholder(modifier: Modifier = Modifier, rows: Int = 3)`. It waits `LOADING_PLACEHOLDER_DELAY_MS = 500L` in a `LaunchedEffect`, then shows a `Panel` of `rows` blank rows. Each row is a 48dp tall line in `FundCircleTheme.colors.avatar` at reduced alpha, with no text. It carries `testTag("loading_placeholder")` and `contentDescription` from a new string `common_loading` ("Loading"). In lazy lists it is placed as `item(key = "loading") { LoadingPlaceholder(Modifier.animateItem()) }`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun showsNothingForTheFirstHalfSecond() {
    rule.mainClock.autoAdvance = false
    rule.setContent { FundCircleTheme { LoadingPlaceholder() } }
    rule.mainClock.advanceTimeBy(400)
    rule.onNodeWithTag("loading_placeholder").assertDoesNotExist()
}
@Test fun showsThePlaceholderAfterHalfASecond() { /* advanceTimeBy(600) → assertExists() */ }
```

- [ ] **Step 2: Run and watch them fail**: `--tests '*LoadingPlaceholderTest'`. Expected: compile failure.
- [ ] **Step 3: Implement**, and replace each `-> Unit // Quiet while loading (spec 10).` branch with the placeholder.
- [ ] **Step 4: Run** `--tests '*LoadingPlaceholderTest' --tests '*CircleHubScreenTest' --tests '*DashboardScreenTest' --tests '*ActivityScreenTest' --tests '*EntryScreenTest' --tests '*MemberScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Show a quiet placeholder when a screen takes more than half a second to load"`

### Task B5: Snackbars sit above the floating button; New entry's handle clears the status bar

**Files:**
- Modify: `screens/dashboard/HomeLayout.kt` (add the function below)
- Modify: the `SnackbarHost` in `DashboardScreen.kt:113-118`, `LedgerScreen.kt:118-123` and `MembersRosterScreen.kt:90-95`
- Modify: `screens/transaction/RecordTransactionSheet.kt:131-152` (the `ModalBottomSheet`)
- Test: `HomeLayoutTest.kt`

**Interfaces:**
- Produces: `fun HomeLayout.snackbarLift(showsFloatingButton: Boolean): Dp`. It returns `FloatingButtonGap + DesignTokens.PrimaryButtonHeight + 8.dp` when the button shows, else `0.dp`. Each `SnackbarHost` adds `.padding(bottom = HomeLayout.snackbarLift(<that screen's flag>))` after `windowInsetsPadding(WindowInsets.navigationBars)`. Members uses its Add member button flag.
- New entry sheet: pass `contentWindowInsets = { WindowInsets.statusBars }` (or the material3 1.3 equivalent `windowInsets = WindowInsets.statusBars`), so the drag handle sits below the status bar at full height.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun snackbarLift_clearsTheFloatingButton_onlyWhenItShows() {
    assertThat(HomeLayout.snackbarLift(showsFloatingButton = true)).isEqualTo(HomeLayout.FloatingButtonGap + DesignTokens.PrimaryButtonHeight + 8.dp)
    assertThat(HomeLayout.snackbarLift(showsFloatingButton = false)).isEqualTo(0.dp)
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*HomeLayoutTest'`.
- [ ] **Step 3: Implement**, then apply it to the three hosts and the New entry insets.
- [ ] **Step 4: Run** `--tests '*HomeLayoutTest' --tests '*DashboardScreenTest' --tests '*ActivityScreenTest' --tests '*MembersScreenTest' --tests '*NewEntrySheetTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Snackbars sit above the floating button; New entry's handle clears the status bar"`

**PR B phone check:**
- Set Dark in the app while the phone is in Light, then force-stop and relaunch: no light flash.
- Throttle the network (airplane mode, then off): the placeholder appears only after a pause.
- Save an entry on Home: the snackbar sits above Add entry.
- Open New entry and drag it to full height: the handle sits below the clock.

---

## PR C: Activity and Entry (branch `fix/activity-and-entry`)

### Task C1: Each Activity row animates on its own

**Files:**
- Modify: `screens/ledger/LedgerScreen.kt:303-333` (`monthItems`)
- Modify: `components/Panel.kt` (add `PanelSegment`)
- Test: `ActivityScreenTest.kt`, `ActivityScreenshotTest` (re-record)

**Interfaces:**
- Produces: `@Composable fun PanelSegment(position: SegmentPosition, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)` with `enum class SegmentPosition { ONLY, FIRST, MIDDLE, LAST }`. It draws the panel background, with the panel's corner radius only on the outer corners for its position, so stacked segments look like one `Panel`.
- `monthItems` emits the label item plus one `item(key = "$key-${entry.id}")` per entry. Each is a `PanelSegment(position(index, size), Modifier.animateItem())` that holds one `EntryRow(showDivider = index > 0)`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun eachEntry_isItsOwnListItem() {
    setActivity(months = listOf(month(entries = listOf(dep("d1"), dep("d2")))))
    rule.onNode(hasScrollToKeyAction()).performScrollToKey("month-2026-11-d2") // key exists only when each entry is an item
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*ActivityScreenTest'`. Expected: the key isn't found.
- [ ] **Step 3: Implement**, then re-record the screenshots: `./gradlew :app:recordRoborazziDebug --tests '*ActivityScreenshotTest'`. Compare the panel shape by eye with the previous images: it should look identical.
- [ ] **Step 4: Run** `--tests '*Activity*'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Each Activity row is its own list item, so single rows animate"`

### Task C2: The export month list follows the calendar

**Files:**
- Modify: `screens/ledger/LedgerViewModel.kt:99` and `:106`
- Test: `LedgerViewModelTest.kt`

**Interfaces:**
- Produces: `ReturnedToActivity -> setState { copy(now = clock.now()).withMonths() }` and `OpenExport -> setState { copy(now = clock.now(), export = ExportSheetState()).withMonths() }`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun openingExport_inANewMonth_offersThatMonth() = runTest {
    clockNow = at(2026, 11, 30); createViewModel(); advanceUntilIdle()
    clockNow = at(2026, 12, 1)
    viewModel.onAction(LedgerUiAction.OpenExport)
    assertThat(viewModel.uiState.value.pickableMonths.first()).isEqualTo(YearMonth.of(2026, 12))
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*LedgerViewModelTest'`.
- [ ] **Step 3: Implement.** **Step 4: Run** (expected PASS). **Step 5: Commit**: `git commit -m "The export month list follows the calendar"`

### Task C3: Export waits until entries have loaded

**Files:**
- Modify: `screens/ledger/LedgerViewModel.kt` (`export()`, :187), `ExportSheet.kt:181`, `LedgerScreen.kt:174-178`
- Test: `LedgerViewModelTest.kt`, `ActivitySheetsTest.kt`

**Interfaces:**
- Produces: `val LedgerUiState.canExport: Boolean get() = !isLoading && loadError == null`. `export()` returns early unless `canExport`. The Export button uses `enabled = state.canExport && !sheet.isExporting`, and the toolbar Export icon uses `enabled = state.canExport`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun export_whileEntriesAreLoading_doesNothing() = runTest { /* deposits flow hasn't emitted; OpenExport; Export → exportLedgerUseCase never called */ }
@Test fun export_afterALoadErrorAndRetry_works() = runTest { /* loadError set, Retry, flows emit, Export → called once */ }
@Test fun exportButton_isOffUntilEntriesLoad() { /* ActivitySheetsTest: state.isLoading = true → "Export CSV" assertIsNotEnabled() */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run**: `--tests '*LedgerViewModelTest' --tests '*ActivitySheetsTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Export waits until entries have loaded"`

### Task C4: Entry tells "not found" apart from "could not load", with Retry

**Files:**
- Modify: `screens/detail/TransactionDetailContract.kt`, `TransactionDetailViewModel.kt:165-205`, `TransactionDetailScreen.kt:120-127`, `strings.xml`
- Test: `TransactionDetailViewModelTest.kt`, `EntryScreenTest.kt`

**Interfaces:**
- Produces:
  - `enum class EntryLoadProblem { NOT_FOUND, NOT_ALLOWED, FAILED }` and `TransactionDetailUiState.loadProblem: EntryLoadProblem?`, which replaces the load use of `errorMessage`. `errorMessage` stays for reversal errors.
  - `TransactionDetailUiAction.Retry`: clears `loadProblem` and calls `observeEntry()`, which the view model's two loader blocks are extracted into.
  - Screen: NOT_FOUND shows `entry_unavailable_title` + `entry_error_not_found`, no action. NOT_ALLOWED shows `entry_unavailable_title` + `error_not_authorized`. FAILED shows the new `entry_error_load_title` ("Could not load this entry") + `members_error_message` ("Check your connection and try again.") + `home_retry` → `Retry`.
  - Remove `entry_error_loading` if nothing else uses it.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun aNetworkFailure_offersRetry_andRetryLoadsAgain() = runTest { /* flow throws IOException → loadProblem FAILED; Retry → observeDepositUseCase called twice */ }
@Test fun aMissingEntry_isNotFound_withNoRetry() = runTest { /* flow emits null → NOT_FOUND */ }
@Test fun failedLoad_showsRetry() { /* EntryScreenTest: loadProblem FAILED → "Could not load this entry" and "Try again" exist */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run**: `--tests '*TransactionDetailViewModelTest' --tests '*EntryScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Entry tells a missing entry apart from a failed load, and offers Retry"`

### Task C5: A pasted reason is cut to 250; search matches what the screen shows

**Files:**
- Modify: `screens/detail/ReverseEntrySheet.kt:122`
- Modify: `screens/ledger/ActivityList.kt:85-91`, `LedgerContract.kt`, `LedgerViewModel.kt`, `LedgerScreen.kt`
- Test: `ReverseEntrySheetTest.kt`, `ActivityListTest.kt`, `LedgerViewModelTest.kt`

**Interfaces:**
- Produces:
  - Reverse entry: `onValueChange = { reason = it.take(MAX_REASON) }`.
  - `data class SearchLabels(val methods: Map<PaymentMethod, String> = emptyMap(), val categories: Map<ExpenseCategory, String> = emptyMap())`.
  - `ActivityList.build(..., labels: SearchLabels = SearchLabels())`. `matches` also checks `labels.methods[paymentMethod]` for both kinds and `labels.categories[category]` for expenses. It keeps `category?.wireValue` as a fallback when no label is known.
  - `LedgerUiAction.SetSearchLabels(val labels: SearchLabels)`: the view model stores the labels in state and rebuilds through `updateList`. `LedgerScreen` sends it once from a `LaunchedEffect(Unit)`, building the maps with `PaymentMethod.entries.associateWith { it.asUiText().asString(context) }` and the same for `ExpenseCategory`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun pastingALongReason_keepsTheFirst250Characters() { /* performTextInput("x".repeat(300)) → field text length 250 */ }
@Test fun search_findsAnEntryByItsShownPaymentMethod() {
    val months = ActivityList.build(listOf(deposit(method = PaymentMethod.BANK_TRANSFER)), emptyList(), kind, ActivityFilters(), "bank", zone,
        SearchLabels(methods = mapOf(PaymentMethod.BANK_TRANSFER to "Bank transfer")))
    assertThat(months.flatMap { it.entries }).hasSize(1)
}
@Test fun search_findsAnExpenseByItsShownCategory() { /* label "Office supplies" for the category; query "office" finds it */ }
@Test fun search_withoutLabels_stillMatchesTheStoredCategory() { /* fallback, Review Focus 4 */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run**: `--tests '*ReverseEntrySheetTest' --tests '*ActivityListTest' --tests '*LedgerViewModelTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Cut a pasted reason to 250 characters; search matches the shown method and category"`

**PR C phone check:**
- Rows slide in one at a time when a filter changes.
- Search "bank" finds a bank-transfer entry.
- Export is off while the list is still loading.
- Open an entry offline after the app was cleared: "Could not load this entry" with Try again.
- Paste 300 characters into Reason: it keeps 250.

---

## PR D: New entry, Members and Member (branch `fix/people-and-new-entry`)

### Task D1: The admin sees a member's number in Details; your own page shows only My details

**Files:**
- Modify: `screens/members/detail/MemberPage.kt:75` and `details()`
- Modify: `strings.xml` (`member_fact_number`: "Member number")
- Test: `MemberPageTest.kt`

**Interfaces:**
- Produces:
  - `details = if (isAdmin && !isSelf) details(member, kyc, isNidRevealed) else null`.
  - `details()` puts `MemberDetailFact(R.string.member_fact_number, text(member.memberId))` first.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun admin_seesTheMembersNumberFirst() { /* build for another member, isAdmin = true → details.first().label == member_fact_number, value "FC-002" */ }
@Test fun admin_onTheirOwnPage_hasNoDetailsPanel() { /* isAdmin = true, isSelf = true → details == null */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*MemberPageTest' --tests '*MemberScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "Show the member number to the admin; your own page shows only My details"`

### Task D2: A failed details load says so; details load once per member

**Files:**
- Modify: `screens/members/detail/MemberDetailContract.kt`, `MemberDetailViewModel.kt:104-121`, `MemberDetailScreen.kt:222-235`, `MemberPage.kt`, `strings.xml`
- Test: `MemberDetailViewModelTest.kt`, `MemberScreenTest.kt`

**Interfaces:**
- Produces:
  - `MemberDetailUiState.kycFailed: Boolean`.
  - `MemberDetailUiAction.RetryDetails`.
  - The view model loads KYC only when `member.userId != kycLoadedFor`. On failure it sets `kycFailed = true` and doesn't record `kycLoadedFor`, so `RetryDetails` (or the next member change) loads again.
  - `MemberPageContent.detailsFailed: Boolean`. When it is true, the screen shows the Details panel with one `LinkRow(text = member_details_failed /* "Could not load these details. Try again." */, onClick = RetryDetails)` instead of the facts.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun detailsLoad_onceForTheSameMember() = runTest { /* member flow emits the same member twice (lastActiveAt changes) → getMemberKycUseCase called once */ }
@Test fun detailsLoadFailure_isShownAsFailed_andRetryLoadsAgain() = runTest { /* first call fails → kycFailed; RetryDetails → called twice; success → kycFailed false */ }
@Test fun failedDetails_showTryAgain_notNotProvided() { /* MemberScreenTest: detailsFailed → "Could not load these details. Try again." exists; "Not provided yet" doesn't */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*MemberDetailViewModelTest' --tests '*MemberScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "A failed details load says so and can be retried; details load once per member"`

### Task D3: "Not in the circle" stops blaming the connection

**Files:**
- Modify: `MemberDetailScreen.kt:120-125`, `MemberDetailContract.kt` (`loadErrorIsNotFound: Boolean`, or an enum like C4's)
- Test: `MemberScreenTest.kt`

**Interfaces:**
- Produces: when the member isn't found, `EmptyState(title = member_error_not_found)` shows with no message and no action. Other failures keep `members_error_message` and Retry.

- [ ] **Step 1: Write the failing test**: not found → "Check your connection and try again." doesn't exist, and "Try again" doesn't exist.
- [ ] **Step 2: Run and watch it fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*MemberScreenTest' --tests '*MemberDetailViewModelTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "A member who isn't in the circle is no longer blamed on the connection"`

### Task D4: New entry: near-limit counters and the locked notice

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/CharactersLeft.kt`
- Modify: `screens/transaction/RecordTransactionSheet.kt`, `strings.xml` (plural `characters_left`: "%d left")
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/CharactersLeftTest.kt` (new), `NewEntrySheetTest.kt`

**Interfaces:**
- Produces:
  - `fun charactersLeftToShow(length: Int, max: Int, showWithin: Int = 20): Int?` returns `max - length` when it is in `0..showWithin`, else `null`.
  - `@Composable fun CharactersLeft(length: Int, max: Int, modifier: Modifier = Modifier)` renders that number in Ink 3 (`colorScheme.outline`), `rowDetail` style, end-aligned, and draws nothing when null.
  - New entry places it under the What for, Paid by and Note rows (max 250).
  - When `state.isCircleLocked`, the sheet shows `StatusLine` with the existing locked text ("This circle is locked. No new entries."; string `home_locked`) above the form, and the Save button is disabled.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun counter_showsOnlyNearTheLimit() {
    assertThat(charactersLeftToShow(200, 250)).isNull()
    assertThat(charactersLeftToShow(231, 250)).isEqualTo(19)
    assertThat(charactersLeftToShow(250, 250)).isEqualTo(0)
}
@Test fun lockedCircle_showsTheNoticeAndTurnsSaveOff() { /* NewEntrySheetTest: isCircleLocked = true → locked text exists, "Save deposit" assertIsNotEnabled() */ }
@Test fun longNote_showsCharactersLeft() { /* note of 240 chars → "10 left" exists */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*CharactersLeftTest' --tests '*NewEntrySheetTest' --tests '*RecordTransactionViewModelTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "New entry shows characters left near the limit and says when the circle is locked"`

**PR D phone check:**
- Another member's page as admin: the Member number row comes first.
- Your own page as admin: only My details.
- Airplane mode on a member page before its details load: "Could not load these details. Try again.", which works once back online.
- Type near 250 characters in a Note: the counter appears.
- Lock the circle from the terminal with the gcloud `curl` PATCH while New entry is open: the notice appears and Save turns off. Then unlock.

---

## PR E: Settings, My details, New circle, Sign in and clean-up (branch `fix/settings-and-cleanup`)

### Task E1: The Lock dialog keeps the action it opened with

**Files:**
- Modify: `screens/settings/SettingsContract.kt:26`, `SettingsViewModel.kt:129, 141, 195-210`, `SettingsScreen.kt:211-221`
- Test: `SettingsViewModelTest.kt`, `CircleSettingsScreenTest.kt`

**Interfaces:**
- Produces:
  - `enum class LockDialog { LOCK, UNLOCK }`, and `SettingsUiState.lockDialog: LockDialog?`, which replaces `showLockDialog`.
  - `OpenLockDialog` sets it from the current `isCircleLocked`. The confirm path locks when `lockDialog == LOCK`, not from `!isCircleLocked`.
  - The screen reads its title, message and button from `lockDialog`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun lockDialog_keepsItsAction_whenTheCircleChangesWhileItIsOpen() = runTest {
    circleFlow.value = circle(isLocked = false); viewModel.onAction(SettingsUiAction.OpenLockDialog)
    circleFlow.value = circle(isLocked = true); advanceUntilIdle()
    assertThat(viewModel.uiState.value.lockDialog).isEqualTo(LockDialog.LOCK)
}
@Test fun confirmingLock_locksEvenIfTheSnapshotFlippedFirst() = runTest { /* → toggleCircleLockUseCase(fundId, true) */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*SettingsViewModelTest' --tests '*CircleSettingsScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "The Lock dialog keeps the action it opened with"`

### Task E2: My details: no keyboard after the Relationship list; the National ID field is focused

**Files:**
- Modify: `screens/profile/ProfileEditScreen.kt` (the Relationship `FieldRow` click, `NidSheet` at :222-250)
- Test: `MyDetailsScreenTest.kt`

**Interfaces:**
- Consumes: `FieldInputRow(autoFocus = true)` from Task A3.
- Produces: the Relationship row's `onClick` calls `LocalFocusManager.current.clearFocus()` before `onAction(ProfileEditUiAction.OpenRelationSheet)`. The National ID sheet's `FieldInputRow` passes `autoFocus = true`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun openingRelationship_clearsFocusFromTheNomineeName() { /* focus nominee Name, click Relationship → nominee Name assertIsNotFocused() */ }
@Test fun nationalIdSheet_focusesItsField() { /* state.showNidSheet = true → the ID field assertIsFocused() */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*MyDetailsScreenTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "My details: no keyboard after picking a relationship; the ID sheet focuses its field"`

### Task E3: New circle: counters, the offline line, and fields locked while creating

**Files:**
- Modify: `screens/create/CreateCircleScreen.kt:100-135`, `CreateCircleContract.kt`, `CreateCircleViewModel.kt`
- Test: `NewCircleScreenTest.kt`, `CreateCircleViewModelTest.kt`

**Interfaces:**
- Consumes: `FieldInputRow(enabled = …)` from A3, `CharactersLeft` from D4. **Order:** PR E is built after PR D merges.
- Produces:
  - Name gets `CharactersLeft(max = 50)` and What it is for gets `CharactersLeft(max = 250)`.
  - When `state.isOffline`, a `StatusLine` reads the existing offline text ("Offline. Showing saved data.", string `home_offline`).
  - While `isLoading`, both inputs have `enabled = false` and the Currency row's `onClick` is null.
  - `DismissError` is removed from the contract and the view model (it is never sent).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun whileCreating_fieldsAndCurrencyCantChange() { /* isLoading = true → name field assertIsNotEnabled(); Currency row has no click action */ }
@Test fun offline_showsTheOfflineLine() { /* isOffline = true → "Offline. Showing saved data." exists */ }
@Test fun longName_showsCharactersLeft() { /* name of 40 chars → "10 left" exists */ }
```

- [ ] **Step 2: Run and watch them fail.** **Step 3: Implement.** **Step 4: Run** `--tests '*NewCircleScreenTest' --tests '*CreateCircleViewModelTest'`. Expected: PASS.
- [ ] **Step 5: Commit**: `git commit -m "New circle: characters left, the offline line, and fields locked while creating"`

### Task E4: Sign in error grows with the text; unused leftovers go

**Files:**
- Modify: `screens/auth/AuthScreen.kt:86, :141`, `AuthViewModel.kt` (:69, :83, :103, :107), `AuthContract.kt`, `domain/model/FundCircleError.kt:30`, `strings.xml` (`auth_error_cancelled`), `presentation/theme/DesignTokens.kt:17`, `presentation/theme/Shape.kt:13`
- Test: `SignInScreenTest.kt`, `AuthViewModelTest.kt`, `DesignTokensAndAtomsTest.kt`, `ShapesTest.kt`

**Interfaces:**
- Produces:
  - Sign in: `Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 12.dp))`.
  - Remove `AuthUiEffect.ShowSnackbar` and its three sends, the `SignInCancelled` branch and the `FundCircleError.Authorization.SignInCancelled` object (only if `grep -rn SignInCancelled app/src` finds no other user), the string `auth_error_cancelled`, and `DesignTokens.PillShape` with its test assertion and comment mentions.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun longError_atLargeText_isNotCut() {
    // @Config(fontScale = 2f); a three-line error
    rule.onNodeWithText(longError).assertHeightIsAtLeast(/* 3 lines at 2x */ 60.dp)
}
```

- [ ] **Step 2: Run and watch it fail**: `--tests '*SignInScreenTest'`. Expected: 36dp.
- [ ] **Step 3: Implement** the height change, then delete the leftovers and their test references.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest lintDebug`. Expected: PASS, with no `UnusedResources` warning for the removed string.
- [ ] **Step 5: Commit**: `git commit -m "Sign in errors grow with the text; remove unused leftovers"`

### Task E5: WordingTest catches more symbols and any case of the app name; no release unit tests

**Files:**
- Modify: `app/src/test/java/com/fundcircle/app/WordingTest.kt:29, :40`
- Modify: `app/build.gradle.kts` (add an `androidComponents { beforeVariants(selector().withBuildType("release")) { it.enableUnitTest = false } }` block; in AGP 8.9 use the `HostTestBuilder` API if `enableUnitTest` is deprecated)
- Test: `WordingTest.kt` itself

**Interfaces:**
- Produces:
  - `decorative(cp)` adds `0x2300..0x23FF`, `0x25A0..0x25FF`, `0x2B00..0x2BFF`, and `cp == 0x2022 || cp == 0x2122 || cp == 0x2139 || cp == 0x20E3 || cp == 0x200D`.
  - The app-name check becomes `value.contains("fund circle", ignoreCase = true)`.

- [ ] **Step 1: Write the failing checks.** Move the two predicates to private top-level functions `isDecorative(cp: Int)` and `namesTheApp(value: String)`, and add `@Test fun checksCatchKnownBadValues()` that runs them on literal samples, so the rules are themselves tested: `"⏰ Reminder"`, `"▶ Play"`, `"⭐"`, `"• dot"`, `"FUND CIRCLE"` must each count as bad, and `"৳500 – €20…"` must not.
- [ ] **Step 2: Run and watch it fail**: `--tests '*WordingTest'`.
- [ ] **Step 3: Implement** the ranges and the case-insensitive check. Then add the `androidComponents` block.
- [ ] **Step 4: Run** `--tests '*WordingTest'`, then `./gradlew tasks --all | grep -c testReleaseUnitTest`. Expected: PASS, and 0.
- [ ] **Step 5: Commit**: `git commit -m "WordingTest catches more symbols and any case of the app name; drop release unit tests"`

**PR E phone check:**
- Lock and Unlock: the dialog title doesn't flip while it saves.
- My details: pick a relationship, and the keyboard stays closed; open National ID, and the keyboard opens on its field.
- New circle offline: the offline line shows, and the fields freeze while creating.
- Sign in error at the largest text size (Settings › Display size and text): fully visible.

---

## Order and hand-off

A → B → C → D → E, one PR at a time, each merged before the next branch is cut, because A's components and D's `CharactersLeft` are used later. B, C and D only depend on A, so they could run in parallel worktrees after A merges. E needs A and D.
