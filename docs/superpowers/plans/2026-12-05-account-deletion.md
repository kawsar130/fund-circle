# Account Deletion Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let a person delete their Fund Circle account from inside the app, and from a web page, as Google Play requires. It deletes or erases everything personal except what the design keeps and discloses.

**Architecture:** Everything runs on the device under Firestore security rules (free Firebase plan, no server).
- **Rules first:** the rules gain a narrow delete exception, a last-one admin leave, and erase rights over your own member records.
- **Domain:** a pure planner sorts the person's circles into four cases. One use case runs the ordered, resumable steps through a new `AccountRepository`.
- **UI:** a new Delete account screen, reached from the account sheet on Your circles, collects the new admins, signs in again and runs it.
- **Hosting:** Firebase Hosting serves the privacy policy and the deletion page.

**Tech Stack:** Kotlin 2.0.21, Compose BOM 2024.10.01 (Material 3 1.3.1), Hilt, MVI on `BaseViewModel`, Firebase Auth + Firestore (KTX), Credential Manager. JUnit4 + Truth + MockK + Turbine, Robolectric 4.13. Rules tests use `@firebase/rules-unit-testing` on the emulator (`firestore-tests`, `npm run test:emulator`).

**Spec:** [docs/superpowers/specs/2026-12-04-account-deletion-design.md](../specs/2026-12-04-account-deletion-design.md), approved 2026-12-05.

## Global Constraints

- AGENTS.md invariants hold, except the one approved Invariant 4 exception (Task 9 writes it into AGENTS.md):
  - money is `Long`;
  - totals move only by `FieldValue.increment`;
  - paths stay under `/funds/{fundId}`;
  - wording lives in `strings.xml` and goes through `UiText`;
  - colours come from the theme;
  - touch targets are at least 48dp;
  - lazy items use `animateItem()`.
- Spec §6.14: dialogs only for confirmations. Spec §10: quiet loading.
- Deletion runs only online, and every Firestore write in it waits for the server (`await()`), never `awaitSyncOrQueue`.
- Contact address: `kawsarahmed130m+fundcircle@gmail.com`. Pages: `https://fund-circle-app.web.app/privacy` and `https://fund-circle-app.web.app/delete-account`. Email requests are handled within 30 days.
- New Robolectric Compose tests use `@GraphicsMode(GraphicsMode.Mode.NATIVE)` and `@Config(qualifiers = "w411dp-h891dp-xxhdpi")`.
- Rules ship before the app. PR J's rules must be deployed (by the owner) before any app build that writes `hadOtherMembers` talks to the real project.
- **Process:**
  - One branch per PR, each phone-checked and reviewed by a fresh reviewer.
  - Commit messages end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
  - No push, PR, merge or deploy without the owner's word.

## Review Focus

1. **Resume after a failure at every step.** A second run must finish without errors and without double-moving any count. Pinned in Task 5: `resumesAfterAFailureAtEachStep`.
2. **A cancelled Google prompt or no network changes nothing.** Pinned in Task 5: `cancelledSignIn_changesNothing` and `offline_changesNothing`.
3. **A circle shared in the past is never fully deletable.** This holds even when only the admin is left, and for every existing circle (field missing). Pinned in Task 1: `DENY delete of a circle whose hadOtherMembers is missing` and `DENY delete after every other member was marked Left`.
4. **A cleared admin can't come back.** Signing in again with the same email gives no admin rights over a last-one circle. Pinned in Task 2: `DENY admin update by the old admin's email after a last-one leave`.
5. **Erasing your old records can't touch anyone else's,** or write anything but empty values. Pinned in Task 2: `DENY erase of another person's member record` and `DENY erase that sets a non-empty name`.

---

## PR J: rules, index and the circle field (branch `feat/account-deletion-rules`)

### Task 1: `hadOtherMembers` and the only-ever-yours delete exception

**Files:**
- Modify: `firestore.rules`: `validNewFund`, `isAdminGovernance`, the add-member paths, `/funds/{fundId}` `allow delete`, and `allow delete` in `members`, `kyc`, `deposits`, `expenses`, `audit_logs`.
- Modify: `app/src/main/java/com/fundcircle/app/data/dto/FundCircleDto.kt`, `domain/model/FundCircle.kt`, and the fund mapper. Also the create, invite and rejoin writes in `FundRemoteDataSourceImpl.kt` and `MemberRemoteDataSourceImpl.kt`.
- Test: `firestore-tests/rules.test.mjs` (new `describe('account deletion: only-ever-yours circles')`) and the existing data-source tests for create and invite.

