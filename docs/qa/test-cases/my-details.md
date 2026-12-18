# My details (P1)

**Setup:** S2 Two members; B on D2. My details is in Circle settings, and on your own member page.

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-KYC-001 | P1 | B · D2 | Open My details. | "About you": Name "QA Member B" and Phone "01700000001", both read-only; National ID "Not provided yet". The note "Only you and the admin of this circle can see these details." A "Nominee" panel. "Save" disabled. | US-KYC-01 | | ☐ |
| TC-KYC-002 | P1 | B · D2, A · D1 | National ID 1234567890 (10 digits) → Done; nominee "QA Nominee", Spouse, 01800000001; Save. | The screen closes. Reopened, the National ID shows masked with its last 4 digits, and the nominee rows as saved. On A's phone, B's page shows the same. | US-KYC-01, 02 | | ☐ |
| TC-KYC-003 | P1 | B · D2 | National ID with 9, 11, 12, 14, 16 and 18 digits (the field stops at 17). | Each length other than 10, 13 and 17: "Enter 10, 13 or 17 digits". | US-KYC-01 | | ☐ |
| TC-KYC-004 | P1 | B · D2 | National ID with 13 digits; then 17. | Both save. | US-KYC-01 | | ☐ |
| TC-KYC-005 | P1 | B · D2 | Nominee name "QA" (2); "QAN" (3); 100 characters; 101 characters. | 2 and 101: "Enter a name of 3 to 100 characters". 3 and 100: save. | US-KYC-01 | | ☐ |
| TC-KYC-006 | P2 | B · D2 | Type a 150-character nominee name. | Note whether typing stops at 100. | US-KYC-01 | RF-21 | ☐ |
| TC-KYC-007 | P1 | B · D2 | Nominee phone with 10 digits; try a 12th. | 10: "Enter an 11-digit phone number". The 12th doesn't appear. | US-KYC-01 | | ☐ |
| TC-KYC-008 | P1 | B · D2 | Fill everything but Relationship; Save. | "Choose a relationship". | US-KYC-01 | | ☐ |
| TC-KYC-009 | P1 | B · D2 | With a Bangla keyboard, type the National ID and nominee phone in Bangla digits. | Expected: refused, or converted to 0-9. Fails if stored as Bangla digits (check DB). | US-KYC-01 | RF-19 | ☐ |
| TC-KYC-010 | P1 | B · D2 | Change the nominee name; change it back. | "Save" enables after the change and disables again when it matches what's stored. | US-KYC-01 | | ☐ |
| TC-KYC-011 | P1 | B · D2 | Open the National ID sheet; tap Done with it empty. Then open it, type a number, tap Cancel. | Both: the stored National ID is unchanged. | US-KYC-01 | | ☐ |
| TC-KYC-012 | P2 | B · D2, A · D1 | Save Relationship "Business partner". | Note the stored value (DB) and what A's view of B's page shows. Today it's the English label as typed. | US-KYC-02 | RF-36 | ☐ |
| TC-KYC-013 | P1 | A · D1 | Open B's page → Details. Tap Show on the National ID; then Hide. | Masked by default; Show reveals all digits; Hide masks again. Nominee name, relationship and phone are shown. Rows not provided read "Not provided yet". | US-KYC-02 | | ☐ |
| TC-KYC-014 | P2 | B · D2 | Save a change. | Note that nothing confirms the save; the screen just closes. | US-KYC-01 | RF-35 | ☐ |
| TC-KYC-015 | P2 | B · D2 | Change the nominee name; press Back without saving. | Note that the change is discarded without asking. | US-KYC-01; US-NAV-02 | RF-35 | ☐ |
| TC-KYC-016 | P1 | B · D2 | B is in two circles. Save details in QA Circle 01; open My details in the other. | The other circle's details are empty: details are kept per circle. Note whether that's clear to the user. | US-KYC-01 | | ☐ |
| TC-KYC-017 | P1 | A · D1 | As admin, fill in and save A's own My details. | Saves, as for a member. | US-KYC-01 | | ☐ |
| TC-KYC-018 | P1 | B · D2 | Lock the circle (A); B edits and saves My details. | Saves (the lock doesn't cover personal details). | US-KYC-01; US-LCK-01 | | ☐ |
| TC-KYC-019 | P1 | B · D2 | Enter a National ID and rotate the phone with the sheet open; then rotate on the main screen with unsaved changes. | Nothing typed is lost. | US-NAV-02 | | ☐ |
