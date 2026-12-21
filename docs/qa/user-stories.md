# User stories

The repo has no separate user-story document. These stories are drawn from the code, AGENTS.md, the UI spec, the API spec, the account deletion spec, the ADRs and the user journeys (CUJ-01 to CUJ-08), in that order of authority. Where a journey and the code disagree, the story follows the code.

Each story has an ID that the test cases name in their **Story** column. [traceability.md](traceability.md) lists the cases for every story.

Roles: **admin** (manages the circle), **member** (any active member), **person** (anyone with a Google account).

## Sign-in and session (AUTH)

| ID | Story | Source |
|---|---|---|
| US-AUTH-01 | As a person, I sign in with my Google account, so I can see my circles. | CUJ-01; UI spec 5 |
| US-AUTH-02 | As a person, when I can't sign in (no connection, no Google account, I cancel), I'm told why in plain words and can try again. | UI spec 7 |
| US-AUTH-03 | As a member, the app reopens the circle I last used, unless I've left it or lost access. | CUJ-01; #100 |
| US-AUTH-04 | As a person, I sign out, and nothing of my circles stays on the phone; I'm warned first if changes are still waiting to sync. | ADR 0010 |
| US-AUTH-05 | As a person who shares a phone, switching Google accounts never shows me the previous account's screens or data. | #99, ADR 0010 |

## Circles (CIR)

| ID | Story | Source |
|---|---|---|
| US-CIR-01 | As a person, I create a circle with a name, a currency and an optional purpose, and become its admin. | CUJ-02 |
| US-CIR-02 | As an admin, the circle's currency never changes once the circle exists. | Invariant 1 |
| US-CIR-03 | As a person, I can be in at most five circles, counting ones I created and ones I was added to. | CUJ-02, CUJ-03 |
| US-CIR-04 | As a person, Your circles lists my circles with their balance, member count, and whether I manage them or they're locked. | UI spec 5 |

## Members (MEM)

| ID | Story | Source |
|---|---|---|
| US-MEM-01 | As an admin, I add a person by their Google email, name and phone, and they're a member straight away. | CUJ-03 |
| US-MEM-02 | As a person who was added, the circle appears in Your circles the first time I sign in with that Google account. | CUJ-03 |
| US-MEM-03 | As an admin, I can't add someone twice, or add someone who is already in five circles. | CUJ-03 |
| US-MEM-04 | As an admin, I deactivate and reactivate a member; a deactivated member stays in the record but no new deposits can be added for them. | UI spec 5 |
| US-MEM-05 | As an admin, I mark a member as left; if I add them again later they return on their old record with their history. | CUJ-03 |
| US-MEM-06 | As a member, I see the member list, each with what they've paid in, and who has left or been deactivated. | UI spec 5 |
| US-MEM-07 | As a member, I open a member's page and see their deposits. | UI spec 5 |

## Entries (ENT)

| ID | Story | Source |
|---|---|---|
| US-ENT-01 | As an admin, I record a deposit: who paid, the amount, the date, the method, and a note. | CUJ-05 |
| US-ENT-02 | As an admin, I record an expense: the amount, what it was for, the category, the date, the method, and who paid. | CUJ-05 |
| US-ENT-03 | As an admin, wrong input is refused with a message that says what to fix: no decimals, no zero, no future dates, no empty "What for". | CUJ-05; Invariant 1 |
| US-ENT-04 | As a member, I open any entry and see every fact about it, including who recorded it and when. | UI spec 5 |

## Reversal (REV)

| ID | Story | Source |
|---|---|---|
| US-REV-01 | As an admin, I reverse a wrong entry with a reason; it stays visible, struck through, with "Reversed" and the reason, and the balance is corrected. | CUJ-06; Invariant 4 |
| US-REV-02 | As an admin, a reversal can't be undone, and an entry can't be reversed twice. | CUJ-06 |

## Money integrity (MNY)

| ID | Story | Source |
|---|---|---|
| US-MNY-01 | As a member, the balance, "paid in" and "spent" always equal the sum of the entries that aren't reversed. | Invariant 2 |
| US-MNY-02 | As a member, each member's "paid in" always equals the sum of their deposits that aren't reversed. | Invariant 2 |
| US-MNY-03 | As a member, every amount is a whole number in the circle's currency, shown the same way everywhere. | Invariant 1 |

## Lock (LCK)