**Interfaces:**
- **Produces:**
  - `FundCircle.hadOtherMembers: Boolean`. A missing Firestore field maps to `true`.
  - Circle creation writes `hadOtherMembers = false`.
  - Every write that adds an email to `memberEmails` (invite, rejoin) writes `hadOtherMembers = true` in the same batch.
  - Rules function `isOnlyEverMine(fund)`: `isAdminOf(fund) && fund.memberEmails == [myEmail()] && fund.get('hadOtherMembers', true) == false`.

- [ ] **Step 1: Write the failing rules tests.** In the new `describe`, seed a circle with `memberEmails: ['admin@x.com'], memberCount: 1, hadOtherMembers: false`, with one deposit, one expense, one audit log, the admin's member doc and its `kyc/identity`.
  - `ALLOW admin deletes the deposit, expense, audit log, kyc, member, then the circle with circle_counts -1 in one batch`
  - `DENY delete of a circle whose hadOtherMembers is missing`
  - `DENY delete of a circle whose hadOtherMembers is true`
  - `DENY delete by a non-admin` (seed `memberEmails: ['admin@x.com','member@x.com']` and delete as `member`)
  - `DENY delete while another email is on memberEmails`
  - `DENY delete after every other member was marked Left` (the seed had `hadOtherMembers: true`, now `memberEmails: ['admin@x.com']`)
  - `ALLOW create a circle with hadOtherMembers false`; `DENY create with hadOtherMembers true`
  - `ALLOW invite sets hadOtherMembers true`; `DENY invite that leaves hadOtherMembers false`; `DENY any update setting hadOtherMembers back to false`
- [ ] **Step 2:** Run `cd firestore-tests && npm run test:emulator`. Expected: the new ALLOW tests fail and the existing suite passes.
- [ ] **Step 3: Implement the rules.**
  - `validNewFund` allows the key and requires `d.get('hadOtherMembers', false) == false`.
  - `isAdminGovernance` allows the key. When `memberEmails` grows, it requires `after.get('hadOtherMembers', true) == true`. It refuses any change to `false`.
  - The fund `allow delete` becomes `isOnlyEverMine(resource.data)`.
  - Each subcollection `allow delete` becomes `isOnlyEverMine(get(fundPath(fundId)).data)`.
  - Keep `isCountMove` as it is. It already allows −1 when the circle doesn't exist afterwards.
- [ ] **Step 4:** Run `npm run test:emulator`. Expected: everything passes.
- [ ] **Step 5: Write the failing app tests.**
  - `FundCircleDto` → domain: a missing field gives `hadOtherMembers == true`; `false` stays `false`.
  - Creating a circle writes `hadOtherMembers = false`.
  - Inviting writes `hadOtherMembers = true` on the fund.

  Follow the existing data-source test style.
- [ ] **Step 6:** Implement the field in the DTO, mapper, domain model (default `true`), create, invite and rejoin. Run `./gradlew testDebugUnitTest --tests '*FundCircle*' --tests '*MemberRemoteDataSource*' --tests '*FundRemoteDataSource*'`. Expected: PASS.
- [ ] **Step 7: Commit** ("Circles record whether they ever had another member; only-ever-yours circles can be deleted").

### Task 2: Last-one admin leave, erasing your own records, and deleting your count

**Files:**
- Modify: `firestore.rules`: new `isLastAdminLeave()` on `/funds/{fundId}` update; `isSelfMemberUpdate` lets the last admin go Left; new `isOwnDetailsErase()` on members; new KYC erase; a collection-group `match /{path=**}/members/{memberDocId}`; `circle_counts` `allow delete`.
- Modify: `firestore.indexes.json`: add a `fieldOverrides` entry for collection group `members`, field `email`, ascending, `queryScope: COLLECTION_GROUP`.
- Test: `firestore-tests/rules.test.mjs` (new `describe('account deletion: leaving, erasing, counts')`).

