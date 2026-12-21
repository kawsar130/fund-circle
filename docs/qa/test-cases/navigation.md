# Navigation and lifecycle (P2)

**Setup:** S3 With entries. Cases that use "Don't keep activities" need the owner to turn it on in Developer options, and off again afterwards.

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-NAV-001 | P1 | A · D1 | From Home, press Back; from Your circles, press Back. | Home → Your circles; Your circles → the app closes. | US-NAV-01 | | ☐ |
| TC-NAV-002 | P1 | A · D1 | Go Home → Activity → Entry; Home → Members → member page; Home → More → My details. Press Back from each. | Each Back returns to the screen before. | US-NAV-01 | | ☐ |
| TC-NAV-003 | P1 | A · D1 | Create a circle; press Back from its Home. | Your circles, not New circle. | US-NAV-01 | | ☐ |
| TC-NAV-004 | P1 | B · D2 | Leave a circle; press Back on Your circles. | The app closes; it never returns to the left circle. | US-NAV-01 | | ☐ |
| TC-NAV-005 | P1 | A · D1 | Sign out; press Back on Sign in. | The app closes; no screen of A's appears. | US-NAV-01; US-AUTH-05 | | ☐ |
| TC-NAV-006 | P2 | A · D1 | Use the back gesture slowly on Home (predictive back). | A preview of Your circles shows during the gesture; letting go there goes back; cancelling stays on Home. | US-NAV-01 | | ☐ |
| TC-NAV-007 | P1 | A · D1 | Rotate on each screen with something in progress: Your circles; Home; Activity with a filter and search; Entry; Members with search; a member page; Circle settings with the lock dialog open; My details with unsaved changes; New circle with typed text; the Export sheet with choices made; Delete account with an admin chosen. | Every screen keeps its state and any open dialog or sheet. | US-NAV-02 | | ☐ |
| TC-NAV-008 | P1 | A · D1 | New entry with every field filled; rotate twice. | Every value is kept. | US-NAV-02 | | ☐ |
| TC-NAV-009 | P1 | A · D1 | Open the "Lock this circle?" dialog; rotate. | The dialog stays open. | US-NAV-02 | | ☐ |
| TC-NAV-010 | P1 | A · D1 | Add member: type a name, email and phone; rotate. | Expected: the values stay. Fails if the form is emptied. | US-NAV-02 | RF-32 | ☐ |
| TC-NAV-011 | P2 | Owner, A · D1 | Turn on "Don't keep activities". Open Home → Activity; switch to another app and back. Repeat from a member page and from New entry. | The app returns to the same screen of the same circle, with no crash. Note what form input is lost. | US-NAV-02 | | ☐ |
| TC-NAV-012 | P2 | A · D1 | Leave the app in the background for 30 minutes (another app in front), then return. | No crash; the data is current (changes made on D2 meanwhile show). | US-NAV-02 | | ☐ |
| TC-NAV-013 | P1 | A · D1 | Pull down the notification shade, or receive a call, while saving a deposit. | The deposit is saved once. | US-NAV-02; US-MNY-01 | | ☐ |
| TC-NAV-014 | P1 | A · D1 | Open the app from the launcher while it's already open on Activity. | Activity is still showing; no second copy of the app (TC-AUTH-015 checks the task). | US-AUTH-05 | | ☐ |
| TC-NAV-015 | P1 | A, B · D1 | Sign out as A and sign in as B quickly. | No screen or figure of A's appears, even briefly. | US-AUTH-05 | | ☐ |
| TC-NAV-016 | P1 | A · D1 | In each sheet (New entry, Export, Add member, Reverse, the National ID sheet): open a sub-page or picker and press Back; then press Back on the main form; then press Back while it saves. | Sub-page → back to the form; form → the sheet closes; while saving → nothing happens. | US-NAV-01 | | ☐ |
