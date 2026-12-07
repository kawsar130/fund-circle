# Fund Circle redesign: direction C

**Date:** 2026-11-30
**Status:** Approved by the owner on 2026-11-30, with the defaults in section 11
**Visual reference:** [`docs/design/mockups/direction-c.html`](../../design/mockups/direction-c.html) (open in a browser; Home, Activity and New entry in light mode)

This document replaces the look, wording and navigation of the whole app. It does not change what the app stores or how money is calculated.

---

## 1. Why

The app shows a group what money came in, what went out and what is left. The current screens bury that under boxes, badges, emoji, competing colours and engineer wording ("100 MB Persistent Disk Cache", "Stakeholders Roster", "atomically reversed"). The owner called the result ugly and dated, and asked for a full rebuild that is minimal, simple and Apple-like, where simplicity carries the elegance.

### Who it is for

The ordinary member of a small, trusted group: 3 to 20 friends, relatives or partners in Bangladesh who pool money in taka. This person did not set the circle up and records nothing. They open the app a few times a month, usually just after handing money to the admin. In the first few seconds they want three answers:

1. Is our money all there? (the balance)
2. Did my payment get recorded? (recent activity, with their own entry easy to spot)
3. Did anything change that I should know about? (an expense or a reversal since they last looked)

The admin gets the same screens plus one "add" action. Member-first costs the admin nothing.

**Unchecked assumption:** the first real users are groups like this. If they turn out to be a business partnership that needs formal statements, the wording and the weight given to exports would change.

## 2. Goals, non-goals, anti-goals

**Goals**
- One idea per screen. Home answers the three questions above without scrolling.
- Plain words a member would use.
- One visual system (colours, type, spacing, about a dozen components) used on every screen.
- Fewer places to go: no bottom tab bar.
- Light and dark mode, both following the phone by default.

**Non-goals**
- No change to the data model, Firestore rules, money maths or the seven invariants' data rules.
- No Bangla translation yet. The typeface is chosen so one can be added without a second font.
- No new features, with one exception: "new since your last visit" on Home (section 6.3).
- No new app icon or Play Store artwork. That is a separate follow-up.
- No tablet-specific layout. Screens must not break on a wide window; a centred column of at most 600dp is enough.

**Anti-goals** (the redesign has failed if any of these come back)
- Emoji anywhere in the interface.
- Badges that announce a normal state ("Live", "Active", "Admin" on every screen).
- A box around every list row.
- More than one accent colour, or colour used as decoration.
- Explanatory paragraphs about how the app works internally.
- The same action offered in two places on one screen.

## 3. Approaches

### 3.1 How to build it (chosen: foundation first, then screens in slices)

| Approach | Trade-off | Outcome |
|---|---|---|
| **Foundation first, then screens in slices** | App stays working after every PR; old and new screens sit side by side for a while | **Chosen by the owner** |
| Reskin only | Fastest, but keeps the five tabs, per-row boxes and duplicate actions | Rejected: not the full rebuild asked for |
| Build alongside and switch once | Never a mixed look, but one very large change that cannot be used until the end | Rejected: hard to review, late feedback |

### 3.2 How it looks (chosen: C)

Three directions were mocked up with identical content:

- **A. Flat page:** white page, hairlines, bold narrow numbers, green for "new" and the main action, three bottom tabs.
- **B. Soft panels:** grey ground, white rounded panels, thin centred numbers, faces on rows, black actions, green for money in, no tab bar.
- **C. B's layout with A's numbers.** The owner chose C. Thin numbers are harder to read on cheaper screens and in daylight, and the balance must always be readable. B's layout has fewer places to go and its faces make the group feel like people.

## 4. The visual system

Values below are the spec. Where the mockup differs, this document wins (two known differences are noted).

### 4.1 Colour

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
- **Reversed entries** are struck through in Ink 2 (the mockup uses the lighter Ink 3; Ink 2 is the spec, for contrast).
- Ink 2 is darker than in the mockup so 14sp labels pass 4.5:1 on the ground colour.
- Dynamic (wallpaper) colour stays off.
- Dark values have not been mocked up. They are reviewed on a phone in slice 1 and may be tuned there.

