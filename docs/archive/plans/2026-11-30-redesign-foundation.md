# Redesign Foundation (PR 1 of 5) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lay the base for redesign direction C: the documents, the bundled typeface, the new light and dark theme, the shared components, and the System/Light/Dark appearance setting, with every existing screen still working.

**Architecture:** Theme values live in `presentation/theme` (Material 3 colour scheme plus a small `FundCircleTheme.colors` extension and a named type scale). Shared UI lives in `presentation/components`, one file per family of components, built only on the theme. Old screens keep their layout and pick up the new colours and typeface through the Material slots; they are rebuilt in PRs 2 to 5.

**Tech Stack:** Kotlin 2.0.21, Jetpack Compose (BOM 2024.10.01, Material 3 1.3), Hilt, JUnit 4 + Truth, Robolectric 4.13 (offline, SDK 34), Compose UI test, Roborazzi 1.32.0.

**Spec:** [`docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`](../specs/2026-11-30-redesign-direction-c-design.md) (approved 2026-11-30). Visual reference: [`docs/design/mockups/direction-c.html`](../../design/mockups/direction-c.html).

**Branch:** create `feat/redesign-foundation` from `docs/redesign-direction-c` (it carries the spec, the mockup and this plan). PR 1 targets `main`.

**Scope of this plan:** PR 1 only. PRs 2 to 5 each get their own plan when they start, because they build on the component signatures this PR fixes. Their scope is listed at the end.

## Global Constraints

- Min SDK 26, target and compile SDK 36. No new runtime dependency except the font file; test-only additions are listed in Task 5.
- Invariant 6: no literal user-facing text in `app/src/main/.../presentation`; every string goes in `res/values/strings.xml`. `scripts/check_hardcoded_strings.py` must pass.
- Invariant 7: colours come from `MaterialTheme.colorScheme` or `FundCircleTheme.colors`, never hex values outside `presentation/theme/Color.kt`. Touch targets at least 40dp, 48dp for primary actions.
- Sentence case. No emoji. No all-caps text in new components.
- All numbers use tabular figures (`fontFeatureSettings = "tnum"`).
- Amounts: currency symbol then the grouped number with no space (`৳86,500`); signs `+` and `−` (U+2212) in lists. Grouping stays Western (`250,000`) for every currency (spec 11.1).
- Dynamic colour stays off.
- Data rules are untouched: no changes under `data/` or `domain/` in this PR.
- `./scripts/verify.sh` passes at the end of every task.
- Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. **Very large balances** (12 or more digits): the hero amount stays on one line and never drops below 40sp. Pinned by `heroAmount_longValue_staysOnOneLine` in Task 7.
2. **Large phone font size** (font scale 2.0): chips, buttons and icon buttons keep their minimum touch height. Pinned by the `atFontScale2` tests in Task 5.
3. **Long names in a row**: a 60-character title takes one line with an ellipsis and the amount stays fully visible. Pinned by `entryRow_longTitle_keepsAmountVisible` in Task 6.
4. **Dates at the edges**: midnight, 31 Dec to 1 Jan, and an entry dated later than the phone's clock. Pinned by the `RelativeDateTest` cases in Task 4.
5. **Pasted or odd amount input** ("5,000", "৳5000", "0005", 15 digits): cleaned to digits, leading zeros dropped, capped at 12 digits. Pinned by `AmountInputTest` in Task 4.

---

### Task 1: Project documents (spec section 8)

**Files:**
- Modify: `AGENTS.md`, `README.md`, `docs/README.md`, `docs/Fund_Circle_API_Specification_v1.0.md`, `docs/Fund_Circle_System_Architecture_and_Tech_Stack_v1.0.md`, `docs/Fund_Circle_User_Flowcharts_v1.0.md`
- Rewrite: `docs/Design_Tokens.md`
- Move: `docs/Fund_Circle_Wireframes_and_UI_Spec_v1.0.md`, `docs/design_preview/`, `docs/audits/` into `docs/archive/`

**Interfaces:**
- Produces: `docs/Design_Tokens.md` names the code locations later tasks create: `presentation/theme/Color.kt`, `Theme.kt` (`FundCircleTheme.colors`), `Type.kt` (`FundCircleType`), `Fonts.kt`, `DesignTokens.kt`, and `presentation/components/`.

- [ ] **Step 1: Move the archived files**

```bash
git mv docs/Fund_Circle_Wireframes_and_UI_Spec_v1.0.md docs/archive/
git mv docs/design_preview docs/archive/design_preview
git mv docs/audits docs/archive/audits
```

- [ ] **Step 2: Edit `AGENTS.md` with these exact replacements**

