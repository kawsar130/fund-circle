# Fund Circle release test plan

- **Version:** 1.0, 2026-12-18
- **Release under test:** the first production release (v1.0.0), built from `main`
- **Status:** draft for the owner's review

## 1. Purpose

This plan checks that Fund Circle is ready for real users. It covers every user story, every role and the edge cases around them, on two real phones with real Google accounts.

No test plan can prove an app has no defects. This one aims for something that can be checked:
- every user story and every role/action pair has a test with an exact checkpoint;
- the riskiest areas get the most tests;
- the release goes ahead only when the exit criteria in section 11 are met.

## 2. Scope

**In scope**
- Every screen, sheet and dialog in the app, for every role (section 6).
- Money integrity: the stored totals after every kind of write, checked in the app and in the database.
- Server-side permissions, as seen from the app and by direct reads from an account that should be refused.
- Offline use, syncing, and writes the server rejects later.
- Account deletion, in the app and on the web page.
- Navigation, lifecycle (rotation, process death), and the session.
- Display and accessibility: dark mode, large fonts, small screens, TalkBack.
- CSV export, including what spreadsheet apps do with the file.
- The Play policy items: the in-app privacy link, the deletion page, and the Data safety answers.
- Installing the release over an older build.
- How easy the app is for a first-time user of any age (section 15).

**Out of scope**
- Load testing and Firebase quotas beyond normal use.
- Tablets, foldables and Chromebooks. The app targets phones.
- Languages other than English. The app ships in English only.
- Re-running the automated suites by hand (section 4 says what they cover).

## 3. Test basis

In order of authority, as AGENTS.md section 8 sets out:

1. The code on `main`. For behaviour and wording, the code decides.
2. AGENTS.md, including the 7 invariants.
3. The UI spec, `docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md`.
4. The API spec, `docs/Fund_Circle_API_Specification_v1.0.md`, and `firestore.rules`.
5. The account deletion spec, `docs/superpowers/specs/2026-12-04-account-deletion-design.md`.
6. The ADRs in `docs/adr/`.
7. The user journeys in `docs/Fund_Circle_User_Flowcharts_v1.0.md`. Parts of these are older than the code. Where a journey and the code differ, the test follows the code, and the difference is logged as a documentation defect.

The user stories in [user-stories.md](user-stories.md) are drawn from all of these. A read of the code before testing produced [review-findings.md](review-findings.md): 42 suspected problems, each linked to the case that will confirm or clear it. [traceability.md](traceability.md) maps each story to its test cases.

## 4. Approach

**Risk-based.** Each test case has a priority:

| Priority | Meaning | Suites |
|---|---|---|
| P0 | A failure loses or corrupts money, leaks private data, or breaks account deletion | Money integrity, permissions, offline and sync, account deletion |
| P1 | A failure blocks a main task or gives a wrong result | Sign-in, circles, members, entries, reversal, lock, Activity, My details, export |
| P2 | A failure is visible but has a workaround | Navigation edge cases, display, accessibility, upgrade, policy wording |

**What is already automated, and not repeated by hand:**
- Domain use cases and validation: `:domain` unit tests.
- ViewModels and screens: Robolectric tests and a screenshot for every screen.
- Server rules: about 170 cases in `firestore-tests/rules.test.mjs`, run against the emulator.
- Architecture and wording rules: `ArchitectureTest`, `WordingTest`, `StringNamesTest`, `PlayDataSafetyTest`.

Manual testing covers what those can't: real devices and accounts, two people at once, real networks, lifecycle, the exported file, accessibility and policy. Where a manual test finds a rules gap, the fix adds a case to the rules suite as well.