**Interfaces:**
- **Consumes:** `isOnlyEverMine` (Task 1).
- **Produces** these rules, which Task 4 writes against:
  - **Last-one leave.** One batch that:
    - removes only my email from `memberEmails`;
    - sets `isLocked = true`;
    - sets `adminId = ''` and `adminEmail = ''`;
    - sets `memberCount = before - 1` (≥ 0);
    - sets my member doc's `status = 'LEFT'`;
    - moves `circle_counts` by −1.
  - **Erase:** an update of only `name`, `phone` and `updatedAt` on a member doc whose `email == myEmail()`, with `name == ''` and `phone == ''`. It works whether or not I'm still a member.
  - **KYC erase:** an update of `kyc/identity` to `nidNumber == ''`, `nomineeName == ''`, `nomineePhone == ''`, `nomineeRelation == ''` and `verifiedByAdmin == false`, when `get(memberPath).data.email == myEmail()`. Reading that document is allowed under the same condition.
  - **Collection-group read:** of member docs where `resource.data.email == myEmail()`.
  - **`circle_counts/{email}` delete:** when `email == myEmail()` and `resource.data.count == 0`.

- [ ] **Step 1: Write the failing rules tests:**
  - `ALLOW last-one leave: admin alone (plus a deactivated member) removes own email, locks, clears admin, count -1`
  - `DENY last-one leave that keeps adminEmail`; `DENY last-one leave that doesn't lock`; `DENY last-one leave that removes another email`; `DENY last-one leave by a non-admin`
  - `DENY admin update by the old admin's email after a last-one leave` (sign in again as `admin@x.com` with a new uid and try to mark the deactivated member Left)
  - `ALLOW a former member erases name and phone on their own record` (status LEFT, email off the circle)
  - `DENY erase of another person's member record`; `DENY erase that sets a non-empty name`; `DENY erase that also changes status`
  - `ALLOW a former member blanks their own kyc/identity`; `DENY blanking someone else's kyc`
  - `ALLOW collection-group query on members where email == own email`; `DENY that query for another email`
  - `ALLOW delete own circle_counts at 0`; `DENY delete own circle_counts at 1`; `DENY delete someone else's circle_counts`
- [ ] **Step 2:** Run `npm run test:emulator`. Expected: the new ALLOW tests fail.
- [ ] **Step 3: Implement the rules exactly as in Interfaces.**
  - `isSelfMemberUpdate`'s status branch becomes `request.resource.data.status == 'LEFT' && (!isAdminOf(fund) || getAfter(fundPath(fundId)).data.adminEmail == '') && !isMemberOf(getAfter(...))`.
  - Add the index entry.
- [ ] **Step 4:** Run `npm run test:emulator`. Expected: everything passes, the earlier suites included.
- [ ] **Step 5: Commit** ("Rules let a person leave as the last admin, erase their own details anywhere, and delete their empty count").

**PR J phone check:** none (rules only). The owner deploys the rules and the index with `firebase deploy --only firestore`, on their word, after the PR is reviewed.

---

## PR K: domain and data (branch `feat/account-deletion-core`)

### Task 3: The deletion planner

**Files:**
- Create: `domain/model/AccountDeletion.kt`, `domain/usecase/DeletionPlanner.kt`.
- Test: `app/src/test/java/com/fundcircle/app/domain/usecase/DeletionPlannerTest.kt`.

**Interfaces:**
- **Produces:**

```kotlin
enum class DeletionCase { ONLY_YOURS, HAND_OVER, LAST_ONE, LEAVE }

data class CircleInDeletion(
    val circle: FundCircle,
    val case: DeletionCase,
    val self: CircleMember?,             // your member record in this circle
    val candidates: List<CircleMember>,  // ACTIVE members other than you (HAND_OVER only)
    val pendingInvites: List<CircleMember> // PENDING members (LAST_ONE only)
)

object DeletionPlanner {
    fun plan(circles: List<FundCircle>, members: Map<String, List<CircleMember>>, uid: String, email: String): List<CircleInDeletion>
}
```

- **The cases:**
  - Admin means `adminId == uid || adminEmail.equals(email, ignoreCase = true)`.
  - `ONLY_YOURS`: admin, `memberEmails` (lower-cased) equal `[email]`, and `!hadOtherMembers`.
  - `HAND_OVER`: admin, and `candidates` isn't empty.
  - `LAST_ONE`: admin, otherwise.
  - `LEAVE`: not admin.
  - Output keeps the input circle order.

