# Redesign PR 5: Circle settings, My details, New circle, Sign in and the clean-up — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the last four screens in direction C, put every confirmation on the shared dialog, delete the old components, styles and strings nothing uses, and walk the whole app on a phone in both modes.

**Architecture:** Each screen keeps its route and view model (`SettingsViewModel`, `ProfileEditViewModel`, `CreateCircleViewModel`, `AuthViewModel`). Choices that open a list (Appearance, Currency, Relationship, Transfer admin role) use one new shared `ChoiceSheet`. It follows the Back pattern PR 4 and PR 28 settled on: the sheet's own Back is off, and a `BackHandler` in the content decides. View-model changes are tested with plain unit tests; screens get Robolectric Compose tests and Roborazzi screenshots. The last tasks delete what nothing uses, and add a test that keeps the old wording out of `strings.xml`.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (Material 3 1.3; `ModalBottomSheet` runs in its own window, and its own Back hides the sheet without asking `confirmValueChange`), Navigation Compose 2.8, Hilt, Firestore, JUnit 4 + Truth + MockK + Turbine, Robolectric 4.13 with Compose UI tests and Roborazzi.

**Spec:** [`docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`](../specs/2026-11-30-redesign-direction-c-design.md), sections 6.1, 6.11 to 6.14, 4.4 (deletions), 7 (wording) and 9 (PR 5). Components from PR 1: [`docs/Design_Tokens.md`](../../Design_Tokens.md) section 4.

**Branch:** `feat/redesign-settings` from `main`. PR 5 targets `main`.

## Global Constraints

- Everything in the PR 1 to PR 4 plans' Global Constraints still holds:
  - Min SDK 26, target 36;
  - strings in `strings.xml` (Invariant 6, `scripts/check_hardcoded_strings.py` passes); view models emit `UiText` and never a raw exception message;
  - colours only from the theme (Invariant 7);
  - touch targets ≥ 40dp, 48dp for primary actions; `Modifier.animateItem()` on lazy items;
  - sentence case, no emoji;
  - `./scripts/verify.sh` passes at the end of every task.
- Writes are unchanged:
  - `LeaveCircleUseCase`, `TransferAdminOwnershipUseCase`, `FundRepository.toggleCircleLock`, `UpdateMemberKycUseCase`, `CreateCircleUseCase` and sign-in;
  - no changes to `firestore.rules`, `firestore.indexes.json` or any DTO.
- Today's rules stay:
  - National ID is 10, 13 or 17 digits and shown masked;
  - nominee name 3 to 100 characters; nominee phone 11 digits; relationship required;
  - circle name 3 to 50 characters, description at most 250;
  - the admin cannot leave without handing over the role;
  - at most five circles (`CircleLimitReached`);
  - the currency cannot change after creation.
- Errors appear only after the action is tried (Save, Create circle, Sign in), never while typing.
- Every bottom sheet in this PR uses `ModalBottomSheetProperties(shouldDismissOnBackPress = false)` plus a `BackHandler` in its content. Every confirmation uses `ConfirmDialog`.
- Wording (spec 7):
  - screen and row names: "Circle settings", "My details", "Appearance", "Currency", "Transfer admin role", "Lock circle", "Unlock circle", "Leave circle", "New circle", "Create circle";
  - currency names: "Taka (৳)", "US dollar ($)", "Euro (€)";
  - no "Fund Circle" as a thing in the app (the app name stays), no "Stakeholder", "Ledger", "Transaction", "KYC" or "Governance".
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **The admin taps Leave circle:** they are told to hand over the admin role first, and nothing is written. A member who leaves lands on Your circles. Pinned by `leave_asAdmin_explainsAndWritesNothing` and `leave_asMember_confirmThenGoesToYourCircles` (Task 6).
2. **Transfer admin role with no one able to take over, then with someone:** the sheet says "No one else can take over yet". Choosing a member asks once, with their name. After the transfer the admin panel disappears from this screen. Pinned by `transferSheet_noCandidates_saysSo`, `transfer_confirmNamesTheMember`, `transfer_success_hidesAdminPanel` (Tasks 6 and 7).
3. **My details opened and left unchanged, or changed and changed back:** Save stays off; it turns on only when a value really differs from what was loaded. Pinned by `save_offUntilSomethingChanges`, `save_offAgainWhenChangedBack` (Task 4).
4. **A National ID never shown in full:** the screen shows only the mask. Typing a new one replaces it; leaving it alone keeps the stored number on save. Pinned by `nid_untouched_savesTheStoredNumber`, `nid_neverRenderedInFull` (Tasks 4 and 5).
5. **Back on a sheet or dialog in the middle of an action** (lock, transfer, leave, save, create): nothing is left on screen that cannot be closed, and the action is not sent twice. Pinned by `choiceSheet_back_closes`, `dialog_busy_disablesButtons` (Tasks 1 and 7) and the phone walk in Task 9.

