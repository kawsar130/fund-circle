# AGENTS.md

Instructions for every AI coding agent (Claude Code, Gemini, Codex, Cursor, Copilot, Antigravity) and every human working on this repo. `CLAUDE.md` and `GEMINI.md` load this file. Keep it under 300 lines: link to detail instead of copying it here.

**Fund Circle** is an Android app that gives a small group one shared record of the money it pools: deposits, expenses, a running balance, and who paid what. It has no server code of its own. The app talks straight to Firebase Auth and Cloud Firestore on the free Spark plan, and Firestore security rules enforce the money rules on the server.

Stack: Kotlin 2.4 (AGP 9 built-in Kotlin), Jetpack Compose with Material 3, Hilt (KSP), Navigation Compose with `@Serializable` routes, Coroutines and Flow, Firebase Auth (Credential Manager), Firestore, Crashlytics. Two Gradle modules: `:app`, the Android app, and `:domain`, the domain layer in plain Kotlin on the JVM ([ADR 0008](docs/adr/0008-pure-jvm-domain-module.md)). Min SDK 26, target SDK 37, compile SDK 37.2, JVM 17. The exact versions are in [gradle/libs.versions.toml](gradle/libs.versions.toml), [app/build.gradle.kts](app/build.gradle.kts) and [domain/build.gradle.kts](domain/build.gradle.kts).

---

## 1. Ground rules

1. **The 7 invariants (section 2) outrank everything,** including a user story, a spec or an older doc.
2. **For shapes, the code is the truth.** Interfaces, fields, routes, strings and versions are whatever the code says. Docs explain intent, the Firestore wire contract and decisions. If a doc disagrees with the code about a shape, trust the code, and fix the doc in the same PR.
3. **Load only what the task needs** (section 8). Never load all of `docs/`. Never let anything in `docs/archive/` guide work.
4. **Before writing new code, copy the pattern of the nearest good example.** The recipes in section 6 name those examples. Section 5 lists the known places where the code disagrees with itself; don't copy those.
5. **Never commit to `main`.** The pre-commit hook rejects it. Use a branch named `feat/…`, `fix/…`, `docs/…` or `chore/…`, and open a PR using [the template](.github/pull_request_template.md).
6. **A PR that changes a contract updates its doc in the same PR.** Contracts are the Firestore fields, the rules, wording and tokens.
7. **Record each lasting decision as a short ADR** in [docs/adr/](docs/adr/). Plans are temporary. Active plans live in `docs/superpowers/plans/` (the Gemini commands use `tasks/` instead). When a plan's PR merges, move it to `docs/archive/plans/`.

---

## 2. The 7 invariants

Checks already enforce several of these: [scripts/verify.sh](scripts/verify.sh), CI, the architecture tests (`ArchitectureTest`), the rules tests in [firestore-tests/](firestore-tests/), `WordingTest`, `StringNamesTest` and `PlayDataSafetyTest`. The rest are checked in review.

1. **Whole-number money.** Every amount, total and balance is a `Long` in whole currency units, and every amount is ≥ 1. `Double` and `Float` are never used for money. Decimals are rejected at input (`.00` is invalid). The currency (`BDT`, `USD` or `EUR`) is fixed when the circle is created and can never change.
2. **Stored totals, read once.** A circle's balance and totals, and a member's total, come from stored fields, never from adding up entries. Home reads them from **one** document. Every write that moves money updates the totals in the **same** batch with `FieldValue.increment()`, and the rules check that the two match (`lastTxId`). Reading lists for display is fine: recent entries, the members line, month subtotals over entries Activity has already loaded, and exports.
3. **Each circle lives under `/funds/{fundId}/…`.** That covers `members`, `members/{id}/kyc`, `deposits` and `expenses`. Queries never cross circles, with one exception: account deletion finds the person's member records with a collection-group query on `members` by email. The circle document holds `memberEmails`, so the rules can authorise without an extra `get()`. The only top-level collections are `/users/{uid}` (with `invitations`) and `/circle_counts/{email}`.
4. **Nothing is deleted.** An entry is corrected by reversing it: set `isVoid = true` with `voidReason`, `voidedAt` and `voidedBy`, and apply `FieldValue.increment(-amount)` in the same batch. A reversed entry stays visible, struck through, with the word "Reversed" and its reason. **The one exception:** deleting an account removes any circle that only ever had that person in it ([ADR 0004](docs/adr/0004-reverse-never-delete.md)). Those deletes live only in `AccountRemoteDataSourceImpl.kt`.
5. **Offline first.** Firestore uses a 100 MB persistent cache and `NetworkMonitor` reports connectivity. When offline, a quiet line reads "Offline. Showing saved data." An entry saved offline shows "Waiting to sync" until the server confirms it. Writes use `awaitSyncOrQueue`, and a later rejection surfaces through `WriteRejections`.
6. **No hardcoded text.** All user-facing text is in [strings.xml](app/src/main/res/values/strings.xml). ViewModels never touch `Context` and never emit a raw `String` for display: they emit `UiText`. Never show `Throwable.message` to the user. The wording rules are in the UI spec, section 7.
7. **Tokens only.** Colours come from `MaterialTheme.colorScheme` or `FundCircleTheme.colors` ([Design_Tokens.md](docs/Design_Tokens.md)). No hex values outside `presentation/theme/`; the Google brand mark is the one exception. Touch targets are ≥ 40 dp, and 48 dp for primary actions. Every `LazyColumn` item uses `Modifier.animateItem()`. `dynamicColor` stays off.