- [ ] **Step 1: Write the failing tests:**
  - `aCircleOnlyEverYours_isOnlyYours`
  - `aCircleYouManageAlone_thatWasShared_isLastOne`
  - `aCircleWithAnActiveMember_isHandOver_withThemAsCandidate`
  - `deactivatedAndInvitedOnly_isLastOne_withTheInvitesToCancel`
  - `aCircleYouDontManage_isLeave`
  - `adminByEmailAfterATransfer_countsAsAdmin`
  - `yourOwnRecord_isNeverACandidate`
- [ ] **Steps 2–4:** Run `--tests '*DeletionPlannerTest'`. It fails first, then passes once implemented.
- [ ] **Step 5: Commit.**

### Task 4: `AccountRepository` and its Firestore implementation

**Files:**
- Create: `domain/repository/AccountRepository.kt`, `data/datasource/remote/AccountRemoteDataSource.kt`, `data/datasource/remote/AccountRemoteDataSourceImpl.kt`, `data/repository/AccountRepositoryImpl.kt`.
- Modify: `core/di/AuthModule.kt` (bind both).
- Modify: `domain/model/FundCircleError.kt` (add `Authorization.RecentSignInRequired` and `Network.Offline`).
- Test: `AccountRepositoryImplTest.kt` (mapping and errors, with the data source mocked).

**Interfaces:**
- **Produces:**

```kotlin
data class MemberRecordRef(val fundId: String, val memberDocId: String)

interface AccountRepository {
    suspend fun reauthenticate(idToken: String): Result<Unit>
    suspend fun deleteOnlyYoursCircle(fundId: String, email: String): Result<Unit>
    suspend fun eraseMyDetails(record: MemberRecordRef): Result<Unit>
    suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int): Result<Unit>
    suspend fun findMyMemberRecords(email: String): Result<List<MemberRecordRef>>
    suspend fun deleteProfile(uid: String): Result<Unit>
    suspend fun deleteCircleCount(email: String): Result<Unit>
    suspend fun deleteSignInAccount(): Result<Unit>
}
```

- **How each method works** (all writes `await()` the server):
  - **`deleteOnlyYoursCircle`:**
    - First delete `deposits`, `expenses`, `audit_logs`, each member's `kyc/identity`, and the `members` docs, in batches of at most 500.
    - Then delete the fund with `CircleCounts.move(..., change = -1)` in one batch.
    - If the fund is already gone, return success.
  - **`eraseMyDetails`:** update `name = ""`, `phone = ""` and `updatedAt`. If `kyc/identity` exists, set the four fields to `""` and `verifiedByAdmin = false`.
  - **`leaveAsLastAdmin`:** writes the Task 2 batch exactly.
  - **`findMyMemberRecords`:** `collectionGroup("members").whereEqualTo("email", email.lowercase())`. The `fundId` comes from `ref.parent.parent.id`.
  - **`deleteProfile`:** deletes `users/{uid}/invitations/*`, then `users/{uid}`.
  - **`deleteSignInAccount`:** `FirebaseAuth.currentUser?.delete()`. Map `FirebaseAuthRecentLoginException` to `RecentSignInRequired`. No user means success.
  - **`reauthenticate`:** `currentUser.reauthenticate(GoogleAuthProvider.getCredential(idToken, null))`.

- [ ] **Step 1: Write the failing tests:**
  - `deleteSignInAccount_mapsRecentLogin_toRecentSignInRequired`
  - `deleteSignInAccount_withNoUser_succeeds`
  - `findMyMemberRecords_lowercasesTheEmail`
  - `eachMethod_wrapsFailures_inResult`
- [ ] **Steps 2–4:** Run `--tests '*AccountRepositoryImplTest'`. It fails first, then passes. Run the whole suite to check the Hilt bindings compile.
- [ ] **Step 5: Commit.**

### Task 5: `LoadDeletionPlanUseCase` and `DeleteAccountUseCase`

**Files:**
- Create: `domain/usecase/LoadDeletionPlanUseCase.kt`, `domain/usecase/DeleteAccountUseCase.kt`.
- Test: `DeleteAccountUseCaseTest.kt`, `LoadDeletionPlanUseCaseTest.kt`.