| Line today | Becomes |
|---|---|
| `> **Project:** Fund Circle — Enterprise Collective Capital & Pooled Fund Management for Android` | `> **Project:** Fund Circle — A shared money record for small groups, for Android` |
| The three reference bullets for Wireframes, Figma and the gallery | `> - Redesign spec (UI, wording, navigation): [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md)` and `> - Visual reference: [docs/design/mockups/direction-c.html](docs/design/mockups/direction-c.html)` |
| Hierarchy Level 4 | `4. **Level 4 (UI, Wording & Navigation):** [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md) and its mockup [docs/design/mockups/direction-c.html](docs/design/mockups/direction-c.html). The earlier wireframes, Figma prototype and screen gallery are archived.` |
| Hierarchy Level 5 description | `(colour roles, type scale, spacing, shapes and components)` |
| In the reversal conflict note, `UI presentation: "Reverse Transaction" / "REVERSED ↩" / "Transparency Audit Note"` | `UI presentation: "Reverse entry", and the entry shown struck through with the word "Reversed" and its reason` |
| `- **UI / Jetpack Compose tasks:** Read ...` | `- **UI / Jetpack Compose tasks:** Read the redesign spec (docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md) & \`Design_Tokens.md\`.` |
| Invariant 2 `Zero Client Ledger Scanning` bullet | `- **Zero Client Ledger Scanning:** Balances and totals shown for a circle or a member **MUST** come from the stored totals, never from adding up deposit or expense documents. The balance and totals on Home come from **one document read**. Reading lists for display is allowed: recent entries, the members line on Home, month subtotals over entries Activity has already loaded, and exports.` |
| Invariant 4 `Permanent Visibility` bullet | `- **Permanent Visibility:** Reversed entries remain in the record permanently, shown struck through with the word "Reversed" and their reason.` |
| Invariant 5 `Status Indication` bullet | `- **Status Indication:** When offline, a quiet status line reads "Offline. Showing saved data." Entries saved offline show "Waiting to sync" until the server confirms them.` |
| Invariant 7 `Semantic Mapping` bullet | `- **Semantic Mapping:** Colors must resolve strictly from \`MaterialTheme.colorScheme\` or \`FundCircleTheme.colors\`, as defined in \`docs/Design_Tokens.md\`. Never hardcode hex colors inline.` |

Nothing else in `AGENTS.md` changes.

- [ ] **Step 3: Rewrite `docs/Design_Tokens.md`**

Sections, in order: 1. Colour (the spec 4.1 table and rules, verbatim, plus the Material 3 mapping table from Task 3 Step 3), 2. Type (spec 4.2 table and rules, with line heights from Task 3), 3. Shape and spacing (spec 4.3, plus the `DesignTokens` constant names from Task 3), 4. Components (spec 4.4 table, with the file each lives in, from Tasks 5 to 7), 5. Motion (spec 4.5), 6. Predefined expense categories (keep today's section 4 unchanged), 7. Code locations (the list in this task's Interfaces). Delete the old emerald/navy tables and the embedded `Theme.kt` listing.

- [ ] **Step 4: Fix links to the moved files**

- `README.md` and `docs/README.md`: replace the gallery, prototype and wireframes rows with two rows, "Redesign spec" (the spec path) and "Visual reference" (the mockup path). In `README.md`'s tree, replace `docs/design_preview/index.html (Figma Node 42:3)` with `docs/design/mockups/direction-c.html`.
- API spec, architecture doc and flowcharts: in their reference lists, change each link to the moved files into a relative link under `docs/archive/` and add "(archived)" after the label. Leave the rest of those documents alone.
- `docs/Fund_Circle_User_Flowcharts_v1.0.md`: add this line directly under the title: `> **Navigation note (2026-11-30):** Screen-to-screen navigation is now defined in section 5 of the redesign spec (docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md). The data flows below remain valid.`

- [ ] **Step 5: Verify no live document points at the old locations, and the rules no longer name the old look**

Run: `grep -rnE "Wireframes_and_UI_Spec|design_preview|docs/audits" AGENTS.md README.md docs --include=*.md | grep -v "^docs/archive/" | grep -v "(archived)" | grep -v "^docs/superpowers/"`
Expected: no output.

Run: `grep -nE "REVERSED ↩|Viewing Offline Cache|#006D4D|Slate Navy|Emerald" AGENTS.md docs/Design_Tokens.md`
Expected: no output. (The API and architecture docs still mention the old look in places; they describe data and infrastructure and are out of scope for this PR.)

- [ ] **Step 6: Commit**

```bash
git add -A AGENTS.md README.md docs
git commit -m "Point the project docs at the redesign spec and archive the old design docs"
```

---

### Task 2: Bundle the typeface

**Files:**
- Create: `app/src/main/res/font/anek_bangla_variable.ttf`, `docs/licenses/AnekBangla-OFL.txt`, `app/src/main/java/com/fundcircle/app/presentation/theme/Fonts.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/theme/FontsTest.kt`

**Interfaces:**
- Produces: `val AnekBangla: FontFamily` (width 100, weights 400, 500, 600), `val AnekBanglaNarrow: FontFamily` (width 86, weights 400, 600), `val AnekBanglaTitle: FontFamily` (width 90, weight 600), all in `com.fundcircle.app.presentation.theme`.

- [ ] **Step 1: Add the font and its licence**

```bash
curl -fsSL -o app/src/main/res/font/anek_bangla_variable.ttf "https://github.com/google/fonts/raw/main/ofl/anekbangla/AnekBangla%5Bwdth,wght%5D.ttf"
mkdir -p docs/licenses
curl -fsSL -o docs/licenses/AnekBangla-OFL.txt "https://github.com/google/fonts/raw/main/ofl/anekbangla/OFL.txt"
```

Expected: the `.ttf` is about 1.3 MB and `file` reports TrueType. Its axes are `wght` 100 to 800 and `wdth` 75 to 125, and its GSUB table includes `tnum` (checked on 2026-11-30).

- [ ] **Step 2: Write the failing test**

```kotlin
class FontsTest {
    private fun settingsOf(family: FontFamily) =
        (family as FontListFontFamily).fonts.map { it as ResourceFont }

    @Test fun anekBangla_isFullWidth_atBodyWeights() {
        val fonts = settingsOf(AnekBangla)
        assertThat(fonts.map { it.weight }).containsExactly(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)
        fonts.forEach { assertThat(it.variationSettings.settings.single { s -> s.axisName == "wdth" }.toVariationValue(null)).isEqualTo(100f) }
    }

    @Test fun anekBanglaNarrow_is86PercentWide() { /* same shape: weights 400, 600; wdth 86 */ }

    @Test fun anekBanglaTitle_is90PercentWide() { /* weight 600; wdth 90 */ }
}
```

