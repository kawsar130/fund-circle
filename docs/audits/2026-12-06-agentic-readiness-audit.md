# Fund Circle: codebase and documentation audit for agentic development

**Date:** 2026-12-06 · **Scope:** the whole repo at `cbb2ae0` (app code, tests, Firestore rules, CI, docs, agent tooling)

**Progress:**
- **Phase 0 is done** on branch `docs/agentic-phase-0`: D1–D11 are fixed, and so are T8 and the ignore half of T9.
- **Phase 1 is done** on branch `chore/phase-1-guardrails`:
  - **T1:** Konsist architecture tests, with allow-lists that may only shrink, and lint warnings as errors against a baseline. Detekt was left out: the architecture tests and lint cover the rules that matter here, and detekt would mostly add style noise.
  - **T2:** CI now runs `scripts/verify.sh --static`.
  - **T3:** 47 screenshot references are committed and compared by `verifyRoborazziDebug`, locally and in CI.
- **Phase 2 is done** on branch `fix/phase-2-correctness`. Each fix has a test that fails on the old code:
  - **B1:** effect handlers launch snackbars separately. `CircleHubRouteTest` plus an architecture rule cover it.
  - **B2:** `AddMemberUseCase` fails closed when it can't read the member list or the circle. `CreateCircleUseCase` and `CircleLockGuard` stay fail-open on purpose, because the rules enforce the same checks on the server.
  - **B3:** reversal errors are raised where their cause is known.
  - **B4:** a shared `toUiText()` helper replaces the four screens that showed `Throwable.message`, and an architecture rule now forbids showing it.
  - **B5:** waiting for Google is state, and `AuthRouteTest` reproduces the rotation.
  - `setState` is atomic.
- **Phase 3, data step, is done** on branch `refactor/phase-3-data`:
  - **A5:** `FirestoreSchema` now holds every Firestore name.
  - **A7:** `observeList` and `observeDocument` replace 11 hand-written listeners.
  - **A4:** `MembershipWrites` builds the leave and hand-over batches for both flows.
  - **A6 (data half):** `DomainErrors.toDomainError()` replaces three drifted copies, and Account maps through it too.
  - **N7:** `MemberDto` is deleted.
  - Emails are normalised everywhere with `normalizedEmail()`.

  New architecture rules keep all of this in place. A8 and the raw exceptions in use cases were fixed later, in #94 and #91.
- **Phase 3, domain step, is done** on branch `refactor/phase-3-domain`:
  - **A1:** the `ReportGenerator` interface in domain.
  - **A2:** `GoogleAuthClient` and `ReportFileManager` moved to core, and Your circles reads the session through `ObserveAuthStateUseCase`.
  - **A3:** a new `ToggleCircleLockUseCase`, and Home uses `SetActiveCircleUseCase`.
  - **N6:** `Clock` is injected in 13 classes.

  The layer allow-lists are now empty. The time allow-list keeps 4 files with stated reasons: `Clock`, the composables' date-picker bounds and "Today" label, and one UI-state default. A new rule keeps presentation off the circle-writing repositories.
- **Phase 3, presentation step, is done** on branch `refactor/phase-3-presentation`:
  - **N3:** `CollectEffects` is now the one way to carry out effects, and it is lifecycle-aware for every screen, not only Delete account. ViewModels read their route only with `toRoute`, and their tests run under Robolectric with a typed `SavedStateHandle(route = …)`. The `Init` actions and `KEY_*` names are gone. The two sheets take the circle in an `Open` action.
  - **N4:** `ScreenWithSnackbar` and `ScreenMessages` replace 8 pasted snackbar setups. `BaseViewModel.observeConnectivity` replaces 10 offline observers.

  Four rules keep this in place, and each one flags the old code on `main`. AGENTS.md now lists no known violations.
- **Phase 3, strings step, is done** on branch `refactor/phase-3-strings`:
  - **N5:** 65 strings are renamed or merged, so no screen's string is used on another screen. `home_retry` is now `common_try_again`, `home_offline` is `common_offline`, and the shared entry-row and fact labels have their own families (`entry_row_`, `fact_`).
  - The mixed prefixes are gone: `auth_` and `sign_` became `sign_in_`, `ledger_` became `activity_`, and `dashboard_` became `home_`. Three duplicates ("Cancel" twice, "Search" once) were merged into existing strings. No visible text changed.
  - `strings.xml` is grouped by family in spec order, without the stale "Screen 07" and empty section comments.
  - `StringNamesTest` enforces it: every string has a known prefix, a screen's strings stay on that screen, and a `common_` or `error_` string is really shared.
- **Phase 3, naming step (N1), is done** on branch `refactor/phase-3-naming`:
  - Every member ID in Kotlin now says which one it holds: `memberDocId` for the document ID (`CircleMember`, `Deposit`, `MemberKyc`, the Member route, and the repository, use-case and screen-state parameters), and `memberCode` for the "FC-001" display code. The renames were compiler-guided, so other `userId`s (the signed-in user) are untouched.
  - The Firestore field names and the DTOs are unchanged, so stored data is unaffected.
  - The Member page's fallback query by display code is gone: every route carries the document ID. It was the last listener outside `observeDocument`, so that allow-list is empty too.
  - A new architecture rule forbids declaring anything called `memberId` outside the DTOs.
