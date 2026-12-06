# Remaining Minors Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the six user-visible minors left by the reviews of kawsar130/fund-circle#42–#45, and add the missing Home count test, in one PR.

**Architecture:** Presentation layer only. No data, rules or Firestore changes. One branch, `fix/remaining-minors`.

**Tech Stack:** Kotlin 2.0.21, Compose BOM 2024.10.01 (Material 3 1.3.1), MVI on `BaseViewModel`, JUnit4 + Truth + MockK + Turbine, Robolectric 4.13 (SDK 34). Accessibility is checked through `AccessibilityNodeInfo` from the `AndroidComposeView`'s node provider.

**Spec:** [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](../specs/2026-11-30-redesign-direction-c-design.md) under [AGENTS.md](../../../AGENTS.md). The previous plan is [2026-12-02-review-minor-findings.md](2026-12-02-review-minor-findings.md).

## Global Constraints

- The AGENTS.md invariants apply:
  - Strings live in `strings.xml`.
  - Colours come from the theme.
  - Touch targets are ≥ 40dp.
  - Spec §6.7: no helper text before a save.
  - Spec §10: quiet loading.
- New Robolectric Compose tests use `@GraphicsMode(NATIVE)` and `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`.
- A node that should announce a change exists before the change (a node that first appears with a live region isn't announced; a zero-size node is left out).
- Home's member count stays as it is (the larger of the stored total and the loaded members).

## Review Focus

1. **Sheets:** each sheet's bar icons must match the app's Appearance, both when the sheet opens and when the mode changes while it is open, without touching the main window.
2. **Member details row:** TalkBack focus must stay on the row through Try again → loading → result, and each change must be read out.
3. **Export:** the sheet must never be left off with no way forward.

---

### Task 1: Member details say they're loading on any reload after a failure, and TalkBack hears it

**Files:** `MemberDetailViewModel.kt`, `MemberDetailScreen.kt`. Tests: `MemberDetailViewModelTest`, `MemberScreenTest`.

- **Loading state:** `loadKyc` sets `kycLoading = true` whenever a load starts while `kycFailed` is true, not only on Try again.
- **One persistent row:** the failed and loading states are one row node, merged, with a polite live region.
  - While loading it has no click and reads `member_details_loading`.
  - Otherwise it is a button reading `member_details_failed`.
  - The node id stays the same across the change, so TalkBack focus stays and the new words are read.
- **Tests:**
  - `anAutomaticReload_afterAFailure_showsLoading`.
  - `theDetailsRow_staysTheSameNode_andIsALiveRegion` (node info).

### Task 2: A disabled field row tells TalkBack it's off

**Files:** `Rows.kt` (`FieldRow`). Test: `FieldRowsTest`.

- `FieldRow(enabled = false)` adds `disabled()` to its merged semantics.
- **Test:** `fieldRow_disabled_isDisabledForTalkBack`. Node info `isEnabled` is false.

### Task 3: Export says what to do when entries failed to load

**Files:** `ExportSheet.kt`, `LedgerScreen.kt`, `strings.xml`. Test: `ActivitySheetsTest`.

- `ExportSheet` takes `loadFailed: Boolean`.
- **While `!canExport`:**
  - If loading, the line reads `export_waiting`.
  - If `loadFailed`, it reads `export_load_failed` ("Some entries could not load.") with a Try again text button (`home_retry`) that sends `LedgerUiAction.Retry`.
- The line's container is always present (1dp, polite live region).
- **Tests:**
  - `exportSheet_afterALoadFailure_offersTryAgain`.
  - `exportSheet_line_isAKnownLiveRegion`.

### Task 4: Sheets follow the app's Appearance, also when it changes while open

**Files:**
- Create `presentation/components/SheetBars.kt`: `@Composable fun SheetBarsFollowTheme()`.
- Call it in the content of all eight `ModalBottomSheet`s.

**Test:** `SheetBarsTest`.

- **Rule:** inside a sheet, take the sheet's own window from `(LocalView.current.parent as? DialogWindowProvider)?.window`. In a `SideEffect`, set `isAppearanceLightStatusBars` and `isAppearanceLightNavigationBars` to `!LocalFundCircleDarkTheme.current`, writing only when they differ.
- **Tests:**
  - `aSheet_inTheDarkTheme_hasLightIcons`.
  - `aSheet_followsAThemeChange_whileOpen`.

### Task 5: Search matches both words a method is shown with

**Files:** `ActivityList.kt` (`SearchLabels`, `searchLabels`, `matches`), `EntryRowContent.kt`. Tests: `SearchLabelsTest`, `ActivityListTest`.

- **`SearchLabels.methods` becomes `Map<PaymentMethod, List<String>>`.** It holds the Entry word (`payment_method_*`, from `asUiText`) and the row word (`entry_method_*`, from a new `PaymentMethod.rowUiText()` that the row also uses).
- **`matches`** checks any of them.
- **Tests:**
  - `searchLabels_holdTheRowAndEntryWordsForEachMethod`.
  - `search_findsAnEntryByItsRowWord`.

### Task 6: Home's count test with a stored total that differs from the list

**Test:** `DashboardViewModelTest.membersLine_countsTheStoredTotal_notTheLoadedList`. With `memberCount = 7` and two members loaded, the count is 7. It passes today; it pins the call site.

**Phone check:**
- Appearance flip with a sheet open: its bar icons follow.
- Member details Try again: if it can be triggered, the row reads loading.
- Export after a load failure: if it can be triggered, Try again works.