---

### Task 1: Shared ChoiceSheet and a PrimaryButton icon

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/ChoiceSheet.kt`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/components/Buttons.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/ChoiceSheetTest.kt`

**Interfaces:**

```kotlin
/**
 * A sheet that lists choices as CheckRows (or plain rows with a detail line). Choosing one calls
 * [onChoose] and then [onDismiss]. The sheet's own Back is off; Back in the content closes it.
 */
@Composable fun <T> ChoiceSheet(
    title: String,
    choices: List<T>,
    label: @Composable (T) -> String,
    selected: T?,
    onChoose: (T) -> Unit,
    onDismiss: () -> Unit,
    detail: ((T) -> String?)? = null,
    emptyText: String? = null        // shown in place of the list when choices is empty
)

/** Stateless content of the sheet, for tests and screenshots. */
@Composable internal fun <T> ChoiceSheetContent(/* same parameters */)

// Buttons.kt
fun PrimaryButton(..., leading: (@Composable () -> Unit)? = null)   // drawn before the text, 8dp gap
```

- [ ] **Step 1: Write the failing tests** (in `ChoiceSheetTest`)

```kotlin
@Test fun choosing_callsOnChooseThenOnDismiss()
@Test fun selected_isChecked()
@Test fun detail_isShownUnderTheLabel()
@Test fun empty_showsEmptyText()
@Test fun choiceSheet_back_closes()          // createAndroidComposeRule<ComponentActivity>; onBackPressed -> onDismiss once
@Test fun primaryButton_drawsLeadingBeforeText()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*ChoiceSheetTest'`. Expected: FAIL, unresolved `ChoiceSheet`.
- [ ] **Step 3: Write `ChoiceSheet` (SheetBar with the title, one Panel of rows) and the `leading` slot**
- [ ] **Step 4: Run and see them pass** — same command. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Add a shared ChoiceSheet and a leading icon on PrimaryButton"`

---

### Task 2: Sign in

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/screens/auth/AuthScreen.kt`
- Modify: `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/auth/SignInScreenTest.kt`

**Interfaces:**
- Consumes: Task 1's `PrimaryButton(leading = { GoogleIcon(size = 20.dp) })`; `AuthViewModel` and `AuthUiState` unchanged.
- Produces: `AuthScreen(onNavigateToHub, onNavigateToDashboard, modifier, viewModel, googleAuthClient)`, signature unchanged. Also a stateless `SignInContent(state: AuthUiState, onSignIn: () -> Unit, modifier)`.

Layout (spec 6.1):
1. The app name in `FundCircleType.screenTitle`, vertically centred.
2. One sentence in Ink 2: `sign_in_sentence` "Keep your group's money in one clear record."
3. Near the bottom: `PrimaryButton` "Continue with Google" (`sign_in_google`) with the Google mark. While signing in it reads "Signing in…" and is disabled.
4. An error (`state.errorMessage`) shows under the button in Danger, with a polite live region, instead of a snackbar.

Remove: `BrandLogo`, the subtitle, the description paragraph, the Credential Manager notice and the offline banner. Offline shows up as the network error after tapping. Error strings get the new wording:
- `auth_error_network`: "No connection. Check your internet and try again."
- `auth_error_sign_in_failed`: "Could not sign in. Try again."
- `auth_error_session_expired`: "Your session ended. Sign in again."
- a cancelled sign-in shows nothing.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun shows_appName_sentence_andGoogleButton_only()   // no other text nodes
@Test fun tap_sendsSignIn()
@Test fun signingIn_disablesButton_andSaysSigningIn()
@Test fun error_showsUnderTheButton()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*SignInScreenTest'`. Expected: FAIL.
- [ ] **Step 3: Rewrite the screen; update `AuthViewModelTest` only where error strings were renamed**
- [ ] **Step 4: Run** — `./gradlew :app:testDebugUnitTest --tests '*SignInScreenTest' --tests '*AuthViewModelTest'`. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Rebuild Sign in: the name, one sentence, and Google"`

