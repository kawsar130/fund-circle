# Members (P1)

**Setup:** S1 One circle (A admin on D1, B member on D2), unless a case says otherwise. Add member is reached from Members → "Add member".

## Add member

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-MEM-001 | P1 | A · D1 | Open Members. | A's row reads "You" with "Admin" on the right; B's row "QA Member B", "No deposits yet". | US-MEM-06 | | ☐ |
| TC-MEM-002 | P1 | A · D1 | Add C: name "QA Member C", C's email, phone 01700000002. | The sheet closes; "QA Member C added."; C's row appears. **DB:** new member record (random ID), `memberId` FC-003, `status` ACTIVE, `role` MEMBER, `email` lower-case; circle `memberCount` 3, `memberEmails` includes C; `circle_counts/{C}` 1. | US-MEM-01 | | ☐ |
| TC-MEM-003 | P1 | A · D1 | Name "Q" (1 character). | "Enter a name of 2 to 100 characters". | US-MEM-01 | | ☐ |
| TC-MEM-004 | P1 | A · D1 | Name "QA" (2 characters). | Accepted. | US-MEM-01 | | ☐ |
| TC-MEM-005 | P1 | A · D1 | Name of exactly 100 characters. | Accepted. | US-MEM-01 | | ☐ |
| TC-MEM-006 | P1 | A · D1 | Name of 101 characters. | "Enter a name of 2 to 100 characters". | US-MEM-01 | | ☐ |
| TC-MEM-007 | P2 | A · D1 | Type a 150-character name. | Note whether typing stops at 100, as every other limited field does. | US-MEM-01 | RF-21 | ☐ |
| TC-MEM-008 | P1 | A · D1 | Email empty. | "Enter a Gmail address". | US-MEM-01 | | ☐ |
| TC-MEM-009 | P1 | A · D1 | Email "abc"; "a@b"; "a b@gmail.com"; "@gmail.com". | Each: "Enter a Gmail address". | US-MEM-01 | | ☐ |
| TC-MEM-010 | P2 | A · D1 | Email "qa.extra@example.com". | Accepted (any Google account may use a non-Gmail address). Note that the label and error say "Gmail address". | US-MEM-01; US-UI-02 | RF-20 | ☐ |
| TC-MEM-011 | P1 | A · D1, C · D2 | Add C typed as " Upper.Case@Gmail.COM " with C's real address in mixed case and spaces. C signs in. | **DB:** `email` stored trimmed and lower-case. C sees QA Circle 01 on first sign-in. | US-MEM-01, 02 | | ☐ |
| TC-MEM-012 | P1 | A · D1 | Phone with 10 digits; then try typing a 12th digit. | 10 digits: "Enter an 11-digit phone number". The 12th digit doesn't appear. | US-MEM-01 | | ☐ |
| TC-MEM-013 | P2 | A · D1 | Paste "+880 1700-000002" into Phone. | Note what remains (digits only, cut to 11: "88017000000"). A wrong number is accepted silently; record for the owner. | US-MEM-01 | | ☐ |
| TC-MEM-014 | P1 | A · D1 | With a Bangla keyboard, type the phone in Bangla digits (০১৭০০০০০০০২). | Expected: refused, or converted to 01700000002. Fails if stored as Bangla digits (check DB). | US-MEM-01 | RF-19 | ☐ |
| TC-MEM-015 | P1 | A · D1 | Add B again (already active). | "This Google account is already in the circle." on the email. Nothing changes. | US-MEM-03 | | ☐ |
| TC-MEM-016 | P1 | A · D1 | Add B's email in upper case. | Same message as TC-MEM-015. | US-MEM-03 | | ☐ |
| TC-MEM-017 | P1 | A · D1 | Add A's own email. | Same message. | US-MEM-03 | | ☐ |
| TC-MEM-018 | P1 | A · D1 | Deactivate B; then add B's email. | Same message: a deactivated member can't be added again; reactivate them instead. | US-MEM-03 | | ☐ |
| TC-MEM-019 | P1 | A · D1 | B has a ৳200 deposit. Mark B as left; add B again with name "QA Member B2" and phone 01700000009. | B returns: same FC code, "৳200 paid in", name now "QA Member B2". **DB:** same member document, `status` ACTIVE, B's email back on the circle, `circle_counts/{B}` up by 1. | US-MEM-05 | | ☐ |
| TC-MEM-020 | P1 | A · D1 | S4 (C in 5 circles). Add C to QA Circle 01. | "This Google account is already in five circles." Nothing changes. | US-MEM-03 | | ☐ |
| TC-MEM-021 | P1 | C · D2 | S2 (C added, never signed in). C signs in for the first time. | Your circles lists QA Circle 01, and C can open it. C sees their own row as "You". | US-MEM-02 | | ☐ |
| TC-MEM-022 | P1 | A · D1 | Tap "Add member" twice quickly on a valid form. | One member is added. | US-MEM-01 | | ☐ |