| ID | Story | Source |
|---|---|---|
| US-LCK-01 | As an admin, I lock the circle so no one can add entries or members, and unlock it later. | UI spec 5; CUJ-08 |
| US-LCK-02 | As a member, I can see that a circle is locked. | UI spec 5 |

## Circle settings (SET)

| ID | Story | Source |
|---|---|---|
| US-SET-01 | As an admin, I hand the admin role to another active member, and become a member. | CUJ-08 |
| US-SET-02 | As a member, I leave a circle; everything I paid in stays in the record. The admin must hand over first. | CUJ-08 |
| US-SET-03 | As a person, I choose light, dark or the system appearance. | UI spec 5 |

## My details (KYC)

| ID | Story | Source |
|---|---|---|
| US-KYC-01 | As a member, I record my National ID and my nominee, and only I and the admin can see them. | CUJ-04 |
| US-KYC-02 | As an admin, I see each member's phone, National ID (masked until I choose to show it) and nominee. | UI spec 5 |

## Home (HOM)

| ID | Story | Source |
|---|---|---|
| US-HOM-01 | As a member, Home shows the balance, what's been paid in and spent, the members, and the latest entries. | UI spec 5; Invariant 2 |
| US-HOM-02 | As a member, Home shows what's new since my last visit. | UI spec 5 |

## Activity (ACT)

| ID | Story | Source |
|---|---|---|
| US-ACT-01 | As a member, I see every entry grouped by month, with each month's money in and out. | UI spec 5 |
| US-ACT-02 | As a member, I search entries and filter them by direction, date, method and category. | UI spec 5 |

## Export (EXP)

| ID | Story | Source |
|---|---|---|
| US-EXP-01 | As a member, I export a monthly summary, the totals by member, all deposits or all expenses as a CSV file, and share it. | CUJ-07; ADR 0001 |
| US-EXP-02 | As a member, the exported file opens correctly in a spreadsheet, whatever text the entries contain. | CUJ-07 |

## Offline and sync (OFF)

| ID | Story | Source |
|---|---|---|
| US-OFF-01 | As a member, I can open my circles without internet and see the saved data, with a quiet line saying I'm offline. | Invariant 5 |
| US-OFF-02 | As an admin, what I record offline shows "Waiting to sync" and syncs by itself later; if the server refuses it, I'm told. | Invariant 5 |
| US-OFF-03 | As two people changing the same circle at once, neither of us corrupts the totals or the member list. | Invariant 2 |

## Security and privacy (SEC)

| ID | Story | Source |
|---|---|---|
| US-SEC-01 | As a member, only the people in a circle can see it, and only its admin can change its money or its members, even by going around the app. | API spec; firestore.rules |
| US-SEC-02 | As a member, my phone number and identity details are seen only by me and the admin. | CUJ-04; privacy policy |

## Account deletion (DEL)

| ID | Story | Source |
|---|---|---|
| US-DEL-01 | As a person, I delete my account in the app; I'm shown what happens to each circle and choose new admins where needed. | Deletion spec |
| US-DEL-02 | As a person, after deletion my sign-in and personal details are gone, and the shared record stays for the other members. | Deletion spec; privacy policy |
| US-DEL-03 | As a person without the app, I can find out how to delete my account on the web. | Play policy |

## Navigation and lifecycle (NAV)

| ID | Story | Source |
|---|---|---|
| US-NAV-01 | As a person, Back always takes me somewhere sensible, and never back into a circle I've left or an account I've signed out of. | UI spec 5; #99 |
| US-NAV-02 | As a person, rotating the phone, switching apps or the phone reclaiming memory never loses what I've typed or leaves me on a wrong screen. | AGENTS.md pitfalls |

## Display and accessibility (UI)

| ID | Story | Source |
|---|---|---|
| US-UI-01 | As a person, the app is readable and usable in light and dark mode, with large text, on a small screen, and with TalkBack. | Invariant 7; UI spec 6 |
| US-UI-02 | As a person, the wording is plain and consistent everywhere. | UI spec 7 |

## Policy and updates (POL)

| ID | Story | Source |
|---|---|---|
| US-POL-01 | As a person, I can open the privacy policy from the app, and the Play listing describes the data the app handles truthfully. | Play policy |
| US-POL-02 | As a person, updating the app keeps me signed in and keeps my settings. | Phase 4 notes |