---

### Task 3: New circle

**Files:**
- Modify: `.../screens/create/CreateCircleContract.kt`, `.../CreateCircleViewModel.kt`, `strings.xml`
- Rewrite: `.../screens/create/CreateCircleScreen.kt`
- Test: `CreateCircleViewModelTest.kt` (update), `app/src/test/java/com/fundcircle/app/presentation/screens/create/NewCircleScreenTest.kt`

**Interfaces:**
- State changes:
  - `nameError` and `descriptionError` are set only by `CreateClicked`; typing clears that row's error;
  - `isCreateEnabled` becomes `!isLoading`;
  - add `showCurrencySheet: Boolean`;
  - add the actions `OpenCurrencySheet` and `DismissCurrencySheet`.
- Failures map to strings, never `error.message`:
  - `CircleLimitReached` → `circle_error_limit_reached`, reworded "You can be in up to five circles.";
  - a network failure → `auth_error_network`;
  - anything else → `new_circle_error_create` "Could not create the circle. Try again.";
  - `generalError` shows on the screen. The `ShowSnackbar` effect is removed.
- `CreateCircleRoute(onNavigateToDashboard, onNavigateBack, modifier, viewModel)`, signature unchanged. Also a stateless `NewCircleScreen(state, onAction, modifier)`.

Layout (spec 6.13):
1. TopBar with back.
2. ScreenTitle "New circle".
3. One panel:
   - Name (`FieldInputRow`, words capitalisation, Next);
   - Currency (`FieldRow`, value "Taka (৳)" / "US dollar ($)" / "Euro (€)", chevron, opens a `ChoiceSheet`);
   - What it is for (`FieldInputRow`, placeholder "Optional", single line).
4. Under the panel in Ink 2: "The currency cannot be changed later."
5. The general error in Danger.
6. `PrimaryButton` "Create circle". While creating it reads "Creating circle…" and is disabled.

Strings: `currency_bdt` "Taka (৳)", `currency_usd` "US dollar ($)", `currency_eur` "Euro (€)". These are also used by Settings in Task 7.

- [ ] **Step 1: Write the failing tests**

```kotlin
// CreateCircleViewModelTest
@Test fun typing_aShortName_showsNoErrorUntilCreate()
@Test fun create_shortName_showsNameError_andWritesNothing()
@Test fun failure_unknown_neverShowsRawMessage()
@Test fun failure_limit_saysUpToFiveCircles()
// NewCircleScreenTest
@Test fun showsNameCurrencyWhatFor_andTheCurrencySentence()
@Test fun currencyRow_opensTheSheet_andChoosingEuroSendsIt()
@Test fun creating_disablesTheButton()
@Test fun error_showsOnScreen()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*CreateCircleViewModelTest' --tests '*NewCircleScreenTest'`. Expected: FAIL.
- [ ] **Step 3: Change the view model and rewrite the screen**
- [ ] **Step 4: Run and see them pass** — same command. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Rebuild New circle"`

---

### Task 4: My details, the view model

**Files:**
- Modify: `.../screens/profile/ProfileEditContract.kt`, `.../ProfileEditViewModel.kt`, `strings.xml`
- Test: `ProfileEditViewModelTest.kt`

**Interfaces:**
- State:
  - **Remove:** `fullName`, `FullNameChanged`, `isSuccess`.
  - **Add:** `phone: String` (from `member.phone`, read only) and `loaded: Snapshot?`, where `Snapshot(nid, nomineeName, nomineePhone, nomineeRelation)` holds what was loaded.
  - **Add:** `showNidSheet: Boolean`, `nidDraft: String` and `showRelationSheet: Boolean`.
  - **Getters:** `hasChanges` (any field differs from `loaded`, comparing trimmed values) and `canSave = hasChanges && !isSaving`.
- Actions:
  - `OpenNidSheet`, `NidDraftChanged(String)` (digits only, at most 17), `ConfirmNid` (`nidNumber = nidDraft`, closes the sheet), `DismissNidSheet`;
  - `OpenRelationSheet`, `SelectRelation(String)`, `DismissRelationSheet`.
  - Keep `NomineeNameChanged`, `NomineePhoneChanged` (digits, at most 11), `Save` and `NavigateBack`.