**Interfaces:**
- **Consumes:**
  - `DeletionPlanner.plan` (Task 3) and `AccountRepository` (Task 4);
  - `FundRepository.observeUserCircles()` and `MemberRepository.observeMembers(fundId)`, using `.first()`;
  - `TransferAdminOwnershipUseCase`, `ToggleMemberStatusUseCase` (to cancel invites, `PENDING → LEFT`) and `LeaveCircleUseCase`;
  - `AuthRepository.userSession` (uid and email), `AuthRepository.signOut()`, and `NetworkMonitor.isOnline`.
- **Produces:**

```kotlin
class LoadDeletionPlanUseCase { suspend operator fun invoke(): Result<List<CircleInDeletion>> }

class DeleteAccountUseCase {
    /** [newAdmins]: fundId -> the chosen ACTIVE member, for every HAND_OVER circle. */
    suspend operator fun invoke(idToken: String, newAdmins: Map<String, CircleMember>): Result<Unit>
}
```

- **Order** (spec "Order of work"; every run starts from fresh state, so it resumes):
  1. Offline → `Result.failure(FundCircleError.Network.Offline)` (added in Task 4), with nothing changed.
  2. `reauthenticate(idToken)`. On failure, return with nothing changed.
  3. Load the plan.
  4. Every `HAND_OVER` circle without a chosen admin → `failure(IllegalStateException)` before any write.
  5. Handle each circle by its case:
     - `HAND_OVER`: transfer, then erase, then leave.
     - `ONLY_YOURS`: `deleteOnlyYoursCircle`.
     - `LAST_ONE`: cancel each pending invite, erase, then `leaveAsLastAdmin`.
     - `LEAVE`: erase, then leave.
  6. `findMyMemberRecords`, then `eraseMyDetails` on each.
  7. `deleteProfile`, then `deleteCircleCount`.
  8. `deleteSignInAccount`.
  9. `authRepository.signOut()`.

  Stop at the first failure and return it.

- [ ] **Step 1: Write the failing tests** (all fakes and mocks; no Firestore):
  - `steps_runInTheSpecOrder` (verify with `verifyOrder`)
  - `offline_changesNothing`
  - `cancelledSignIn_changesNothing` (`reauthenticate` fails, so no other repository call happens)
  - `aMissingNewAdmin_changesNothing`
  - `lastOne_cancelsPendingInvites_beforeLeaving`
  - `onlyYours_isDeleted_notLeft`
  - `formerCircles_areErased_too`
  - `resumesAfterAFailureAtEachStep`: for each step, fail once, run again with the state the first run left behind, and assert it finishes, with every count moved once.
  - `LoadDeletionPlanUseCase`: `groupsMembersByCircle_andPassesTheSession`.
- [ ] **Steps 2–4:** Run `--tests '*DeleteAccountUseCaseTest' --tests '*LoadDeletionPlanUseCaseTest'`. They fail first, then pass.
- [ ] **Step 5: Commit.**

**PR K phone check:** none on screen. A debug-only run of `DeleteAccountUseCase` on a throwaway account belongs to PR L.

---

## PR L: the Delete account screen (branch `feat/account-deletion-ui`)

### Task 6: `DeleteAccountViewModel` and its screen

**Files:**
- Create: `presentation/screens/account/DeleteAccountContract.kt`, `DeleteAccountViewModel.kt`, `DeleteAccountScreen.kt`.
- Modify: `res/values/strings.xml`.
- Test: `DeleteAccountViewModelTest.kt`, `DeleteAccountScreenTest.kt`.

**Interfaces:**
- **Consumes:** `LoadDeletionPlanUseCase`, `DeleteAccountUseCase`, `NetworkMonitor`.
- **Produces:**
  - **State:** `DeleteAccountUiState(isLoading, circles: List<CircleInDeletion>, chosenAdmins: Map<String, CircleMember>, pickingFor: String?, showConfirm, isDeleting, error: UiText?, isOffline)`, with `canDelete = !isOffline && !isDeleting && every HAND_OVER circle has a chosen admin`.
  - **Actions:** `PickAdmin(fundId)`, `AdminChosen(member)`, `DismissPicker`, `DeleteClicked`, `DismissConfirm`, `ConfirmClicked`, `SignedIn(idToken)`, `SignInCancelled`, `Back`.
  - **Effects:** `RequestSignIn` (the screen gets a Google ID token with `GoogleAuthClient.getGoogleIdToken(context)` and replies `SignedIn` or `SignInCancelled`), `AccountDeleted`, `NavigateBack`.