Each `ResourceFont` must also carry a `wght` setting equal to its weight.

- [ ] **Step 3: Run it to see it fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*FontsTest'`
Expected: FAIL, unresolved reference `AnekBangla`.

- [ ] **Step 4: Implement `Fonts.kt`**

One private helper `anekFamily(width: Float, vararg weights: FontWeight): FontFamily` that builds `Font(R.font.anek_bangla_variable, weight, FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.width(width)))` for each weight. Opt in to `ExperimentalTextApi` at file level only if the compiler asks for it.

- [ ] **Step 5: Run the test to see it pass**

Run: `./gradlew :app:testDebugUnitTest --tests '*FontsTest'`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/res/font docs/licenses app/src/main/java/com/fundcircle/app/presentation/theme/Fonts.kt app/src/test/java/com/fundcircle/app/presentation/theme/FontsTest.kt
git commit -m "Bundle Anek Bangla as the app's only typeface"
```

---

### Task 3: Colours, theme extension and type scale

**Files:**
- Rewrite: `app/src/main/java/com/fundcircle/app/presentation/theme/Color.kt`, `Type.kt`
- Modify: `app/src/main/java/com/fundcircle/app/presentation/theme/Theme.kt`, `DesignTokens.kt`
- Modify: the one screen file that uses `DesignTokens.ReversedStrikethroughLight/Dark` (switch to `MaterialTheme.colorScheme.onSurfaceVariant`)
- Test: `app/src/test/java/com/fundcircle/app/presentation/theme/ThemeColorsTest.kt`, `TypeScaleTest.kt`

**Interfaces:**
- Consumes: the font families from Task 2.
- Produces:
  - `LightColorScheme`, `DarkColorScheme` (unchanged names).
  - `data class FundCircleColors(val moneyIn: Color, val avatar: Color)`, `LightFundCircleColors`, `DarkFundCircleColors`, `LocalFundCircleColors`, and `object FundCircleTheme { val colors: FundCircleColors @Composable @ReadOnlyComposable get() }`. `FundCircleTheme(darkTheme, content)` provides the right set.
  - `object FundCircleType` with `TextStyle` vals: `balance`, `entryAmount`, `screenTitle`, `barTitle`, `rowTitle`, `fieldText`, `rowAmount`, `rowDetail`, `label`, `heroLabel`, `button`, `avatarInitials`.
  - New `DesignTokens` constants: `ScreenEdge = 20.dp`, `PanelInset = 12.dp`, `PanelShape = RoundedCornerShape(18.dp)`, `PanelLabelStart = 28.dp`, `RowPaddingHorizontal = 14.dp`, `RowPaddingVertical = 10.dp`, `RowGap = 12.dp`, `RowDividerInsetWithAvatar = 58.dp`, `AvatarSize = 32.dp`, `StackAvatarSize = 30.dp`, `StackAvatarOverlap = 9.dp`, `RoundIconButtonSize = 40.dp`, `ChipHeight = 34.dp`, `PrimaryButtonHeight = 52.dp`, `SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)`. The colour constants in `DesignTokens` are deleted.

- [ ] **Step 1: Write the failing colour test**

```kotlin
class ThemeColorsTest {
    @Test fun light_mapsSpecRoles() {
        with(LightColorScheme) {
            assertThat(background).isEqualTo(Color(0xFFF0F0F2))   // Ground
            assertThat(surface).isEqualTo(Color(0xFFFFFFFF))      // Panel
            assertThat(onSurface).isEqualTo(Color(0xFF111315))    // Ink
            assertThat(primary).isEqualTo(onSurface)              // actions are ink
            assertThat(onPrimary).isEqualTo(surface)
            assertThat(onSurfaceVariant).isEqualTo(Color(0xFF63676D)) // Ink 2
            assertThat(outline).isEqualTo(Color(0xFFA9ACB1))      // Ink 3
            assertThat(outlineVariant).isEqualTo(Color(0xFFEAEAED)) // Line
            assertThat(error).isEqualTo(Color(0xFFB3261E))        // Danger
        }
        assertThat(LightFundCircleColors.moneyIn).isEqualTo(Color(0xFF0A7A4E))
        assertThat(LightFundCircleColors.avatar).isEqualTo(Color(0xFFD9DADF))
    }

    @Test fun dark_mapsSpecRoles() { /* same assertions with the spec's dark column: 0E0F11, 1B1D20, F2F3F5, A3A7AE, 666A71, 2B2E32, FF6B60, 3FCF8E, 34373C */ }

    @Test fun textColours_passWcagAA_onGroundAndPanel_inBothModes() {
        // contrastRatio(fg, bg) >= 4.5 for: Ink 2 on Ground, Ink 2 on Panel, Money in on Panel,
        // Danger on Panel, onPrimary on primary, onError on error. Compute with the WCAG relative-luminance formula.
    }
}
```

- [ ] **Step 2: Run it to see it fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*ThemeColorsTest'`
Expected: FAIL, the values are still emerald and navy.

- [ ] **Step 3: Implement the colours and the extension**

`Color.kt` holds the nine spec colours per mode as `val`s named after their role (`GroundLight`, `PanelLight`, `InkLight`, `Ink2Light`, `Ink3Light`, `LineLight`, `AvatarLight`, `MoneyInLight`, `DangerLight`, and the `Dark` set). Map every Material 3 role so old screens stay readable:

| Material role | Value |
|---|---|
| `primary` / `onPrimary` | Ink / Panel |
| `primaryContainer`, `secondaryContainer`, `tertiaryContainer` | Ground |
| `onPrimaryContainer`, `onSecondaryContainer`, `onTertiaryContainer` | Ink |
| `secondary`, `tertiary` / their `on` colours | Ink 2 / Panel |
| `error` / `onError` | Danger / Panel (light), Ground (dark) |
| `errorContainer` / `onErrorContainer` | Ground / Danger |
| `background` / `onBackground` | Ground / Ink |
| `surface`, `surfaceBright`, every `surfaceContainer*` | Panel |
| `surfaceDim`, `surfaceVariant` | Ground |
| `onSurface` / `onSurfaceVariant` | Ink / Ink 2 |
| `outline` / `outlineVariant` | Ink 3 / Line |
| `inverseSurface` / `inverseOnSurface` / `inversePrimary` | Ink / Panel / Panel |

In `Theme.kt`, `FundCircleTheme` adds `LocalFundCircleColors provides (if (darkTheme) DarkFundCircleColors else LightFundCircleColors)` next to the existing locals.

- [ ] **Step 4: Run the colour test to see it pass**

Run: `./gradlew :app:testDebugUnitTest --tests '*ThemeColorsTest'`
Expected: PASS.

- [ ] **Step 5: Write the failing type test**

```kotlin
class TypeScaleTest {
    @Test fun balance_matchesSpec() {
        with(FundCircleType.balance) {
            assertThat(fontSize).isEqualTo(68.sp); assertThat(fontWeight).isEqualTo(FontWeight.SemiBold)
            assertThat(fontFamily).isEqualTo(AnekBanglaNarrow); assertThat(letterSpacing).isEqualTo((-0.02).em)
            assertThat(fontFeatureSettings).isEqualTo("tnum")
        }
    }
    @Test fun scale_sizesAndWeights() {
        // entryAmount 62sp/600/Narrow, screenTitle 32sp/600/Title, barTitle 16sp/600, rowTitle 17sp/500,
        // fieldText 17sp/400, rowAmount 17sp/500, rowDetail 14sp/400, label 14sp/500, heroLabel 15sp/400,
        // button 16sp/600, avatarInitials 11sp/600; all but the Narrow and Title ones use AnekBangla; all "tnum".
    }
    @Test fun materialSlots_useAnekBangla() {
        listOf(Typography.bodyLarge, Typography.titleMedium, Typography.labelLarge, Typography.headlineLarge)
            .forEach { assertThat(it.fontFamily).isEqualTo(AnekBangla) }
    }
}
```

- [ ] **Step 6: Run it to see it fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*TypeScaleTest'`
Expected: FAIL, unresolved reference `FundCircleType`.

- [ ] **Step 7: Implement `Type.kt`**

`FundCircleType` styles use these line heights: balance 74sp, entryAmount 66sp, screenTitle 38sp, barTitle 22sp, rowTitle 22sp, fieldText 22sp, rowAmount 22sp, rowDetail 19sp, label 19sp, heroLabel 20sp, button 20sp, avatarInitials 14sp. Every Material `Typography` slot keeps its current size and weight and switches to `AnekBangla`. Keep `TabularNumLarge`, `TabularNumMedium`, `TabularNumSmall`, `SectionHeaderStyle` and `BadgeTextStyle` with their current sizes on `AnekBangla`, each marked `@Deprecated("Old screens only; removed in PR 5")`.

- [ ] **Step 8: Add the `DesignTokens` constants, delete its colour constants, fix the one caller**

- [ ] **Step 9: Run the type test, then the full gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*TypeScaleTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 10: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/presentation app/src/test/java/com/fundcircle/app/presentation/theme
git commit -m "Replace the emerald theme with direction C's colours and type scale"
```

---

### Task 4: Money, date and amount-input helpers

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/common/MoneyText.kt`, `RelativeDate.kt`, `AmountInput.kt`
- Modify: `app/src/main/res/values/strings.xml` (add `date_today` "Today", `date_yesterday` "Yesterday")
- Test: `app/src/test/java/com/fundcircle/app/presentation/common/MoneyTextTest.kt`, `RelativeDateTest.kt`, `AmountInputTest.kt`

**Interfaces:**
- Produces:
  - `enum class MoneyDirection { In, Out }`
  - `object MoneyText { fun plain(amount: Long, currency: Currency): String; fun signed(amount: Long, currency: Currency, direction: MoneyDirection): String }`
  - `object RelativeDate { fun format(timestamp: Long, now: Long, zone: TimeZone = TimeZone.getDefault(), locale: Locale = Locale.getDefault()): UiText }`
  - `object AmountInput { const val MAX_DIGITS = 12; fun sanitize(raw: String): String; fun toAmount(digits: String): Long? }` and `class GroupedDigitsTransformation : VisualTransformation`

- [ ] **Step 1: Write the failing tests**