- The National ID shown is always `PrivacyMaskUtils.maskNid(nidNumber)`, or "Not provided yet" when blank. The full number never goes into a `UiText` or onto the screen.
- Save validates with today's rules and sets row errors only on Save, with new wording:

| Row | Message |
|---|---|
| National ID | "Enter 10, 13 or 17 digits" |
| Nominee name | "Enter a name of 3 to 100 characters" |
| Nominee phone | "Enter an 11-digit phone number" |
| Relationship | "Choose a relationship" |

  - Success: `ShowSnackbar(my_details_saved "Details saved.")`, then `NavigateBack`.
  - Failure: `my_details_error_save` "Could not save. Check your connection and try again." Never the raw message.
  - A load failure sets `loadError` (`my_details_error_loading` "Could not load your details").
- Relationship choices (stored as the shown text, as today): Spouse, Child, Parent, Sibling, Business partner, Other.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun save_offUntilSomethingChanges()
@Test fun save_offAgainWhenChangedBack()
@Test fun nid_untouched_savesTheStoredNumber()      // loaded "1234567890", change nominee only -> UpdateMemberKycUseCase gets nidNumber "1234567890"
@Test fun nid_confirmedDraft_replacesTheNumber()
@Test fun nid_draft_isDigitsOnly_max17()
@Test fun save_withErrors_showsEachRowsMessage_andWritesNothing()
@Test fun save_failure_neverShowsRawMessage()
@Test fun save_success_saysSaved_andGoesBack()
@Test fun phone_comesFromTheMember_andIsNotSaved()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*ProfileEditViewModelTest'`. Expected: FAIL.
- [ ] **Step 3: Change the contract and view model**
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 5: Commit** — `git commit -m "My details view model: save only real changes, keep the ID masked"`

---

### Task 5: My details, the screen

**Files:**
- Rewrite: `.../screens/profile/ProfileEditScreen.kt`
- Modify: `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/profile/MyDetailsScreenTest.kt`

**Interfaces:**
- `ProfileEditRoute(onNavigateBack, modifier, fundId, viewModel)`, signature unchanged. Also a stateless `MyDetailsScreen(state, onAction, modifier)`.

Layout (spec 6.11):
1. TopBar: back on the left; a "Save" `TopBarTextAction` on the right, enabled by `canSave`, reading "Saving…" while saving.
2. ScreenTitle "My details".
3. `PanelLabel` "About you", then a panel:
   - Name and Phone as `FieldRow`s with no chevron (the value in Ink 2);
   - National ID as a `FieldRow` showing the mask, with a chevron, that opens a sheet. The sheet has a `SheetBar` (Cancel, title "National ID", Done), one `FieldInputRow` (number keyboard, placeholder "10, 13 or 17 digits"), and Back handled as in Task 1.
4. One sentence in Ink 2 under the first panel: "Only you and the admin of this circle can see these details."
5. `PanelLabel` "Nominee", then a panel:
   - Name and Phone as `FieldInputRow`s (phone keyboard, single line, Next);
   - Relationship as a `FieldRow` that opens a `ChoiceSheet`.
6. Row errors as in Task 4.
7. `loadError` shows an `EmptyState` with "Try again".

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun showsAboutYouAndNomineePanels_withTheSentence()
@Test fun nameAndPhone_haveNoChevronAndCannotBeEdited()
@Test fun nid_neverRenderedInFull()             // state nidNumber "1234567890123" -> no node contains it; the mask is shown
@Test fun save_disabledUntilChanged()
@Test fun relationshipRow_opensChoices()
@Test fun errors_showInTheirRows()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*MyDetailsScreenTest'`. Expected: FAIL.
- [ ] **Step 3: Rewrite the screen; delete the old `profile_edit_*` strings it no longer uses**
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 5: Commit** — `git commit -m "Rebuild My details"`

---

### Task 6: Circle settings, the view model

**Files:**
- Modify: `.../screens/settings/SettingsContract.kt`, `.../SettingsViewModel.kt`, `strings.xml`
- Test: `SettingsViewModelTest.kt`

**Interfaces:**

State:
- **Remove:** `showTransferAdminDialog` and `selectedNewAdminUserId`.
- **Add:**
  - `showAppearanceSheet`;
  - `showTransferSheet`;
  - `transferTo: CircleMember?` (when set, the confirm dialog shows);
  - `loadError: UiText?`, replacing the `errorMessage` that was set from `error.localizedMessage`.