Other fixed decisions: on-device CSV export through `FileProvider` ([ADR 0001](docs/adr/0001-on-device-csv-export.md)). Signing out erases the offline cache and exported CSVs, after warning about changes still waiting to sync ([ADR 0010](docs/adr/0010-sign-out-erases-the-phones-copy.md)). No FCM, Analytics, deep links or notifications in v1 ([ADR 0002](docs/adr/0002-no-fcm-or-analytics.md)); `FundCircleApplication` creates a notification channel, but nothing posts to it.

---

## 3. Glossary: UI words and code words

The UI wording follows the redesign spec. Every screen and the reversal now use the spec's words in code (audit item N2). A few older names remain, such as `FundCircle` and `fund` for Circle, and Firestore's field names never change. **Use the UI word in strings and the code word in identifiers.**

| UI word | Code name(s) | Firestore |
|---|---|---|
| Circle | `FundCircle`, `fund`, `fundId`, `FundRepository` | `/funds/{fundId}` |
| Your circles | `yourcircles`, `YourCircles*` (`YourCirclesScreen`, `YourCirclesViewModel`, `ScreenRoute.YourCircles`, `NavigateToYourCircles`, `CircleNavigation.returnToYourCircles`) | n/a |
| Home | `home`, `Home*` (`HomeScreen`, `HomeViewModel`, `ScreenRoute.Home`, `HomeEntries`, `HomeLayout`) | circle doc totals |
| Activity | `activity`, `Activity*` (`ActivityScreen`, `ActivityViewModel`, `ScreenRoute.Activity`, `ActivityList`); the CSV export is `LedgerCsvGenerator` | `deposits`, `expenses` |
| Entry | `entry`, `Entry*` (`EntryScreen`, `EntryViewModel`, `ScreenRoute.Entry`, `EntryFacts`); a list row is still `TransactionItem` | a deposit or expense doc |
| New entry | `newentry`, `NewEntry*` (`NewEntrySheet`, `NewEntryViewModel`, `NewEntryMode`); saved by `RecordDeposit/ExpenseUseCase` | n/a |
| Deposit / Expense | `Deposit`, `Expense` | `deposits/{id}`, `expenses/{id}` |
| Reverse entry, "Reversed" | `ReverseEntryUseCase`, `Reversal`, `isReversed`, `reversalReason`, `reversedAt`, `reversedBy`, `WriteKind.REVERSAL`; only the DTOs and `FirestoreSchema` keep the Firestore names (`ArchitectureTest` checks) | `isVoid`, `voidReason`, `voidedAt`, `voidedBy` |
| Members, Member | `CircleMember`, `members`, `MembersRoster*`, `MemberDetail*` (older code says "stakeholder") | `members/{memberDocId}` |
| Add member | `AddMemberUseCase` → `MemberRepository.inviteMember` | new member doc, the circle's `memberEmails`, and `/circle_counts/{email}` (one batch) |
| My details | `mydetails`, `MyDetails*` (`MyDetailsScreen`, `MyDetailsViewModel`, `ScreenRoute.MyDetails`, `NavigateToMyDetails`), `MemberKyc` | `members/{id}/kyc/identity` |
| Circle settings | `settings`, `CircleSettingsScreen` | n/a |
| New circle | `create`, `CreateCircle*` | n/a |
| Sign in | `auth`, `ScreenRoute.Welcome`, `SignInContent` | Firebase Auth |
| Lock circle | `toggleCircleLock`, `isLocked`, `CircleLockGuard` | `isLocked` |

