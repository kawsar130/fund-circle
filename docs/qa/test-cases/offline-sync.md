# Offline, sync and concurrency (P0)

**Setup:** S3 With entries. "Offline" means Wi-Fi and mobile data both off (`adb shell svc wifi disable` and `svc data disable`); "online" means both back on. Phone calls still work offline. For the two-device cases, A is signed in on both phones unless a case says otherwise.

## Offline

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-OFF-001 | P0 | A · D1 | Go offline on Your circles. | "Offline. Showing saved data." appears; the circles stay listed with their balances. | US-OFF-01 | | ☐ |
| TC-OFF-002 | P0 | A · D1 | Offline, open QA Circle 01, then Activity, an Entry, Members, a member's page, and Circle settings. | Each shows its saved data and the offline line; nothing spins forever or shows an error. | US-OFF-01 | | ☐ |
| TC-OFF-003 | P0 | A · D1 | Offline, record a ৳30 deposit from A. | "Saved. Waiting to sync."; the row reads "Today, cash, Waiting to sync"; the balance rises by ৳30 on this phone. | US-OFF-02 | | ☐ |
| TC-OFF-004 | P0 | A · D1, B · D2 | Go online on D1. | Within 30 seconds "Waiting to sync" disappears. B's phone shows the deposit. **DB:** the deposit and its totals are stored once. | US-OFF-02 | | ☐ |
| TC-OFF-005 | P0 | A · D1 | Offline, record an expense; go online. | As TC-OFF-003 and 004, with "Saved. Waiting to sync." and then synced. | US-OFF-02 | | ☐ |
| TC-OFF-006 | P0 | A · D1 | Offline, reverse a deposit that is already synced; go online. | "Entry reversed. Waiting to sync."; the Entry screen shows "Waiting to sync"; after going online it clears. **DB:** `isVoid` true, totals moved once. | US-OFF-02; US-REV-01 | | ☐ |
| TC-OFF-007 | P0 | A · D1 | Offline, add C as a member; go online. | The member appears at once; after syncing, C's `circle_counts` rises by 1 and C can open the circle. | US-OFF-02; US-MEM-01 | | ☐ |
| TC-OFF-008 | P1 | A · D1 | Offline, create "QA Offline Circle"; go online. | The circle opens and appears in Your circles at once; after going online it exists in the DB. Note whether anything says it is waiting to sync. | US-OFF-02 | RF-14 | ☐ |
| TC-OFF-009 | P1 | B · D2 | Offline, save a change in My details; go online. | The change is kept and synced. | US-OFF-02; US-KYC-01 | | ☐ |
| TC-OFF-010 | P1 | A · D1 | Offline, lock the circle; go online. | The lock applies at once on this phone, and reaches B after syncing. | US-OFF-02; US-LCK-01 | | ☐ |
| TC-OFF-011 | P0 | A · D1 | Offline, record a deposit. Swipe the app away from recent apps. Reopen it, still offline. Then go online. | After reopening, the deposit is still there with "Waiting to sync". After going online it syncs once. | US-OFF-02 | | ☐ |
| TC-OFF-012 | P0 | A · D1, A · D2 | D1 offline: record a ৳40 deposit. Swipe the app away on D1. On D2 (online): lock the circle. Reopen the app on D1 and go online. | The refused deposit disappears and the user is told: "A deposit you added wasn't saved." Fails if the entry vanishes with no notice. | US-OFF-02 | RF-09 | ☐ |
| TC-OFF-013 | P0 | A · D1, A · D2 | D1 offline: record two deposits, keep the app open. On D2: lock the circle. On D1: go online; tap OK on the first notice. | "A deposit you added wasn't saved." shows, and after OK it shows a second time for the second deposit. Fails if the second notice never appears. | US-OFF-02 | RF-33 | ☐ |
| TC-OFF-014 | P1 | A · D1 | Join a Wi-Fi network with no internet (for example a phone hotspot with its mobile data off). Open the circle and record a deposit. | Note what shows: the offline line or not; "Deposit saved." or "Saved. Waiting to sync." after about 4 seconds. Expected: the app treats this as offline. | US-OFF-01 | RF-11 | ☐ |
| TC-OFF-015 | P0 | A · D1 | After a refused write (TC-OFF-012 or 013), check Home and the DB. | The balance on Home has gone back to the DB value; the refused entry isn't in any list. | US-OFF-02; US-MNY-01 | | ☐ |
| TC-OFF-016 | P1 | Signed out · D1 | Offline, tap "Continue with Google". | "No connection. Check your internet and try again." Google's picker doesn't open. | US-AUTH-02 | | ☐ |
| TC-OFF-017 | P1 | A · D1 | Offline, open Delete account. | The offline line shows and "Delete account" is disabled. | US-DEL-01 | | ☐ |
| TC-OFF-018 | P1 | A · D1 | Offline, export each of the four reports. | Each file is created from the saved data and shares normally. | US-EXP-01 | | ☐ |
| TC-OFF-019 | P0 | A · D1 | Online, start saving a deposit and turn on airplane mode during the save; turn it off after 10 seconds. | Exactly one deposit is stored (DB), with totals moved once. | US-OFF-02; US-MNY-01 | | ☐ |
| TC-OFF-020 | P1 | A · D1 | Offline, try Add member when the member list was never loaded on this phone (sign in fresh online, go offline before opening Members). | "Couldn't reach the server. Check your connection and try again." Nothing is queued. | US-OFF-02 | | ☐ |