Actions:
- **Add:**
  - `NavigateBack`;
  - `OpenAppearanceSheet` and `DismissAppearanceSheet`;
  - `OpenTransferSheet`, `ChooseNewAdmin(member: CircleMember)` (closes the sheet and sets `transferTo`), and `DismissTransfer`;
  - `Retry`.
- **Keep:** `SetAppearance`, `OpenLeaveDialog`, `ConfirmLeaveCircle`, `ConfirmTransferAdmin` (uses `transferTo`), `OpenLockDialog`, `ConfirmToggleCircleLock`, `DismissDialogs`, `ClickMyProfile`.
- **Remove:** `ClickSwitchCircle`, `SelectNewAdmin`, `OpenTransferAdminDialog` and `DismissError`.

Effects: `NavigateToHub`, `NavigateToProfile`, `ShowSnackbar` and the new `NavigateBack`.

Behaviour:
- **Admin taps Leave circle:** `ShowSnackbar(settings_leave_admin "Hand over the admin role before you leave.")`. No dialog, no write.
- **Repeated confirms:** a second Confirm while `isActionInProgress` does nothing.
- **Failures** close the dialog and show a snackbar:
  - `settings_error_leave` "Could not leave the circle. Try again.";
  - `settings_error_transfer` "Could not hand over the admin role. Try again.";
  - `settings_error_lock` "Could not change the lock. Try again.".
- **Successes:**
  - leaving: `settings_left "You left the circle."`, then `NavigateToHub`;
  - handing over: `settings_transferred "%1$s is now the admin."`, and `isAdmin = false`;
  - locking: `settings_locked "Circle locked."` / unlocking: `"Circle unlocked."`.

- [ ] **Step 1: Write the failing tests** (rewrite the existing tests whose actions were renamed or removed)

```kotlin
@Test fun leave_asAdmin_explainsAndWritesNothing()
@Test fun leave_asMember_confirmThenGoesToYourCircles()
@Test fun transferSheet_listsActiveMembersOtherThanYou()
@Test fun transfer_chooseThenConfirm_sendsThatMember()
@Test fun transfer_success_hidesAdminPanel()          // isAdmin false, snackbar names the member
@Test fun lock_confirmTwice_writesOnce()
@Test fun failures_neverShowRawMessages()
@Test fun loadFailure_setsLoadError_andRetryReloads()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*SettingsViewModelTest'`. Expected: FAIL.
- [ ] **Step 3: Change the contract and view model**
- [ ] **Step 4: Run and see them pass.**
- [ ] **Step 5: Commit** — `git commit -m "Circle settings view model: transfer by sheet, clear messages, no raw errors"`

---

### Task 7: Circle settings, the screen

**Files:**
- Rewrite: `.../screens/settings/SettingsScreen.kt`
- Modify: `.../navigation/FundCircleNavHost.kt` (pass `onNavigateBack`; drop the unused `bottomBar` parameter), `strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/presentation/screens/settings/CircleSettingsScreenTest.kt`

**Interfaces:**
- `SettingsRoute(fundId, onNavigateToHub, onNavigateToProfile, onNavigateBack, modifier, viewModel)`. Also a stateless `CircleSettingsScreen(state, onAction, modifier)`.

Layout (spec 6.12):
1. TopBar with back.
2. ScreenTitle "Circle settings".
3. Panel 1:
   - `LinkRow` "My details";
   - `FieldRow` "Appearance" with "System" / "Light" / "Dark" and a chevron, opening a `ChoiceSheet`;
   - `FieldRow` "Currency" with "Taka (৳)" and no chevron.
4. Panel 2, admin only:
   - `LinkRow` "Transfer admin role", opening a `ChoiceSheet` of active members (name, email as detail, empty text "No one else can take over yet");
   - `LinkRow` "Lock circle", or "Unlock circle" when locked.
5. Panel 3: `LinkRow` "Leave circle" in Danger.
6. An offline `StatusLine` under the title when offline.
7. `loadError` shows an `EmptyState` with "Try again".

Dialogs, all `ConfirmDialog` with `isBusy = isActionInProgress`:

| Dialog | Title | Sentence | Button |
|---|---|---|---|
| Transfer | "Make %1$s the admin?" | "You will become a member. Only the admin can add entries and members." | "Make admin" |
| Lock | "Lock this circle?" | "No one can add entries or members until it is unlocked." | "Lock circle" |
| Unlock | "Unlock this circle?" | "Entries and members can be added again." | "Unlock circle" |
| Leave | "Leave this circle?" | "You will no longer see it. Everything you paid in stays in the record." | "Leave circle", Danger |

