# Reversal (P1)

**Setup:** S3 With entries. Money checks for reversals are in [money.md](money.md) (TC-MNY-006, 007, 011).

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-REV-001 | P1 | A · D1 | Open the ৳100 deposit. | A Danger row "Reverse entry" at the bottom. | US-REV-01 | | ☐ |
| TC-REV-002 | P1 | A · D1 | Tap "Reverse entry". | A sheet with Cancel, "Reverse this entry?", "The entry stays in the record, marked as reversed, and the balance is corrected.", the placeholder "Reason, for example entered twice", and a disabled "Reverse entry" button. | US-REV-01 | | ☐ |
| TC-REV-003 | P1 | A · D1 | Type "abcd" (4); then "    a" (spaces and one letter); then "abcde" (5). | The button stays disabled for the first two and is enabled for "abcde". | US-REV-01 | | ☐ |
| TC-REV-004 | P2 | A · D1 | Type 250 characters, then one more. | The 251st doesn't appear. Note that no "left" counter shows here, unlike other limited fields. | US-REV-01; US-UI-02 | | ☐ |
| TC-REV-005 | P1 | A · D1 | Reverse the ৳100 deposit with "Entered twice by mistake". | "Entry reversed."; the Entry screen shows the amount struck through and a "Reversed" panel with Reason, "Reversed by" and "Reversed on" ("Today at h:mm"); "Reverse entry" is gone. **DB:** `isVoid` true, `voidReason` as typed, `voidedBy` A's email. | US-REV-01 | | ☐ |
| TC-REV-006 | P1 | A · D1 | Reverse the ৳50 expense. | As TC-REV-005; the balance rises by ৳50. | US-REV-01 | | ☐ |
| TC-REV-007 | P1 | A · D1 | Look at the reversed entries on Home and in Activity. | Struck through, grey, with "Reversed: <reason>" instead of the date. TalkBack announces them as reversed. | US-REV-01; US-UI-01 | | ☐ |
| TC-REV-008 | P1 | B · D2 | Open the reversed deposit on B's phone. | The same struck amount, reason, "Reversed by" and date; no "Reverse entry". | US-REV-01 | | ☐ |
| TC-REV-009 | P1 | A · D1 | Look for any way to undo a reversal on a reversed entry. | There is none. | US-REV-02 | | ☐ |
| TC-REV-010 | P1 | B · D2, A · D1 | A transfers the admin role to B. B reverses the ৳200 deposit. | Saved. **DB:** `voidedBy` is B's email. | US-REV-01; US-SET-01 | | ☐ |
| TC-REV-011 | P1 | A · D1, A · D2 | D1: open the reverse sheet and type a reason. D2: lock the circle. D1: tap "Reverse entry". | "This circle is locked, so entries cannot be reversed." The sheet stays open with the reason. Nothing changes in the DB. | US-REV-01; US-LCK-01 | | ☐ |
| TC-REV-012 | P1 | A · D1 | Type a reason; tap Cancel. | The sheet closes; the entry isn't reversed. | US-REV-01 | | ☐ |
| TC-REV-013 | P1 | A · D1 | Type a reason; rotate the phone. | The sheet stays open with the reason. | US-NAV-02 | | ☐ |
| TC-REV-014 | P1 | A · D1 | Reverse with a reason containing a line break, an emoji, Bangla text and a comma. | The reason shows exactly as typed on the Entry screen and in rows; the Deposits export quotes it correctly (see TC-EXP-012). | US-REV-01 | | ☐ |
| TC-REV-015 | P1 | B · D2 | B was last on Home before A reverses an entry; B opens Home again. | The reversed entry appears under the "Since …" panel. | US-HOM-02 | | ☐ |
| TC-REV-016 | P1 | A · D1 | While "Reverse entry" is saving, press Back and tap outside the sheet. | The sheet stays until the save ends. | US-NAV-01 | | ☐ |
