# Fund Circle — Design Tokens

> The visual system for redesign direction C. Source of truth for values: section 4 of the [redesign spec](superpowers/specs/2026-11-30-redesign-direction-c-design.md). Visual reference: [`design/mockups/direction-c.html`](design/mockups/direction-c.html). Load this file, not the spec, for theme and component work.

---

## 1. Colour

| Role | Light | Dark | Used for |
|---|---|---|---|
| Ground | `#F0F0F2` | `#0E0F11` | The page behind everything |
| Panel | `#FFFFFF` | `#1B1D20` | Rounded panels, sheets, round icon buttons, chips |
| Ink | `#111315` | `#F2F3F5` | Main text, numbers, primary buttons, the selected chip, your own avatar |
| Ink 2 | `#63676D` | `#A3A7AE` | Secondary text, labels, icons on rows |
| Ink 3 | `#A9ACB1` | `#666A71` | Placeholders, chevrons, the ৳ sign in the entry field |
| Line | `#EAEAED` | `#2B2E32` | Hairlines between rows |
| Avatar | `#D9DADF` | `#34373C` | Other people's avatars |
| Money in | `#0A7A4E` | `#3FCF8E` | Amounts coming in, and nothing else |
| Danger | `#B3261E` | `#FF6B60` | Destructive actions and error text only |

Rules:
- **Actions are ink, not a colour.** Primary buttons are ink with panel-coloured text (black on light, near-white on dark).
- **Green means money in.** It is never used for buttons, links, selection or status.
- **Money out is ink** with a minus sign. It is not red.
- **Reversed entries** are struck through in Ink 2.
- Ink 2 passes 4.5:1 on the ground colour at 14sp.
- Dynamic (wallpaper) colour stays off.

### Material 3 mapping

Every Material role is set so screens built on Material components stay readable.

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

Money in and Avatar are not Material roles. Read them from `FundCircleTheme.colors.moneyIn` and `FundCircleTheme.colors.avatar`.

---

## 2. Type

One typeface: **Anek Bangla** (variable, width and weight axes, SIL Open Font Licence), bundled in `res/font`. It draws English, Bangla and the ৳ sign in one design. All numbers use tabular figures.

| Style | `FundCircleType` | Size | Line height | Weight | Width | Notes |
|---|---|---|---|---|---|---|
| Balance | `balance` | 68sp | 74sp | 600 | 86% | Letter spacing −0.02em. The ৳ sign is weight 400, Ink. |
| Entry amount | `entryAmount` | 62sp | 66sp | 600 | 86% | The ৳ sign is weight 400, Ink 3. |
| Screen title | `screenTitle` | 32sp | 38sp | 600 | 90% | Used on pushed screens such as Activity |
| Bar title | `barTitle` | 16sp | 22sp | 600 | 100% | Centred in the top bar |
| Row title, field text | `rowTitle, fieldText` | 17sp | 22sp | 500 (fields 400) | 100% |  |
| Row amount | `rowAmount` | 17sp | 22sp | 500 | 100% |  |
| Row detail | `rowDetail` | 14sp | 19sp | 400 | 100% | Ink 2 |
| Panel label, chip | `label` | 14sp | 19sp | 500 | 100% | Ink 2 (selected chip: Panel on Ink) |
| Hero label and summary | `heroLabel` | 15sp | 20sp | 400 | 100% | Ink 2 |
| Button | `button` | 16sp | 20sp | 600 | 100% |  |
| Avatar initials | `avatarInitials` | 11sp | 14sp | 600 | 100% |  |

- Sentence case everywhere. No all-caps labels.
- The balance and the entry amount must stay on one line. For long amounts they shrink, down to 40sp. How to implement the shrink is the builder's call.
- Sizes are in sp so the phone's font-size setting is respected.

The typeface is bundled as `res/font/anek_bangla_variable.ttf` (licence: [`licenses/AnekBangla-OFL.txt`](licenses/AnekBangla-OFL.txt)). `Fonts.kt` defines three families over it: `AnekBangla` (width 100), `AnekBanglaNarrow` (width 86) and `AnekBanglaTitle` (width 90).

---

## 3. Shape and spacing