```kotlin
// MoneyTextTest
assertThat(MoneyText.plain(86_500, Currency.BDT)).isEqualTo("৳86,500")
assertThat(MoneyText.signed(5_000, Currency.BDT, MoneyDirection.In)).isEqualTo("+৳5,000")
assertThat(MoneyText.signed(8_500, Currency.BDT, MoneyDirection.Out)).isEqualTo("−৳8,500")
assertThat(MoneyText.plain(250_000, Currency.USD)).isEqualTo("$250,000")

// RelativeDateTest (zone Asia/Dhaka, locale US, now = 2026-11-30 10:00)
format(2026-11-30 00:00) == StringResource(R.string.date_today)
format(2026-11-29 23:59) == StringResource(R.string.date_yesterday)
format(2026-11-24 12:00) == DynamicString("24 Nov")
format(2025-11-24 12:00) == DynamicString("24 Nov 2025")
// now = 2027-01-01 08:00: format(2026-12-31 22:00) == Yesterday; format(2026-12-24) == DynamicString("24 Dec 2026")
// later than now, same day == Today; later than now, next day == DynamicString("1 Dec")

// AmountInputTest
sanitize("5,000") == "5000"; sanitize("৳5000") == "5000"; sanitize("0005") == "5"; sanitize("0") == ""
sanitize("1234567890123456") == "123456789012"   // capped at 12 digits
toAmount("") == null; toAmount("5000") == 5000L
// GroupedDigitsTransformation on "1234567": text "1,234,567"; originalToTransformed(4) == 5; transformedToOriginal(5) == 4; originalToTransformed(7) == 9
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*MoneyTextTest' --tests '*RelativeDateTest' --tests '*AmountInputTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 3: Implement the three files**

`MoneyText` builds on `AmountFormatter.format` and `Currency.symbol`. `RelativeDate` compares calendar days in `zone` (not 24-hour spans); patterns `d MMM` and `d MMM yyyy`. `AmountInput.sanitize` keeps digits only, drops leading zeros, takes the first 12.

- [ ] **Step 4: Run the tests to see them pass**

Same command. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/presentation/common app/src/main/res/values/strings.xml app/src/test/java/com/fundcircle/app/presentation/common
git commit -m "Add money, relative date and amount input helpers for the redesign"
```

---

### Task 5: Compose test setup and the basic components

**Files:**
- Modify: `gradle/libs.versions.toml` (add `androidx-compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }`), `build.gradle.kts` (add `alias(libs.plugins.roborazzi) apply false`), `app/build.gradle.kts`
- Create in `app/src/main/java/com/fundcircle/app/presentation/components/`: `Panel.kt`, `Avatar.kt`, `Chips.kt`, `Buttons.kt`, `StatusLine.kt`, `EmptyState.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/BasicComponentsTest.kt`

**Interfaces:**
- Consumes: `FundCircleTheme`, `FundCircleType`, `DesignTokens` (Task 3).
- Produces:
  - `@Composable fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit)`
  - `@Composable fun PanelLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null)`
  - `@Composable fun Avatar(initials: String, modifier: Modifier = Modifier, isSelf: Boolean = false, size: Dp = DesignTokens.AvatarSize)`
  - `@Composable fun AvatarStack(initials: List<String>, modifier: Modifier = Modifier)` (shows the first four)
  - `@Composable fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun ChipRow(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, centered: Boolean = false, trailing: @Composable RowScope.() -> Unit = {})`
  - `enum class ButtonTone { Ink, Danger }`
  - `@Composable fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tone: ButtonTone = ButtonTone.Ink)`
  - `@Composable fun FloatingPrimaryButton(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun RoundIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun StatusLine(icon: ImageVector, text: String, modifier: Modifier = Modifier)`
  - `@Composable fun EmptyState(title: String, message: String, modifier: Modifier = Modifier, actionLabel: String? = null, onAction: (() -> Unit)? = null)`

- [ ] **Step 1: Enable Compose tests on Robolectric**

In `app/build.gradle.kts`: apply `alias(libs.plugins.roborazzi)`; set `testOptions.unitTests.isIncludeAndroidResources = true` (keep `isReturnDefaultValues = true`); add `testImplementation(platform(libs.androidx.compose.bom))`, `testImplementation(libs.androidx.compose.ui.test.junit4)`, `debugImplementation(libs.androidx.compose.ui.test.manifest)`.

Run: `./gradlew :app:testDebugUnitTest`
Expected: all existing tests still pass (resources are now merged into unit tests).

- [ ] **Step 2: Write the failing component tests**

Test class runs with `@RunWith(RobolectricTestRunner::class)` and `createComposeRule()`, wrapping content in `FundCircleTheme(darkTheme = false)`.

```kotlin
@Test fun chipRow_click_reportsIndex_andMarksSelection() {
    var picked = -1
    setContent { ChipRow(listOf("All", "Money in", "Money out"), selectedIndex = 0, onSelect = { picked = it }) }
    onNodeWithText("All").assertIsSelected()
    onNodeWithText("Money out").performClick(); assertThat(picked).isEqualTo(2)
}
@Test fun primaryButton_disabled_doesNotClick()
@Test fun touchTargets_meetMinimums()            // Chip >= 40dp tall; PrimaryButton, FloatingPrimaryButton, RoundIconButton >= 48dp
@Test fun touchTargets_meetMinimums_atFontScale2() // same, inside LocalDensity provides Density(density, fontScale = 2f)
@Test fun avatarStack_showsAtMostFour()           // 6 initials in, 4 "XX" texts out
@Test fun emptyState_withoutAction_hasNoButton()
```

- [ ] **Step 3: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*BasicComponentsTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 4: Implement the components**