## Member page and status

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-MEM-023 | P1 | A · D1 | S3. Open B's page. | "Joined d MMM yyyy" (today's date); "Paid in ৳200, 1 deposit"; a Deposits panel with the deposit; a "Details" panel (member number FC-002, phone 01700000001, National ID, nominee); actions "Deactivate" and "Mark as left". | US-MEM-07; US-KYC-02 | | ☐ |
| TC-MEM-024 | P1 | A · D1 | Deactivate B (dialog: "Deactivate this member?" / "They stay in the record, but no new deposits can be added for them."). | "Member deactivated."; B moves under "No longer active"; subtitle "Joined …, deactivated". **DB:** `status` INACTIVE, `memberCount` −1, B's email still on the circle, `circle_counts/{B}` unchanged. | US-MEM-04 | | ☐ |
| TC-MEM-025 | P1 | A · D1 | With B deactivated, open New entry → From. | B isn't in the list. | US-MEM-04 | | ☐ |
| TC-MEM-026 | P1 | A · D1 | Reactivate B ("Reactivate this member?" / "New deposits can be added for them again."). | "Member reactivated."; B back in the main list and in From. **DB:** ACTIVE, `memberCount` +1. | US-MEM-04 | | ☐ |
| TC-MEM-027 | P1 | A · D1, B · D2 | Mark B as left ("Mark this member as left?" / "They stay in the record with everything they paid in."). | "Marked as left."; B under "No longer active", subtitle "Joined …, left". QA Circle 01 leaves B's Your circles. **DB:** `status` LEFT, B's email off the circle, `circle_counts/{B}` −1. | US-MEM-05 | | ☐ |
| TC-MEM-028 | P1 | A · D1 | S4 for C. C was in QA Circle 01 and was marked as left. Reactivate C. | "This Google account is already in five circles." C stays left. | US-MEM-03, 05 | | ☐ |
| TC-MEM-029 | P1 | A · D1 | Open A's own page. | No actions; a "My details" link instead of the Details panel. | US-MEM-07 | | ☐ |
| TC-MEM-030 | P2 | B · D2 | B is deactivated. B opens the app. | Note what B sees: the circle still listed and readable, with no notice that B is deactivated. Record for the owner. | US-MEM-04 | RF-24 | ☐ |
| TC-MEM-031 | P1 | B · D2 | As member B, open Members and A's page. | No "Add member"; A's page has no Details panel and no actions. | US-SEC-02; US-MEM-06 | | ☐ |
| TC-MEM-032 | P1 | A · D1 | Add 7 more members with example.com emails (9 in all). Search for a name, a phone, an email and "FC-005". | The search icon appears only once there are more than 8 members. Each search finds the right member. A query with no match shows "No matching members" / "Try another name, phone number or email." | US-MEM-06 | | ☐ |
| TC-MEM-033 | P1 | A · D1 | Look at the FC codes of A, B, C and the next member added. | FC-001, FC-002, FC-003, FC-004, in order of adding. | US-MEM-01 | | ☐ |