- **Phase 3, test fixtures step, is done** on branch `test/phase-3-fixtures`:
  - `testutil/Fixtures.kt` has a builder for each domain model (`aCircle`, `aMember`, `anAdmin`, `aDeposit`, `anExpense`, `aTransactionItem`, `aSession`, `aKyc`), with the model's own parameters and a default for each, plus `FakeNetworkMonitor`. 165 constructor calls in 56 test files and 19 hand-made `NetworkMonitor` mocks now go through them, so a new model field changes one file.
  - New tests for the shared data-layer helpers: `MembershipWritesTest` (the leave and hand-over batches the rules check) and `FirestoreListenersTest` (mapping, errors, listener removal). Mutation checks confirmed they fail on broken code.
  - An architecture rule keeps tests on the fixtures.
- **Phase 3, N2 renames, done:** Home is renamed (`screens/home`, `Home*`, `ScreenRoute.Home`, `NavigateToHome`) on branch `refactor/rename-home`, Activity (`screens/activity`, `Activity*`, `ScreenRoute.Activity`) on branch `refactor/rename-activity`, Entry (`screens/entry`, `Entry*`, `ScreenRoute.Entry`, `NavigateToEntry`) on branch `refactor/rename-entry`, New entry (`screens/newentry`, `NewEntry*`) on branch `refactor/rename-new-entry`, Your circles (`screens/yourcircles`, `YourCircles*`, `ScreenRoute.YourCircles`, `NavigateToYourCircles`, strings `your_circles_`) on branch `refactor/rename-your-circles`, My details (`screens/mydetails`, `MyDetails*`, `ScreenRoute.MyDetails`, `NavigateToMyDetails`) on branch `refactor/rename-my-details`, and the reversal (`ReverseEntryUseCase`, `Reversal`, `isReversed`, `reversalReason`, `reversedAt`, `reversedBy`, `EntryAlreadyReversed`, `ReversalReasonRequired`) on branch `refactor/rename-reverse`, with an architecture rule that keeps the Firestore names (`isVoid`, `voidReason`, `voidedAt`, `voidedBy`) in the DTOs and `FirestoreSchema`. The CSV export's "Void Reason" column keeps its header, because changing it would change exported files. The `/users/{uid}` profile document (`deleteProfile`, `syncUserProfile`) keeps its name: it is the sign-in profile, not the screen. `LedgerCsvGenerator` keeps its name: it is the data layer's export, not the screen.
- **Phase 3 is done.**
- **Phase 4 is done** in PRs #73–#79:
  - **T4, upgrades:**
    - Kotlin 2.4.21, compiled by AGP 9's built-in Kotlin, with the `compilerOptions` DSL. It is 2.4 rather than 2.5 because Hilt 2.61 reads class metadata only up to 2.4.
    - AGP 9.5.3 on Gradle 9.9.3.
    - Compose BOM 2026.12.00 with compileSdk 37.2.
    - Firebase BoM 35.2.0 on the main modules, without `-ktx`.
    - Hilt 2.61, KSP 2.3.15 and Roborazzi 1.81.0.
    - All 47 screenshots were re-recorded, because each capture is now the full 891 dp window.
  - **Session storage (also T11):** the session moved from the deprecated `security-crypto` to DataStore, encrypted with an Android Keystore key (ADR 0006). Signed-in users are migrated, and corrupt data reads as signed out.
  - **T5:** the version comes from the release tag (ADR 0007): `v1.4.2` gives versionCode 10402.
  - **T6:** the ProGuard rules keep only the Firestore DTOs and their annotations, and the APK is about 17% smaller.
  - **T10:** `release.yml` runs `verify.sh` and the rules suite before it uploads, labels the internal track correctly, and pins the Play upload action by SHA.
  - **T7:**
    - Deposits and expenses accept only the fields the app writes, with type checks.
    - One `isTotalsMove` function replaces the four totals functions.
    - The suite grows from 146 to 170 rules cases.
    - The two unused indexes are removed.
