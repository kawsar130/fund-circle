# Account Deletion — Design

**Status:** Approved by the owner on 2026-12-04; built and merged in PRs #47–#50.
**Sits under:** [AGENTS.md](../../../AGENTS.md) (this design amends Invariant 4; see "The Invariant 4 exception") and the redesign spec [2026-11-30-redesign-direction-c-design.md](2026-11-30-redesign-direction-c-design.md) for wording, layout and tokens.

## Why

Fund Circle is going on Google Play. Play requires every app that lets people create an account to let them delete it from inside the app, and to offer a web link for the same request. Deleting has to remove the account and the data tied to it. Freezing or deactivating doesn't count. Data may be kept only for a legitimate reason that is clearly disclosed.

The app has no deletion path today, and the privacy policy already promises one. A Play policy audit (2026-12-04) flagged this as the main finding.

Success means the following:
- **Play review:** the app passes the account-deletion check.
- **The person:** whoever deletes their account leaves nothing personal behind that isn't plainly explained.
- **Other members:** no one loses the financial record they still share with others.

## Goals

- **One place to start it.** A "Delete account" action inside the app, reachable whether or not the person is in any circle.
- **It really deletes:**
  - the Firebase sign-in account;
  - the `/users/{uid}` profile and its invitations;
  - the person's `circle_counts/{email}` record;
  - their name, phone, National ID and nominee details in every circle they have ever been a member of, including circles they left earlier or were removed from;
  - circles that only ever had them in them, entries included.
- **Shared circles keep working.** A circle they manage with other active members gets a new admin, chosen by them in the same flow. Circles they're a member of are left the way "Leave circle" works today.
- **What stays is disclosed:**
  - entries in circles shared with others, which still carry the person's name and email;
  - their member record there, marked Left, with their email and no other details.

  Both are disclosed in the app, the privacy policy and the Play data safety form. They are the other members' financial record (Invariant 4).
- **A web path.** A public page says how to request deletion by email, handled within 30 days, with an owner runbook for carrying it out by hand.
- **Docs match:** the privacy policy, the Play Store guide's data safety answers, and the reviewer access note. The policy and the deletion page are hosted on Firebase Hosting.

## Non-goals

- No server code: the project stays on the free Firebase plan, so everything runs on the device under security rules.
- No grace period, undo or account recovery: deletion is immediate and final.
- No anonymising entries in shared circles. Entries are immutable (Invariant 4).
- No deletion of other people's data.

## Anti-goals (failure even if it "works")

- **An admin can wipe a shared circle's history.** For example, by marking everyone Left and then deleting the circle.
- **A half-finished deletion that can't be retried.** For example, circles left but the sign-in account still there and the flow unreachable, or the sign-in account gone with personal data still in circles.
- **Deleting without a fresh sign-in,** or after a mistaken tap without a confirmation.
- **Freezing passed off as deletion.**
- **The deleted person keeps a way back in.** For example, admin rights over a locked circle that come back when the same Google account signs up again.

## Constraints

- **Rules are the boundary.** Every write runs on the device and must pass Firestore security rules, which the owner deploys. Rule changes ship with emulator tests in `firestore-tests/rules.test.mjs`.
- **Entries can't be deleted or edited** (Invariant 4), except in the narrow exception below.
- **Admins can't leave today.** `isSelfMemberUpdate` and `isSelfLeave` exclude the admin.
- **Who is on a circle's list today:**
  - Invited (PENDING) and deactivated (INACTIVE) members stay on `memberEmails`; only LEFT comes off.
  - Only ACTIVE members are offered in the Transfer admin sheet (`SettingsViewModel`).
- **Firebase wants a recent sign-in** before it deletes an account. Sign-in is Google only, through Credential Manager.
- **App rules apply:**
  - `UiText` and `strings.xml` for all wording.
  - Theme tokens.
  - Touch targets of at least 48dp.
  - Dialogs only for confirmations (spec §6.14).
  - Offline shows the quiet status line.

## Approaches considered

| | Approach | Trade-off |
|---|---|---|
| A | **Block** until every managed circle is handed over | Simple, but someone alone in their own circle can never delete. That's a dead end Play reviewers may reject. |
| B | **Hand over automatically** to the longest-standing member | No dead ends, but someone becomes admin without choosing to. |
| **C (chosen)** | **Mixed:** pick the new admin inside the flow; circles only ever yours are deleted; shared circles keep their record | Clearly compliant, with no dead ends. Needs rule changes and one narrow Invariant 4 exception. |

The owner chose C on 2026-12-04 and approved the Invariant 4 exception for circles that were only ever the person's own.

## The design

### Where it starts

Your circles → the account button (your initials) → the account sheet. "Delete account" sits under Sign out, in the danger colour. This is reachable with no circles. The privacy policy's path changes to match.

