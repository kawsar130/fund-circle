# Circle settings (P1)

**Setup:** S2 Two members (A admin, B and C members), B signed in on D2. Circle settings is Home → "More".

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-SET-001 | P1 | A · D1 | Open Circle settings. | Title "Circle settings". Rows: My details, Appearance, Currency (showing Taka, not tappable); then Transfer admin role, Lock circle; then Leave circle (Danger). | US-SET-01 | | ☐ |
| TC-SET-002 | P1 | B · D2 | Open Circle settings as B. | My details, Appearance, Currency, Leave circle only. | US-SET-02; US-SEC-01 | | ☐ |
| TC-SET-003 | P1 | A · D1 | Deactivate C. Tap "Transfer admin role". | The list shows B only (active, not A); C isn't listed. | US-SET-01 | | ☐ |
| TC-SET-004 | P1 | A · D1 | In a circle where A is the only active member, tap "Transfer admin role". | "No one else can take over yet". | US-SET-01 | | ☐ |
| TC-SET-005 | P0 | A · D1, B · D2 | Transfer to B. | "Make QA Member B the admin?" / "You will become a member. Only the admin can add entries and members." → "Make admin" → "QA Member B is now the admin." A's settings lose the admin rows; B's gain them within 5 seconds. **DB:** `adminId` = B's member record ID, `adminEmail` = B; A's `role` MEMBER, B's ADMIN. | US-SET-01 | | ☐ |
| TC-SET-006 | P0 | B · D2 | As the new admin, B: adds a deposit (From starts on B), reverses an entry, adds a member, locks and unlocks. | Each works. Your circles shows "…, you manage it" for B. | US-SET-01 | | ☐ |
| TC-SET-007 | P1 | B · D2, A · D1 | B transfers the admin role back to A. | A is admin again; B is a member. | US-SET-01 | | ☐ |
| TC-SET-008 | P1 | A · D1 | "Transfer admin role" → choose B → Cancel. | Nothing changes. | US-SET-01 | | ☐ |
| TC-SET-009 | P1 | B · D2 | B is admin by transfer. Sign out and in again on a slow network; open Circle settings and tap "Transfer admin role" → A as fast as possible. | The transfer succeeds. Fails on "Could not transfer the admin role. Try again." | US-SET-01 | RF-30 | ☐ |
| TC-SET-010 | P1 | A · D1 | Tap "Leave circle" as admin. | "Transfer the admin role before you leave." No dialog; nothing changes. | US-SET-02 | | ☐ |
| TC-SET-011 | P0 | B · D2, A · D1 | B: "Leave circle" → "Leave this circle?" / "You will no longer be a member. Everything you paid in stays in the record." → "Leave". | B lands on Your circles without QA Circle 01. A sees B under "No longer active" with B's deposits still counted. **DB:** B `status` LEFT, B's email off the circle, `memberCount` −1, `circle_counts/{B}` −1. | US-SET-02 | | ☐ |
| TC-SET-012 | P2 | B · D2 | Cause a leave, transfer or lock to fail (for example, A marks B as left while B's leave dialog is open, then B confirms). | Note the message shown. Expected: it says what happened. Today it's a generic "Could not … Try again." | US-SET-02; US-UI-02 | RF-23 | ☐ |
| TC-SET-013 | P1 | B · D2 | After TC-SET-011, swipe the app away and open it again. | Your circles, not QA Circle 01. | US-AUTH-03 | | ☐ |
| TC-SET-014 | P1 | A · D1 | Appearance → Dark, then Light, then System; change the phone's dark mode while on System. | Each choice applies at once to every screen, without a flash or restart, and stays after the app is swiped away and reopened. | US-SET-03 | | ☐ |
| TC-SET-015 | P2 | A · D1 | Choose Dark; sign out; sign in as B on D1. | Note whether Dark stays (it's a phone setting, not an account one). | US-SET-03 | | ☐ |
| TC-SET-016 | P2 | B · D2 | Leave a circle (as TC-SET-011). | Note that no message confirms the leave; the app just returns to Your circles. | US-SET-02 | RF-38 | ☐ |
| TC-SET-017 | P1 | B · D2 | Lock the circle (A); B leaves it. | B can leave a locked circle. | US-SET-02; US-LCK-01 | | ☐ |