**A member has three IDs.** The Kotlin names say which one they hold; Firestore keeps the older field names, which only the DTOs use. Never name anything `memberId` (`ArchitectureTest` fails on it).

| Meaning | Where it appears | Example |
|---|---|---|
| Member **document ID** | `memberDocId`: `CircleMember.memberDocId`, `Deposit.memberDocId`, `ScreenRoute.MemberDetail.memberDocId`, repository parameters. Stored as the member's `userId` field and a deposit's `memberId` field | Firebase uid for the creator; a **random UUID** for anyone added later, kept even after they sign in (people are matched by email) |
| Member **display code** | `memberCode`: `CircleMember.memberCode`. Stored as the member's `memberId` field | `"FC-001"` (the circle's creator gets `FC-001`; codes count up from there) |
| **Email** | `CircleMember.email`, `memberEmails[]` | always normalised with `normalizedEmail()` |

---

## 4. Code map

Both modules use the package `com.fundcircle.app`. `:app` is `app/src/main/java/com/fundcircle/app/`. `:domain` is `domain/src/main/kotlin/com/fundcircle/app/`: it holds `domain/` and the two core interfaces marked `[:domain]`.

```
FundCircleApplication.kt  MainActivity.kt
core/
  auth/        GoogleAuthClient (Credential Manager picker, called from the sign-in screens)
  common/      UiText, Clock [:domain], ClockModule, DateUtils, AmountFormatter, WriteRejections, DispatchersModule
  database/    Firestore provider (100 MB cache)
  di/          Hilt bindings: AuthModule, FundModule, MemberModule, TransactionModule
  files/       ReportFileManager (export cache and FileProvider share URI)
  network/     NetworkMonitor [:domain], ConnectivityManagerNetworkMonitor, NetworkModule
  security/    KeystoreSessionCipher (AES-GCM, Keystore key) for the session DataStore, SessionKeys, PrivacyMaskUtils
  theme/       night mode / appearance preference
domain/                       [:domain] pure Kotlin: no android.*, no Firebase
  model/       entities, enums, FundCircleError, WriteStatus, EntryDates (no future dates)
  repository/  interfaces the data layer implements, including ReportGenerator
  usecase/     one class per operation, plus CircleLockGuard and DeletionPlanner
data/
  datasource/remote/  Firestore and Auth access: *RemoteDataSource(Impl); FirestoreSchema (every collection and field name),
                      FirestoreListeners (observeList / observeDocument), MembershipWrites (leave, hand-over),
                      FirestoreWrites (awaitSyncOrQueue), CircleCounts
  datasource/local/   session storage, Firestore cache eraser
  dto/                Firestore DTOs, with their toDomain()/toDto() mappers in the same file
  reports/            LedgerCsvGenerator (implements ReportGenerator)
  repository/         *RepositoryImpl; DomainErrors (the one Firebase → FundCircleError mapping)
presentation/
  common/      BaseViewModel, MVI marker interfaces, formatters, UiText helpers
  components/  shared composables (rows, buttons, chips, sheets, TopBar, StatusLine …)
  navigation/  ScreenRoute, FundCircleNavHost, CircleNavigation (back-stack rules)
  theme/       Color, Type, Shape, DesignTokens, Theme
  screens/     account activity auth create entry home members members/detail mydetails newentry settings yourcircles
```

Tests mirror this tree: `domain/src/test/kotlin/…` for `:domain` (plain JVM, no Robolectric) and `app/src/test/java/…` for the rest. The sample-data builders and `FakeNetworkMonitor` (`testutil/Fixtures.kt`) are `:domain`'s test fixtures, in `domain/src/testFixtures/`, and both modules' tests use them. App-only helpers (`Screenshots.kt`, the session fakes) are in `app/src/test/…/testutil/`. Firestore rules tests live in `firestore-tests/`.

---

## 5. Layer rules

Dependencies flow `presentation → domain ← data`. `core` may be used by all three.