Mapping to Material 3 (Invariant 7 still requires colours to come from the theme): `background` = Ground, `surface` and the `surfaceContainer*` family = Panel, `onSurface`/`onBackground` = Ink, `onSurfaceVariant` = Ink 2, `outline` = Ink 3, `outlineVariant` = Line, `primary` = Ink, `onPrimary` = Panel, `error` = Danger. Money in, Avatar and Ground-on-panel fills come from a small theme extension (a `CompositionLocal` next to `FundCircleTheme`), not from `DesignTokens` constants. The old emerald, navy and amber roles are removed.

### 4.2 Type

One typeface: **Anek Bangla** (variable, width and weight axes, SIL Open Font Licence), bundled in `res/font`. It draws English, Bangla and the ৳ sign in one design. All numbers use tabular figures.

| Style | Size | Weight | Width | Notes |
|---|---|---|---|---|
| Balance | 68sp | 600 | 86% | Letter spacing −0.02em. The ৳ sign is weight 400, Ink. |
| Entry amount | 62sp | 600 | 86% | The ৳ sign is weight 400, Ink 3. |
| Screen title | 32sp | 600 | 90% | Used on pushed screens such as Activity |
| Bar title | 16sp | 600 | 100% | Centred in the top bar |
| Row title, field text | 17sp | 500 (fields 400) | 100% | |
| Row amount | 17sp | 500 | 100% | |
| Row detail | 14sp | 400 | 100% | Ink 2 |
| Panel label, chip | 14sp | 500 | 100% | Ink 2 (selected chip: Panel on Ink) |
| Hero label and summary | 15sp | 400 | 100% | Ink 2 |
| Button | 16sp | 600 | 100% | |
| Avatar initials | 11sp | 600 | 100% | |

- Sentence case everywhere. No all-caps labels.
- The balance and the entry amount must stay on one line. For long amounts they shrink, down to 40sp. How to implement the shrink is the builder's call.
- Sizes are in sp so the phone's font-size setting is respected.

### 4.3 Shape and spacing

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

### 4.4 Components

Build these once in `presentation/components` and use them on every screen. Names are suggestions.

| Component | What it is |
|---|---|
| `TopBar` | Three slots: left (round back button or a text action), centred title, right (up to two round icon buttons) |
| `HeroAmount` | Label, the large amount, a one-line summary; centred |
| `Panel` + `PanelLabel` | The white rounded container and the label above it |
| `EntryRow` | Avatar or icon, title, detail line, amount; has reversed and waiting-to-sync states |
| `LinkRow` | Text with a chevron, for "All activity" and settings rows |
| `FieldRow` | Label on the left, value or placeholder on the right, chevron when it opens a picker |
| `Avatar` + `AvatarStack` | Initials in a circle; own avatar is Ink |
| `ChipRow` | Single-choice pill chips |
| `PrimaryButton` | The ink pill, fixed or floating |
| `RoundIconButton` | The panel-coloured circle |
| `AmountField` | The large amount entry with caret |
| `StatusLine` | One quiet line of Ink 2 text with a small icon, for offline and locked states |
| `EmptyState` | A title, one sentence, and at most one action |

`AtomicBadges.kt`, `FundCircleNavigationBar.kt`, `SegmentedControl.kt` and `BrandLogo.kt` are deleted once nothing uses them.

### 4.5 Motion

Keep Invariant 7's rules (`Modifier.animateItem()` on list items, the standard expand and collapse transitions). Add nothing decorative: no number count-ups, no entrance animations. Sheets and screen transitions use the platform defaults.

## 5. Getting around

There is no bottom tab bar. The app is a simple stack:

```
Sign in
  └─ Your circles
       ├─ New circle
       └─ Home (one circle)
            ├─ Activity ── Entry ── Reverse entry
            ├─ Members ── Member ── (admin: Add member)
            ├─ Circle settings ── My details, Transfer admin role (sheet)
            └─ New entry (sheet, admin only)
```

- **Back** always goes one level up. From Home it goes to Your circles; from Your circles it leaves the app. This is today's behaviour.
- Opening the app with a remembered circle still lands on its Home, with Your circles underneath.
- Home's top bar has a back button on the left (to Your circles) and a "more" button on the right (to Circle settings). The old "Switch Fund Circle" row is gone; the back button does that job.
- `CircleNavigation.openCircleTab` and the saved-tab handling in `openCircle` are removed with the tab bar. `openRememberedCircle` and `returnToYourCircles` stay.
- Predictive back stays on.

## 6. Screens

For every screen: title in sentence case, no emoji, no role badge, admin-only actions simply absent for members.

### 6.1 Sign in
The app name, one sentence ("Keep your group's money in one clear record."), and the Google sign-in button. Nothing else.

### 6.2 Your circles
- Top bar: title "Your circles", and the account's avatar on the right, which opens a sheet with the email address, "Privacy policy" (opens the hosted policy in the browser), then "Sign out" and "Delete account" in Danger.
- One panel listing every circle, admin and joined together: name, a detail line ("5 members", plus ", you manage it" when the user is the admin), and the balance on the right in Ink.
- A locked circle adds ", locked" to its detail line.
- A `LinkRow` "New circle" at the bottom of the panel. It is hidden when the user is already in five circles, counting managed and joined together, which is what the code enforces today. A line under the panel then says "You can be in up to five circles."
- Empty state: "No circles yet" and a "New circle" button.

