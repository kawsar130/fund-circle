# Entries (P1)

**Setup:** S1 One circle, A on D1. "New entry" is opened from Home's "Add entry" (or "Add the first entry").

## Deposit (Money in)

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-ENT-001 | P1 | A · D1 | Open New entry. | Title "New entry" with Cancel; "Money in" selected; the amount field focused with the number keyboard; From = A's name; Date "Today"; Method "Cash"; Note empty. | US-ENT-01 | | ☐ |
| TC-ENT-002 | P1 | A · D1 | Amount 100, Save deposit. | "Deposit saved."; Home row "You", "Today, cash", "+৳100". | US-ENT-01 | | ☐ |
| TC-ENT-003 | P1 | A · D1 | Leave the amount empty; Save deposit. | "Enter an amount of 1 or more". Nothing is saved. | US-ENT-03 | | ☐ |
| TC-ENT-004 | P1 | A · D1 | Type 0. | The field stays empty (a leading zero is dropped). | US-ENT-03 | | ☐ |
| TC-ENT-005 | P1 | A · D1 | Type 007. | The field shows 7. | US-ENT-03 | | ☐ |
| TC-ENT-006 | P1 | A · D1 | Type 12 digits, then a 13th. | The 12 digits show with commas (999,999,999,999); the 13th doesn't appear. | US-ENT-03; US-MNY-03 | | ☐ |
| TC-ENT-007 | P1 | A · D1 | Paste each into the amount: "12.50", "1,234.56", "৳5,000", "abc", "5.000". | 12; 1234; 5000; unchanged; 5000 (three digits after a dot are read as a thousands separator). | US-ENT-03 | | ☐ |
| TC-ENT-008 | P1 | A · D1 | Look at the keyboard on the amount field. | It has no decimal point or comma key. | US-ENT-03 | | ☐ |
| TC-ENT-009 | P2 | A · D1 | With a Bangla keyboard, type ১০০. | Nothing appears (Bangla digits are ignored in amounts). Note it; compare with TC-MEM-014. | US-ENT-03 | | ☐ |
| TC-ENT-010 | P1 | A · D1 | S2; deactivate C. Open From. | The list shows A and B (active members), each with their email; C isn't listed. | US-ENT-01; US-MEM-04 | | ☐ |
| TC-ENT-011 | P0 | B · D2 | A transfers the admin role to B. B opens New entry. | From is B, not A (#100). | US-ENT-01; US-SET-01 | | ☐ |
| TC-ENT-012 | P1 | A · D1, B · D2 | Record ৳50 from B. | A's row reads "QA Member B"; on B's phone the same entry reads "You". | US-ENT-01 | | ☐ |
| TC-ENT-013 | P1 | A · D1 | Open Date. | Days after today can't be picked. | US-ENT-03 | | ☐ |
| TC-ENT-014 | P1 | A · D1 | Pick yesterday; save. | The row's date reads "Yesterday". | US-ENT-01 | | ☐ |
| TC-ENT-015 | P1 | A · D1 | Pick 15 March 2020; save. | Saved. Activity shows it under "March 2020"; its row date reads "15 Mar 2020". | US-ENT-01; US-ACT-01 | | ☐ |
| TC-ENT-016 | P1 | A · D1 | Method "Bank transfer", then another with "Mobile banking". | Rows read "Today, bank transfer" and "Today, mobile banking". | US-ENT-01 | | ☐ |
| TC-ENT-017 | P1 | A · D1 | Note: type 250 characters on several lines, then one more. | A counter appears from 20 left; the 251st character doesn't appear; the note saves with its line breaks and shows in full on the Entry screen. | US-ENT-01 | | ☐ |
| TC-ENT-018 | P1 | A · D1 | Save a deposit with no note. | The Entry screen has no Note row. | US-ENT-04 | | ☐ |

## Expense (Money out)

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-ENT-019 | P1 | A · D1 | Type 80 in Money in, switch to "Money out". | The amount stays 80; the rows change to What for, Category, Date, Method, Paid by. | US-ENT-02 | | ☐ |
| TC-ENT-020 | P1 | A · D1 | What for empty; Save expense. | "Write at least 3 characters". | US-ENT-03 | | ☐ |
| TC-ENT-021 | P1 | A · D1 | What for "ab"; then "abc". | "ab": "Write at least 3 characters". "abc": saves. | US-ENT-03 | | ☐ |
| TC-ENT-022 | P1 | A · D1 | What for: 250 characters, then one more. | The 251st doesn't appear; 250 saves. | US-ENT-03 | | ☐ |
| TC-ENT-023 | P1 | A · D1 | Open Category. | 8 choices: Office & administration (default), Travel & transportation, Bank & transaction charges, Legal & documentation, Meetings & events, Utilities & communication, Rent & maintenance, Others. The choice shows on the Entry screen. | US-ENT-02 | | ☐ |
| TC-ENT-024 | P1 | A · D1 | Leave Paid by empty; save. | The row reads "Today, paid by <A's Google name>". | US-ENT-02 | | ☐ |
| TC-ENT-025 | P1 | A · D1 | Paid by: type 100 characters, then one more. | The 101st doesn't appear. | US-ENT-02 | | ☐ |
| TC-ENT-026 | P1 | A · D1 | Save a valid expense of ৳80. | "Expense saved."; the row shows the description and "−৳80". | US-ENT-02 | | ☐ |
| TC-ENT-027 | P1 | A · D1 | Cause an error in Money out (empty What for); switch to Money in. | The error is gone; the values typed are kept. | US-ENT-03 | | ☐ |

## Saving and leaving the sheet

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-ENT-028 | P0 | A · D1 | Tap Save deposit twice quickly. | One deposit (Home and DB). | US-ENT-01; US-MNY-01 | | ☐ |
| TC-ENT-029 | P1 | A · D1 | Fill the form; tap Cancel. Then fill it and swipe the sheet down. | The sheet closes; nothing is saved. | US-ENT-01 | | ☐ |
| TC-ENT-030 | P1 | A · D1 | Open From; press Back. | Back returns to the form, with the typed values; the sheet stays open. | US-NAV-01 | | ☐ |
| TC-ENT-031 | P1 | A · D1 | Fill the form; rotate the phone twice. | The sheet stays open with every value. | US-NAV-02 | | ☐ |
| TC-ENT-032 | P2 | A · D1 | Open New entry again after saving one. | A fresh form: empty amount, From = A, Date today, Method cash. | US-ENT-01 | | ☐ |

## Entry screen

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-ENT-033 | P1 | A · D1 | Open a deposit with a note. | "+৳…" and "Deposit from <name>"; rows From, Date, Method, Note, "Recorded on" ("Today at h:mm"), and "Entry ID" with a copy button. | US-ENT-04 | | ☐ |
| TC-ENT-034 | P1 | A · D1 | Open an expense. | Rows What for, Category, Date, Method, Paid by, "Recorded by" (A's name), "Recorded on", "Entry ID". | US-ENT-04 | | ☐ |
| TC-ENT-035 | P2 | A · D1 and D2 | Copy the Entry ID on each phone; paste it in a text field. | The pasted text is the ID. D1 (Android 16) and D2 (Android 13) show the system's copy confirmation. | US-ENT-04 | | ☐ |
| TC-ENT-036 | P1 | B · D2 | As member B, open any entry. | The same facts; no "Reverse entry". | US-ENT-04; US-SEC-01 | | ☐ |
| TC-ENT-037 | P1 | A · D1 | Save a note and a "What for" containing: quotes, commas, a line break, an emoji, Bangla text, and "=1+1". | Each shows exactly as typed in the row and on the Entry screen. | US-ENT-04 | | ☐ |
| TC-ENT-038 | P1 | A · D2 | An expense with a 250-character "What for" in the list. | The row wraps or ends with "…" without overlapping the amount; the Entry screen shows it in full. | US-ENT-04; US-UI-01 | | ☐ |
| TC-ENT-039 | P2 | A · D1 | Record a deposit at about 23:58; look at it again after midnight. | Before midnight it reads "Today"; after, "Yesterday", without restarting the app. | US-ENT-01 | | ☐ |
| TC-ENT-040 | P1 | Owner · D1 | The owner sets the phone's clock 10 minutes ahead (Settings → Date & time, automatic off). A records a deposit dated today. Then the clock is set back to automatic. | Note the message. Expected: a message that says the phone's clock is wrong, or the save succeeds. Fails on "You do not have permission to access this circle." | US-ENT-03 | RF-10 | ☐ |
| TC-ENT-041 | P2 | Owner · D1 | The owner sets the phone's date one day back. A records a deposit with today's (wrong) date. Reset the clock. | Saved, dated the day before; no error. | US-ENT-01 | | ☐ |
