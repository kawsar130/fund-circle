# Security and privacy (P0)

**Setup:** S3 With entries, plus C added as a member (S2). Cases marked **Rules suite** are new cases in `firestore-tests/rules.test.mjs`, run against the emulator: the app can't make those writes, but anyone with a member's account can, without the app. A rules case passes when the server **refuses** the write. If the rules allow it today, the case fails and the review finding is confirmed.

## Writes only the admin may make

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-SEC-001 | P0 | Rules suite | As an active, non-admin member, create a deposit credited to themself, with the circle and member totals moved to match. | Refused. | US-SEC-01 | RF-01 | ☐ |
| TC-SEC-002 | P0 | Rules suite | As a deactivated member, create a deposit credited to themself, totals moved to match. | Refused. | US-SEC-01 | RF-01 | ☐ |
| TC-SEC-003 | P0 | Rules suite | As the admin, create a deposit credited to a member whose status is LEFT, and to one that is INACTIVE. | Both refused, as in the app, where the "From" list shows active members only. | US-SEC-01; US-MEM-04 | RF-01 | ☐ |
| TC-SEC-004 | P0 | Rules suite | As the admin, create a deposit for member X whose `memberName` and `memberEmail` name member Y. | Refused. | US-SEC-01 | RF-01 | ☐ |
| TC-SEC-005 | P0 | B · D2 | As member B, look at Home, Activity, an Entry, Members, a member's page and Circle settings. | No "Add entry", no "Add the first entry", no "Reverse entry", no "Add member", no member actions, no "Transfer admin role", no "Lock circle". Home's empty state, if shown, reads "Entries appear here once the admin adds them." | US-SEC-01 | | ☐ |
| TC-SEC-006 | P0 | Rules suite | As a non-admin member: lock the circle; unlock it; change its name; transfer the admin role to themself. | All refused. | US-SEC-01; US-LCK-01 | | ☐ |

## Who can read what

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-SEC-007 | P0 | C · D2 | Before C is added to QA Circle 01, sign in as C. | Your circles doesn't list QA Circle 01. | US-SEC-01 | | ☐ |
| TC-SEC-008 | P0 | Rules suite | As an outsider, read the circle, its members, its deposits, its expenses and a member's identity details. | All refused (existing cases; confirm they still pass). | US-SEC-01 | | ☐ |
| TC-SEC-009 | P0 | B · D2 | A marks B as left while B has QA Circle 01's Home open. | B's Home switches to "Could not load this circle" with "You do not have permission to access this circle." The circle leaves B's Your circles. | US-SEC-01; US-AUTH-03 | | ☐ |
| TC-SEC-010 | P0 | Rules suite | As a non-admin member, read another member's document. | The other member's `phone` can't be read. _Today the whole document, phone included, is readable by every member. Needs an owner decision: members may see each other's emails (the app shows them), but phones are meant to be for the admin only._ | US-SEC-02 | RF-03 | ☐ |
| TC-SEC-011 | P0 | B · D2 | As member B, open A's member page and C's member page. | No "Details" panel: no member number, phone, National ID or nominee on either page. | US-SEC-02; US-KYC-02 | | ☐ |
| TC-SEC-012 | P0 | Rules suite | As a member who has left, write a non-empty National ID and nominee to their own old identity record; then read it. | Both refused, except writing blank values (what account deletion does). | US-SEC-02 | RF-04 | ☐ |
| TC-SEC-013 | P0 | Rules suite | As a member, change their own `name` and `phone` on their member record. | Refused (My details shows these as set by the admin). If the owner decides members may edit them, the app should offer it. | US-SEC-01 | RF-05 | ☐ |
| TC-SEC-014 | P0 | Rules suite | As the admin, transfer the admin role to a deactivated member. | Refused, as in the app, which offers active members only. | US-SEC-01; US-SET-01 | RF-06 | ☐ |
| TC-SEC-015 | P0 | Rules suite | As the admin, set another member's `role` to ADMIN without changing the circle's admin. | Refused. | US-SEC-01 | RF-06 | ☐ |

## Input the server must check itself

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-SEC-016 | P0 | Rules suite | Write each text field one character over the app's limit: circle name 51, description 251, member name 101, note 251, "What for" 251, "Paid by" 101, reversal reason 251, nominee name 101; and a 100,000-character note. | All refused. | US-SEC-01 | RF-07 | ☐ |
| TC-SEC-017 | P0 | Rules suite | Create a deposit of 1,000,000,000,000 (13 digits) and one of 9,223,372,036,854,775,807. | Both refused (the app's limit is 12 digits). | US-SEC-01; US-MNY-03 | RF-07 | ☐ |
| TC-SEC-018 | P0 | Rules suite | Create an entry with payment method "CRYPTO", an expense with category "Party", identity details with relationship "Neighbour", an 8-digit National ID and a 5-digit phone. | All refused. | US-SEC-01 | RF-08 | ☐ |
| TC-SEC-019 | P0 | Rules suite | Create a deposit with amount 0; with no date; and an expense with a 2-character description, each with totals moved to match. | All refused, so no entry can count in the totals while being hidden from the lists. | US-MNY-01 | RF-15 | ☐ |
| TC-SEC-020 | P0 | Rules suite | Create an entry dated 4 minutes ahead of server time, and one 6 minutes ahead. | 4 minutes: allowed. 6 minutes: refused. | US-ENT-03 | RF-10 | ☐ |

## Data on the phone and in logs

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-SEC-021 | P0 | Tester · D1 | Clear the log (`adb logcat -c`). Run sign-in, Add member, My details save, a deposit and an export. Save the log. | The log contains no phone number, National ID, nominee name, or ID token. (Emails in Firebase's own lines are noted, not failed.) | US-SEC-02 | | ☐ |
| TC-SEC-022 | P1 | A · D1 | As admin, open B's page, tap Show on the National ID, then open the recent-apps view. | Note whether the full National ID is readable in the app's thumbnail. _No spec covers this; record what happens for the owner to decide._ | US-SEC-02 | | ☐ |
| TC-SEC-023 | P0 | Tester · D1, debug build | With the debug build installed, export two CSVs, then list the app's cache (`adb shell run-as com.fundcircle.app ls -R cache`). Sign out and list it again. | Before: the files are under `cache/reports/`. After sign-out: no `reports/` or `exports/` files remain. | US-AUTH-04; US-SEC-02 | | ☐ |