## Two phones at once

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-CON-001 | P0 | A · D1 and D2 | On both phones, prepare a deposit (৳11 on D1, ৳13 on D2) and tap Save at the same moment. Repeat 3 times. | All 6 deposits are stored; the balance rises by exactly ৳72. **DB:** equations hold. | US-OFF-03 | | ☐ |
| TC-CON-002 | P0 | A · D1, B · D2 | A records a deposit while B has Home open. | B's Home updates within 5 seconds with the same figures as A's, without B doing anything. | US-OFF-03; US-HOM-01 | | ☐ |
| TC-CON-003 | P0 | A · D1 and D2 | Open the same deposit on both phones. Reverse it on D1, then on D2 a few seconds later. | D1: "Entry reversed." D2: "This entry is already reversed." **DB:** reversed once; totals moved once. | US-REV-02; US-OFF-03 | | ☐ |
| TC-CON-004 | P1 | A · D1 and D2 | As TC-CON-003, but tap Reverse on both phones at the same moment. | One succeeds. The other shows "This entry is already reversed." Note the exact message: today it may be "You do not have permission to access this circle." **DB:** reversed once. | US-REV-02 | RF-13 | ☐ |
| TC-CON-005 | P0 | A · D1 and D2 | D1: open New entry and type ৳20. D2: lock the circle. D1: tap Save. | D1 shows the locked line and Save is disabled, or the save is refused with "This circle is locked. No new entries." Nothing is stored. | US-LCK-01; US-OFF-03 | | ☐ |
| TC-CON-006 | P0 | A · D1, A · D2 | D1: open New entry. D2: transfer the admin role to B. D1: tap Save. | The save is refused (a permission message), and A's phone no longer shows admin actions. Nothing is stored. | US-SET-01; US-OFF-03 | | ☐ |
| TC-CON-007 | P0 | A · D1, B · D2 | B leaves the circle on D2 while A deactivates B on D1, at the same moment. | One wins; the other is refused or has no effect. **DB:** B ends LEFT or INACTIVE (not both); `memberCount`, `memberEmails` and B's `circle_counts` agree with that status. | US-OFF-03; US-MEM-04 | | ☐ |
| TC-CON-008 | P1 | A · D1 and D2 | Both phones offline. D1 adds C; D2 adds "qa.extra@example.com". Both go online. | Both members are added, with different FC codes. Fails if two members share a code. | US-OFF-03; US-MEM-01 | RF-12 | ☐ |
| TC-CON-009 | P1 | A · D1 and D2 | Both phones offline. Both add C. Both go online. | C is added once. The other phone shows "A member you added wasn't saved." **DB:** one member record for C; `circle_counts` for C is 1. | US-OFF-03; US-MEM-03 | | ☐ |
| TC-CON-010 | P1 | A · D1, A · D2 | D1 offline: reverse an entry. D2 online: reverse the same entry. D1 online. | D1 shows "An entry you reversed wasn't saved." **DB:** reversed once, with D2's reason. | US-OFF-02; US-REV-02 | | ☐ |