### The Delete account screen

A full screen, not a dialog, with this content in order:

1. **Title:** "Delete your account".
2. **One sentence:** "This deletes your sign-in and your details. It can't be undone."
3. **"Choose a new admin"** (only if needed). A panel with one row per circle the person manages that has another ACTIVE member. The row shows the circle's name and opens the existing choice sheet of ACTIVE members. The row then shows the chosen name.
4. **"What happens to your circles"**, a panel with one row per circle the person is currently in, each with one line:
   - **Circles only ever yours:** "Deleted, with all its entries."
   - **Circles you manage with another active member:** "[Name] becomes admin. You leave."
   - **Circles you manage with no active member left:** "Locked and kept as the record of its members. You leave."
   - **Circles you're a member or invitee of:** "You leave."
5. **A note:** "Your details are also removed from circles you left before. Entries you were part of in shared circles stay, with your name, as the other members' record."
6. **A Danger button, "Delete account".** It's off until every needed admin is chosen, and off while offline (with the usual offline line).

The confirmation dialog reads "Delete your account? This can't be undone." with Cancel and Delete. Then Google asks the person to sign in again. Then a quiet progress state shows.

When it's done, the app returns to Sign in and shows "Your account was deleted."

**If a step fails,** the screen stays, says "Couldn't finish deleting your account. Try again.", and Try again resumes. All wording goes through `strings.xml`; the copy here is the intended meaning.

### Circle cases (exact definitions)

These definitions use a new circle field `hadOtherMembers: Boolean`. A new circle sets it `false`, and the first invite sets it `true`. A missing field reads as `true`, so every existing circle counts as shared.

| Case | Test | What deletion does |
|---|---|---|
| **Only ever yours** | You're admin, `memberEmails == [you]`, `hadOtherMembers == false` | Delete every entry, audit log, member record and KYC document, then the circle, and lower your circle count in the same write. |
| **Shared, another active member** | You're admin and at least one other member is ACTIVE | Hand over to the chosen ACTIVE member (existing transfer), then treat as "member". |
| **Shared, no active member left** | You're admin and no other member is ACTIVE (everyone else is Left, invited or deactivated) | Cancel each pending invite (the admin's existing mark-Left path, which also lowers that person's circle count). Erase your details. Then leave the "last one" way: your email comes off, the circle is locked, and `adminId` and `adminEmail` are cleared. Deactivated members stay on the list and keep read-only access to the locked circle, which has no admin. New rule. |
| **Member or invitee** | You're not admin | Erase your details, then leave, as "Leave circle" does today. |
| **Left before** | A member record with your email in a circle you're no longer on | Erase your details there: name, phone, National ID, nominee. |

### Order of work

Each step can be run again safely, so Try again resumes from where it stopped.

1. **Must be online.** Sign in again with Google, before anything changes, so a cancelled prompt changes nothing.
2. **For each shared circle you manage with another active member,** hand over to the chosen member.
3. **For each circle you're still in:**
   - If it's only ever been yours, delete it.
   - If you're admin with no active member left, cancel the pending invites first.
   - Otherwise erase your details: set `name` and `phone` to empty on your member record, and set the National ID and nominee fields to empty on `kyc/identity` if it exists. Then leave (or do the last-one leave).
4. **For circles you left before:** find every member record with your email across all circles (a collection-group query on `members`) and erase your details there in the same way.
5. **Delete your profile:** `/users/{uid}` and its `invitations`.
6. **Delete `circle_counts/{email}`.** By now its count is 0.
7. **Delete the Firebase sign-in account.** If Firebase still asks for a recent sign-in, sign in again once and retry.
8. **Clear everything on the device:**
   - the session, the active circle and the Credential Manager state;
   - Firestore's offline cache, so no circle data stays on the phone.

Steps 2–6 skip work that's already done, for example a circle you've already left, a record already erased, or a document that's already gone.

### Rule and index changes (the owner deploys)

1. **`hadOtherMembers` on circles:**
   - `validNewFund` allows it and requires `false`.
   - Adding a member (`addsOneMember` paths) requires it to be `true` afterwards.
   - It can never go back to `false`.
2. **The Invariant 4 exception.** `delete` is allowed on `/funds/{fundId}` and on its `members`, `kyc`, `deposits`, `expenses` and `audit_logs` documents, only when all of these hold:
   - the requester is the circle's admin;
   - `memberEmails == [requester]`;
   - `hadOtherMembers == false`.

   Children go before the circle, because the rules read the circle. Deleting the circle lowers `circle_counts` in the same batch, which `isCountMove` already allows when the circle no longer exists afterwards.