**Techniques used:** equivalence classes and boundary values for every input, a state-transition model for member status and circle lock, a role-by-action matrix for permissions, concurrency pairs on two devices, and error guessing from past bugs (#99, #100, #101).

## 5. Environment

| Item | Value |
|---|---|
| Device 1 (D1) | Motorola Edge 50 Fusion, Android 16 |
| Device 2 (D2) | Google Pixel 4a, Android 13 (to confirm when connected) |
| Build | Release build of `main` (R8 on), signed with the same key as the installed app |
| Backend | The live Firebase project `fund-circle-app` (Firestore, Auth, Hosting), with the current `firestore.rules` deployed before testing starts |
| Network | Wi-Fi; mobile data; offline (Wi-Fi and data off); a slow network where noted |
| Tools | `adb` for screenshots, logs and input; the Firestore REST API for reading stored totals; `gcloud`/`firebase` CLIs |

The two phones cover a current Android version and an older one. Android 8 to 12 (the app's minimum is Android 8, API 26) is covered only by a smoke test on an emulator. That is a known risk (section 12).

## 6. Accounts and roles

Three Google accounts, called A, B and C here. The emails are in `docs/qa/accounts.local.md`, which is not committed, because this repo is public.

| Role | Played by |
|---|---|
| Signed out | any device, before sign-in |
| New user with no circles | A, B or C right after a data reset |
| Admin who created the circle | A |
| Active member | B, and C where a second member is needed |
| Admin who received the role by transfer | B, after A transfers it |
| Deactivated member | B or C, after the admin deactivates them |
| Member who left | B or C, after leaving |
| Added but never signed in | C, added before C has ever signed in after a reset |
| User at the five-circle limit | C |
| Outsider to a circle | C |

The owner does every Google sign-in and account switch. The tester (Claude) drives the phones over USB and reads the database.

## 7. Test data and resets

- **Reset:** delete every Firestore document, then confirm each collection is at 0 (`scripts/reset-firestore.sh`, to be added). Sign-in accounts in Firebase Auth stay.
- **When:** before each suite that needs a clean start, as each suite's preconditions say.
- **Phones:** after a reset, sign out on both phones, so neither keeps an old copy (ADR 0010).
- **Amounts:** small whole numbers (৳1 to ৳1,000), except in boundary tests.
- **Names:** test data says it is test data, for example "QA Circle 01" and "QA deposit".

## 8. Test case format

Each suite in `test-cases/` is a checklist table, one row per case, with an ID, priority, role and device, steps, **one checkpoint**, the user story, the review finding it confirms (if any), and a result box. [test-cases/README.md](test-cases/README.md) explains the columns, the shared setups (S0 to S4) and how the tester checks stored values in the database.

- **One checkpoint per case,** stated so anyone can say pass or fail without judgement. Quoted text is the exact text on screen.
- **Database checks:** a checkpoint marked **DB** passes only if the screen and the stored document agree.
- **Evidence:** screenshots and logs go in `docs/qa/evidence/<case ID>/`, which is not committed because it can show emails and identity details. The result names the files.

## 9. Defects

Every problem goes in [bug-log.md](bug-log.md) when it is found, in the format set out there.

**Severity** (the impact):

| Severity | Meaning | Examples |
|---|---|---|
| Critical | Money wrong or lost, private data exposed, data loss, or a crash on a main path | A balance that doesn't match its entries; a member reading another member's National ID |
| High | A main task can't be done, or gives a wrong result, with no workaround | Can't add a member; a reversal that doesn't change the balance |
| Medium | Wrong behaviour with a workaround, or a wrong message | A misleading error; a dialog that loses input on rotation |
| Low | Cosmetic, wording or layout | Truncated text; an inconsistent word |

**Priority** (when to fix): P1 before release, P2 before release if possible, P3 later.

**Lifecycle:** New → Confirmed → Fixed (PR linked) → Verified, or Won't fix / Not a bug with a reason. Testing stops for a Critical or blocking defect until it is fixed.

## 10. Entry criteria

- The current `firestore.rules` and indexes are deployed.
- The release build of `main` is installed on both phones.
- `./scripts/verify.sh` and the rules suite pass on `main`.
- The database is reset, and both phones are signed out.
- The owner has reviewed this plan and the test cases.

## 11. Exit criteria

- Every P0 and P1 case has been run, and passes.
- At least 90% of P2 cases have been run.
- No open Critical or High defects.
- Every Medium defect is fixed or accepted by the owner, in writing in the bug log.
- Every fixed defect is re-tested, and its area's P0 cases are run again.
- The automated suites are green on the build that ships.
- [test-report.md](test-report.md) is written, with a release recommendation.

## 12. Risks

| Risk | Mitigation |
|---|---|
| Android 8 to 12 aren't covered by a real phone | Emulator smoke test on API 26 and API 30 |
| Testing on the live project changes real data | The app isn't released yet, so it has no other users; reset between suites |
| Free-plan quotas (50,000 reads and 20,000 writes a day) | Far above this plan's needs; watch the Firebase console |
| Two-device timing is hard to repeat exactly | Run each concurrency case three times; record timings |
| Docs older than the code | Follow the code; log each difference as a documentation defect |

## 13. Deliverables

| File | Contents |
|---|---|
| `test-plan.md` | This plan |
| `user-stories.md` | The numbered user stories |
| `traceability.md` | Story-to-test map, and the role-by-action matrix |
| `review-findings.md` | Problems suspected from reading the code, each with the case that confirms or clears it |
| `test-cases/*.md` | One checklist file per suite: 367 cases (86 P0, 239 P1, 42 P2) |
| `bug-log.md` | Every defect found |
| `ux-notes.md` | Where the app would confuse or slow down a first-time user, with the smallest fix (section 15) |
| `test-report.md` | Results, open risks, and the release recommendation |

## 14. Order of work

1. The owner reviews these documents.
2. Deploy the current rules; add `scripts/reset-firestore.sh`; install the release build on both phones.
3. Do the first-run walkthrough (section 15).
4. Run the P0 suites, then P1, then P2. Log each defect as it is found.
5. Fix defects in batches, through normal PRs; re-test each fix.
6. Write the test report, with the top UX notes.

## 15. UX review

Alongside the functional tests, the tester notes where the app would confuse or slow down a first-time user of any age. The aim is small fixes that keep the current design; this is not a redesign.

**First-run walkthrough.** Before any test case, the tester signs in on a fresh account with no instructions and does four tasks as a newcomer would: sign in, create a circle, add a member, record a deposit and find the balance. Every point where a newcomer would hesitate is noted. It comes first because after running the test cases the tester knows the app too well to see it fresh.

**On every screen during the test cases,** the same five questions:
1. Is it clear what this screen is for, and what to do next?
2. Are the words everyday words, used the same way everywhere?
3. Can older eyes and fingers manage it: text size, contrast, button size?
4. After an action, is it clear what happened, and how to go back?
5. Before anything that can't be undone (reversing, leaving, deleting), is it clear what will happen?

**Three people to picture:** an older first-time smartphone user with large text on; a busy admin entering many deposits; a member who only checks the balance now and then.

**What gets noted.** Only when both are true:
- a real person would hesitate, misread something, or make a mistake;
- the fix fits the current design: a clearer word, a short hint, a label, an order or a size.

No redesigns, no new features, no personal taste. A UX problem that stops a task or risks a wrong amount is also logged as a bug.

**Where:** one line per note in [ux-notes.md](ux-notes.md). At the end of testing, the top notes (about 10) go into [test-report.md](test-report.md), ranked, for the owner to choose from.

**Language:** the app is English-only, and many users in Bangladesh may be more comfortable in Bangla. This is recorded once in `ux-notes.md` as a decision for the owner, not repeated per screen.

**Owner's own check (optional, high value):** one older relative or neighbour tries the four walkthrough tasks while the owner watches without helping. Anything they struggle with goes in `ux-notes.md`.