- **Strings** (meaning fixed by the spec; English as written here):
  - `delete_account_title` "Delete your account"
  - `delete_account_body` "This deletes your sign-in and your details. It can't be undone."
  - `delete_account_new_admins` "Choose a new admin"
  - `delete_account_choose` "Choose"
  - `delete_account_circles` "What happens to your circles"
  - `delete_account_case_only_yours` "Deleted, with all its entries."
  - `delete_account_case_hand_over` "%1$s becomes admin. You leave."
  - `delete_account_case_hand_over_unchosen` "Choose who becomes admin. You leave."
  - `delete_account_case_last_one` "Locked and kept as the record of its members. You leave."
  - `delete_account_case_leave` "You leave."
  - `delete_account_note` "Your details are also removed from circles you left before. Entries you were part of in shared circles stay, with your name, as the other members' record."
  - `delete_account_button` "Delete account"
  - `delete_account_confirm_title` "Delete your account?"
  - `delete_account_confirm_body` "This can't be undone."
  - `delete_account_confirm_action` "Delete"
  - `delete_account_failed` "Couldn't finish deleting your account. Try again."
  - `delete_account_done` "Your account was deleted."
  - `hub_delete_account` "Delete account"

- [ ] **Step 1: Write the failing tests.**
  - **View model:**
    - `button_isOff_untilEveryNewAdminIsChosen`
    - `button_isOff_offline`
    - `confirm_requestsSignIn_thenRunsDeletion_withTheChosenAdmins`
    - `signInCancelled_runsNothing`
    - `aFailure_saysTryAgain_andDeleteRunsAgain`
    - `success_sendsAccountDeleted`
  - **Screen:**
    - `eachCase_readsItsLine`
    - `newAdminRow_opensTheMemberChoices`
    - `confirmDialog_namesItCantBeUndone`
    - `deleteButton_isDanger_andAtLeast48dp`
    - `failure_showsTheTryAgainLine`
- [ ] **Steps 2–4:** Run `--tests '*DeleteAccountViewModelTest' --tests '*DeleteAccountScreenTest'`. They fail first, then pass.
  - Rows use `Panel` and `FieldRow`; the picker is the existing `ChoiceSheet`; the button is the Danger `PrimaryButton` style; the dialog is `ConfirmDialog`.
  - While deleting, show quiet progress (spec §10) and block Back.
- [ ] **Step 5: Commit.**

### Task 7: Entry from the account sheet, restart and the Sign in message

**Files:**
- Modify: `presentation/screens/hub/CircleHubScreen.kt`, `CircleHubContract.kt`, `CircleHubViewModel.kt`. Add a "Delete account" row under Sign out, in danger style, with action `DeleteAccountClicked` and effect `NavigateToDeleteAccount`.
- Modify: `presentation/navigation/ScreenRoute.kt` (`@Serializable data object DeleteAccount`) and `FundCircleNavHost.kt`.
- Create: `data/datasource/local/LocalDataEraser.kt`: `suspend fun eraseFirestoreCache()`, which runs `terminate()` then `clearPersistence()`.
- Modify: `MainActivity.kt` (read `EXTRA_ACCOUNT_DELETED`) and `presentation/screens/auth/AuthScreen.kt` (new parameter `accountDeleted: Boolean`, which shows `delete_account_done` as a quiet status line).
- Test: `CircleHubScreenTest` (the row and its action), `AuthScreenTest` (the message), and a nav test if one exists for routes.