Removed: the cache row, the workspace switcher card, the governance card, the "Live" and currency-lock badges, and every emoji.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun member_seesPanelsOneAndThree_only()
@Test fun admin_seesTransferAndLock()
@Test fun locked_saysUnlockCircle()
@Test fun currency_hasNoChevron_andCannotBeTapped()
@Test fun transferSheet_noCandidates_saysSo()
@Test fun transfer_confirmNamesTheMember()
@Test fun dialog_busy_disablesButtons()
@Test fun back_sendsNavigateBack()
```

- [ ] **Step 2: Run and see them fail** — `./gradlew :app:testDebugUnitTest --tests '*CircleSettingsScreenTest'`. Expected: FAIL.
- [ ] **Step 3: Rewrite the screen and wire `onNavigateBack` in the nav host**
- [ ] **Step 4: Run** — `./gradlew :app:testDebugUnitTest --tests '*CircleSettingsScreenTest' --tests '*CircleBackStackTest'`. Expected: PASS.
- [ ] **Step 5: Commit** — `git commit -m "Rebuild Circle settings"`

---

### Task 8: Delete what nothing uses, and guard the wording

**Files:**
- Delete:
  - `components/AtomicBadges.kt` and `components/BrandLogo.kt`;
  - in `DesignTokens.kt`: `CardShape`, `DialogShape`, `HeroCardShape`, `InputShape` and the `Spacing*` values no file uses;
  - in `Type.kt`: `SectionHeaderStyle`, `BadgeTextStyle` and the `TabularNum*` styles, if nothing uses them;
  - the Members contract's dead `errorMessage`, `DismissError` and `ShowSnackbar` (PR 4 review);
  - every string nothing references.
- Modify the tests that only checked deleted code (for example `DesignTokensAndAtomsTest`).
- Create: `app/src/test/java/com/fundcircle/app/WordingTest.kt`

**Interfaces:** none. Grep before each deletion; a symbol still used by a rebuilt screen stays.

The test reads `app/src/main/res/values/strings.xml` and fails on:
- any emoji (code points in the emoji blocks);
- any of the words "Stakeholder", "Ledger", "Transaction", "KYC", "Governance", or "Fund Circle" (except the string named `app_name`);
- any value of four or more letters written entirely in capitals.

- [ ] **Step 1: Write `WordingTest` and run it** — `./gradlew :app:testDebugUnitTest --tests '*WordingTest'`. Expected: FAIL on whatever old text is left. Then fix each string or delete it if unused.
- [ ] **Step 2: Delete the unused code, styles and strings; run `./gradlew :app:lintDebug`.** Expected: 0 errors and no `UnusedResources`.
- [ ] **Step 3: Full check** — `./scripts/verify.sh`. Expected: passes.
- [ ] **Step 4: Commit** — `git commit -m "Delete the old badges, logo, styles and strings; keep old wording out"`

---

### Task 9: Screenshots and the whole-app walk

**Files:**
- Create: `app/src/test/java/com/fundcircle/app/presentation/screens/SettingsScreenshotTest.kt`

- [ ] **Step 1: Record screenshots** with `./gradlew :app:recordRoborazziDebug --tests '*SettingsScreenshotTest'`. Light and dark unless noted:
  - Sign in, and Sign in with an error (light);
  - New circle, and the currency sheet;
  - My details, and the National ID sheet (light);
  - Circle settings as admin;
  - Circle settings as a member (light);
  - the transfer sheet; the Lock dialog (light).

  Look at every image.
- [ ] **Step 2: Phone walk, the whole app, dark then light.** Install the debug build and go through it on a test circle:
  - Sign out, then sign in.
  - Your circles → New circle: create and cancel; check the currency sheet.
  - Home → Activity → Entry, then Back.
  - Members → Member → My details: change the nominee, save, reopen.
  - Circle settings:
    - Appearance: switch Dark, Light, System;
    - Lock, check Add entry is hidden, then Unlock;
    - open the transfer sheet; don't confirm unless a second test account exists.
  - Back from every screen and sheet.

  Note anything that looks wrong; fix it test first.
- [ ] **Step 3: Full check** — `./scripts/verify.sh`. Expected: passes.
- [ ] **Step 4: Commit** — `git commit -m "Add Sign in, New circle, My details and Circle settings screenshots"`