Follow spec 4.3 for sizes and the mockup for look. `Panel` uses `colorScheme.surface`, `DesignTokens.PanelShape`, horizontal padding `PanelInset`, no border or shadow. `Avatar` fills `FundCircleTheme.colors.avatar` (self: `colorScheme.onSurface` with `colorScheme.surface` initials). `AvatarStack` uses 30dp circles overlapped by 9dp with a 2dp ring in `colorScheme.background`. `Chip` is a pill: unselected `surface` with `onSurfaceVariant` text, selected `onSurface` with `surface` text; set `Modifier.selectable(selected, role = Role.Tab)` semantics. `PrimaryButton` is a 52dp pill in `onSurface` (Danger tone: `colorScheme.error` with `onError` text). `FloatingPrimaryButton` is the same pill with a leading icon and one soft shadow; callers place it centred, 24dp above the navigation-bar insets. `RoundIconButton` draws a 40dp `surface` circle inside `minimumInteractiveComponentSize()`. `StatusLine` is one line of `FundCircleType.rowDetail` in `onSurfaceVariant` with an 16dp icon. `EmptyState` is centred: title `rowTitle`, message `rowDetail`, optional `PrimaryButton`.

- [ ] **Step 5: Run the tests to see them pass, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*BasicComponentsTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 6: Commit**

```bash
git add gradle/libs.versions.toml build.gradle.kts app/build.gradle.kts app/src/main/java/com/fundcircle/app/presentation/components app/src/test/java/com/fundcircle/app/presentation/components
git commit -m "Add Compose UI tests on Robolectric and the basic redesign components"
```

---

### Task 6: Row components

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/Rows.kt`
- Modify: `app/src/main/res/values/strings.xml` (add `entry_waiting_to_sync` "Waiting to sync", `entry_reversed` "Reversed")
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/RowsTest.kt`

**Interfaces:**
- Consumes: `Avatar`, `Panel` (Task 5); `MoneyDirection` (Task 4).
- Produces:
  - `sealed interface RowLeading { data class Person(val initials: String, val isSelf: Boolean = false) : RowLeading; data class Icon(val icon: ImageVector) : RowLeading }`
  - `@Composable fun EntryRow(title: String, detail: String, amount: String, direction: MoneyDirection, leading: RowLeading, modifier: Modifier = Modifier, isReversed: Boolean = false, isPendingSync: Boolean = false, showDivider: Boolean = false, onClick: (() -> Unit)? = null)`
  - `@Composable fun LinkRow(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, detail: String? = null, isDanger: Boolean = false, showDivider: Boolean = false)`
  - `@Composable fun FieldRow(label: String, value: String?, modifier: Modifier = Modifier, placeholder: String? = null, error: String? = null, onClick: (() -> Unit)? = null, showDivider: Boolean = false)` (chevron when `onClick != null`)
  - `@Composable fun FieldInputRow(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String? = null, error: String? = null, keyboardOptions: KeyboardOptions = KeyboardOptions.Default, showDivider: Boolean = false)` (text input on the value side; needed by spec 6.6, 6.7, 6.10, 6.11)

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun entryRow_pending_appendsWaitingToSync()   // detail "Today, cash" shows "Today, cash, Waiting to sync"
@Test fun entryRow_reversed_hasReversedStateDescription_andStruckThroughTitle()
    // stateDescription == "Reversed"; title's TextLayoutResult.layoutInput.text spanStyles contain TextDecoration.LineThrough
@Test fun entryRow_moneyIn_usesMoneyInColour_reversedUsesInk2()  // read color from the amount's TextLayoutResult style
@Test fun entryRow_longTitle_keepsAmountVisible()   // 60-char title: title lineCount == 1, amount node fully displayed (assertIsDisplayed and unclipped width)
@Test fun fieldRow_error_replacesValueWithError()   // error "Enter an amount of 1 or more" shown, value text absent
@Test fun linkRow_danger_hasNoChevron()            // no node with the chevron's content description
@Test fun rows_withClick_meetMinimumHeight()       // EntryRow, LinkRow, FieldRow with onClick >= 48dp tall
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*RowsTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 3: Implement `Rows.kt`**

Padding `RowPaddingHorizontal` by `RowPaddingVertical`, gap `RowGap`. When `showDivider`, draw a 1dp `outlineVariant` line at the top, starting at `RowDividerInsetWithAvatar` when there is a leading avatar or icon, else at `RowPaddingHorizontal`. Icon leading: 32dp circle in `colorScheme.background` with a 15dp `onSurfaceVariant` icon. Title `rowTitle` single line with ellipsis; amount `rowAmount`, never ellipsized, `FundCircleTheme.colors.moneyIn` for `In`, `onSurface` for `Out`, and `onSurfaceVariant` with line-through on title and amount when reversed. Rows merge their descendants' semantics into one node. Chevron is a 13dp `outline` icon with no content description.