- `domain` imports nothing from `android.*`, `androidx.*`, Firebase, `data` or `presentation`. The compiler enforces this: `domain` is the `:domain` module, whose only dependencies are `javax.inject` and `kotlinx-coroutines-core`. The only core types it uses are `Clock` and `NetworkMonitor`, which live in `:domain` for that reason. A domain file never goes in `:app`, and nothing else goes in `:domain`.
- `presentation` imports `domain` and `core`, never `data`. ViewModels never use `Context`.
- `data` implements the `domain/repository` interfaces, and nothing outside `data` uses a data source.
- **Writes** always go through a use case. **Reads** may come from a repository's `observe*` method.
- Failures are reported as `Result.failure(FundCircleError.…)`. Use cases never fail with a raw `IllegalStateException`, `IllegalArgumentException`, `checkNotNull` or `error()`; `ArchitectureTest` checks.

These rules are tests: [ArchitectureTest.kt](app/src/test/java/com/fundcircle/app/architecture/ArchitectureTest.kt) covers both modules. It checks the imports of each layer, which module each layer is in, `BaseViewModel` and a Contract for every ViewModel, `operator fun invoke` on every use case, no floating-point money, `Clock` for the time, that presentation never shows `Throwable.message`, one way to collect effects, show messages, read route arguments and track the offline flag, that presentation never depends on the repositories that write circle data, and the data layer's single schema, listener helpers and error mapping. Where code breaks a rule today, the test has an allow-list that may **only shrink**: a new violation fails the build, and so does an entry that has been fixed and not removed. Never add an entry to make a test pass.

**Known violations.** None in the layer rules. The N2 renames the audit planned are done; the older names the glossary still lists are not scheduled. All five phases of [the audit](docs/audits/2026-12-06-agentic-readiness-audit.md) are done; it records what changed and the one item still blocked (Kotlin 2.5).

---

## 6. Recipes

### Add a screen

Model it on **Settings** (`presentation/screens/settings/`):
1. `XContract.kt`: `data class XUiState : UiState`, `sealed interface XUiAction : UiAction`, `sealed interface XUiEffect : UiEffect`.
2. `XViewModel.kt`: `@HiltViewModel class XViewModel @Inject constructor(…, savedStateHandle: SavedStateHandle) : BaseViewModel<…>(XUiState())`. Read the route only as `savedStateHandle.toRoute<ScreenRoute.X>()`: no `KEY_*` names and no `Init` action. A screen inside a circle reads the circle as `savedStateHandle.toRoute<ScreenRoute.Circle>().fundId`; its own route never carries `fundId`, only its own IDs (Entry's `txId`, Member's `memberDocId`). A sheet is not a route, so the screen that opens it passes the circle in an `Open` action. Set the offline flag with `observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }`. Map failures to words with your screen's specific cases first, then `error.toUiText(fallback = R.string.x_error_loading)` (`presentation/common/ErrorText.kt`).
3. `XScreen.kt`: a stateful `XRoute(onNavigate…, viewModel = hiltViewModel())` that takes no route arguments, plus a stateless `XScreen(state, onAction)`. Carry out effects with `CollectEffects(viewModel.uiEffect) { effect -> … }`. If the screen shows messages, use `val messages = rememberScreenMessages()`, wrap the screen in `ScreenWithSnackbar(messages) { … }`, and show each message with `messages.show(text)`, which never holds up the effects behind it.
4. Add a `@Serializable` entry to `ScreenRoute.kt` and a destination to `FundCircleNavHost.kt`: `composable<ScreenRoute.X>` outside a circle, or `circleScreen<ScreenRoute.X>(navController)` inside the `navigation<ScreenRoute.Circle>` graph, which gives the screen's ViewModels the circle's `fundId` (`presentation/navigation/CircleScope.kt`). Only `presentation/navigation/` looks up back-stack entries. If the back stack changes, update `CircleNavigation.kt` and `CircleBackStackTest`.
5. Add strings to `strings.xml` in the screen's section, with the screen's prefix. Text that more than one screen shows goes under `common_` or `error_`. `StringNamesTest` lists every prefix and fails when a screen's string is used anywhere else.
6. Add tests: `XViewModelTest` (MockK, Turbine, `Dispatchers.setMain`; run it with `RobolectricTestRunner` and build the handle as `SavedStateHandle(route = ScreenRoute.X(…))`, or for a circle screen as `circleHandle(fundId, ScreenRoute.X(…))` from `testutil/CircleRoutes.kt`, because `toRoute` needs a real `Bundle`), a Robolectric `XScreenTest`, and a Roborazzi capture saved to `"$SCREENSHOTS/x_light.png"`. Record it with `./gradlew recordRoborazziDebug` and commit the image. Build sample data with the builders in `testutil/Fixtures.kt` (`domain/src/testFixtures/`: `aCircle`, `aMember`, `aDeposit`, …) and use `FakeNetworkMonitor`. Never call a model's constructor in a test; `ArchitectureTest` checks.