3. **Last-one admin leave.** The admin may take only their own email off `memberEmails`, when the same write:
   - sets `isLocked = true`;
   - clears `adminId` and `adminEmail` to empty;
   - lowers `memberCount` by one (0 allowed here only).

   Their member record may go to Left in that write.

   Rules can't check other members' statuses, so the app is what ensures no ACTIVE member is left. This is an accepted risk: the worst a misbehaving admin could do is lock their circle and walk away, and an admin can already lock a circle and never unlock it.
4. **Your own member records anywhere.**
   - A collection-group read rule on `members` lets a person read and list member documents whose `email` is their own.
   - An update rule lets them set only `name` and `phone` to empty on those records, whether or not they're still a member.
   - The same rule on `kyc/identity` lets them set only the National ID and nominee fields to empty when the parent member record's `email` is theirs.
   - `firestore.indexes.json` gains the collection-group single-field index on `members.email`.
5. **`circle_counts/{email}` delete,** only by the owner of that email and only when `count == 0`.
6. **Unchanged:**
   - Leaving and the admin's mark-Left already allow the leave and invite-cancel steps.
   - `/users/{uid}` already allows the owner to delete.

### The Invariant 4 exception

AGENTS.md Invariant 4 gains one sentence:

> "Exception: when a person deletes their account, a circle that only ever had them as a member is deleted with its entries; no one else ever saw it."

This is a Level 1 change, approved by the owner on 2026-12-04.

### Web path, hosting and docs

- **Contact address:** `kawsarahmed130m+fundcircle@gmail.com` replaces `support@fundcircle.app` everywhere (the owner has no domain).
- **Hosting:** the privacy policy and the deletion page live on Firebase Hosting in the existing project `fund-circle-app`:
  - `https://fund-circle-app.web.app/privacy`
  - `https://fund-circle-app.web.app/delete-account`

  `firebase.json` gains the hosting config and a public folder. The owner deploys with `firebase deploy --only hosting`.
- **The deletion page** says:
  - what deletion does and what is kept;
  - how to delete in the app;
  - how to request it by email from the account's address, handled within 30 days.
- **Owner runbook** (in the repo, not hosted):
  - Act only on a request sent from the account's own email address, confirmed by a reply from that address.
  - Ask which member becomes admin of each shared circle they manage. With no answer in 14 days, the circle is locked and kept as in the "no active member left" case.
  - Carry out the same steps and the same retention in the Firebase console.
- **Privacy policy:** the new in-app path, what's deleted, what's kept and why, the web path, the contact address, and 30 days in place of "48 business hours".
- **Play Store guide:**
  - Data safety table: add phone number, National ID and nominee details (Personal info → Other), and say which data the person can ask to delete.
  - The real deletion URL and contact address.
  - A new "App access" note: give reviewers a test Google account that's in a circle with entries.

### Tests

- **Rules (emulator):**
  - The exception allows deleting an only-ever-yours circle and its children.
  - It refuses a circle with `hadOtherMembers` true or missing.
  - It refuses a non-admin, or when another email is present.
  - Invites set `hadOtherMembers`.
  - Last-one leave locks the circle, clears the admin, and removes only the requester.
  - Collection-group read and erase work only on your own records, and only to empty values.
  - The `circle_counts` delete works only at 0 and only for its owner.
  - A cleared `adminEmail` gives nobody admin rights.
- **Domain and view model:**
  - Case sorting, including invites and deactivated members.
  - Step order.
  - Resume after a failure at each step.
  - Re-authentication before any write.
  - Offline turns the button off.
- **UI:** the screen's rows and lines for each case; the button off until admins are chosen; the confirmation dialog; touch targets; TalkBack labels.
- **Phone:** delete a throwaway test account that has a circle of each case plus a circle left earlier, then check Firestore by REST.

## Related, separate from this design

- **The invite-link claim.** `AndroidManifest.xml` claims `https://fundcircle.app/invite` links with `autoVerify`. The owner has no such domain, and the app never makes invite links. Recommendation: remove the claim in a small separate change, and add verified links on `fund-circle-app.web.app` only if invite links are ever built.
- **Reviewer access.** Play Console → App access needs a test Google account. This is a Play Console step for the owner; the guide will say what to enter.

## Left to the builder

- Splitting the work into PRs. A sensible split: rules and tests, then the domain and data layer, then the UI, then hosting and docs.
- How to clear Firestore's offline cache safely while the app runs. For example, terminate then `clearPersistence`, then restart the task to Sign in.
- Batch sizes when deleting a circle's entries (500 writes per batch).
- Exact copy, within the meanings above and the wording rules in the redesign spec.
- Whether the account sheet's "Delete account" row and the screen reuse existing components (`LinkRow` danger style, `ChoiceSheet`, `Panel`).
- The hosting pages' look: plain, readable HTML that matches the policy text.