- **Phase 4 follow-ups, done (2026-12-09):**
  - The new rules and indexes are deployed to `fund-circle-app`, with the two unused indexes deleted, and the hosted privacy page is redeployed.
  - A release build (R8, real Firebase config) passed on the owner's Android 16 phone. Updating over the old build kept the session, and the main screens opened with no crashes.
  - `security-crypto` and the one-time migration are removed (#83), after the only install had migrated.
  - The deprecated Compose APIs are gone (#84): state-based text fields, one full-height sheet state, the new clipboard API and `hideFromAccessibility`. The amount, phone, National ID, search and reversal-reason fields were checked on the phone.
  - The app targets Android 17, targetSdk 37 (#82). The system bars now go through `enableEdgeToEdge`, and `OldTargetApi` lint is on again.
  - The architecture doc names `isTotalsMove`, and the `firestore.rules` header no longer names SDK levels (T13, #81).
- **Remaining items (2026-12-09):**
  - **The v2 Compose test rules:** done in #89 (imports only).
  - **The stale lint-baseline entry and the safe-call warnings in `MyDetailsViewModel.kt`:** done in #86.
  - **Activity search:** it now finds "You" on your own deposits (#87).
  - **T13, `audit_logs`:** removed from the rules and the app (#88). Deploy the rules only after the new app is installed, because an older build still reads it during account deletion.
  - **Android 17 keyboard on rotation:** accepted as platform behaviour, with no app change.
  - **Still blocked:** Kotlin 2.5 waits for a Hilt version that reads its class metadata (2.61 reads up to 2.4).
- **Findings left between phases, fixed before Phase 5 (2026-12-09):**
  - **A8 (#94):** every read builds a list row through one path: DTO, then `toDomain()`, which validates, then `toTransactionItem()`. A document that fails validation is left out and logged. Home now hides the same invalid entries Activity already hid.
  - **A9 (#91):** the five-circle limit is one constant, `CircleLimits.MAX_CIRCLES`, and only the use cases check it (the rules enforce it on the server).
  - **Raw exceptions (#91):** five use cases now fail with a `FundCircleError`, and `ArchitectureTest.useCasesFailWithAFundCircleError` keeps raw exceptions out. This closes the API spec's A6 note.
  - **N8 (#92):** the CSV writes payment methods and categories as their Firestore values. The member statement uses the stored totals and no longer matches deposits by two IDs.
  - **T12 (#93):** the Firestore cache is excluded from backup and from phone-to-phone transfer.
  - **Still blocked:** Kotlin 2.5, until Hilt can read it.
- **Phase 5, done (2026-12-09):**
  - **A10, `:domain` module (#96):** the domain layer is a pure-JVM Kotlin module, so the compiler now keeps Android and Firebase out of it. `Clock` and `NetworkMonitor` moved into it, `EntryDates.isInFuture` replaces `DateUtils.isDateInFuture`, and the shared test builders are its `testFixtures`. `verify.sh` and CI run `:domain:test`. There are no `:feature:*` modules: build times and team size don't call for them (ADR 0008).
  - **Circle navigation graph (#97):** the open circle is a nested graph, `navigation<ScreenRoute.Circle>`, and its screens read `fundId` from the graph's route instead of passing it along. Home, Activity, Members, My details and Settings take no arguments, and `CircleBackStackTest` has 18 cases (ADR 0009). On the owner's phone, every circle screen, Back, switching circle, a cold start and rotation all worked.
  - **Still blocked:** Kotlin 2.5, until Hilt can read it.
- **After the phases: two-person phone test (2026-12-09).** The owner and a second Google account ran the full flow on Limit Four on one phone: add a member, a ৳1 deposit from each, one expense reversed, lock and unlock, admin handed over and back, and the second account leaving. Totals and the member list stayed right throughout. It found four problems, all fixed:
  - **Old screens after switching account (#99):** a launch from outside the app could start a second `MainActivity` on top of the first, which kept the previous account's screens and listeners. `MainActivity` is now `singleTask` (`MainActivityLaunchModeTest`).
  - **A left circle reopened at launch (#100):** leaving kept the circle remembered, so the next start showed "You do not have permission". `LeaveCircleUseCase` forgets it, and Home forgets it when the rules refuse the read or the circle is gone.
  - **New entry's "From" (#100):** it started on the first member, not on the admin adding the entry.
  - **The last account's data stayed on the phone (#101, #102):** sign-out now erases Firestore's offline cache and exported CSVs, after warning about changes still waiting to sync, then restarts the app (ADR 0010). On the phone the warning, "Sign out anyway" and signing in again all worked, and the erased offline entry never reached the server. The hosted privacy page says so.
  - **Not yet seen on the phone:** "From" for an admin who isn't the circle's creator, and a second leave. Unit tests cover both.
  - **Still to do after the first release:** deploy `firestore.rules` once the new build is installed (T13 above).
- **All five phases are done.** The finding tables below still describe the state at `cbb2ae0`.

---

## 1. Verdict

The code is in better shape than the brief suggests. The documentation and the guardrails are what is holding agentic work back.

- **The code is fine.** It is small (17k lines of main code, 19k lines of tests) and its files are a sensible size: only one production file is over 425 lines. Every screen follows the same Contract / ViewModel / Screen pattern. The domain layer has no Android or Firebase imports. Money is `Long` everywhere, and every money write is one atomic batch. All 14 ViewModels and every screen have tests. The Firestore rules have 146 emulator cases that run in CI.
- **The docs are the weak point.** AGENTS.md ranks the API spec and the architecture doc above the code, and both have drifted from the code. Agents therefore start each task with wrong facts. Examples:
  - The package tree lists folders that do not exist.
  - It says there are "14 use cases"; there are 31.
  - It lists repository methods that were never built.
  - Two of its commands are wrong.
  - The primary colour is given as `#006D4D`; the app uses `#111315`.
- **Most conventions are not enforced.** Grep scripts and tests enforce a few rules: Long money, no hard deletes, strings in strings.xml, the spec's wording, and Play data safety. The rest exist only as prose, or not at all: layer boundaries, error mapping, route arguments, Firestore field names, string prefixes and test fixtures. Each agent session follows whichever existing example it happens to read, and the examples disagree. That is where the inconsistency comes from.

**So the fix is not a rewrite.** Make the docs short and true, and turn the conventions into checks that fail the build. Then remove the duplication that lets examples disagree, and fix the five real bugs below.

### Scorecard

| Area | Grade | Why |
|---|---|---|
| Domain model and invariants | **A-** | Pure Kotlin, Long money, atomic aggregates, void protocol, strong rules |
| Data layer | **B-** | Correct, but Firestore writes and listener code are duplicated; errors are converted 5 ways; field names are scattered |
| Presentation (MVI) | **B** | Uniform screen structure; effects collected 4 ways, route arguments read 3 ways, snackbar setup pasted 8 times |
| Tests | **B+** | Broad coverage; screenshots are captured but never compared; no shared fixtures |
| Build and CI | **B-** | Good release guards; no static analysis or architecture test; dependencies about 2 years old; one module |
| Docs for agents | **D+** | The top-ranked docs are stale or contradict the code; the glossary and the "add a feature" recipe are missing |
| Agent tooling | **C** | 356 tracked skill files, about 13 irrelevant; personas don't know the invariants; Gemini doesn't load AGENTS.md |

---

## 2. Why agent work drifts here

```mermaid
flowchart LR
    A[Agent starts a task] --> B[Reads AGENTS.md + Level 2/3 docs]
    B -->|stale tree, wrong counts,<br/>missing repos & methods| C[Wrong model of the code]
    A --> D[Greps for an existing example]
    D -->|4 effect patterns, 3 arg patterns,<br/>5 error mappings, 2 write paths| E[Copies whichever it finds first]
    C --> F[New code that is plausible but inconsistent]
    E --> F
    F --> G{Gates}
    G -->|only money, deletes,<br/>strings, wording checked| H[Merged]
    H -->|becomes the next example| D
```

Each loop through this cycle adds one more variant. There are two ways to break it:
1. Make the text agents read first short, accurate, and checked against the code.
2. Leave one way to do each thing, and fail the build on the others.

---

## 3. Findings

Severity: **H** = fix soon (wrong behaviour or misleads agents) · **M** = slows or misleads, worth a planned fix · **L** = tidy-up.
All file references were checked against the code on 2026-12-06.

### 3.1 Correctness bugs (fix first)

| # | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| B1 | H | **A snackbar holds up navigation.** The effect collector waits on `showSnackbar(...)`, so taps on Back or a row wait about 4 s behind it. | `MemberDetailScreen.kt:87`, `CircleHubScreen.kt:82`, `LedgerScreen.kt:114`. Settings, My details and Entry already launch the snackbar separately. | One shared `CollectEffects` helper that always shows snackbars in `scope.launch` |
| B2 | H | **Adding a member can skip the duplicate check (fail-open).** If reading the member list fails, the error is treated as an empty list. Then the duplicate-email check passes and the next code becomes `FC-001`, which is the admin's code. | `AddMemberUseCase.kt:44-50`, `:86`. The same pattern is in `CreateCircleUseCase:31-37`, `FundRepositoryImpl.createCircle`, `CircleLockGuard`. | Add suspend `get*` reads and fail closed on errors |
| B3 | M | **Wrong "already reversed" message.** Any `IllegalStateException` on the reversal path is reported as `TransactionAlreadyVoided`. | `TransactionRepositoryImpl.kt:124` | Throw the domain error at its source (`TransactionRemoteDataSourceImpl:347`); stop matching on the exception type |
| B4 | M | **English error text can reach the screen.** `FundCircleError` holds English messages, and four ViewModels show `error.message` as a fallback. This breaks Invariant 6. | `AddMemberUseCase:55-57`; `LedgerViewModel:232`, `DashboardViewModel:150`, `TransactionDetailViewModel:272`, `CircleHubViewModel:63` | One shared `FundCircleError → UiText` mapper; never show `.message` |
| B5 | M | **Sign in can stick on "Signing in…" after rotation.** The Google picker runs inside the effect collector, and rotation recreates the activity. *Plausible, not reproduced on a device.* | `AuthScreen.kt:64-79`; the manifest handles only `uiMode` | Copy the `awaitingSignIn` pattern that `DeleteAccountScreen.kt:87-96` already uses |

Also found: `BaseViewModel.setState` is not atomic (`_uiState.value = …`, `BaseViewModel.kt:28`). Nothing triggers a race today. Switch to `_uiState.update { }` before something does.

### 3.2 Architecture and boundaries

| # | Sev | Finding | Evidence | Fix |
|---|---|---|---|---|
| A1 | H | **Domain imports data.** | `GenerateReportCsvUseCase.kt:3` imports `data.reports.LedgerCsvGenerator` | A `ReportGenerator` interface in domain, bound in data |
| A2 | M | **Presentation imports data in 6 places.** | `AuthScreen.kt:36-37` and `DeleteAccountScreen.kt:38-39` use `GoogleAuthClient`; `CircleHubViewModel.kt:8` uses `SessionLocalDataSource`; `LedgerViewModel.kt:10` uses `ReportFileManager` | Interfaces in domain or core, then a boundary test (see T1) |
| A3 | M | **The use-case layer is optional in practice.** About 12 of 31 use cases are one-line pass-throughs, and some ViewModels skip use cases that exist. | `SettingsViewModel:204` calls `fundRepository.toggleCircleLock`; `DashboardViewModel:67` calls `authRepository.setActiveCircleId` although `SetActiveCircleUseCase` exists; 8 ViewModels read `AuthRepository.userSession` | Write the rule down, e.g. *"writes always go through a use case; reads may go to a repository"*, then enforce it |
| A4 | H | **The same Firestore writes are built twice.** Leaving a circle and handing over the admin role each have two near-identical batches. A change to the rules must be made in both copies, or one path breaks. | `AccountRemoteDataSourceImpl:48,58` vs `MemberRemoteDataSourceImpl:264` and `FundRemoteDataSourceImpl:103` | One batch builder per operation, with the commit mode (wait for server or queue offline) as a parameter |
| A5 | M | **Firestore names are scattered.** Each data source declares its own `COLLECTION_*` and `FIELD_*` constants; there are also inline literals (`"memberEmails"`, `"role" to "MEMBER"`, `"users"`), and the repository passes field names down. | `AccountRemoteDataSourceImpl:35,53,148-151`; `TransactionRepositoryImpl:150-151` | One `FirestoreSchema` object, mirrored by the rules and the API spec §4 |
| A6 | M | **Errors are converted 5 ways.** `toDomainError()` is copied into 3 repositories and the copies have drifted (Member lacks `ALREADY_EXISTS`). Account throws while the others return `Result`. Some use cases throw raw `IllegalStateException`. Four error types are never used. | `MemberRepositoryImpl:165` vs `FundRepositoryImpl:169`; `AccountRemoteDataSource.kt:12-17`; `TransferAdminOwnershipUseCase:23-32` | One `Throwable.toFundCircleError()`; domain returns only `FundCircleError`; delete the unused types |
| A7 | M | **Snapshot-listener boilerplate is pasted 15 times.** | 9 in `TransactionRemoteDataSourceImpl`, 3 in Member, 3 in Fund | Generic `Query.observe(map)` and `DocumentReference.observe(map)` helpers; this roughly halves the largest data file |
| A8 | M | **Two ways to build a list row.** The DTO path to `TransactionItem` skips the `amount >= 1` check that the domain mapper enforces, and bad documents are dropped silently. | `DepositDto.toTransactionItem()` vs `TransactionItemMapping.kt`; `runCatching{}.getOrNull()` in `TransactionRepositoryImpl:39-40,67-85` | One path, DTO → domain → item; log what is dropped |
| A9 | L | **The five-circle limit lives in two places**, with a bare `5` in each. | `CreateCircleUseCase:39`, `FundRepositoryImpl:77` | Keep it in the use case only, as a domain constant |
| A10 | L | Single `:app` module. | `settings.gradle.kts` | **Not worth a full feature split at this size.** Extracting a pure-JVM `:domain` module is the best value: the compiler then enforces A1, and domain tests run without Robolectric. Do it after T1, if at all. |

### 3.3 Naming and patterns agents copy

| # | Sev | Finding | Fix |
|---|---|---|---|
| N1 | H | **`memberId` means two different things.** In `CircleMember.memberId` it is the display code `"FC-001"`. In `Deposit.memberId` it is the member's document ID (`RecordTransactionViewModel:272` sets `memberId = member.userId`). For invited members, `userId` is a random UUID, not a Firebase uid. An agent following the names will write to the wrong document. | Rename to `memberDocId` and `memberCode`, and document the three IDs in the glossary |
| N2 | M | **Code words differ from UI words**, and no table maps them. Examples: `dashboard`/Home, `ledger`/Activity, `detail`/Entry, `transaction`/New entry, `hub`/Your circles, `profile`/My details, `Void`/Reverse, `Fund`/Circle, `Stakeholder`/Member, `inviteMember`/Add member. | Add a glossary to AGENTS.md now; rename packages and routes to the spec words later, one PR per screen |
| N3 | M | **Effects are collected 4 ways** (`collect`, `collectLatest`, `repeatOnLifecycle`, a helper). **Route arguments are read 3 ways**, and 11 ViewModels repeat `KEY_FUND_ID`. | One `CollectEffects` helper. Read arguments only with `savedStateHandle.toRoute<T>()` in the ViewModel. Remove the `Init(fundId)` actions. |
| N4 | M | **The snackbar setup is pasted into 8 route composables.** The offline flag is wired the same way in 10 ViewModels. | A `ScreenWithSnackbar` scaffold; observe the offline flag once, in `BaseViewModel` |
| N5 | M | **Shared strings are named after one screen.** `home_retry` is used on 9 other screens, and `home_offline` and `home_locked` are used widely too. Prefixes are mixed: `activity_` and `ledger_`, `auth_` and `sign_`, `common_` and `error_`. | Rename shared strings to `common_*`; one prefix per screen in the spec; delete the empty section comments |
| N6 | L | **Dates are formatted in 7 files using two APIs** (`SimpleDateFormat` and `java.time`). `Clock` is used by 4 ViewModels, but there are 27 `System.currentTimeMillis()` calls elsewhere. | Formatters in `presentation/common`; inject `Clock` everywhere (this also removes a test that can flake at midnight) |
| N8 | L | **CSV export details, found while rewriting the API spec:**<br>• The CSV writes payment method and category as enum names (`BANK_TRANSFER`), although the enum comments say the wire value is exported.<br>• The member statement counts deposits from the loaded list instead of the stored `depositCount`.<br>• The member statement matches deposits against both the document ID and the `FC-` code (`LedgerCsvGenerator.kt:98-99`).<br>• `/users/{uid}.createdCircleCount` is written but never read. | Export `wireValue`; match on document ID only (with N1); drop the unused field |
| N7 | L | **Dead code:** `MemberDto` (a second DTO for the member document), `@Serializable` on DTOs, `LedgerUiEffect.ShowSnackbar`, the unused `fundId` in `SettingsRoute`, the JUnit 5 and Espresso dependencies, and two unused indexes. | Delete |

### 3.4 Documentation

| # | Sev | Finding | Fix |
|---|---|---|---|
| D1 | H | **The AGENTS.md package tree is wrong.** It lists `data/mapper/` and `screens/reports/`, which do not exist. It leaves out `core/di`, `core/theme`, `data/dto`, `data/reports`, `presentation/common`, and the screen folders `account`, `create`, `detail` and `transaction`. The architecture doc copies the same tree and adds three use cases that don't exist. | Generate the tree from the code; keep it in one place only |
| D2 | H | **The API spec (Level 2) has drifted.** It describes `getDepositsPaged`/`PagedResult` and an `AnalyticsRepository` that don't exist. It leaves out `WriteStatus`, the `observe*` methods, `AccountRepository`, `LastVisitRepository` and account deletion. Its `FundCircleError` model is wrong. | Keep §4 (wire schemas, collections, fields) as the contract. Replace §5 and §7 with pointers to `domain/repository/*.kt` and `FundCircleError.kt`. |
| D3 | H | **The precedence order says docs outrank code**, which means stale docs win. | New rule: *the invariants outrank everything; for shapes (interfaces, fields, routes) the code is the truth; docs explain intent and decisions.* |
| D4 | H | **Wrong commands.** `android run --variant=debug` has no `--variant` option. `firebase emulators:exec … "./gradlew testDebugUnitTest"` does not run the rules tests (CI runs `npm test` in `firestore-tests/`). `verify.sh`, the `google-services.json` placeholder step and Roborazzi are never mentioned. | Copy the exact commands from `ci.yml`; add a "fresh clone" section |
| D5 | H | **Nine merged plans in `docs/superpowers/plans/` look unfinished** (0 of their checkboxes are ticked), and the account-deletion spec still says "Draft". An agent may re-run them. | Move them to `docs/archive/plans/` with "Merged in #NN"; mark the spec Approved |
| D6 | M | **The invariants are stated 5 times and the copies disagree.** README, CONSTRAINTS.md and the PR template say Target SDK 35, an Emerald primary colour, and the "Enterprise Collective Capital" tagline. The architecture doc says "Six" invariants. README's 14-screen inventory lists screens that were deleted. | Keep the invariants only in AGENTS.md; README and CONSTRAINTS.md link to it |
| D7 | M | **The Level 2 and 3 docs are 54 KB and 61 KB.** The architecture doc pastes in copies of `libs.versions.toml`, Gradle files, the manifest and ProGuard rules, and those copies are already stale. | Replace the pasted copies with file links; split by topic |
| D8 | M | **No glossary, no "add a screen / feature" recipe, no ADRs.** Decisions are scattered: the CSV engine, no FCM, the account-deletion exception, digit grouping. | Add `docs/glossary.md` (or a section of AGENTS.md), a recipe, and `docs/adr/` |
| D9 | M | **The notifications line is misleading.** AGENTS.md says notifications are handled through snapshot listeners, but nothing posts one; only an unused channel is created. | "No notifications in v1." |
| D10 | M | **The loading matrix sends agents to an archived doc for tests** (`docs/README.md:73`). | Point it at `app/src/test` and the testing patterns reference |
| D11 | L | `tasks/` is a stale plan marked "Active". The `feat/slice-<N>` branch rule no longer matches real branches. The Figma links are shown as live. | Archive or delete them |

### 3.5 Tooling, build and CI

| # | Sev | Finding | Fix |
|---|---|---|---|
| T1 | H | **No architecture test, detekt or ktlint**, and lint warnings never fail the build. | **The single highest-leverage change for agents.** Add Konsist tests: domain imports no `android`/`data`; presentation imports no `data`; every `*ViewModel` extends `BaseViewModel`; no `Double`/`Float` money; no `System.currentTimeMillis` outside `Clock`. Add `lint { warningsAsErrors; baseline }` and detekt with a baseline. |
| T2 | M | **CI and `verify.sh` run different copies of the invariant greps.** The money regexes differ, and the no-delete check never runs in CI. | CI calls `scripts/verify.sh --static` (a gradle-free mode), so local checks and CI are identical |
| T3 | M | **Roborazzi screenshots are never compared.** There are about 50 captures, but no reference images and no `verifyRoborazziDebug` in CI. | Commit the baselines and verify them in CI. This is the UI regression net agents need most. |
| T4 | M | **Dependencies are about 2 years old**: AGP 8.9, Kotlin 2.0.21, Compose BOM 2024.10, Firebase BoM 33.5 with deprecated `-ktx` artifacts, and alpha `security-crypto`. | One upgrade PR per stack (Kotlin and AGP, Compose, Firebase), each landed with T3 in place |
| T5 | M | **`versionCode = 1` is hard-coded**, so the second Play upload will fail. | Derive it from the tag or the CI run number |
| T6 | M | **Broad ProGuard `-keep` rules** for Firebase, coroutines, `@Composable` and domain largely defeat R8. | Rely on the libraries' consumer rules; keep only the DTOs Firestore reflects on |
| T7 | M | **Rules: the deposit and expense documents have no allowed-fields list** (`validLedgerCreate` lacks `keys().hasOnly`). The four functions that move totals are near-copies. | Add `hasOnly` and type checks plus deny tests; one parameterised function each |
| T8 | M | **Agent tooling noise.** `.agents/` has 369 tracked files (4.4 MB), about 13 irrelevant skills (camerax, litert, glance, media3, …) and an `_archived/` folder. The personas don't mention AGENTS.md. Gemini has no `GEMINI.md`. Claude has no `CLAUDE.md`. | Prune the skills; add a one-line `GEMINI.md` and `CLAUDE.md` (`@AGENTS.md`); give each persona the invariants |
| T9 | L | **Git hooks aren't installed on a fresh clone.** `.claude/worktrees`, `.scratch` and `.superpowers` are ignored only through `.git/info/exclude`, which applies to this machine only. | Document `git config core.hooksPath .githooks`; move the ignores into `.gitignore` |
| T10 | L | **The release workflow** runs no lint and no rules tests, labels the internal track "Closed testing", and pins the Play upload action by tag. | Gate on CI; pin the action by SHA |
| T11 | M | **A corrupted Keystore crashes the app at startup.** `SecurityModule.provideEncryptedSharedPreferences` doesn't handle a key failure, which is a known failure mode of EncryptedSharedPreferences on some devices. *Found while rewriting the architecture doc; not reproduced.* | Catch the failure, clear the prefs and recreate them (the session can be signed in again); fold into the DataStore move in T4 |
| T12 | L | **Device-to-device transfer may copy the Firestore cache.** `allowBackup="false"`, but the data-extraction rules exclude only shared prefs. On Android 12+, device-to-device transfer may still copy the Firestore cache. *Needs checking on a device.* | Exclude the Firestore cache in `data_extraction_rules.xml` for `device-transfer` |
| T13 | L | **Stale comments and unused pieces:** `audit_logs` is allowed by the rules but the app never writes it; the `firestore.rules` and `proguard-rules.pro` headers still say SDK 35; nothing in the repo deploys Firebase Hosting. | Remove `audit_logs` or start using it; fix the headers; document the Hosting deploy |

---

## 4. Target operating model for agentic development

### 4.1 Documentation that stays true

```mermaid
flowchart TB
    subgraph L0["Always loaded, under 250 lines"]
        AG["AGENTS.md<br/>invariants · glossary · recipes · exact commands"]
        CL["CLAUDE.md / GEMINI.md<br/>one line: @AGENTS.md"]
    end
    subgraph L1["Truth for shapes = the code"]
        CODE["domain/repository/*.kt · domain/model/*<br/>FirestoreSchema.kt · ScreenRoute.kt · strings.xml"]
    end
    subgraph L2["Intent & decisions (load per task)"]
        ADR["docs/adr/NNNN-*.md"]
        WIRE["docs/firestore-schema.md<br/>(wire contract, checked by a test)"]
        UI["UI spec + Design_Tokens.md"]
        FEAT["docs/features/*.md"]
    end
    subgraph AR["Archive (never guides work)"]
        OLD["merged plans · old PRD/FSD · audits"]
    end
    CL --> AG --> CODE
    AG --> L2
    L2 -.-> CODE
```

Rules for keeping it true:
1. **Docs don't duplicate code.** No pasted Gradle files, no copied interfaces, no file counts. Link to the file instead.
2. **Shapes are checked by tests.** For example, a test reads `FirestoreSchema` and fails when `docs/firestore-schema.md` lacks one of its fields. `WordingTest` and `PlayDataSafetyTest` already prove this works.
3. **Every decision is an ADR.** It is short and dated, and later ADRs supersede it rather than edit it.
4. **Plans are temporary.** Once a plan's PR merges, the plan moves to the archive.
5. **Every PR touching a contract updates the doc in the same PR.** Add this as a PR template checkbox and a reviewer-persona rule.

### 4.2 Guardrails ordered by strength

| Strength | Mechanism | Use for |
|---|---|---|
| Strongest | Compiler: types and module boundaries | `ReportGenerator` interface, `memberDocId` vs `memberCode` value classes, `:domain` module (later) |
| Strong | Tests: Konsist architecture tests, rules tests, Roborazzi verify, doc-sync tests | Layer rules, BaseViewModel use, Clock use, schema/doc sync, UI regressions |
| Medium | Lint, detekt, `verify.sh` in CI | Style, warnings, money and delete greps |
| Weak | AGENTS.md prose | Intent, vocabulary, recipes |
| Weakest | Memory of a past session | Nothing important |

Today most rules sit in the two weakest tiers. The plan below moves each one as high as it can go.

### 4.3 Recipes AGENTS.md should carry

Recipes, not essays, so that each agent produces the same shape of code:

- **Add a screen:** `XContract.kt` (State/Action/Effect) → `XViewModel : BaseViewModel` reading `toRoute<ScreenRoute.X>()` → `XScreen.kt` with `XRoute` (`CollectEffects` + `ScreenWithSnackbar`) and a stateless `XScreen` → route in `ScreenRoute.kt` and `FundCircleNavHost.kt` → strings with the screen's prefix → ViewModel test, Robolectric screen test, Roborazzi capture.
- **Add a write:** domain use case (validation and the `FundCircleError`) → repository method returning `Result<WriteStatus>` → batch builder in the data source using `FirestoreSchema` and `FieldValue.increment` → rules change plus allow/deny tests in `firestore-tests/` → update the schema doc.
- **Add a field:** DTO, then the mapper, then the domain model, then `FirestoreSchema`, then a `hasOnly` change in the rules and tests, then the schema doc.
- **Workflow:** a `feat|fix|docs|chore/<topic>` branch → `scripts/verify.sh` → PR from the template. Agents never commit to `main` (the hook enforces this).

---

## 5. Roadmap

Each step is a small PR that can be reviewed and reverted on its own. The order matters: put the safety nets in first, then refactor under them.

```mermaid
flowchart LR
    P0["Phase 0<br/>Truthful docs<br/>(1–2 PRs)"] --> P1["Phase 1<br/>Guardrails<br/>(3 PRs)"]
    P1 --> P2["Phase 2<br/>Bug fixes<br/>(2–3 PRs)"]
    P1 --> P3["Phase 3<br/>One way to do each thing<br/>(5–6 PRs)"]
    P3 --> P4["Phase 4<br/>Upgrades & release<br/>(3–4 PRs)"]
    P4 --> P5["Phase 5 (optional)<br/>:domain module, renames"]
```

### Phase 0: docs that tell the truth (no code changes)
1. **Rewrite AGENTS.md (target 200-250 lines):**
   - the 7 invariants, with the Invariant 3 exceptions (`/users`, `/circle_counts`) listed;
   - the new precedence rule (D3);
   - the generated package tree;
   - the glossary (N1, N2), including the three member IDs;
   - the recipes (§4.3);
   - the exact commands from CI, plus fresh-clone setup;
   - "No notifications in v1".
2. Add `CLAUDE.md` and `GEMINI.md` (`@AGENTS.md`). Reduce README and CONSTRAINTS.md to links. Fix the PR template.
3. Archive the merged plans, `tasks/`, the stale Figma links and the `webperf` command. Mark the account-deletion spec Approved.
4. Shrink the API spec to the wire contract (§4) and the architecture doc to topology, rules and indexes. Replace the pasted code with links.
5. Add `docs/adr/` with five short ADRs: on-device CSV, no FCM or Analytics, whole-integer money, void instead of delete (with the account-deletion exception), and the Firestore Spark-plan backend.
6. Prune the irrelevant `.agents/skills`. Give the personas the invariants. Move the local ignores into `.gitignore`.

### Phase 1: guardrails (before any refactor)
1. **Konsist architecture tests (T1)**, each with an explicit allow-list for today's violations. The list may only shrink, which turns A1, A2, A3 and N6 into a visible to-do.
2. **One `verify.sh` for CI and local runs (T2)**, plus `lint { warningsAsErrors; baseline }` and detekt with a baseline.
3. **Roborazzi baselines committed and `verifyRoborazziDebug` in CI (T3).**

### Phase 2: correctness
1. B2: fail-closed reads (`get*` methods) in AddMember, CreateCircle and CircleLockGuard, with tests for the error path.
2. B3 and B4: errors created at their source, and one `FundCircleError → UiText` mapper.
3. B1 and B5: the `CollectEffects` helper, snackbars launched separately, and the Auth `awaitingSignIn` pattern. Add route-level effect tests.

### Phase 3: one way to do each thing
1. **Data:**
   - `FirestoreSchema`, generic listener helpers, and shared batch builders for leaving a circle and handing over admin (A4, A5, A7);
   - one error converter (A6);
   - one DTO → domain → item path (A8);
   - delete `MemberDto`.
2. **Domain:**
   - a `ReportGenerator` interface (A1) and interfaces for the presentation→data imports (A2);
   - the written use-case rule (A3);
   - `ToggleCircleLockUseCase`;
   - `Clock` everywhere (N6).
3. **Presentation:**
   - route arguments read with `toRoute` only, removing the `Init` actions and `KEY_*` constants (N3);
   - the `ScreenWithSnackbar` scaffold and the offline flag in `BaseViewModel` (N4);
   - an atomic `setState`.
4. **Strings:** `common_*` for shared strings and the prefix clean-up (N5), with a test that enforces the prefixes.
5. **Naming:** `memberDocId` and `memberCode` (N1). Then rename packages and routes to the spec words, one screen per PR (N2).
6. **Tests:** shared `testutil/Fixtures.kt` and fake repositories, and fill the data-source test gaps.

### Phase 4: platform and release
1. Kotlin, AGP and the `compilerOptions` DSL. Then the Compose BOM. Then the Firebase BoM, dropping the `-ktx` artifacts. Then replace alpha `security-crypto` with DataStore plus Keystore. Do each as its own PR, protected by the screenshot checks.
2. `versionCode` from the tag (T5), narrower ProGuard rules (T6), and release workflow gating (T10).
3. Rules: `hasOnly` on deposits and expenses, parameterised functions for the totals, deny tests (T7), and removal of the unused indexes.

### Phase 5 (optional, when the app grows)
- A pure-JVM `:domain` module (A10). Add `:feature:*` modules only if build times or team size demand it.
- A nested navigation graph scoped to the circle, so screens stop passing `fundId` around.

---

## 6. Keep these: they are already right

- Pure-Kotlin domain; `Long`-only money; atomic `FieldValue.increment` batches with `lastTxId` pairing; the void protocol; currency lock.
- `awaitSyncOrQueue` together with `WriteRejections`, a clean and tested pattern for offline writes.
- Type-safe `@Serializable` routes, back-stack rules in one place, and `CircleBackStackTest`.
- `WordingTest` and `PlayDataSafetyTest`, the model for "docs checked by tests".
- The Firestore rules design (whole-number amounts, no future dates, totals that move only with a matching deposit or expense, default deny) and its 146-case emulator suite in CI.
- The release guards: refusing a debug key, a placeholder Firebase config or an empty client ID, and cleaning up secrets.
- The redesign spec: concise, with an explicit wording section.

---

## 7. How this audit was done

Four read-only reviews ran in parallel: domain/data/core, presentation, docs/agent tooling and build/CI/rules. I then checked every High finding by hand against the code (B1, B2, B3, A1, A2, A3, N1, D1, D4). No Gradle build or device run was done. B5 is a code-reading finding and has not been reproduced.
