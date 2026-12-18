# Display, accessibility, policy and upgrade (P2)

**Setup:** S3 With entries.

## Display and accessibility

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-UI-001 | P2 | A · D1 | Dark appearance: visit every screen, sheet and dialog. | All text is readable; no white flashes; no element in light colours by mistake. | US-UI-01 | | ☐ |
| TC-UI-002 | P2 | A · D1 | Light appearance: the same visit. | As TC-UI-001. | US-UI-01 | | ☐ |
| TC-UI-003 | P1 | A · D2 | Set the largest font size and display size; visit every screen and the New entry sheet. | No text cut off or overlapping on Home's balance, rows, buttons, dialogs or sheets; everything can be reached by scrolling. | US-UI-01 | | ☐ |
| TC-UI-004 | P1 | A · D2 | On the Pixel, type a 12-digit amount in New entry. | The amount fits on one line (it shrinks, not below its minimum size). | US-UI-01 | | ☐ |
| TC-UI-005 | P1 | A · D1 | TalkBack on: sign in, open a circle, read Home, open an entry, record a deposit, open Members. | Every control has a spoken name (for example "Amount", "Your circles", "Circle settings", "Account"); rows read name, amount and date; reversed rows say "Reversed"; nothing says "button" without a name. | US-UI-01 | | ☐ |
| TC-UI-006 | P2 | A · D1 | Run Accessibility Scanner on Your circles, Home, Activity, New entry, Members and Settings. | No touch target under 40 dp (48 dp for main actions); no contrast failures. | US-UI-01 | | ☐ |
| TC-UI-007 | P1 | A · D1 and D2 | With gesture navigation (D1) and 3-button navigation (D2 if set): every screen, and every sheet with the keyboard open. | Nothing sits under the status bar or the navigation bar; the keyboard never covers the field being typed in or the Save button. | US-UI-01 | | ☐ |
| TC-UI-008 | P2 | A · D1 | Check the keyboard for each field: amount, phones, National ID, names, notes. | Number pad for amounts, phones and the National ID; words capitalised for names. | US-UI-01 | | ☐ |
| TC-UI-009 | P2 | A · D1 | Read every screen's text. | No "transaction", "stakeholder", "ledger", "KYC" or "Fund Circle" (as a thing) in the app; sentence case; no all-caps words; the same action has the same name everywhere. | US-UI-02 | | ☐ |
| TC-UI-010 | P2 | A · D1 | Look at amounts everywhere. | "৳" with no space, thousands separated by commas, and a real minus sign (−) on negatives and money out. | US-MNY-03; US-UI-02 | | ☐ |
| TC-UI-011 | P2 | A · D1 | Look at dates in lists. | "Today", "Yesterday", "24 Nov" this year, "24 Nov 2025" for other years; never "Tomorrow". | US-UI-02 | | ☐ |
| TC-UI-012 | P2 | Owner · D1 | Set the phone's language to Bangla; open Home and Activity. Set it back. | Note how dates and amounts look (dates may show Bangla month names and digits, amounts Western digits). Record for the owner. | US-UI-02 | RF-41 | ☐ |
| TC-UI-013 | P2 | A · D1 | Dark appearance; open the app from cold. | No white flash at start; the splash and first screen are dark. | US-UI-01 | | ☐ |
| TC-UI-014 | P2 | A · D1 | Landscape: Home, Activity and New entry. | Usable: the content scrolls and nothing important is hidden. | US-UI-01 | | ☐ |

## Play policy

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-POL-001 | P1 | A · D1 | Your circles → avatar → "Privacy policy". | The browser opens https://fund-circle-app.web.app/privacy, including the "Offline Copy" line. | US-POL-01 | | ☐ |
| TC-POL-002 | P1 | Tester | Compare the Data safety answers in `docs/playstore/Play_Store_Listing_and_Policy_Guide.md` with what the tests saw the app collect and share (emails, names, phones, National ID, nominee, amounts, Crashlytics). | Every kind of data the app handles is declared; nothing declared is untrue. | US-POL-01 | | ☐ |
| TC-POL-003 | P1 | Tester · D1 | `adb shell dumpsys package com.fundcircle.app` → requested permissions; use the whole app. | Only internet and network-state permissions (and what the libraries add, each explained); no runtime permission prompt ever appears. | US-POL-01 | | ☐ |
| TC-POL-004 | P2 | A · D1 | Android Settings → Apps → Fund Circle. | The name "Fund Circle", the right icon, and the version being released. | US-POL-01 | | ☐ |

## Upgrade and other Android versions

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-UPG-001 | P1 | A · D1 | With an older release installed and signed in, install the new release over it. | Still signed in; the remembered circle opens; appearance kept; no crash. | US-POL-02 | | ☐ |
| TC-UPG-002 | P1 | A · emulator API 26 | On an Android 8.0 emulator: sign in, create a circle, record a deposit and an expense, reverse one, export a CSV, sign out. | Each works with no crash or layout break. | US-POL-02; US-UI-01 | | ☐ |
| TC-UPG-003 | P1 | A · emulator API 30 | As TC-UPG-002 on Android 11. | As TC-UPG-002. | US-POL-02; US-UI-01 | | ☐ |
| TC-UPG-004 | P1 | Tester · D1 | During the whole test run, keep `adb logcat` filtered for `FATAL`, `AndroidRuntime` and `ClassNotFound`. | No crash and no missing-class error (release build, R8). | US-POL-02 | | ☐ |