- **Panel:** 18dp corners, 12dp from the screen edges, no border, no shadow.
- **Rows inside a panel:** 14dp side padding, 10dp top and bottom, 12dp between avatar and text. A 1dp Line hairline separates rows, starting where the text starts (58dp from the panel edge when there is an avatar, 14dp when there is not).
- **Panel label:** sits on the ground above its panel, 28dp from the screen edge, 16dp above and 6dp below.
- **Avatar:** 32dp circle. Home's member stack uses 30dp circles overlapping by 9dp, with a 2dp ring in the ground colour.
- **Round icon button:** 40dp panel-coloured circle with a 20dp icon; touch target 48dp.
- **Chip:** pill, 34dp tall, 15dp side padding; touch target at least 40dp tall.
- **Primary button:** pill, 52dp tall. Full width inside sheets (12dp side margins). The floating "Add entry" button is centred, 24dp above the system gesture area, with one soft shadow.
- **Sheets:** 28dp top corners. **Dialogs:** 28dp corners (`Shapes.extraLarge`, already set).
- Free text outside panels (hero, screen title) is 20dp from the screen edges.
- Touch targets follow Invariant 7: at least 40dp, 48dp for primary actions.

`DesignTokens` constants: `ScreenEdge` 20dp, `PanelInset` 12dp, `PanelShape` 18dp, `PanelLabelStart` 28dp, `RowPaddingHorizontal` 14dp, `RowPaddingVertical` 10dp, `RowGap` 12dp, `RowDividerInsetWithAvatar` 58dp, `AvatarSize` 32dp, `StackAvatarSize` 30dp, `StackAvatarOverlap` 9dp, `RoundIconButtonSize` 40dp, `ChipHeight` 34dp, `PrimaryButtonHeight` 52dp, `SheetShape` 28dp top corners, `MinTouchTarget` 48dp, `CompactTouchTarget` 40dp.

---

## 4. Components

All live in `presentation/components/`.

| Component | File | What it is |
|---|---|---|
| `TopBar`, `TopBarTextAction`, `ScreenTitle` | `TopBar.kt` | Three slots: left (round back button or a text action), centred title, right (up to two round icon buttons); the large screen title |
| `HeroAmount` | `HeroAmount.kt` | Label, the large amount, a one-line summary; centred; shrinks to fit, never below 40sp |
| `Panel`, `PanelLabel` | `Panel.kt` | The rounded container and the label above it |
| `EntryRow`, `LinkRow`, `FieldRow`, `FieldInputRow` | `Rows.kt` | Entry with avatar or icon, title, detail and amount (reversed and waiting-to-sync states); text with a chevron; label and value; label and text input |
| `Avatar`, `AvatarStack` | `Avatar.kt` | Initials in a circle; your own avatar is Ink |
| `Chip`, `ChipRow` | `Chips.kt` | Single-choice pill chips |
| `PrimaryButton`, `FloatingPrimaryButton`, `ButtonTone` | `Buttons.kt` | The ink (or danger) pill, fixed or floating |
| `RoundIconButton` | `Buttons.kt` | The panel-coloured circle |
| `AmountField` | `AmountField.kt` | The large amount entry with caret |
| `StatusLine` | `StatusLine.kt` | One quiet line for offline and locked states |
| `EmptyState` | `EmptyState.kt` | A title, one sentence, and at most one action |

---

## 5. Motion

Keep Invariant 7's rules (`Modifier.animateItem()` on list items, the standard expand and collapse transitions). Add nothing decorative: no number count-ups, no entrance animations. Sheets and screen transitions use the platform defaults.

---

## 6. Predefined Expense Categories (Strictly 8)

1. `Office & Administration`
2. `Travel & Transportation`
3. `Bank & Transaction Charges`
4. `Legal & Documentation`
5. `Meetings & Events`
6. `Utilities & Communication`
7. `Rent & Maintenance`
8. `Others`

---

## 7. Code locations

- `presentation/theme/Color.kt`: the colour values per mode.
- `presentation/theme/Theme.kt`: `FundCircleTheme`, the Material colour schemes and `FundCircleTheme.colors`.
- `presentation/theme/Type.kt`: `FundCircleType` and the Material `Typography`.
- `presentation/theme/Fonts.kt`: the three Anek Bangla families.
- `presentation/theme/DesignTokens.kt`: spacing, sizes and shapes.
- `presentation/components/`: the shared components above.