### 6.3 Home
As in the mockup.
- **Hero:** "Balance", the amount, and "৳95,000 paid in, ৳8,500 spent". All three numbers come from the circle document (Invariant 2: one read, no scanning).
- **Members line:** up to four avatars and "5 members"; opens Members. The initials need the members' names, so Home now reads the circle's members (at most twenty documents). See the Invariant 2 note in section 8.
- **What is new:** entries recorded or reversed since the member's last visit appear first, in a panel labelled "Since Thursday" (the day of the last visit; "Since yesterday", or "Since 21 Nov" when older than a week). They come from their own queries, not from the five most recent, so a reversal of an old entry or a backdated entry is still caught: deposits and expenses whose `createdAt` is later than the last visit, and those whose `voidedAt` is later. Show at most ten, newest first. If there are more, the panel ends with a `LinkRow` "See all in Activity". These filter on one field each and need no composite index.
- **Recent entries:** below that, the five most recent entries by entry date (today's query, unchanged), leaving out any already shown above, in a panel labelled "Earlier" that ends with the "All activity" link. With nothing new there is a single panel labelled "Recent".
- **Last visit (new behaviour):** store one timestamp per user and circle on the device. Read it when Home opens to decide what is new; write the current time when the user leaves Home. On the first ever visit nothing is marked new. `createdAt` and `voidedAt` are already stored on entries; map them into the domain models (reading a stored field is not a data-model change). Entries saved before `createdAt` existed never count as new. Where to store the timestamp is the builder's call (the existing encrypted preferences are fine). This needs a use case and unit tests.
- **Your own entries:** a deposit from the signed-in member shows "You" as its title and an Ink avatar. Other deposits show the member's name and a grey avatar. Expenses show what the money was for and an arrow icon.
- **Admin:** a floating "Add entry" button. Hidden when the circle is locked.
- **States:** offline shows a `StatusLine` under the hero, "Offline. Showing saved data."; a locked circle shows "This circle is locked. No new entries."; an entry not yet synced shows "Waiting to sync" at the end of its detail line. Empty circle: "No entries yet", and for the admin "Add the first entry".
- The bell is removed. There is no notifications feature behind it.

### 6.4 Activity
As in the mockup.
- Top bar: back, then search and export on the right. Large title "Activity".
- Chips: All, Money in, Money out. Deposits and expenses share one list, newest first by entry date.
- Entries are grouped by month. The month label shows that month's totals on the right ("+৳30,000 −৳8,500"), calculated from the entries already loaded for the list. Reversed entries are not counted.
- A fourth chip, "Filters", opens a sheet with the existing filters: date range and method, which apply to deposits and expenses alike, and category, which applies to expenses only. Choosing a category switches the list to Money out; choosing All or Money in clears the category. When any filter is on, the chip shows Ink like a selected chip.
- Search opens a field in the top bar, as today.
- **Export** opens a sheet: what to export (the four existing report types, in plain words: "Monthly summary", "Totals by member", "Deposits", "Expenses"), a period ("This month", "Pick a month", "All time") shown only for Monthly summary, the one report that uses a period today, and an "Export CSV" button that uses the existing on-device generator and share sheet. Deposits, Expenses and Totals by member export everything, as they do today. The Reports screen and its on-screen preview are removed.
- Admin: the floating "Add entry" button.
- Empty and no-results states use `EmptyState`.

### 6.5 Entry
- `HeroAmount` with the signed amount (green for money in, Ink for money out, struck through in Ink 2 when reversed) and a one-line summary: "Deposit from Nasrin Akter" or "Expense: land survey fee".
- One panel of facts as `FieldRow`s without chevrons: for a deposit From, Date, Method, Note (when present), Recorded on; for an expense What for, Category, Date, Method, Paid by (when present), Recorded by, Recorded on. "Recorded on" is the entry's `createdAt`, with the time; hide the row for old entries that lack it. Deposits store no recorder, so they have no "Recorded by" row. The entry ID is the last row, in Ink 2, with a copy button.
- If reversed: a second panel labelled "Reversed" with Reason, Reversed by and Reversed on. No explanatory paragraph.
- Admin, when not reversed and the circle is not locked: a separate panel with a single row "Reverse entry" in Danger. It is the quietest element on the screen, not the loudest.

### 6.6 Reverse entry
A sheet: title "Reverse this entry?", one sentence ("The entry stays in the record, marked as reversed, and the balance is corrected."), a "Reason" field, and a Danger pill button "Reverse entry" that is enabled once the reason is long enough. "Cancel" in the top bar. The reason rule (5 to 250 characters) is unchanged; its error appears only after a failed attempt.

### 6.7 New entry
As in the mockup, with one correction: the row for how the money was paid is labelled **Method**, not "Paid by".
- Chips at the top: Money in, Money out. Switching keeps the amount and date.
- The amount comes first, large, with the number keyboard open.
- **Money in rows:** From (member picker), Date, Method, Note (optional).
- **Money out rows:** What for (required text), Category, Date, Method, Paid by (optional text).
- Date and Method come in the same position in both. Date defaults to "Today" and still rejects future dates.
- Button: "Save deposit" or "Save expense". After a save the sheet closes and the new row appears in the list.
- Required fields carry no asterisk; optional ones show "Optional" as their placeholder. No helper text is shown until a save is attempted with something missing or wrong; then the row's value turns Danger with a short message such as "Enter an amount of 1 or more".

### 6.8 Members
- Top bar: back; search on the right when there are more than eight members. Large title "Members".
- One panel: avatar, name ("You" for the signed-in member), a detail line "৳25,000 paid in, 3 deposits" (from the stored member totals; "No deposits yet" when zero), and the word "Admin" in Ink 2 on the right for the admin only.
- A member who has been added but has not joined yet (status pending) stays in the first panel and shows "Invited" in place of the totals line.
- Members who have left or been deactivated sit in a second panel labelled "No longer active".
- Admin: a floating "Add member" button.

### 6.9 Member
- A 64dp avatar, the name, and "Joined 21 Nov 2026" (plus ", admin" when true).
- `HeroAmount`-style total: "Paid in" and the amount, with "3 deposits" beneath. Both come from the stored member totals.
- A panel of that member's deposits as `EntryRow`s.
- For the signed-in member: a `LinkRow` "My details".
- Admin only: a panel labelled "Details" with Phone, National ID (masked, with a "Show" action, as today) and the nominee's name, relationship and phone. Rows the member has not filled in read "Not provided yet".
- Admin, for other members: a panel with today's three actions, shown when they apply: "Deactivate member", "Mark as left" and "Reactivate member". The first two are Danger. Each is confirmed by a dialog with one sentence.

### 6.10 Add member (admin)
A sheet with three `FieldRow`s: Name, Gmail address, Phone. Button "Add member". One sentence under the Gmail row once it is focused: "They sign in with this Google account."

### 6.11 My details
One screen, two panels: "About you" (Name, Phone, National ID) and "Nominee" (Name, Relationship, Phone). The ID stays masked as today. Name and Phone cannot be edited here, as today: they show in Ink 2 with no chevron. National ID and the nominee fields are editable. One "Save" action in the top bar, enabled when something changed. One sentence under the first panel: "Only you and the admin of this circle can see these details."

### 6.12 Circle settings
- Panel 1: "My details"; "Appearance" (System, Light, Dark; default System); "Currency" showing "Taka (৳)" with no chevron, since it cannot change.
- Panel 2, admin only: "Transfer admin role" and "Lock circle" (today's archive action, renamed). The lock is a toggle today, so the row reads "Unlock circle" when the circle is locked. Lock and unlock each open a confirmation with one sentence. "Transfer admin role" opens a sheet listing the members who can take over ("No one else can take over yet" when there are none); choosing one opens a confirmation with one sentence.
- Panel 3: "Leave circle" in Danger, with the existing rule about who may leave.
- The cache row, the "workspace switcher" card and the governance card are removed.

### 6.13 New circle
A screen with three `FieldRow`s: Name, Currency (Taka, US dollar, Euro), What it is for (optional). One sentence under Currency: "The currency cannot be changed later." Button "Create circle".

### 6.14 Dialogs
Use dialogs only to confirm something that cannot be undone. Title as a question, one sentence, two buttons: a plain "Cancel" and an action named for what it does ("Sign out", "Lock circle", "Leave circle"). Destructive actions are Danger.

## 7. Wording

| Old | New |
|---|---|
| Stakeholder, Stakeholders Roster | Member, Members |
| Fund Circle (as a thing in the app) | Circle |
| Recorded Pool Balance | Balance |
| Capital Contribution | Deposit (in lists and chips: "Money in") |
| Operational Expense | Expense (in lists and chips: "Money out") |
| Transactions Ledger | Activity |
| Transaction | Entry |
| Reverse Transaction (Admin Only) | Reverse entry |
| REVERSED ↩ | Reversed |
| Completed & Posted, Verified | (removed; a recorded entry needs no status) |
| Circle Governance, Workspace Switcher | (removed) |
| Viewing Offline Cache | Offline. Showing saved data. |
| Financial Reports Engine, Export Ledger (CSV) | Export, Export CSV |

Rules for all text:
- Sentence case. No emoji, no symbols used as decoration, no all caps.
- Name things by what a member sees, never by how the app is built.
- Buttons say what happens ("Save deposit"), and the same action keeps the same name everywhere.
- Errors say what is wrong and what to do. They do not apologise.
- Dates read "Today", "Yesterday", then "24 Nov", then "24 Nov 2025" for other years.
- Amounts are `৳` followed by the number with no space, with `+` or `−` (a real minus sign) in lists.
- Every string still lives in `strings.xml` (Invariant 6). Each slice rewrites the strings of the screens it rebuilds and deletes the ones no longer used.

## 8. Changes to the project's rules and documents

The owner's approval of this document covers these edits. They ship in the first PR.

- **`AGENTS.md`**
  - Level 4 and 5 of the hierarchy point to this document and a rewritten `docs/Design_Tokens.md`. The Figma link and the screen gallery leave the hierarchy.
  - Invariant 4, "Permanent Visibility": reversed entries stay in the record, shown struck through with the word "Reversed" and their reason. Remove the `REVERSED ↩` badge and the "expandable transparency audit disclosure card".
  - The conflict-resolution note that names "REVERSED ↩" and "Transparency Audit Note" as UI presentation is updated to match.
  - Invariant 5, "Status Indication": the offline line reads "Offline. Showing saved data."; pending entries show "Waiting to sync".
  - Invariant 7, "Semantic Mapping": remove "Emerald Primary `#006D4D`, Slate Navy surface tokens"; colours come from the theme defined in this document.
  - The tagline "Enterprise Collective Capital & Pooled Fund Management" becomes "A shared money record for small groups".
  - Invariant 2 gets one clarifying sentence, with no change in what the code does: the balance and totals shown for a circle or a member always come from the stored totals, never from adding up entries. Reading lists for display is allowed: recent entries, the members line on Home, month subtotals over entries Activity has already loaded, and exports. "The home dashboard must load in exactly one document read" becomes "The balance and totals on Home come from one document read."
  - Apart from that clarification, the data rules in Invariants 1 to 6 are untouched.
- **`docs/Design_Tokens.md`** is rewritten from section 4.
- **Archived** (moved to `docs/archive/`): `Fund_Circle_Wireframes_and_UI_Spec_v1.0.md`, `docs/design_preview/`, `docs/audits/`.
- **`docs/Fund_Circle_User_Flowcharts_v1.0.md`** gets a note at the top pointing to section 5 for navigation; its data flows remain valid.
- `scripts/verify.sh` and `scripts/check_hardcoded_strings.py` stay as they are.

## 9. How it is built

Five PRs. After each one the app builds, `./scripts/verify.sh` passes, and the changed screens are checked on a phone in light and dark mode.

1. **Foundation.** The document changes in section 8; the bundled typeface; the new theme (light and dark) and theme extension; the components in 4.4; the appearance setting changed to System, Light, Dark. Old screens pick up the new colours and typeface but keep their layout. Dark values are reviewed on a phone here.
2. **Home and Your circles.** The stack navigation in section 5 and removal of the tab bar; Home; Your circles; "new since your last visit". Screens not yet rebuilt stay reachable from Home and lose their bottom bar.
3. **Activity, Entry and Reverse entry.** The merged list, filters, search and the export sheet; the Reports screen is deleted.
4. **New entry, Members, Member and Add member.**
5. **Settings, My details, New circle, Sign in and dialogs.** Then delete dead code and unused strings, and walk the whole app on a phone in both modes.

Existing ViewModels, use cases and repositories are reused. Change them only where a screen now needs something different (the merged Activity list, the last-visit timestamp, the export sheet's inputs).

## 10. Left to the builder

- File and component names, and how components are split.
- How the balance shrinks to fit.
- Where the last-visit timestamp is stored.
- Icon choices, as long as they are simple outlined icons from the Material set used at one stroke weight.
- Loading states: keep them quiet (a placeholder panel or nothing for the first half second), not spinners in the middle of the screen.
- Test structure. New behaviour needs unit tests; navigation changes extend `CircleBackStackTest`.

## 11. Open questions for the owner

The owner approved the default for each on 2026-11-30.

1. **Digit grouping for taka.** Bangladesh groups as 2,50,000; the app shows 250,000. *Default: keep 250,000 for every currency.*
2. **Dark mode.** Review it on the phone in slice 1, or see a mockup first? *Default: review on the phone.*
3. **Reports preview.** The on-screen monthly statement is removed; month totals appear in Activity and the full figures are in the CSV. *Default: remove it.*
4. **"Lock circle".** Today's "Archive Circle" is renamed, with no change in what it does. *Default: rename.*
5. **Circle limit.** The current screen says "Circles I manage (2/5)", but the code stops you creating a circle once you are in five circles in total, managed and joined. *Default: keep what the code does and say "You can be in up to five circles."*