**Interfaces:**
- **Consumes:** `AccountDeleted` (Task 6).
- **Produces:** the restart. On `AccountDeleted`:
  1. `eraseFirestoreCache()`.
  2. Start `MainActivity` with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` and `EXTRA_ACCOUNT_DELETED = true`.
  3. End the process with `Runtime.getRuntime().exit(0)`, so the terminated Firestore singleton is never reused.

- [ ] **Step 1: Write the failing tests:**
  - `accountSheet_hasDeleteAccount_belowSignOut`
  - `deleteAccount_sendsTheAction`
  - `signIn_afterDeletion_saysYourAccountWasDeleted`
  - `signIn_normally_saysNothingExtra`
- [ ] **Steps 2–4:** Run `--tests '*CircleHubScreenTest' --tests '*AuthScreenTest'`. They fail first, then pass. Then run `./scripts/verify.sh`. Expected: everything passes, with 0 lint errors.
- [ ] **Step 5: Commit.**

**PR L phone check** (after the owner deploys PR J's rules):
1. Create a throwaway Google test account with:
   - a circle only ever its own;
   - a circle shared with `kawsarahmed130`, which it manages (hand over);
   - a circle it manages where the only other person is deactivated;
   - a circle it's a member of;
   - a circle it left earlier, with a National ID saved.
2. Delete the account. Check that:
   - the screen's lines match each case;
   - Google asks to sign in again;
   - the app lands on Sign in with the message.
3. Over the REST API, check:
   - the only-yours circle is gone;
   - the new admin is set;
   - the last-one circle is locked, with empty admin fields;
   - name, phone and KYC are empty everywhere;
   - the profile and count are gone;
   - the Auth user is gone (sign-in creates a fresh account).

---

## PR M: hosting and docs (branch `docs/account-deletion-pages`)

### Task 8: Firebase Hosting pages

**Files:**
- Modify: `firebase.json` (add `"hosting": { "public": "hosting/public", "cleanUrls": true, "ignore": ["**/.*"] }`).
- Create: `hosting/public/privacy.html` and `hosting/public/delete-account.html`. They're plain, readable pages with the same content as the Markdown sources in Task 9, and include a viewport meta tag.
- Test: a check that `firebase.json` parses and both files exist, and that every link in the pages points at the agreed URLs or `mailto:kawsarahmed130m+fundcircle@gmail.com`.

- [ ] **Step 1:** Add a small Node test in `firestore-tests` (`hosting.test.mjs`) asserting the files, their `<title>`s and the mailto address. Run it and watch it fail.
- [ ] **Step 2:** Create the pages and config. Run the test; it passes.
- [ ] **Step 3: Commit.** The owner deploys with `firebase deploy --only hosting` on their word.

### Task 9: Privacy policy, Play guide, runbook and AGENTS.md

**Files:**
- Modify: `docs/playstore/Privacy_Policy.md`:
  - the in-app path (Your circles → your initials → Delete account);
  - what's deleted;
  - what's kept and why;
  - the web page;
  - the contact address;
  - 30 days in place of "48 business hours".
- Modify: `docs/playstore/Play_Store_Listing_and_Policy_Guide.md`:
  - data safety rows for phone number, National ID and nominee details (Personal info → Other) and the ledger (Financial info);
  - which data can be deleted on request;
  - the real deletion URL;
  - a new "App access" section: a test Google account in a circle with entries, and the steps for reviewers;
  - replace the `<your-username>`, `support@yourdomain.com` and `support@fundcircle.app` placeholders.
- Create: `docs/playstore/Account_Deletion_Runbook.md`. It covers:
  - verifying a request (sent from the account's address, confirmed by reply);
  - asking who becomes admin, and 14 days without an answer meaning the circle is locked and kept;
  - the same steps in the Firebase console;
  - what's kept;
  - logging the date handled.
- Modify: `AGENTS.md` Invariant 4. Add the exception sentence from the spec, verbatim.
- Test: `WordingTest` or a doc check isn't needed. Verification is `grep -rn "support@fundcircle.app\|yourdomain\|your-username\|48 business" docs/ hosting/`, which must print nothing.

- [ ] **Step 1:** Edit the docs.
- [ ] **Step 2:** Run the grep. Expected: no output.
- [ ] **Step 3: Commit.**

**Follow-up, outside this plan:** remove the unused `fundcircle.app/invite` App Links claim from `AndroidManifest.xml` (spec, "Related").

## Order and hand-off

J → K → L → M, each merged before the next branch is cut.
- J's rules and index must be deployed before L's phone check.
- M can be built in parallel with K and L, since it shares no files with them.

After the last merge, update main, collect the rulings and deferred minors, and delete this plan's workspace.