### Add a write (anything that changes Firestore)

1. **Use case** in `domain/usecase/` (the `:domain` module, `domain/src/main/kotlin/…`): validate the input, apply `CircleLockGuard` if the action is blocked while the circle is locked, and return `Result<…>` failing with a `FundCircleError`. Give it an `@Inject constructor`; Hilt in `:app` builds it. Model it on `RecordDepositUseCase`, and test it in `domain/src/test/` like `RecordDepositUseCaseTest`.
2. **Repository** method in `domain/repository/` (`:domain`), implemented in `data/repository/` (`:app`). A money write returns `Result<WriteStatus>`.
3. **Data source:** build one `WriteBatch` that holds the document change **and** every total it moves (`FieldValue.increment`, plus `lastTxId` for money), naming fields through `FirestoreSchema`. Commit it with `awaitSyncOrQueue` (`FirestoreWrites.kt`). Model it on `TransactionRemoteDataSourceImpl.recordDeposit`. If another flow writes the same thing, build the batch contents once and share them, as `MembershipWrites` does. Map failures in the repository with `toDomainError()`.
4. **Rules:** change `firestore.rules`, and add allow **and** deny cases to `firestore-tests/rules.test.mjs`.
5. **Docs:** update the wire contract in [the API spec](docs/Fund_Circle_API_Specification_v1.0.md).

### Add a Firestore field

Change these together, in one PR:
1. The DTO in `data/dto/` and its mapper in the same file.
2. The domain model (`:domain`), and its builder in `testutil/Fixtures.kt`.
3. The field's name in `FirestoreSchema`.
4. The rules: the `hasOnly([...])` list and the type check.
5. A rules test.
6. The field table in the API spec.

### Add or change user-facing text

1. Add the string to `strings.xml`, in its family's section: the screen's prefix, or `common_` / `error_` when more than one screen shows it. Reuse a shared string before adding one with the same text.
2. Expose it from the ViewModel as `UiText.StringResource(R.string.x)`.
3. Check the wording against UI spec section 7. `WordingTest` fails on words the spec banned.
4. If the text appears in the Play listing or the privacy policy, update `docs/playstore/` too.

---

## 7. Commands

Fresh clone:

```bash
git config core.hooksPath .githooks
```

```bash
cp app/google-services.placeholder.json app/google-services.json
```

The placeholder is enough to build, run the tests and lint. To run against real data, use your own `google-services.json` and set `WEB_CLIENT_ID` in `local.properties` (see [local.properties.example](local.properties.example)).

Before pushing (the pre-push hook runs this, and CI runs the same checks). It covers the invariant greps, the string check, the unit tests of both modules (including the architecture and string tests and the screenshot comparison) and lint:

```bash
./scripts/verify.sh
```

The static checks only, without Gradle:

```bash
./scripts/verify.sh --static
```

Single steps. `testDebugUnitTest` and `verifyRoborazziDebug` run only `:app`'s tests; the domain tests are `:domain:test`:

```bash
./gradlew :domain:test
```

```bash
./gradlew :domain:test --tests '*RecordDepositUseCaseTest'
```

```bash
./gradlew testDebugUnitTest
```

```bash
./gradlew testDebugUnitTest --tests '*ActivityViewModelTest'
```

```bash
./gradlew lintDebug
```

```bash
./gradlew assembleRelease
```

The release build checks the R8 rules. Firestore rules tests use the emulator and need Node 22 and Java 17:

```bash
cd firestore-tests && npm ci && npx firebase --config ../firebase.json emulators:exec --only firestore --project demo-fundcircle "npm test"
```

Run on a device or emulator:

```bash
./gradlew installDebug
```

Inspect the running app's layout, or render Compose previews:

```bash
android layout
```

```bash
android preview --help
```

**Screenshots.** The reference images are committed in `app/src/test/screenshots/`, and `verify.sh` and CI compare every screen against them. After an intended UI change, re-record the images and commit them with the code:

```bash
./gradlew recordRoborazziDebug
```

When a comparison fails, the differences are written to `app/build/outputs/roborazzi/`; CI uploads them as the `roborazzi-differences` artifact. Tests run in UTC with the en-US locale on every machine. Every capture passes `SCREENSHOT_OPTIONS`, which absorbs the tiny anti-aliasing differences between macOS and Linux (at most 3/255 per channel) while still failing any visible change.

