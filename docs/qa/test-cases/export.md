# Export (P1)

**Setup:** S3 With entries, plus entries in at least two earlier months and one reversed deposit. Exported files are shared to Google Drive (or Files), then opened in **Google Sheets** and, where noted, **Microsoft Excel** on the phone. Evidence: the saved CSV files.

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-EXP-001 | P1 | A · D1, B · D2 | Open Activity on each phone. | The export icon shows for both admin and member; it's disabled while entries are loading. | US-EXP-01 | | ☐ |
| TC-EXP-002 | P1 | A · D1 | Tap export. | Sheet "Export", "What to export": Monthly summary (chosen), Totals by member, Deposits, Expenses; "Period": This month (chosen), Pick a month, All time; "Export CSV". | US-EXP-01 | | ☐ |
| TC-EXP-003 | P1 | A · D1 | Monthly summary, This month → Export CSV. | Android's share sheet titled "Share CSV". The file's header is `Month,Opening Balance,Total Deposits,Total Expenses,Net Change,Closing Balance`; its one row matches this month's totals in Activity. | US-EXP-01 | | ☐ |
| TC-EXP-004 | P1 | A · D1 | Pick a month. | The list runs from the month of the earliest entry to now, newest first; last month is chosen by default. The file is for the chosen month. | US-EXP-01 | | ☐ |
| TC-EXP-005 | P1 | A · D1 | Pick a month; the month before has entries. | Opening Balance = the net of every earlier month; Closing = Opening + Net Change. | US-EXP-01 | | ☐ |
| TC-EXP-006 | P1 | A · D1 | All time. | Opening Balance 0; Closing Balance equals Home's Balance. Month reads "All Time". | US-EXP-01; US-MNY-01 | RF-29 | ☐ |
| TC-EXP-007 | P1 | A · D1 | Look up the file's name in the share sheet or Drive. | `FundCircle_QA_Circle_01_MONTHLY_SUMMARY_<number>.csv`. | US-EXP-01 | | ☐ |
| TC-EXP-008 | P2 | A · D1 | Export last month's summary. Reverse one of last month's deposits today. Export last month again. | Note that last month's figures change, though the reversal happened this month. Record for the owner. | US-EXP-01 | RF-27 | ☐ |
| TC-EXP-009 | P1 | A · D1 | Totals by member. | Header `Member ID,Name,Email,Total Contributed,Deposit Count,Status`; one row per member, including deactivated and left ones (status INACTIVE, LEFT); totals equal Members and the DB. | US-EXP-01; US-MNY-02 | | ☐ |
| TC-EXP-010 | P1 | A · D1 | Deposits. | Header `Deposit ID,Date,Member ID,Member Name,Member Email,Amount,Payment Method,Note,Status,Void Reason`; every deposit, reversed ones with Status REVERSED and their reason; Member ID is the FC code; dates `yyyy-MM-dd`. | US-EXP-01 | | ☐ |
| TC-EXP-011 | P1 | A · D1 | Expenses. | Header `Expense ID,Date,Category,Description,Amount,Payment Method,Paid By,Creator Email,Status,Void Reason`; every expense. | US-EXP-01 | | ☐ |
| TC-EXP-012 | P0 | A · D1 | Before exporting, save notes and reasons containing: a comma; a double quote; a line break; `=1+1`; `+8801700000001`; `-5`; `@SUM(A1)`; ` =1+1` (with a leading space). Export Deposits; open in Google Sheets and in Excel. | Every cell shows its text exactly; nothing is calculated as a formula, and no row is split or shifted. | US-EXP-02; US-SEC-01 | RF-28 | ☐ |
| TC-EXP-013 | P1 | A · D1 | Bangla names, Bangla notes and emoji in the data; open the exports in Sheets and in Excel. | The text shows correctly in both (no garbled characters). | US-EXP-02 | | ☐ |
| TC-EXP-014 | P0 | B · D2 | As member B, export Totals by member. | Note that B's file lists every member's email (and nothing else private: no phones, no National IDs). _Owner decision: may every member see every member's email?_ | US-SEC-02 | RF-03 | ☐ |
| TC-EXP-015 | P2 | A · D1 | Export from the circle named "সমিতি তহবিল 🌟". | Note the file name: today the Bangla name becomes underscores. Record for the owner. | US-EXP-01 | RF-28 | ☐ |
| TC-EXP-016 | P1 | B · D2 | Make the member list fail to load on Activity (go offline on a phone that has never opened this circle's Members), then export Totals by member. | Expected: an error, or the full list. Fails if the file has only the header row. | US-EXP-01 | RF-26 | ☐ |
| TC-EXP-017 | P1 | A · D1 | Offline, export each report. | Each works from the saved data. | US-EXP-01; US-OFF-01 | | ☐ |
| TC-EXP-018 | P2 | A · D1 | Offline, record a deposit; export Deposits. | Note that the deposit waiting to sync is in the file. | US-EXP-01 | | ☐ |
| TC-EXP-019 | P2 | A · D1 | Import a Deposits file into Excel on a computer. | Rows split correctly. Note that lines end with LF, not CRLF. | US-EXP-02 | RF-28 | ☐ |
| TC-EXP-020 | P1 | A · D1 | Export; sign out (see TC-SEC-023 for the file check). | Exported files are gone after sign-out. | US-AUTH-04 | RF-28 | ☐ |
| TC-EXP-021 | P1 | A · D1 | While "Export CSV" is working, press Back and tap outside the sheet. | The sheet stays until the file is ready. | US-EXP-01 | | ☐ |
| TC-EXP-022 | P1 | B · D2 | Lock the circle (A). B exports. | Export works on a locked circle. | US-EXP-01 | | ☐ |
| TC-EXP-023 | P1 | A · D1 | Export Deposits from QA Circle USD. | Amounts are plain whole numbers, with no symbol. | US-EXP-01 | | ☐ |
