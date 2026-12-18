# Test cases

One file per suite. Run the P0 suites first, then P1, then P2 ([test-plan.md](../test-plan.md#4-approach)).

| Suite | File | Priority mix |
|---|---|---|
| Money integrity | [money.md](money.md) | P0 |
| Security and privacy | [security.md](security.md) | P0 |
| Offline, sync and concurrency | [offline-sync.md](offline-sync.md) | P0 |
| Account deletion | [account-deletion.md](account-deletion.md) | P0 |
| Sign-in and session | [auth.md](auth.md) | P1 |
| Circles | [circles.md](circles.md) | P1 |
| Members | [members.md](members.md) | P1 |
| Entries | [entries.md](entries.md) | P1 |
| Reversal | [reversal.md](reversal.md) | P1 |
| Lock | [lock.md](lock.md) | P1 |
| Circle settings | [settings.md](settings.md) | P1 |
| My details | [my-details.md](my-details.md) | P1 |
| Home and Activity | [home-activity.md](home-activity.md) | P1 |
| Export | [export.md](export.md) | P1 |
| Navigation and lifecycle | [navigation.md](navigation.md) | P2 |
| Display, accessibility, policy and upgrade | [display-policy.md](display-policy.md) | P2 |

## How to read a case

Each suite is a checklist table:

| Column | Meaning |
|---|---|
| ID | `TC-<suite>-<number>`. Numbers are never reused. |
| P | Priority, P0 to P2. |
| Who · where | Role and account (A, B, C), and device (D1 Motorola, D2 Pixel 4a). |
| Steps | What to do, in order. Starts from the setup named in the suite's header unless it says otherwise. |
| Checkpoint | The one result that decides pass or fail. Quoted text is the exact text on screen. |
| Story | The user story it covers ([user-stories.md](../user-stories.md)). |
| RF | The review finding it confirms or clears, if any ([review-findings.md](../review-findings.md)). |
| Result | `☐` before the run; then `✅` pass, `❌ BUG-nnn` fail, `⛔` blocked, `➖` not run, with evidence files in `evidence/<ID>/`. |

**DB** in a checkpoint means: also read the stored document and compare (below). A money case passes only if the screen **and** the database agree.

## Shared setups

Each suite's header names the setup it starts from. Amounts are in Taka (৳) unless a case says otherwise.

| Setup | State |
|---|---|
| **S0 Clean** | Database reset (every collection at 0). Both phones signed out. Release build of `main` installed on both. |
| **S1 One circle** | S0, then A signs in on D1 and creates **QA Circle 01** (Taka, purpose "QA test"). A adds B as **QA Member B**, phone `01700000001`. B signs in on D2. |
| **S2 Two members** | S1, then A adds C as **QA Member C**, phone `01700000002`. C is not signed in on any phone unless a case says so. |
| **S3 With entries** | S1, then A records: deposit ৳100 from A (cash), deposit ৳200 from B (bank transfer), expense ৳50 "Stationery" (Office & administration). Balance ৳250, paid in ৳300, spent ৳50. |
| **S4 Five circles** | S0, then C signs in and creates QA Limit 1 to QA Limit 5. |

## Checking the database

The tester reads stored values with the Firestore REST API (`gcloud auth print-access-token`), not the app, so a screen can be checked against the truth.

| Document | Fields to compare |
|---|---|
| `funds/{fundId}` | `totalDeposits`, `totalExpenses`, `recordedBalance`, `memberCount`, `memberEmails`, `adminId`, `adminEmail`, `isLocked`, `lastTxId` |
| `funds/{fundId}/members/{memberDocId}` | `status`, `role`, `totalContributed`, `depositCount`, `memberId` (the FC code) |
| `funds/{fundId}/deposits/{id}` and `expenses/{id}` | `amount`, `isVoid`, `voidReason`, `voidedBy`, `voidedAt` |
| `circle_counts/{email}` | `count` |

The money checks always end with the same three equations:
- `recordedBalance == totalDeposits − totalExpenses`
- `totalDeposits ==` the sum of `amount` over deposits with `isVoid == false`; the same for expenses
- for each member, `totalContributed ==` the sum of their deposits with `isVoid == false`

**Rules suite** in a case means the check is a new case in `firestore-tests/rules.test.mjs`, run against the emulator, because the app can't make that write. The case passes when the rules refuse the write.