**Lint.** Any new warning fails the build. The warnings that existed when this was turned on are listed in `app/lint-baseline.xml`. When you fix one, regenerate the file with `./gradlew updateLintBaseline`; never regenerate it to hide a new warning. The baseline matches warnings by file path, so when you move a file that has a baselined warning, edit that entry's `file=` path rather than regenerating.

CI ([ci.yml](.github/workflows/ci.yml)) runs `scripts/verify.sh --static`, the rules suite, `verifyRoborazziDebug` (all unit tests plus the screenshot comparison), `lintDebug`, `assembleDebug` and `assembleRelease`. Pushing a `v*` tag runs [release.yml](.github/workflows/release.yml); see the README for its secrets.

---

## 8. Which doc to read for which task

| Task | Read |
|---|---|
| Firestore fields, writes, queries, rules, errors | [docs/Fund_Circle_API_Specification_v1.0.md](docs/Fund_Circle_API_Specification_v1.0.md) |
| Topology, layers, offline sync, build, CI, security | [docs/Fund_Circle_System_Architecture_and_Tech_Stack_v1.0.md](docs/Fund_Circle_System_Architecture_and_Tech_Stack_v1.0.md) |
| Any screen, wording or navigation | [docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md](docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md) and the mockup [docs/design/mockups/direction-c.html](docs/design/mockups/direction-c.html) |
| Colours, type, spacing, shapes | [docs/Design_Tokens.md](docs/Design_Tokens.md) |
| User journeys and branching | [docs/Fund_Circle_User_Flowcharts_v1.0.md](docs/Fund_Circle_User_Flowcharts_v1.0.md) |
| Account deletion | [docs/superpowers/specs/2026-12-04-account-deletion-design.md](docs/superpowers/specs/2026-12-04-account-deletion-design.md), [docs/playstore/Account_Deletion_Runbook.md](docs/playstore/Account_Deletion_Runbook.md) |
| Play listing, privacy, data safety | [docs/playstore/](docs/playstore/) |
| Release testing: test plan, test cases, bug log | [docs/qa/test-plan.md](docs/qa/test-plan.md) |
| Why something is the way it is | [docs/adr/](docs/adr/) |
| A new feature | [docs/features/README.md](docs/features/README.md), then this file |
| What the audit changed, and what is still blocked | [docs/audits/2026-12-06-agentic-readiness-audit.md](docs/audits/2026-12-06-agentic-readiness-audit.md) |

When two docs conflict, the order is: this file, then the UI spec (for screens and wording), then the API spec (for the wire contract), then the architecture doc, then the design tokens, then the flowcharts. The code decides questions of shape, as section 1 says.

---

## 9. Before you open a PR

- [ ] `./scripts/verify.sh` passes.
- [ ] The invariants hold. In particular: no `Double`/`Float` money, totals move in the same batch, no deletes, no hardcoded text, tokens only.
- [ ] Nothing new from section 5's list of violations was copied.
- [ ] Docs, rules and rules tests are updated with any contract change.
- [ ] New behaviour has tests (ViewModel, screen, use case or repository, and a rules test for a rules change).

## 10. Pitfalls

- **Never put a future date on an entry.** The use cases reject any date after now (`EntryDates.isInFuture`). The rules allow 5 minutes of clock skew. Inject `Clock` rather than calling `System.currentTimeMillis()`.
- **Never treat a failed read as an empty list.** If a check guards something the rules don't, a failed or empty read must fail the operation: see `AddMemberUseCase.readOrFail` (audit B2). Fail open only where the rules enforce the same check, and say so in a comment (`CircleLockGuard`, the five-circle limit in `CreateCircleUseCase`).
- **Anything a screen must survive rotation with is state, not an effect.** An effect is delivered once; a screen recreated mid-wait (for example, Google's picker) must find the wait in its state (`AuthUiState.awaitingGoogleSignIn`, `DeleteAccountUiState.awaitingSignIn`).
- **Don't ignore `Scaffold` inner padding.** The app is edge-to-edge.
- **Use `BackHandler` from `androidx.activity.compose`.** Predictive back is on.
- **Never add FCM, Analytics or a new permission without updating the policy docs first.** Update `docs/playstore/`, the hosted privacy page and the Data safety answers first; `PlayDataSafetyTest` will fail otherwise.
