# Money integrity (P0)

**Setup:** S1 One circle. The cases run in order; each starts from the state the one before left. Every checkpoint marked **DB** also ends with the three equations in [README.md](README.md#checking-the-database).

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-MNY-001 | P0 | A · D1 | Open QA Circle 01. | Home: Balance "৳0", "৳0 paid in, ৳0 spent". **DB:** `totalDeposits`, `totalExpenses`, `recordedBalance` all 0; `memberCount` 2. | US-MNY-01 | | ☐ |
| TC-MNY-002 | P0 | A · D1 | Record a deposit of ৳100 from A, cash. | "Deposit saved."; Balance "৳100", "৳100 paid in, ৳0 spent"; the row reads "You", "+৳100". **DB:** `totalDeposits` 100, `recordedBalance` 100, `lastTxId` = the deposit's ID; A's member doc `totalContributed` 100, `depositCount` 1. | US-MNY-01, 02 | | ☐ |
| TC-MNY-003 | P0 | A · D1 | Record a deposit of ৳200 from QA Member B, bank transfer. | Balance "৳300". Members: B's row reads "৳200 paid in, 1 deposit". **DB:** `totalDeposits` 300; B's `totalContributed` 200, `depositCount` 1; A's unchanged. | US-MNY-02 | | ☐ |
| TC-MNY-004 | P0 | A · D1 | Record an expense of ৳50, "Stationery", Office & administration. | Balance "৳250", "৳300 paid in, ৳50 spent". **DB:** `totalExpenses` 50, `recordedBalance` 250; no member document changed. | US-MNY-01 | | ☐ |
| TC-MNY-005 | P0 | B · D2 | Open QA Circle 01 on B's phone. | B sees exactly the same three figures as A (৳250, ৳300, ৳50), and their own deposit as "You". | US-MNY-01 | | ☐ |
| TC-MNY-006 | P0 | A · D1 | Reverse B's ৳200 deposit with the reason "QA reversal test". | Balance "৳50", "৳100 paid in, ৳50 spent". B's Members row: "No deposits yet". **DB:** deposit `isVoid` true; `totalDeposits` 100; B's `totalContributed` 0, `depositCount` 0. | US-MNY-01, 02; US-REV-01 | | ☐ |
| TC-MNY-007 | P0 | A · D1 | Reverse the ৳50 expense, reason "QA reversal test". | Balance "৳100", "৳100 paid in, ৳0 spent". **DB:** `totalExpenses` 0, `recordedBalance` 100. | US-MNY-01 | | ☐ |
| TC-MNY-008 | P0 | A · D1 | Record an expense of ৳150, "Overspend test", more than the balance. | Saved without a warning. Balance "−৳50" (with a minus sign, U+2212). **DB:** `recordedBalance` −50; equations hold. _Note for the owner: the app allows a negative balance. Confirm that's intended._ | US-MNY-01, 03 | | ☐ |
| TC-MNY-009 | P0 | A · D1 | Record a deposit of ৳999,999,999,999 (12 digits) from A. | "Deposit saved." The amount shows in full, with commas, on Home, in the row and on the Entry screen, with nothing cut off. **DB:** `amount` exactly 999999999999; totals exact. | US-MNY-03 | | ☐ |
| TC-MNY-010 | P0 | A · D2 | Sign in as A on D2 (Pixel, the smaller screen). Open the circle. | The Balance and the summary line fit the screen, with nothing cut off or overlapping. | US-MNY-03; US-UI-01 | | ☐ |
| TC-MNY-011 | P0 | A · D1 | Reverse the ৳999,999,999,999 deposit. | Balance back to "−৳50". **DB:** `totalDeposits` 100; A's `totalContributed` 100, `depositCount` 1. | US-MNY-01, 02 | | ☐ |
| TC-MNY-012 | P0 | A · D1 | Record 15 more entries of mixed kinds and amounts (৳1 to ৳1,000), for A and B, with 3 of them reversed. | **DB:** all three equations hold. Home figures equal the DB. | US-MNY-01, 02 | | ☐ |
| TC-MNY-013 | P0 | A · D1 | Open Activity. Add up each month's totals by hand. | Sum of all months' "+" = "paid in" on Home; sum of "−" = "spent". Reversed entries aren't in any month's total. | US-MNY-01; US-ACT-01 | | ☐ |
| TC-MNY-014 | P0 | A · D1 | Open each member's page. | Each "Paid in" equals that member's row on Members, and the DB `totalContributed`. The Deposits panel lists exactly their deposits that aren't reversed, plus reversed ones marked "Reversed". | US-MNY-02; US-MEM-07 | | ☐ |
| TC-MNY-015 | P0 | A · D1 | Deactivate B. | Circle figures unchanged. B's "paid in" unchanged, now under "No longer active". **DB:** totals unchanged; B's `totalContributed` unchanged. | US-MNY-02; US-MEM-04 | | ☐ |
| TC-MNY-016 | P0 | A · D1 | Reactivate B; then mark B as left. | Totals unchanged at every step. B's history stays under "No longer active". | US-MNY-02; US-MEM-05 | | ☐ |
| TC-MNY-017 | P0 | A · D1 | Add B again (same email). | B is back on the same record: the same FC code, the same "paid in" as before leaving. **DB:** the same member document, `status` ACTIVE. | US-MEM-05; US-MNY-02 | | ☐ |
| TC-MNY-018 | P0 | A · D1, B · D2 | Transfer the admin role to B. B records a ৳10 deposit from themself. | Totals move by exactly ৳10; B's `totalContributed` up by 10. Nothing else changes. Then transfer back to A. | US-MNY-01; US-SET-01 | | ☐ |
| TC-MNY-019 | P0 | A · D1 | Sign out and sign in again as A; open the circle. | The figures are the same as before signing out (downloaded again from the server). | US-MNY-01; US-AUTH-04 | | ☐ |
| TC-MNY-020 | P0 | A · D1 | Create **QA Circle USD** in US dollars and **QA Circle EUR** in euros. Record a deposit of 25 from A in each. | Each circle shows only its own symbol: "$25" and "€25", on Your circles, Home, rows, Entry and Members. No "৳" anywhere in those circles. | US-MNY-03; US-CIR-02 | | ☐ |
| TC-MNY-021 | P0 | Tester | At the end of the whole test run, read every circle in the DB. | The three equations hold for every circle and member. Any mismatch is a Critical bug. | US-MNY-01, 02 | | ☐ |
