# Circles (P1)

**Setup:** S0 Clean, A signed in on D1, unless a case says otherwise.

## New circle

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-CIR-001 | P1 | A · D1 | New circle: name "QA Circle 01", Taka, "What it is for" = "QA test". Create circle. | Home opens titled "QA Circle 01". Back: Your circles lists it as "1 member, you manage it", "৳0". **DB:** circle with `currency` BDT, `memberCount` 1, `memberEmails` [A], A's member record FC-001, ADMIN, ACTIVE; `circle_counts/{A}` 1. | US-CIR-01 | | ☐ |
| TC-CIR-002 | P1 | A · D1 | Name "QA" (2 characters); Create circle. | "Enter a name of 3 to 50 characters" under the name. Nothing is created. | US-CIR-01 | | ☐ |
| TC-CIR-003 | P1 | A · D1 | Name "QA1" (3 characters). | Created. | US-CIR-01 | | ☐ |
| TC-CIR-004 | P1 | A · D1 | Type a 50-character name, then one more character. | The 51st character doesn't appear; a "left" counter shows from 20 left down to "0 left". A 50-character name creates the circle. | US-CIR-01 | | ☐ |
| TC-CIR-005 | P1 | A · D1 | Paste a 60-character name. | Only the first 50 characters stay. | US-CIR-01 | | ☐ |
| TC-CIR-006 | P1 | A · D1 | Name of only spaces; then "  ab  ". | Both: "Enter a name of 3 to 50 characters". | US-CIR-01 | | ☐ |
| TC-CIR-007 | P1 | A · D1 | Name "সমিতি তহবিল 🌟", Taka. | Created; the name shows correctly on Your circles, Home's title, Settings and the Android share sheet title of an export. | US-CIR-01; US-UI-02 | | ☐ |
| TC-CIR-008 | P1 | A · D1 | "What it is for": type 250 characters, then one more; also leave it empty on another circle. | The 251st character doesn't appear; both circles are created. **DB:** the empty one has `description` null. | US-CIR-01 | | ☐ |
| TC-CIR-009 | P1 | A · D1 | New circle in US dollars. Open Circle settings → Currency. | "The currency cannot be changed later." showed under the currency. Settings shows the currency, and tapping it opens nothing. | US-CIR-02 | | ☐ |
| TC-CIR-010 | P1 | A · D1 | Tap "Create circle" twice quickly. | One circle is created (Your circles and DB). | US-CIR-01 | | ☐ |
| TC-CIR-011 | P1 | A · D1 | Fill in the form, then press Back. | Your circles, with no new circle. | US-CIR-01; US-NAV-01 | | ☐ |

## Five-circle limit

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-CIR-012 | P1 | C · D2 | S4 (C has created 5 circles). Look at Your circles. | No "New circle" row; the line "You can be in up to five circles." shows. Note any other wording of the limit met during this suite. | US-CIR-03 | RF-22 | ☐ |
| TC-CIR-013 | P1 | C · D2 | S0. C creates 4 circles; A adds C to QA Circle 01. | C's Your circles lists 5 circles and shows the limit line: joined circles count. | US-CIR-03 | | ☐ |
| TC-CIR-014 | P1 | C · D1 and D2 | S0. C creates 4 circles. Sign in as C on both phones, open New circle on both, and create a circle on each at the same moment. | Only one is created; C ends with exactly 5. The other phone shows "You can be in up to five circles." or "A circle you created wasn't saved." **DB:** `circle_counts/{C}` 5. | US-CIR-03; US-OFF-03 | | ☐ |
| TC-CIR-015 | P1 | C · D2 | S4. C leaves one of the circles they joined (or the admin marks them as left). | "New circle" comes back; C can create a fifth circle again. | US-CIR-03 | | ☐ |

## Your circles

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-CIR-016 | P1 | A · D1 | A manages "Beta" and "alpha"; is a member of "Zeta" and "Gamma". | Order: alpha, Beta, then Gamma, Zeta: managed first, each group by name ignoring case. | US-CIR-04 | | ☐ |
| TC-CIR-017 | P1 | B · D2 | QA Circle 01 is locked. | B's row reads "2 members, locked". | US-CIR-04; US-LCK-02 | | ☐ |
| TC-CIR-018 | P1 | A · D1 | A circle with a balance of −৳50. | The row shows "−৳50". | US-CIR-04 | | ☐ |
| TC-CIR-019 | P1 | C · D2 | C has Your circles open; A adds C to QA Circle 01. | QA Circle 01 appears on C's list within 5 seconds, without C doing anything. | US-CIR-04; US-MEM-02 | | ☐ |
| TC-CIR-020 | P1 | A · D1 | Make Your circles fail to load: sign in, then quickly go offline before the list first loads (or, with the debug build, point it at a blocked network). | Expected: an error with a way to retry. Fails if it says "No circles yet" while A has circles. | US-CIR-04; US-OFF-01 | RF-34 | ☐ |
| TC-CIR-021 | P1 | A · D1 | Your circles with no circles. | "No circles yet" and "Create a circle, or ask a circle's admin to add you.", with a "New circle" button. | US-CIR-04 | | ☐ |