- [ ] **Step 4: Run the tests to see them pass, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*RowsTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/presentation/components/Rows.kt app/src/main/res/values/strings.xml app/src/test/java/com/fundcircle/app/presentation/components/RowsTest.kt
git commit -m "Add the entry, link and field rows"
```

---

### Task 7: Top bar, hero amount and amount field

**Files:**
- Create: `app/src/main/java/com/fundcircle/app/presentation/components/TopBar.kt`, `HeroAmount.kt`, `AmountField.kt`
- Test: `app/src/test/java/com/fundcircle/app/presentation/components/HeaderComponentsTest.kt`

**Interfaces:**
- Consumes: `RoundIconButton` (Task 5); `AmountInput`, `GroupedDigitsTransformation` (Task 4).
- Produces:
  - `@Composable fun TopBar(modifier: Modifier = Modifier, title: String? = null, navigation: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit = {})` (three slots; title centred with `barTitle`; 52dp tall plus status-bar insets)
  - `@Composable fun TopBarTextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)`
  - `@Composable fun ScreenTitle(text: String, modifier: Modifier = Modifier)` (`screenTitle`, `ScreenEdge` padding)
  - `@Composable fun HeroAmount(label: String, currencySymbol: String, amount: String, modifier: Modifier = Modifier, summary: String? = null)`
  - `@Composable fun AmountField(digits: String, onDigitsChange: (String) -> Unit, currencySymbol: String, modifier: Modifier = Modifier, focusRequester: FocusRequester = remember { FocusRequester() })`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun heroAmount_longValue_staysOnOneLine()
    // in a 360dp-wide box: amount "123,456,789,012"; the amount node's TextLayoutResult has lineCount == 1
    // and layoutInput.style.fontSize >= 40.sp (read via SemanticsActions.GetTextLayoutResult)
@Test fun heroAmount_shortValue_usesFullSize()       // "86,500" lays out at 68.sp
@Test fun amountField_filtersInput()                 // performTextInput("৳5,000") -> onDigitsChange receives "5000"
@Test fun topBar_centresTitle_betweenSlots()          // title node's centre x within 1dp of the bar's centre x with a back button left and two actions right
```

- [ ] **Step 2: Run them to see them fail**

Run: `./gradlew :app:testDebugUnitTest --tests '*HeaderComponentsTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 3: Implement the three files**

`HeroAmount` is centred, with `ScreenEdge` side padding: `heroLabel` label in `onSurfaceVariant`, then the amount as one `AnnotatedString` (symbol at weight 400 and a hair space U+200A, number in `FundCircleType.balance`), then the summary in `heroLabel`. It shrinks the amount's font size until the text fits one line, never below 40sp; the method is your call (for example, re-measure in `onTextLayout` when `didOverflowWidth`). `AmountField` is a `BasicTextField` with `FundCircleType.entryAmount`, number keyboard, `GroupedDigitsTransformation`, every change passed through `AmountInput.sanitize`, the symbol in `outline` at weight 400, cursor in `onSurface`, and the same one-line shrink rule.

- [ ] **Step 4: Run the tests to see them pass, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*HeaderComponentsTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/fundcircle/app/presentation/components app/src/test/java/com/fundcircle/app/presentation/components/HeaderComponentsTest.kt
git commit -m "Add the top bar, hero amount and amount field"
```

---

### Task 8: Appearance setting (System, Light, Dark)

**Files:**
- Modify: `app/src/main/java/com/fundcircle/app/core/theme/ThemePreferenceManager.kt`, `app/src/main/java/com/fundcircle/app/MainActivity.kt`, `presentation/screens/settings/SettingsContract.kt`, `SettingsViewModel.kt`, `SettingsScreen.kt`, `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/fundcircle/app/core/theme/ThemePreferenceManagerTest.kt`, `app/src/test/java/com/fundcircle/app/presentation/screens/settings/SettingsViewModelTest.kt`

**Interfaces:**
- Consumes: `ChipRow` (Task 5).
- Produces:
  - `enum class AppearanceMode { SYSTEM, LIGHT, DARK }` with `fun AppearanceMode.isDark(systemIsDark: Boolean): Boolean` (in `core/theme`)
  - `ThemePreferenceManager.appearance: StateFlow<AppearanceMode>` and `fun setAppearance(mode: AppearanceMode)`; `darkThemeOverride` and `setDarkTheme` are removed.
  - `SettingsUiState.appearance: AppearanceMode` and `SettingsUiAction.SetAppearance(val mode: AppearanceMode)`; `darkThemeOverride` and `SetDarkTheme` are removed.

- [ ] **Step 1: Update the tests to the new API (they fail)**

```kotlin
// ThemePreferenceManagerTest
@Test fun `appearance is SYSTEM when nothing was saved`()
@Test fun `setAppearance persists LIGHT and DARK across instances`()
@Test fun `setAppearance SYSTEM removes the saved choice`()      // prefs.contains(KEY_DARK_THEME_OVERRIDE) is false afterwards
@Test fun `a choice saved by the old switch is read back`()      // putBoolean(KEY, true) before construction -> DARK; false -> LIGHT
@Test fun `isDark resolves each mode`()                          // SYSTEM follows the argument; LIGHT false; DARK true
// SettingsViewModelTest: SetAppearance(DARK) calls themePreferenceManager.setAppearance(DARK); state.appearance follows the flow
```

Run: `./gradlew :app:testDebugUnitTest --tests '*ThemePreferenceManagerTest' --tests '*SettingsViewModelTest'`
Expected: FAIL, unresolved references.

- [ ] **Step 2: Implement**

Keep the storage key `KEY_DARK_THEME_OVERRIDE` so existing choices survive: absent means SYSTEM, `true` DARK, `false` LIGHT. `MainActivity` passes `darkTheme = appearance.isDark(isSystemInDarkTheme())`. In `SettingsScreen`, the theme card keeps its place: the title becomes `settings_appearance_title` "Appearance", the subtitle line is removed, and the `Switch` is replaced by a `ChipRow` of `settings_appearance_system` "System", `settings_appearance_light` "Light", `settings_appearance_dark` "Dark" under the title. Delete `settings_dark_theme_title` and `settings_dark_theme_subtitle`, and the `LocalFundCircleDarkTheme` read in this screen.

- [ ] **Step 3: Run the tests to see them pass, then the gate**

Run: `./gradlew :app:testDebugUnitTest --tests '*ThemePreferenceManagerTest' --tests '*SettingsViewModelTest'` then `./scripts/verify.sh`
Expected: PASS, then "Pre-Flight Verification Passed Successfully!".

- [ ] **Step 4: Commit**

