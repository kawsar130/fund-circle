# Review findings before testing

A read of the code, rules and specs on 2026-12-18, done to plan the tests. These are **suspected** problems: each has a test case that confirms or clears it. A finding becomes a bug in [bug-log.md](bug-log.md) only when a test confirms it.

"Suggested severity" is what the bug would be if confirmed, on the scale in [test-plan.md](test-plan.md#9-defects). File references are to `main` at the time of the review.

## Server rules: what the app blocks but the server allows

These matter because anyone with a member's Google account can write to Firestore directly, without the app.

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-01 | **Any member can add a deposit, credited to any member.** The app shows Add entry only to the admin, but `firestore.rules` lets any member, deactivated ones included, create a deposit (`isTotalsMove`, line 303; `validLedgerCreate`, 544-560). The member it credits only has to exist, so it can be one who left, and `memberName` and `memberEmail` aren't checked against it. The rules suite treats a member's deposit as allowed (`rules.test.mjs:228-230`). A member could inflate their own contribution total, or someone else's. | Critical | TC-SEC-001 to 004 |
| RF-02 | **Locking doesn't stop membership changes on the server.** The lock dialog says "No one can add entries or members until it is unlocked." The app hides Add member and the member actions while locked, but neither the use cases nor the rules check the lock for adding, deactivating, marking as left or reactivating (`isAdminGovernance`, 319-337; `isAdminMemberUpdate`, 435-446). A sheet opened before the lock arrived, or a write queued offline, still goes through. | High | TC-LCK-008, 009 |
| RF-03 | **Every member can read every member's phone and email.** The rules let any member read all member documents (line 505). The app shows phone numbers only to the admin, but the "Totals by member" export, open to every member, lists every member's email. Whether members may see each other's emails needs a product decision; phones are meant to be admin-only. | High | TC-SEC-010, TC-EXP-014 |
| RF-04 | **A former member can still read and write their own identity details** in a circle they left. `isMemberSelf` (498-502) doesn't check current membership, so the KYC rules (520-526) still apply. The deletion spec allows only blanking these. | Medium | TC-SEC-012 |
| RF-05 | **Members can change their own name and phone directly** (`isSelfMemberUpdate`, 452-456). My details shows them as read-only, set by the admin. | Low | TC-SEC-013 |
| RF-06 | **The admin role can go to a deactivated member, and a member record can say ADMIN when it isn't.** The rules accept a transfer to anyone whose email is on the circle, deactivated members included (line 331). The admin can also set any member's `role` to ADMIN without changing the circle's admin (439-440). The Members screen then treats that person as admin and shows them Add member, which the server refuses. | Medium | TC-SEC-014, 015 |
| RF-07 | **The server checks no text lengths and no maximum amount.** Circle name, description, member name, notes, "What for", "Paid by", reversal reason and identity details are limited only in the app. Amounts are limited to 12 digits in the app and unlimited on the server. A direct write can store very long text, up to Firestore's 1 MB document limit, or an amount that breaks the totals. | Medium | TC-SEC-016, 017 |
| RF-08 | **The server doesn't check formats.** It accepts any string for payment method, category and relationship, and doesn't check member or nominee phone numbers or the National ID. | Low | TC-SEC-018 |

## Money and sync

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-09 | **A rejected offline write can vanish silently.** The "wasn't saved" notice comes from a listener that lives only in memory. If the app is closed or killed while a write waits to sync, and the server later refuses it, the entry just disappears with no notice. | High | TC-OFF-012 |
| RF-10 | **A phone clock more than 5 minutes fast makes every entry fail.** The app dates new entries with the phone's clock; the server refuses anything more than 5 minutes ahead of its own time, and shows "You do not have permission to access this circle." | Medium | TC-ENT-040 |
| RF-11 | **Wi-Fi without internet counts as online.** The network check uses "has internet capability", not "validated". On a captive portal, saves wait 4 seconds, then report "Waiting to sync", and the offline line never shows. | Low | TC-OFF-014 |
| RF-12 | **Two phones adding members offline can give two members the same code** (FC-00n). Neither the app nor the rules keep codes unique. | Low | TC-CON-008 |
| RF-13 | **When two admins reverse the same entry at once, the slower one sees "You do not have permission to access this circle."** That should say "This entry is already reversed." | Low | TC-CON-004 |
| RF-14 | **A circle you create offline never shows "Waiting to sync".** The app ignores its write status. | Low | TC-OFF-008 |
| RF-15 | **An entry the app can't read still counts in the totals.** A document with a bad amount, no date or a bad description is hidden from every list, but its amount stays in the stored totals. This can only happen through a direct write. | Low | TC-SEC-019 |

## Account deletion

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-16 | **Deletion can dead-end.** It deletes `circle_counts/{email}` last, and the rules allow that only when the count is 0. If the count has drifted, deletion fails after the person has already left every circle, and every retry fails the same way. The same happens if the person's email is on a circle that has no member record for them. | High | TC-DEL-015, 016 |
| RF-17 | **After "last one" deletion, a circle is locked with no admin, forever.** Deactivated members keep read-only access, and no one can unlock it. This is by design (deletion spec, line 111); the test confirms what users see. | Info | TC-DEL-008 |
| RF-18 | **`DeleteAccountUseCase` fails with a raw `check()`** (line 36), which AGENTS.md section 5 forbids. Users see the generic "Couldn't finish deleting your account." | Low | TC-DEL-012 |

## Inputs and wording

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-19 | **Bangla digits get through phone and National ID fields.** These fields use `isDigit()`, which accepts Bangla (০-৯) and other scripts' digits, and stores them as typed. The amount field accepts only 0-9. A Bangla keyboard user would store a National ID other tools can't read. | Medium | TC-MEM-014, TC-KYC-009 |
| RF-20 | **"Gmail address" says more than the check does.** The field label and its error say "Gmail address", but any email is accepted. That's right for Google Workspace accounts, so the wording is what's off. | Low | TC-MEM-010 |
| RF-21 | **Two fields have no typing limit:** the member name in Add member (2-100) and the nominee name (3-100). Every other limited field stops typing at its limit. | Low | TC-MEM-007, TC-KYC-006 |
| RF-22 | **The five-circle limit is worded two ways** ("You can be in up to five circles." and "You have reached the maximum limit of 5 circles."), and Your circles hardcodes 5 instead of using `CircleLimits.MAX_CIRCLES`. | Low | TC-CIR-012 |
| RF-23 | **Errors for leave, transfer, lock and delete are all generic** ("Could not … Try again."), even when the real reason is a refusal or no connection. | Low | TC-SET-012 |
| RF-24 | **Deactivated members aren't told.** They keep the circle in Your circles and see everything, with no notice that they're deactivated. | Low | TC-MEM-030 |
| RF-25 | `FundCircleError.Conflict.CurrencyLocked` is unused, and says the currency locks "once transactions exist", but it is fixed from the start. | Low | review only |

## Export

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-26 | **"Totals by member" can export a file with only the header row.** If the members list fails to load, the error is swallowed. | Medium | TC-EXP-016 |
| RF-27 | **Reversing an old entry changes past months in the monthly summary,** because a reversed entry is left out of every month whatever the reversal date. Past closing balances in the export then differ from earlier exports. | Low | TC-EXP-008 |
| RF-28 | **CSV details:** lines end with LF, not the CRLF of RFC 4180; a cell starting with a space and then `=` isn't guarded against formula injection; a circle name in Bangla becomes underscores in the file name; exported files stay in the cache until sign-out. | Low | TC-EXP-012, 015, 019, 020 |
| RF-29 | **The "All time" summary adds up loaded entries; the API spec says it uses stored totals.** The code is fine under invariant 2 (exports may read lists); the spec needs fixing. | Doc | TC-EXP-006 |

## Screens and navigation

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-32 | **Add member loses what was typed when the phone rotates.** The sheet stays open, but `LaunchedEffect(fundId)` resends `Open`, which resets the form (`AddMemberSheet.kt:62`). New entry guards against this with a saved session key; Add member doesn't. | Medium | TC-NAV-010 |
| RF-33 | **The "wasn't saved" notice can get stuck.** `WriteRejectionNotice` is keyed on the notice text. Two rejections of the same kind in a row (two offline deposits refused) compare equal, so after OK the second never shows, and every later notice waits behind it. | High | TC-OFF-013 |
| RF-34 | **If Your circles fails to load, it says "No circles yet".** The failure shows only as a snackbar, the list counts as empty, and nothing offers a retry. A user who has circles is told they have none. | Medium | TC-CIR-020 |
| RF-35 | **My details gives no sign that a save worked:** it closes straight away. Back with unsaved changes discards them without asking, and the screen has no offline line. | Low | TC-KYC-014, 015 |
| RF-36 | **The relationship is stored as the English label shown** ("Business partner"), not a code, so it can't be translated later and is shown raw on the Member page. | Low | TC-KYC-012 |
| RF-37 | **Searching "o" or "ou" in Activity matches every one of your own deposits,** because they match "You". | Low | TC-ACT-016 |
| RF-38 | **Leaving a circle shows no confirmation;** the app just returns to Your circles. | Low | TC-SET-016 |
| RF-39 | **Members, Entry and Settings don't show the locked line,** although Home and Activity do. | Low | TC-LCK-006 |
| RF-40 | **Activity has no paging.** It listens to every deposit and expense in the circle at once. A circle with years of entries may load slowly and use more reads. | Medium | TC-ACT-022 |
| RF-41 | **Dates follow the phone's language; amounts don't.** On a phone set to Bangla, dates show Bangla month names and digits, while amounts always use Western digits. | Low | TC-UI-012 |
| RF-42 | **"Last visit" marks stay on the phone after sign-out.** They're kept in plain preferences under the user's ID and the circle's ID; sign-out erases only Firestore's copy and the CSV files. | Low | TC-AUTH-016 |

## Other

| ID | Finding | Suggested severity | Confirmed by |
|---|---|---|---|
| RF-30 | **Transfer by an admin who received the role can fail** if the members list hasn't loaded yet: it falls back to comparing the uid, which doesn't match a transferred admin's member ID. The user sees "Could not transfer the admin role. Try again." | Medium | TC-SET-009 |
| RF-31 | **The user journeys doc is out of date.** It describes a Reports tab, archiving and deleting circles, "Switch Fund Circle", and success toasts that the app doesn't have. | Doc | review only |
