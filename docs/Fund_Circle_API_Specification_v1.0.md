# Fund Circle: Firestore Wire Contract and Data Protocols

What Fund Circle stores in Firestore and how the app writes it: fields, guarding rules, batches, queries, errors and CSV export. There is no server code; [firestore.rules](../firestore.rules) is the only server-side enforcement.

**How to read this**

- The 7 invariants are in [AGENTS.md, section 2](../AGENTS.md#2-the-7-invariants); they are not restated here. UI words versus code words are in the [glossary](../AGENTS.md#3-glossary-ui-words-and-code-words).
- **For shapes, the code is the truth.** If this document disagrees with the Kotlin files or `firestore.rules`, it is stale: fix it in the same PR. It carries the wire contract, protocols and decisions.
- Source paths are relative to `app/src/main/java/com/fundcircle/app/` unless they are links.

---

## 1. Conventions

- **Money:** Firestore integer, Kotlin `Long`, whole units. Every entry `amount` is ≥ 1 (rule `isWholeAmount`); totals start at 0.
- **Currency:** `BDT`, `USD` or `EUR`, set at creation and never changed (rules). An unknown stored value reads as BDT.
- **Timestamps:** every date/time field is an integer of **epoch milliseconds from the device clock**. No Firestore `Timestamp`, no `serverTimestamp()`. Entry dates may not be after now (use case); the rules allow 5 minutes past server time for clock skew.
- **Emails:** trimmed and lower-cased with `normalizedEmail()` (`domain/model/EmailIdentity.kt`) before they go into `memberEmails`, `adminEmail`, a member's `email` or a `/circle_counts` ID. Rules compare with `request.auth.token.email.lower()`.
- **Enums:** `paymentMethod` and `category` store the `wireValue` of `PaymentMethod` and `ExpenseCategory` (for example `"Bank Transfer"`, `"Office & Administration"`); `role` and `status` store the `MemberRole` and `MemberStatus` names. Rules check only `role` and `status`. Unknown values read as Cash, Others, MEMBER and PENDING.

| ID | Meaning |
|---|---|
| `fundId` | UUID v4 = document ID (`FundRepositoryImpl.createCircle`) |
| Member document ID (`userId` field; `memberDocId` in Kotlin) | Creator: Firebase uid. Anyone added: a **random UUID** (`MemberRepositoryImpl.inviteMember`), kept even after they sign in. People are matched by email. |
| `memberId` on a member (`memberCode` in Kotlin) | Display code `FC-001`; creator is `FC-001`, then highest + 1 (`AddMemberUseCase.computeNextMemberCode`) |
| `memberId` on a deposit (`memberDocId` in Kotlin) | The contributor's member **document ID**, not the display code |

The Firestore field names stay as they are; only the DTOs in `data/dto/` use them. Everywhere else the Kotlin names say which ID they hold, and an architecture rule forbids declaring anything called `memberId`.
| `depositId` / `expenseId` | UUID v4 = document ID, made once per tap on save (`NewEntryViewModel`) |
| `adminId` | Creator's uid; after a hand-over, the new admin's member document ID; `""` after the last admin leaves. Rules accept a caller as admin by `uid == adminId` **or** email `== adminEmail`. |

**Idempotency.** An entry's ID is fixed per save and Firestore's offline queue resends the same path. The app never re-submits on its own and ignores a second tap while saving. A repeat create cannot double-count: the fund rules require the entry not to exist before the write.

---

## 2. Auth and session

- **Sign-in** (`GoogleAuthClient.kt`, `AuthRemoteDataSourceImpl.kt`): Credential Manager `GetGoogleIdOption` (not filtered to authorised accounts, auto-select on, server client ID `BuildConfig.WEB_CLIENT_ID`, nonce = SHA-256 of a random UUID), then `signInWithCredential(GoogleAuthProvider.getCredential(token, null))`. Rules use `request.auth.uid` and `request.auth.token.email`; no custom claims.
- **Profile:** after sign-in the app creates or merges `/users/{uid}` (3.8), best effort.
- **Session** (`SessionLocalDataSourceImpl.kt`, [ADR 0006](adr/0006-session-in-datastore-with-keystore-key.md)): uid, email, display name, photo URL, ID token and active circle as JSON in the DataStore file `fc_session.json.enc` (`StoredSession`), encrypted with AES-GCM under an Android Keystore key. Sign-out clears Credential Manager state, signs out of Firebase, then clears the stored session even if the remote step failed, and waits until that is written to disk.
- **Last visit:** plain preferences `fc_app_prefs`, device only.

---

## 3. Wire contract

```
/funds/{fundId}
    /members/{memberDocId}/kyc/identity
    /deposits/{depositId}
    /expenses/{expenseId}
/circle_counts/{email}
/users/{uid}/invitations/{id}    invitations never written
```

All other paths are denied. "Member" in the rules means the caller's email is in the circle's `memberEmails`.

### 3.1 `/funds/{fundId}`

DTO `data/dto/FundCircleDto.kt`, plus `lastTxId` (written inline by `TransactionRemoteDataSourceImpl`).

| Field | Type | Rules |
|---|---|---|
| `fundId`, `currency`, `createdAt` | string, string, int | **Immutable.** `fundId` = document ID |
| `name` | string | Non-empty; 3 to 50 (use case) |
| `description` | string or null | Up to 250 (use case) |
| `adminId`, `adminEmail` | string | See IDs. `adminEmail` must stay in `memberEmails` |
| `memberEmails` | list | Read/write authorization. One email added or removed per write, with the matching `/circle_counts` move |
| `memberCount` | int | Counts `ACTIVE` and `PENDING` members |
| `totalDeposits`, `totalExpenses`, `recordedBalance` | int | 0 at create; move only with an entry or its reversal |
| `isLocked` | bool | When true: no new entries or reversals |
| `hadOtherMembers` | bool or missing | `false` at create; `true` once anyone else is added, never back. Missing reads as `true` |
| `updatedAt` | int | Set on every app write |
| `lastTxId` | string | Names the entry each money write is for |

**Create:** only the 15 DTO keys; caller is admin and sole `memberEmails` entry; `memberCount` 1; totals 0; unlocked; caller's circle count +1 (≤ 5) in the same batch.

**Update:** caller is a member, the immutable fields are unchanged, and exactly one shape matches:

| Shape | Who | May change |
|---|---|---|
| `isTotalsMove('deposits', false)` (record deposit) | member | `totalDeposits`, `recordedBalance` (+a), `updatedAt`, `lastTxId` |
| `isTotalsMove('expenses', false)` (record expense) | admin | `totalExpenses` (+a), `recordedBalance` (−a), `updatedAt`, `lastTxId` |
| `isTotalsMove(…, true)` (reverse deposit or expense) | admin | The same, moved back by the entry's stored amount |
| `isAdminGovernance` | admin | `name`, `description`, `isLocked`, `memberCount`, `memberEmails`, `adminId`, `adminEmail`, `hadOtherMembers`, `updatedAt` |
| `isSelfLeave` | non-admin | own email off `memberEmails`; `memberCount` same or −1 |
| `isLastAdminLeave` | admin, shared circle | own email off, `memberCount` −1, locked, `adminId`/`adminEmail` `""` |

Money shapes need the circle unlocked. One function, `isTotalsMove(fundId, collection, reversing)`, covers all four money shapes: a recorded entry must be new in the same write with `amount` equal to the change, and a reversed entry must turn from active to `isVoid == true` in the same write, with its stored `amount` equal to the change. **Delete:** only by the admin when `memberEmails == [caller]` and `hadOtherMembers == false`, with their count −1 in the same write.

### 3.2 `/funds/{fundId}/members/{memberDocId}`

DTO `CircleMemberDto.kt` (also used for the creator's record, written with `role` ADMIN and code `FC-001`).

| Field | Type | Rules |
|---|---|---|
| `userId`, `memberId`, `email`, `joinedAt` | string, string, string, int | **Immutable.** `userId` = document ID; `email` lower-case |
| `name`, `phone` | string | 2 to 100 / 11 digits when added (use case) |
| `role`, `status` | string | The app no longer creates `PENDING`; old records may hold it |
| `totalContributed`, `depositCount` | int | 0 at create; move only with a deposit or its reversal |
| `lastActiveAt`, `updatedAt` | int | `updatedAt` is allowed by rules but not in the DTOs |

**Create:** those keys only, totals 0. The creator's document (ID = uid, `ADMIN`) comes in the circle's creation batch; others are created by the admin as `MEMBER`, with their email added to `memberEmails` in the same batch.

**Update**, one of: *admin* (`role`, `status`, `lastActiveAt`, `updatedAt`, `name`, `phone`; the admin's own record stays `ACTIVE`; `LEFT` must take the email off `memberEmails` in the same write, any other status must leave it on); *self*, by email (`name`, `phone`, `lastActiveAt`, and `status` only to `LEFT` while leaving); *contribution* (`totalContributed`, `depositCount`, by the deposit named in `lastTxId` whose `memberId` is this document); *erase own details* (`name`, `phone` to `""`, in any circle, even one already left). **Delete:** only-ever-mine circles. A collection-group rule lets anyone read member documents with their own email.

### 3.3 `.../members/{memberDocId}/kyc/identity` ("My details")

DTO `MemberKycDto.kt`; document ID must be `identity`. Fields `userId` (if set, = member document ID), `nidNumber` (10, 13 or 17 digits), `nomineeName` (3 to 100), `nomineePhone` (11 digits), `nomineeRelation`, `verifiedByAdmin` (only the admin may write `true`), `updatedAt`. Lengths are use-case checks. Read and write: the admin or the member themselves, by email; written with `set(merge)`. Screens show the NID masked to its last four digits (`PrivacyMaskUtils.maskNid`, `•••• •••• 1234`).

### 3.4 `/funds/{fundId}/deposits/{depositId}`

DTO `DepositDto.kt`; `isPendingSync` is local only (`@Exclude`).

| Field | Type | Rules |
|---|---|---|
| `depositId`, `fundId` | string | = document ID, = parent circle |
| `memberId`, `memberEmail`, `memberName` | string | Contributor (member document ID, email, name at the time) |
| `amount` | int | ≥ 1 |
| `depositDate` | int | Chosen date, not in the future |
| `paymentMethod`, `note` | string, string or null | Type checked |
| `isVoid` | bool | `false` at create |
| `voidReason`, `voidedAt`, `voidedBy` | null at create | Reason ≥ 5 (rules), 5 to 250 trimmed (use case); `voidedBy` = admin email |
| `createdAt` | int | Device time when saved |

**Create:** a member, circle unlocked, in a batch that names it in `lastTxId` and raises `totalDeposits` and the contributor's `totalContributed` by `amount`. Only the 14 keys in this table are allowed (`depositFieldsValid`); any other key is refused. Each field must have the type in the table: `memberId` is required, and the other text fields, `createdAt` and the void fields may be missing but never of another type. **Update:** only the four void fields, once, to reversed (`validVoidUpdate`: `isVoid` true, `voidReason` a string of 5 or more, `voidedAt` an int, `voidedBy` the caller's email); all else, the amount included, is **immutable after create**. **Delete:** only-ever-mine circles. The rules check the types of `memberEmail`, `memberName`, `paymentMethod` and `note`, not their values.

### 3.5 `/funds/{fundId}/expenses/{expenseId}`

DTO `ExpenseDto.kt`. As deposits, without the member fields, plus `expenseId`, `expenseDate`, `category`, `description` (3 to 250; `ExpenseDto.toDomain` rejects others, so every read leaves them out, as section 5 says), `paidBy` (defaults to the recorder's name), `createdBy` (uid), `creatorEmail`. **Create:** admin only. Only the 15 keys of `ExpenseDto` are allowed (`expenseFieldsValid`), and `category`, `description`, `paymentMethod`, `paidBy`, `createdBy` and `creatorEmail` must be strings if present. The rules do not check the description's length or the category's value. **Update:** the same reversal as a deposit.

### 3.6 `/funds/{fundId}/audit_logs/{logId}`

**Removed.** Nothing ever wrote it, so the rules no longer allow it, and account deletion no longer reads it.

### 3.7 `/circle_counts/{email}`

`CircleCounts.kt`, the five-circle limit, keyed by lower-cased email because people are added before they sign in. `count` (0 to 5) and `lastFundId`. Written as `set({count: increment(±1), lastFundId}, merge)` in the batch that changes that circle's `memberEmails`; the rules accept +1 only if the circle gains the email and −1 only if it loses it. Any signed-in user may read; the owner may delete it at 0.

### 3.8 `/users/{uid}`

Owner-only; rules do not check fields. `userId`, `email`, `displayName`, `photoUrl`, `createdCircleCount` (+1 per circle created; never read), `createdAt`, `lastActiveAt`. `invitations` is never written and is deleted with the account.

---

## 4. Write protocols

### 4.1 Offline behaviour

Most writes end in `awaitSyncOrQueue` (`data/datasource/remote/FirestoreWrites.kt`):

1. Offline per `NetworkMonitor` (500 ms to answer, else assumed online): return `PENDING_SYNC` at once; the cache already has the change.
2. Online: wait up to 4 s. Acknowledged is `SYNCED`, no answer is `PENDING_SYNC`, a rejection is thrown.
3. A `PENDING_SYNC` write the server later rejects is reported to `WriteRejections` (`core/common/WriteRejections.kt`) with its `WriteKind`, so the app can say which change was lost.

Every write in `Fund`, `Member` and `TransactionRemoteDataSourceImpl` uses it; money writes return the `WriteStatus`, and entry listeners use `MetadataChanges.INCLUDE` for "Waiting to sync". Account deletion instead `await()`s the server and reads with `Source.SERVER`.

### 4.2 Record deposit or expense

Use case checks: amount ≥ 1, date not after now, member chosen, expense description 3 to 250, circle not known locked (`CircleLockGuard`; if unreadable in 2 s, the rules decide).

```mermaid
sequenceDiagram
    participant App
    participant Rules as firestore.rules
    App->>Rules: one WriteBatch
    Note over App: 1. set deposits/{id} (createdAt = now)<br/>2. funds/{fundId}: totalDeposits +a, recordedBalance +a, updatedAt, lastTxId = id<br/>3. members/{memberId}: totalContributed +a, depositCount +1
    Note over Rules: fund: entry new, exists after, amount == delta<br/>entry: lastTxId == id, totals rose by amount<br/>member: entry's memberId == this doc, +amount, count +1
    Rules-->>App: all accepted, or none
```

An expense (admin only) skips the member: `totalExpenses +a`, `recordedBalance −a`. **Why `lastTxId`:** the rules cannot tie an increment to an entry by themselves, so each money write names its entry; the fund rule reads it after the write and compares amounts, and the entry rule checks the fund names it. Neither write lands alone.

### 4.3 Reverse entry

Read the entry (server online, cache offline): missing is `ResourceNotFound`, already reversed is `EntryAlreadyReversed`. Use its stored amount. One batch: entry `isVoid = true`, `voidReason`, `voidedBy`, `voidedAt`; fund moved back (deposit: `totalDeposits −a`, `recordedBalance −a`; expense: `totalExpenses −a`, `recordedBalance +a`) with `updatedAt`, `lastTxId`; deposit only: member `totalContributed −a`, `depositCount −1`. A batch, not a transaction, so it works offline; a second reversal is refused by the rules.

### 4.4 Members

- **Add** (`AddMemberUseCase`; an existing non-`LEFT` member is `DuplicateEntry`, a count of 5 `MemberCircleLimitReached`). Batch: new member document (UUID, next `FC-` code, `ACTIVE`); circle `memberCount +1`, `memberEmails` arrayUnion, `hadOtherMembers = true`; count +1. Nothing is sent: the circle appears when the person signs in with that Google account.
- **Add back** someone `LEFT`: their record returns to `ACTIVE`, `memberCount +1`; arrayUnion, `hadOtherMembers` and count +1 only if the email is off the circle.
- **Change status** (admin): `status`, `lastActiveAt`; `memberCount` by `MemberStatus.memberCountChange`; `LEFT` takes the email off (count −1), another status puts it back on if absent (count +1).
- **Leave** (non-admin only): own record `LEFT`; email off `memberEmails`; `memberCount` −1 if counted; count −1. Record and entries stay.
- **Hand over admin** (caller's member document ID must equal `adminId`): circle `adminId` = target's member document ID, `adminEmail` = target email; old admin `role = MEMBER`, new `role = ADMIN`.

### 4.5 Circles

- **Create** (`CreateCircleUseCase`: name 3 to 50, description ≤ 250, fewer than 5 circles): set circle; set creator member (ID = uid, `FC-001`, `ADMIN`); `/users/{uid}` `createdCircleCount +1`; count +1.
- **Lock:** admin sets `isLocked`. Use cases fail early with `CircleLocked`; the rules refuse entries and reversals anyway.

### 4.6 Account deletion

`DeleteAccountUseCase`, `DeletionPlanner`, `AccountRemoteDataSourceImpl`; design in [the account deletion spec](superpowers/specs/2026-12-04-account-deletion-design.md). The Invariant 4 exception. Online only (`Network.Offline`); re-authenticates first; every step waits for the server and skips what is done, so rerunning finishes the job.

| Case | When | Writes |
|---|---|---|
| `LEAVE` | someone else is admin | Leave |
| `ONLY_YOURS` | admin, sole email, `hadOtherMembers` false | Delete deposits, expenses, KYC and member docs (batches ≤ 500), then the circle with count −1 |
| `HAND_OVER` | admin, another `ACTIVE` member | Hand over to the chosen member, then leave |
| `LAST_ONE` | admin of a shared circle, no other `ACTIVE` | `PENDING` members to `LEFT` (off the circle, count −1); then leave with `isLocked = true`, `adminId = adminEmail = ""` |

Then: blank `name`, `phone` and KYC fields on every member record with your email (collection-group query); delete `/users/{uid}` with `invitations`, your `/circle_counts` (must be 0) and the Firebase user; sign out. `FirestoreLocalDataEraser` then removes exported CSVs and the offline cache.

---

## 5. Queries

| Purpose | Data source method | Query |
|---|---|---|
| Your circles | `observeUserCircles` | `funds` where `memberEmails` array-contains email |
| Home recent | `observeRecentDeposits` / `observeRecentExpenses` | order by `depositDate` / `expenseDate` desc, limit n |
| New since last visit | `observeDepositsChangedSince` / `observeExpensesChangedSince` | `createdAt > t` order `createdAt` desc, limit n; same on `voidedAt` |
| Activity, member page, exports | `observeDeposits` / `observeExpenses` | order by date desc, no limit |
| Members | `observeMembers` | whole collection |
| One member | `observeMember` | the member document by ID |
| Account deletion | `AccountRemoteDataSourceImpl` | `funds` array-contains; collection group `members` where `email ==`; whole subcollections to delete (all from the server) |

All are snapshot listeners except account deletion.

**From document to row.** Every entry read, whether a list row (Home recent, new since last visit, Activity, member page) or one entry, goes through the DTO's validating `toDomain()` and then, for a row, the domain `toTransactionItem()` (`domain/model/TransactionItemMapping.kt`). There is no other path. `toDomain()` rejects an amount below 1, an entry with no date, and an expense description outside 3 to 250. `TransactionRepositoryImpl` leaves a rejected document out, so one bad document never breaks a screen, and logs one warning line with the collection, document ID and reason, for example `Left out deposits/dep-1: Deposit amount must be a positive integer >= 1`. The reason never reaches the user.

**Indexes** ([firestore.indexes.json](../firestore.indexes.json)): all of these run on automatic single-field indexes, except the collection-group `members.email` query, served by the `fieldOverrides` entry for `members.email` (it keeps the collection-scope ascending index and adds the collection-group one). The file has no composite indexes. The two it used to have, `deposits (memberId, depositDate desc)` and `expenses (category, expenseDate desc)`, matched no query (member deposits are filtered in memory by `GetMemberDepositsUseCase`, and there is no category query), so they were removed. A query that filters on one field and orders by another needs a composite index added here first.

---

## 6. Repository interfaces

**The Kotlin file is the contract; this table is an index.** Writes return `Result`, money writes `Result<WriteStatus>`; `observe*` return a `Flow` that fails with a `FundCircleError`.

| File | Purpose | Methods |
|---|---|---|
| [AccountRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/AccountRepository.kt) | Account deletion; `MemberRecordRef` | `reauthenticate`, `loadMyCircles`, `loadMembers`, `handOver`, `leaveCircle`, `cancelInvite`, `deleteOnlyYoursCircle`, `eraseMyDetails`, `leaveAsLastAdmin`, `findMyMemberRecords`, `deleteProfile`, `deleteCircleCount`, `deleteSignInAccount` |
| [AuthRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/AuthRepository.kt) | Sign-in, session | `userSession`, `signInWithGoogle`, `signOut`, `getActiveCircleId`, `setActiveCircleId`, `forgetActiveCircle` |
| [FundRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/FundRepository.kt) | Circles | `observeUserCircles`, `observeCircle`, `createCircle`, `toggleCircleLock`, `transferAdminRole` |
| [LastVisitRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/LastVisitRepository.kt) | Last Home visit | `lastVisit`, `markVisited` |
| [LocalDataEraser.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/LocalDataEraser.kt) | Clear local data (sign-out, account deletion) | `hasUnsyncedChanges`, `eraseCachedData` |
| [ReportGenerator.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/ReportGenerator.kt) | Build export text (CSV) | `generateCsv` |
| [MemberRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/MemberRepository.kt) | Members, My details | `observeMembers`, `observeMember`, `getMemberKyc`, `updateMemberKyc`, `rejoinMember`, `getCircleCount`, `inviteMember`, `toggleMemberStatus`, `leaveCircle` |
| [TransactionRepository.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/repository/TransactionRepository.kt) | Entries | `observeRecentTransactions`, `observeEntriesChangedSince`, `observeDeposits`, `observeExpenses`, `observeDeposit`, `observeExpense`, `recordDeposit`, `recordExpense`, `reverseEntry` |

---

## 7. Errors

[FundCircleError.kt](../domain/src/main/kotlin/com/fundcircle/app/domain/model/FundCircleError.kt) is a sealed class extending `Exception`; ViewModels map it to `UiText`.

| Subtype | Raised when |
|---|---|
| `Validation.InvalidAmount`, `FutureDateNotAllowed` | Record or reverse: amount < 1; record: date after now |
| `Validation.InvalidName` | Create circle: name not 3 to 50 |
| `Validation.DescriptionTooShort`, `DescriptionTooLong` | Expense description < 3 or > 250; circle description > 250 |
| `Validation.MemberRequired`, `ReversalReasonRequired` | Deposit without a member, or a hand-over with no target; reverse reason not 5 to 250 |
| `Validation.InvalidNid`, `InvalidNomineeName`, `InvalidNomineeRelation` | My details |
| `Validation.InvalidPhone` | Add member or My details: not 11 digits |
| `Validation.InvalidEmail`, `MemberNameRequired` | Add member |
| `Authorization.AdminPrivilegeRequired` | Reverse with a blank admin email; hand-over by someone who isn't the admin |
| `Authorization.SessionExpired` | No session (create circle, account deletion) or no Firebase user (re-auth) |
| `Authorization.AuthenticationFailed` | Sign-in: `FirebaseAuthException` or other non-network failure, or a blank Google ID token |
| `Authorization.NotAuthorized` | Firestore `PERMISSION_DENIED` |
| `Authorization.RecentSignInRequired`, `WrongAccount` | Deletion: `FirebaseAuthRecentLoginRequiredException`; `ERROR_USER_MISMATCH` |
| `Conflict.EntryAlreadyReversed` | Reverse: already reversed |
| `Conflict.DuplicateEntry` | Firestore `ALREADY_EXISTS`; add member: email already a member |
| `Business.CircleLimitReached`, `MemberCircleLimitReached` | You are in 5 (create circle); the added email is in 5 (add member, change status). The number is `CircleLimits.MAX_CIRCLES` |
| `Business.AdminMustHandOver`, `CannotTransferToSelf` | The admin tries to leave without handing over; a hand-over to yourself |
| `Business.CircleLocked` | Record or reverse in a circle known to be locked |
| `NotFound.ResourceNotFound` | Firestore `NOT_FOUND`; circle or entry missing; opening a blank circle ID |
| `Network.Timeout`, `Offline` | Network exception, `UNAVAILABLE`, `DEADLINE_EXCEEDED`; account deletion started offline |
| `Unexpected(code)` | Any other Firestore code, such as `FAILED_PRECONDITION` (often a missing index); a state the app should never reach, with a code naming it (`leave-blank-member-id`, `deletion-no-own-member-record`, `deletion-no-new-admin`) |
| `Network.OfflineNoCache` | Add member could not read the circle's members or the circle (offline, nothing cached) |
| `NotCircleMember`, `CurrencyLocked`, `CannotDeleteActiveFund` | Never raised (a currency change fails as `PERMISSION_DENIED`) |

Every repository maps Firebase failures with the one `toDomainError()` in `data/repository/DomainErrors.kt` (an architecture test forbids local copies):

| Source error | Fund, Member, Transaction, Account | Auth |
|---|---|---|
| `PERMISSION_DENIED`, `NOT_FOUND` | NotAuthorized, ResourceNotFound | n/a |
| `ALREADY_EXISTS` | DuplicateEntry | n/a |
| `UNAVAILABLE`, `DEADLINE_EXCEEDED`, network | Timeout | Timeout (network) |
| Other Firestore codes | Unexpected(code) | n/a |
| `FirebaseAuthException` | Account: RecentSignInRequired, WrongAccount, else as above | AuthenticationFailed |

Use cases fail only with a `FundCircleError`; `ArchitectureTest.useCasesFailWithAFundCircleError` forbids raw `IllegalStateException`, `IllegalArgumentException`, `checkNotNull`, `requireNotNull` and `error()` in `domain/usecase/`.

---

## 8. CSV export

Built by `data/reports/LedgerCsvGenerator.kt` (behind the domain interface `ReportGenerator`) and saved and shared by `core/files/ReportFileManager.kt`, from data Activity has already loaded; no server call.

- **Format:** UTF-8 with BOM, header row, LF line endings, RFC 4180 quoting. Text starting with `=`, `+`, `-`, `@`, tab or CR gets a `'` prefix and quotes (formula guard). Amounts are whole integers. Dates `yyyy-MM-dd` in the device time zone; entry status `POSTED`/`REVERSED`. Payment method and category are the wire values Firestore stores (`PaymentMethod.wireValue`, `ExpenseCategory.wireValue`, for example `Bank Transfer`, `Office & Administration`), so a spreadsheet matches the stored data.

| `ReportType` | Columns |
|---|---|
| `MONTHLY_SUMMARY` | Month, Opening Balance, Total Deposits, Total Expenses, Net Change, Closing Balance |
| `MEMBER_STATEMENT` | Member ID, Name, Email, Total Contributed, Deposit Count, Status |
| `DEPOSIT_HISTORY` | Deposit ID, Date, Member ID, Member Name, Member Email, Amount, Payment Method, Note, Status, Void Reason |
| `EXPENSE_HISTORY` | Expense ID, Date, Category, Description, Amount, Payment Method, Paid By, Creator Email, Status, Void Reason |

- **Member ID** is the member's display code (`memberCode`, for example `FC-001`). In `DEPOSIT_HISTORY` it is looked up from the deposit's `memberId` field (the member's document ID); if no loaded member has that document ID, it falls back to the code of a member with the deposit's `memberEmail`, then to the raw document ID.
- **`MEMBER_STATEMENT`** has one row per member. Total Contributed and Deposit Count are the member document's stored `totalContributed` and `depositCount` (invariant 2), which every deposit and reversal moves in the same batch; they are never recounted from the loaded deposits, so they count only entries that are not reversed. Status is the `MemberStatus` name (`PENDING`, `ACTIVE`, `INACTIVE`, `LEFT`).
- **Payment Method** (deposits and expenses) is `Cash`, `Bank Transfer` or `Mobile Banking`. **Category** (expenses) is one of the eight `ExpenseCategory` wire values, such as `Legal & Documentation`.
- **Void Reason** is the reversal's `voidReason`, empty unless the status is `REVERSED`. The header keeps the Firestore word on purpose; the app shows "Reversed".
- **`MONTHLY_SUMMARY`** with no month chosen writes one `All Time` row from the circle document's stored totals, with an opening balance of 0.

- **File:** `cacheDir/reports/FundCircle_{name}_{REPORT_TYPE}_{epochMillis}.csv` (name sanitised to `[a-zA-Z0-9_-]`), shared through `FileProvider` `{applicationId}.fileprovider` (`res/xml/file_paths.xml`: cache `reports/` and `exports/`) with `ACTION_SEND`, `text/csv` and read permission granted. Account deletion empties both folders.

---

## 9. Not in v1

- **Deep links:** none; the only intent filter is the launcher.
- **Push notifications:** no FCM, nothing posts a notification. `FundCircleApplication` creates a channel (`circle_transactions`) that nothing uses. Changes arrive through snapshot listeners while the app is open.
- **Analytics:** not in the build (Firebase SDKs: Auth, Firestore, Crashlytics). Adding FCM or Analytics needs the policy docs updated first ([AGENTS.md, section 10](../AGENTS.md#10-pitfalls)).
- **Paging:** none; Activity listens to whole collections.
- **Also absent:** Cloud Functions, Cloud Storage, `runTransaction`, server timestamps, invitation documents.