```bash
git add app/src/main app/src/test
git commit -m "Let the appearance follow the phone, or be set to light or dark"
```

---

### Task 9: Component gallery screenshots

**Files:**
- Create: `app/src/test/java/com/fundcircle/app/presentation/components/ComponentGalleryScreenshotTest.kt`

**Interfaces:**
- Consumes: every component from Tasks 5 to 7.

- [ ] **Step 1: Write the screenshot test**

`@RunWith(RobolectricTestRunner::class)`, `@GraphicsMode(GraphicsMode.Mode.NATIVE)`, `@Config(qualifiers = "w411dp-h1800dp-xxhdpi")`. Two tests, `gallery_light` and `gallery_dark`, render the same column on the ground colour and call `onRoot().captureRoboImage("build/outputs/roborazzi/component_gallery_<mode>.png")`. The column shows, using the mockup's content: `TopBar` (back, title "Uttara land fund", more), `HeroAmount` ("Balance", ৳, "86,500", "৳95,000 paid in, ৳8,500 spent"), `AvatarStack` with five initials, `PanelLabel` "Since Thursday" over a `Panel` with a self `EntryRow`, an expense `EntryRow`, a reversed one and a pending one, a `LinkRow` "All activity", `ChipRow` All/Money in/Money out, a `Panel` of `FieldRow`s (one with an error), `AmountField` with "5000", a `StatusLine` "Offline. Showing saved data.", `PrimaryButton` "Save deposit", a Danger `PrimaryButton` "Reverse entry", `FloatingPrimaryButton` "Add entry", and an `EmptyState`. Text lives in the test (test sources are not scanned for Invariant 6).

- [ ] **Step 2: Record the images**

Run: `./gradlew :app:recordRoborazziDebug --tests '*ComponentGalleryScreenshotTest'`
Expected: PASS, and `app/build/outputs/roborazzi/component_gallery_light.png` and `_dark.png` exist.

- [ ] **Step 3: Review the images against the mockup**

Open both PNGs next to `docs/design/mockups/direction-c.html`. Check: the typeface is Anek Bangla, not the system font; nothing is clipped; money in is green and nothing else is; actions are black in light and near-white in dark; panels have no border or shadow; dividers start after the avatar. Fix any component that fails, re-run its task's tests, and re-record.

- [ ] **Step 4: Run the gate and commit**

Run: `./scripts/verify.sh`
Expected: "Pre-Flight Verification Passed Successfully!" (the screenshot test runs without recording here).

```bash
git add app/src/test/java/com/fundcircle/app/presentation/components/ComponentGalleryScreenshotTest.kt
git commit -m "Add a screenshot gallery of the redesign components in light and dark"
```

---

### Task 10: Check on a phone, then open PR 1

**Files:** none, unless a check fails.

- [ ] **Step 1: Release build**

Run: `./gradlew :app:assembleRelease`
Expected: BUILD SUCCESSFUL (R8 keeps the font and the components).

- [ ] **Step 2: Walk the app on a phone in both modes**

Run: `./gradlew :app:installDebug`, then open each screen with Settings set to Light, then Dark, then System (flip the phone's dark mode once while on System). Expected: every old screen is readable with the new colours and typeface; the appearance chips switch the theme at once and survive an app restart; no text is clipped; buttons on old screens are black (light) or near-white (dark). Old layouts, boxes and badges are expected to remain until PRs 2 to 5.

- [ ] **Step 3: Tune dark values only if needed**

If a dark colour fails on the phone (spec 4.1 allows tuning here), change it in `Color.kt`, update the dark column in `ThemeColorsTest`, the spec's table and `docs/Design_Tokens.md` together, and re-run `./scripts/verify.sh`. Commit as "Tune dark mode colours after the phone review".

- [ ] **Step 4: Open the PR**

Push `feat/redesign-foundation` and open a PR to `main` following `.github/pull_request_template.md`. The description lists what old screens will look like in the meantime, links the spec, and attaches the two gallery PNGs.

---

## Later slices (each gets its own plan)

- **PR 2. Home and Your circles** (spec 5, 6.2, 6.3): stack navigation without the tab bar; remove `CircleNavigation.openCircleTab` and the saved-tab handling, keep `openRememberedCircle` and `returnToHub`; Home with the members line, "Since …" and "Earlier"/"Recent" panels; the last-visit timestamp use case and the two `createdAt`/`voidedAt` queries; map `createdAt` and `voidedAt` into the domain models; remove the bell; Your circles with the five-circle rule; extend `CircleBackStackTest`.
- **PR 3. Activity, Entry and Reverse entry** (spec 6.4 to 6.6): merged list with chips and month totals; the Filters sheet with the category rule; search; the Export sheet (period only for Monthly summary); delete the Reports screen; Entry facts with "Recorded on"; the Reverse entry sheet.
- **PR 4. New entry, Members, Member and Add member** (spec 6.7 to 6.10): the New entry sheet with Method and the shared field order; Members with "Invited" and "No longer active"; Member with the admin Details panel and the three member actions; Add member.
- **PR 5. Settings, My details, New circle, Sign in and dialogs** (spec 6.1, 6.11 to 6.14, 7): Circle settings with Lock/Unlock and the transfer picker; My details with read-only Name and Phone; New circle; Sign in; dialogs; rewrite all remaining strings to spec section 7; delete `AtomicBadges.kt`, `FundCircleNavigationBar.kt`, `SegmentedControl.kt`, `BrandLogo.kt`, the deprecated type aliases and unused strings; walk the whole app on a phone in both modes.
