# Home and Activity (P1)

**Setup:** S3 With entries; B on D2.

## Home

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-HOM-001 | P1 | A · D1 | Open QA Circle 01. | Top bar: the circle name, Back, More. "Balance" "৳250"; "৳300 paid in, ৳50 spent". | US-HOM-01 | | ☐ |
| TC-HOM-002 | P1 | A · D1 | Look at the members line; tap it. | "2 members" with B's initials (A's own face left out); tapping opens Members. With 6 members, at most 4 faces show. | US-HOM-01 | | ☐ |
| TC-HOM-003 | P1 | A · D1 | Record 7 entries in a row. | Home lists the 5 latest, newest first, and one "All activity" link at the end. | US-HOM-01 | | ☐ |
| TC-HOM-004 | P1 | B · D2 | First time B opens the circle on D2. | One panel labelled "Recent". | US-HOM-02 | | ☐ |
| TC-HOM-005 | P1 | B · D2, A · D1 | B goes back to Your circles. A records 2 entries. B opens the circle. | A panel "Since earlier today" with those 2 entries, newest change first; the rest under "Earlier"; one "All activity" link. | US-HOM-02 | | ☐ |
| TC-HOM-006 | P1 | B · D2, A · D1 | As TC-HOM-005, but A records 11 entries. | The "Since earlier today" panel shows 10 and the link reads "See all in Activity". | US-HOM-02 | | ☐ |
| TC-HOM-007 | P2 | Owner · D2 | The owner moves D2's date forward 1 day, then 3 days, then 10 days (automatic time off), opening the circle each time after A adds an entry. Reset the clock. | "Since yesterday", then "Since <weekday>", then "Since <d MMM>". | US-HOM-02 | | ☐ |
| TC-HOM-008 | P1 | A · D1, B · D2 | Compare rows on both phones. | A's own deposit reads "You" on D1 and "<A's name>" on D2; expenses show their description with an arrow icon; amounts "+৳" and "−৳" in their colours. | US-HOM-01 | | ☐ |
| TC-HOM-009 | P1 | A · D1, B · D2 | A new circle with no entries, seen by A (admin) and B. | A: "No entries yet", "Record the first deposit or expense.", "Add the first entry". B: "Entries appear here once the admin adds them.", no button. | US-HOM-01 | | ☐ |
| TC-HOM-010 | P1 | A · D1 | Open a circle whose document is gone (delete it directly as the tester, then open it from the remembered launch). | "Could not load this circle" with "The requested circle could not be found."; the next launch opens Your circles. | US-HOM-01; US-AUTH-03 | | ☐ |

## Activity

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-ACT-001 | P1 | A · D1 | Home → "All activity". | Title "Activity"; chips "All", "Money in", "Money out", "Filters"; search and export icons. | US-ACT-01 | | ☐ |
| TC-ACT-002 | P1 | A · D1 | Entries in three months (use past dates). | Groups by month, newest first, labelled like "December 2026", with totals on the right like "+৳300 −৳50"; one side only when the other is 0. | US-ACT-01 | | ☐ |
| TC-ACT-003 | P1 | A · D1 | Reverse one deposit in a month. | That month's "+" total drops by its amount; the row stays, struck through. | US-ACT-01; US-MNY-01 | | ☐ |
| TC-ACT-004 | P1 | A · D1 | "Money in" chip; in a circle with only expenses, too. | Only deposits. With none: "No money in yet" / "Deposits appear here once they are recorded." | US-ACT-02 | | ☐ |
| TC-ACT-005 | P1 | A · D1 | "Money out" chip; with no expenses, too. | Only expenses. With none: "No money out yet" / "Expenses appear here once they are recorded." | US-ACT-02 | | ☐ |
| TC-ACT-006 | P1 | A · D1 | Filters → Method "Cash" → Done. | Only cash entries; the Filters chip shows as on. | US-ACT-02 | | ☐ |
| TC-ACT-007 | P1 | A · D1 | Filters → a category; then the "Money in" chip. | Choosing a category switches to "Money out"; choosing "Money in" clears the category. | US-ACT-02 | | ☐ |
| TC-ACT-008 | P1 | A · D1 | Filters → Date: tap one day → Apply; then a range; then Clear. | One day: only that day's entries, shown as "d MMM yyyy". A range: "d MMM yyyy – d MMM yyyy". Future days can't be picked. Clear: "Any time". | US-ACT-02 | | ☐ |
| TC-ACT-009 | P1 | A · D1 | With a filter and a search on, tap "Clear filters". | Filters and the search text are cleared; the Money in/out chip stays. | US-ACT-02 | | ☐ |
| TC-ACT-010 | P1 | A · D1 | Search "QA Member B". | B's deposits only. | US-ACT-02 | | ☐ |
| TC-ACT-011 | P1 | A · D1 | Search part of B's email. | B's deposits. | US-ACT-02 | | ☐ |
| TC-ACT-012 | P1 | A · D1 | Search a word from a deposit's note. | That deposit. | US-ACT-02 | | ☐ |
| TC-ACT-013 | P1 | A · D1 | Search "bank". | Every entry paid by bank transfer. | US-ACT-02 | | ☐ |
| TC-ACT-014 | P1 | A · D1 | Search "travel". | Expenses in Travel & transportation. | US-ACT-02 | | ☐ |
| TC-ACT-015 | P1 | A · D1 | Search "  STATIONERY  ". | The "Stationery" expense (case and spaces ignored). | US-ACT-02 | | ☐ |
| TC-ACT-016 | P2 | A · D1 | Search "o", then "ou". | Note whether every one of A's own deposits matches (through the word "You"). | US-ACT-02 | RF-37 | ☐ |
| TC-ACT-017 | P1 | A · D1 | Search "zzzz". | "No matching entries" / "Try another search or clear the filters." with "Clear filters". | US-ACT-02 | | ☐ |
| TC-ACT-018 | P2 | A · D1 | Search "100" and "250". | Note that amounts aren't searchable. Record for the owner whether users would expect it. | US-ACT-02 | | ☐ |
| TC-ACT-019 | P1 | A · D1 | Open search; press Back. | Back closes the search first, then a second Back leaves Activity. | US-NAV-01 | | ☐ |
| TC-ACT-020 | P1 | A · D1 | Filter to cash only. | Month totals add up only the cash entries shown. | US-ACT-01 | | ☐ |
| TC-ACT-021 | P1 | A · D1 | Tap any row. | The Entry screen for that entry. | US-ENT-04 | | ☐ |
| TC-ACT-022 | P1 | Tester, A · D2 | **Tester:** add 300 consistent entries (with matching totals) over 24 months to a test circle. Open its Activity on D2 (the slower phone). | Activity shows within 3 seconds; scrolling is smooth; month totals are right (spot-check 3 months against the DB). | US-ACT-01 | RF-40 | ☐ |
