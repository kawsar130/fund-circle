# Sign-in and session (P1)

**Setup:** S0 Clean, unless a case says otherwise.

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-AUTH-001 | P1 | Signed out · D1 | Open the app. | Sign in shows "Fund Circle", "Keep your group's money in one clear record." and "Continue with Google". No other screen flashes first. | US-AUTH-01 | | ☐ |
| TC-AUTH-002 | P1 | A · D1 | Tap "Continue with Google" and pick A. | The button reads "Signing in…" and is disabled; then Your circles opens with "No circles yet". **DB:** `users/{A uid}` exists with A's email. | US-AUTH-01 | | ☐ |
| TC-AUTH-003 | P1 | Signed out · D1 | Tap "Continue with Google", then cancel the picker. | Back on Sign in, the button enabled, no error message. | US-AUTH-02 | | ☐ |
| TC-AUTH-004 | P1 | Signed out · D1 | Tap "Continue with Google"; while it reads "Signing in…", press Back. | Sign-in is cancelled; the button is enabled again; the app doesn't close. | US-AUTH-02; US-NAV-01 | | ☐ |
| TC-AUTH-005 | P1 | A · D1 | Tap "Continue with Google"; rotate the phone while the picker is open; pick A. | Sign-in completes and Your circles opens. | US-AUTH-01; US-NAV-02 | | ☐ |
| TC-AUTH-006 | P1 | A · D1 | S1. Open QA Circle 01. Swipe the app away; open it again. | It opens straight to QA Circle 01's Home. Back goes to Your circles. | US-AUTH-03 | | ☐ |
| TC-AUTH-007 | P1 | A · D1 | S1. Open QA Circle 01; Back to Your circles; swipe the app away; open it again. | It opens QA Circle 01's Home again (the last circle opened is remembered even after Back). _By design; noted for the owner._ | US-AUTH-03 | | ☐ |
| TC-AUTH-008 | P0 | B · D2 | S1. B opens QA Circle 01, then leaves it. Swipe the app away; open it again. | It opens Your circles, without QA Circle 01, and no "You do not have permission" screen (#100). | US-AUTH-03 | | ☐ |
| TC-AUTH-009 | P0 | B · D2 | S1. B opens QA Circle 01; swipe the app away. A marks B as left. B opens the app; then swipes it away and opens it again. | First open: "Could not load this circle" with "You do not have permission to access this circle."; Back goes to Your circles. Second open: Your circles directly. | US-AUTH-03 | | ☐ |
| TC-AUTH-010 | P1 | A · D1 | Your circles → avatar → Sign out → Cancel. | Still signed in; nothing changes. The dialog read "Sign out?" and "Your circles saved on this phone are removed, and you will need to sign in with Google again to open them." | US-AUTH-04 | | ☐ |
| TC-AUTH-011 | P0 | A · D1 | Sign out → Sign out. | The app restarts on Sign in. Back on Sign in closes the app; no earlier screen of A's appears. | US-AUTH-04; US-NAV-01 | | ☐ |
| TC-AUTH-012 | P0 | A · D1 | Offline, record a deposit; sign out. | "Sign out before your changes sync?" with "Some of your changes are still waiting to sync, so connect to the internet first or they will be lost." Cancel keeps A signed in with the entry waiting. "Sign out anyway" signs out; the entry never reaches the DB. | US-AUTH-04; US-OFF-02 | | ☐ |
| TC-AUTH-013 | P1 | A · D1 | Online, with nothing pending, sign out. | No unsynced warning; signed out within about 3 seconds. | US-AUTH-04 | | ☐ |
| TC-AUTH-014 | P0 | A, then B · D1 | S3. A signs out on D1; B signs in on D1. | B sees only B's view: B's own deposit as "You", no admin actions, and never any screen A had open. Back from Your circles closes the app (#99). | US-AUTH-05 | | ☐ |
| TC-AUTH-015 | P1 | A · D1 | Open the app from the launcher 3 times, from recent apps twice, and with `adb shell am start` once. | `adb shell dumpsys activity activities` shows one MainActivity, in one task. | US-AUTH-05 | | ☐ |
| TC-AUTH-016 | P2 | A · D1, debug build | With the debug build, open a circle, sign out, and list the app's shared preferences (`run-as … ls shared_prefs` and read the files). | Note what of A remains: theme setting (expected) and "last visit" marks keyed by A's ID and the circle's ID. | US-AUTH-04 | RF-42 | ☐ |
| TC-AUTH-017 | P1 | A · D1 | Signed in, restart the phone; open the app. | Still signed in; the remembered circle opens. | US-AUTH-01 | | ☐ |
| TC-AUTH-018 | P2 | A · D1 | Signed in, the tester disables A's user in the Firebase console; open the app and use it; then re-enable A. | The app sends A back to Sign in, or shows "Your session ended. Sign in again." It doesn't keep working with stale data. | US-AUTH-02 | | ☐ |
