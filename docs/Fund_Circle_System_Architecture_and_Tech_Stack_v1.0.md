# Fund Circle: System Architecture and Tech Stack

How Fund Circle is put together: services, Firestore layout, how balances stay correct without scanning the ledger, offline behaviour, code layers, build, security and tests. This document carries intent, topology and decisions. For exact shapes (versions, fields, rule bodies, signatures) the code is the truth; follow the links instead of expecting copies here.

## How to read this

- **Invariants.** The seven non-negotiable invariants are defined in [AGENTS.md](../AGENTS.md). This document refers to them by number and does not restate them.
- **Wire contract.** Document fields, DTOs, repository interfaces and the error taxonomy live in [Fund_Circle_API_Specification_v1.0.md](Fund_Circle_API_Specification_v1.0.md).
- **Package tree.** The package layout is in [AGENTS.md](../AGENTS.md) section 4 ("Code map"); the layer rules are in section 5.
- **UI, wording and tokens.** See the [redesign spec](superpowers/specs/2026-11-30-redesign-direction-c-design.md) and [Design_Tokens.md](Design_Tokens.md).
- **Play Store and privacy.** See [docs/playstore/](playstore/).
- **Decisions.** The reasons behind the big choices are in [docs/adr/](adr/).

---

## 1. System topology

Fund Circle is client-only: no app server and no Cloud Functions (there is no `functions/` directory; [firebase.json](../firebase.json) configures only Firestore, Hosting and the emulator). Who may write what is enforced by [firestore.rules](../firestore.rules). Nothing in the repo needs a paid Firebase plan.

```mermaid
flowchart LR
    subgraph Device["Android device"]
        App["Fund Circle app<br/>(Compose, Hilt, MVI)"]
        Cache[("Firestore persistent cache<br/>100 MB")]
        Prefs[("Session DataStore<br/>(Keystore AES-GCM)")]
        CSV["CSV export<br/>(cache dir + FileProvider)"]
        App --- Cache
        App --- Prefs
        App --- CSV
    end
    CM["Credential Manager<br/>(Google sign-in)"]
    Auth["Firebase Auth"]
    FS["Cloud Firestore<br/>+ firestore.rules"]
    Crash["Firebase Crashlytics"]
    Host["Firebase Hosting<br/>hosting/public"]
    App --> CM --> Auth
    App <--> FS
    App --> Crash
    Play["Google Play listing"] -.links to.-> Host
```

- **Firebase Auth:** Google sign-in through Credential Manager; the verified email is the member identity.
- **Cloud Firestore:** all circle data, the offline cache, and [firestore.rules](../firestore.rules) / [firestore.indexes.json](../firestore.indexes.json).
- **Crashlytics:** library and Gradle plugin are in [app/build.gradle.kts](../app/build.gradle.kts); no app code calls it directly.
- **Firebase Hosting:** serves the two static pages Google Play links to, `/privacy` and `/delete-account`, from [hosting/public/](../hosting/public/).

**Deliberately absent:** FCM and Firebase Analytics (see [ADR 0002](adr/0002-no-fcm-or-analytics.md) before adding either), and the `POST_NOTIFICATIONS` permission. CSV reports are built on the device by `data/reports/LedgerCsvGenerator.kt`.

---

## 2. Multi-tenant data layout

Each circle is a subtree under `/funds/{fundId}` (Invariant 3). Field lists are in the API specification; the tree below is verified against the data sources in [data/datasource/remote/](../app/src/main/java/com/fundcircle/app/data/datasource/remote/) and [firestore.rules](../firestore.rules).

```mermaid
flowchart TD
    F["/funds/{fundId}<br/>totals, memberEmails, adminId/adminEmail, isLocked, lastTxId"]
    F --> M["members/{memberDocId}<br/>role, status, totalContributed, depositCount"]
    M --> K["kyc/identity<br/>admin or the member only"]
    F --> D["deposits/{depositId}"]
    F --> E["expenses/{expenseId}"]
    U["/users/{uid}<br/>profile, createdCircleCount"] --> I["invitations/{id}<br/>never written; deleted with the account"]
    C["/circle_counts/{email}<br/>count (0..5), lastFundId"]
```

**Zero-get authorization.** Every circle document stores `memberEmails`, the lower-cased Google emails of its members. The rules' `isMemberOf(fund)` checks the caller's token email against that list, so authorising a read of the circle needs no extra lookup. Identity is the email, not the UID, because members are added by email before they sign in: an invited member's document ID is generated, the creator's is their UID. The admin matches `adminId == uid` or `adminEmail == email` (the latter after a transfer to an invited member).

**Top-level exceptions to the subtree rule:**

- `/users/{uid}`: owner-only profile, written at sign-in and incremented on circle creation. Its `invitations` subcollection is never written by the app.
- `/circle_counts/{email}`: how many circles list an email in `memberEmails`. It enforces the five-circle limit. Any signed-in user may read it (it holds only a number); it may move only by one, in the same batch that adds the email to a circle or removes it, and never past five.
- A collection-group read on `members` is allowed only for documents carrying the caller's own email. Account deletion uses it to find the person's records in every circle.

There is no `audit_logs` collection: it was allowed by the rules but never written, so it was removed.

---

## 3. Aggregate pipeline

Balances and totals come from the stored totals on `/funds/{fundId}` and on each member document, never from adding up entries (Invariant 2). Every write that changes money is one Firestore batch that:

1. creates or reverses the ledger document,
2. moves the circle totals with `FieldValue.increment`,
3. sets `lastTxId` on the circle to the ID of that ledger document, and
4. for deposits, moves the member's `totalContributed` and `depositCount`.

The rules check the pairing both ways: the circle-update case (`isTotalsMove(fundId, collection, reversing)`, one function for deposits, expenses and their reversals) requires the entry named by `lastTxId` to be created or voided in the same write with an amount equal to the change in totals, and the ledger rules (`validLedgerCreate`, `validVoidUpdate`) require `lastTxId` to name the entry and the totals to move by its amount. Neither a total nor an entry can change alone. The rules also require whole amounts of at least 1, dates no more than five minutes ahead, an unlocked circle, and for a reversal a reason of five or more characters with the admin's own email in `voidedBy`.

Any member may record a deposit. Only the admin may record an expense or reverse an entry. The code is in [TransactionRemoteDataSourceImpl.kt](../app/src/main/java/com/fundcircle/app/data/datasource/remote/TransactionRemoteDataSourceImpl.kt).

```mermaid
sequenceDiagram
    participant VM as ViewModel / UseCase
    participant DS as TransactionRemoteDataSourceImpl
    participant FS as Firestore (cache, then server)
    participant R as firestore.rules

    Note over VM,R: Record a deposit
    VM->>DS: recordDeposit(fundId, deposit)
    DS->>FS: batch: set deposit; fund totals +a, lastTxId = id; member +a, count +1
    FS->>R: commit
    R-->>FS: allow only if entry, totals and lastTxId agree on a

    Note over VM,R: Reverse an entry (admin)
    VM->>DS: reverseEntry(fundId, isExpense, txId, reason)
    DS->>FS: read entry (server if online, else cache): amount, memberId
    DS->>FS: batch: void fields on entry; fund totals back by a, lastTxId = txId; deposit only: member -a, count -1
    FS->>R: commit
    R-->>FS: allow only if entry goes active to void and totals move by its amount
```

Reversal is a batch, not a transaction, so it works offline; the rules reject a second reversal of the same entry.

---

## 4. Offline-first behaviour

- **Cache.** `core/database/DatabaseModule.kt` configures Firestore with `PersistentCacheSettings` of 100 MB (Invariant 5). Signing out and deleting the account erase it (`FirestoreLocalDataEraser`: terminate, `clearPersistence`, then the app restarts). Sign-out first waits up to 3 seconds for pending writes and warns if any remain ([ADR 0010](adr/0010-sign-out-erases-the-phones-copy.md)).
- **Connectivity.** `NetworkMonitor` (`core/network/`; the interface is in `:domain`, the implementation in `:app`) exposes `isOnline: Flow<Boolean>`, implemented with `ConnectivityManager` callbacks in `ConnectivityManagerNetworkMonitor`.
- **Writes that queue.** Ordinary writes go through `awaitSyncOrQueue` in [FirestoreWrites.kt](../app/src/main/java/com/fundcircle/app/data/datasource/remote/FirestoreWrites.kt). If the device is offline, or the server has not acknowledged within 4 seconds, the write is reported as `WriteStatus.PENDING_SYNC` and syncs in the background; the UI shows "Waiting to sync" from the document's `hasPendingWrites()` metadata. A rejection that arrives in time is thrown to the caller.
- **Late rejections.** If the server later rejects a write the app already reported as saved, a failure listener sends its `WriteKind` to the singleton [WriteRejections](../app/src/main/java/com/fundcircle/app/core/common/WriteRejections.kt) channel. `WriteRejectionViewModel` (app-wide, hosted by `MainActivity`) queues a notice for each one until the person dismisses it.
- **Writes that wait for the server.** Account deletion (`AccountRemoteDataSourceImpl.kt`) runs only online, reads with `Source.SERVER` and awaits every commit, so a stale cache cannot misclassify a circle. The sign-in profile upsert (`AuthRemoteDataSourceImpl.kt`) also awaits.

Queued: new circle, add or rejoin member, member status, leave, lock, admin transfer, own KYC details, deposit, expense, reversal.

---

## 5. Android client architecture

### 5.1 Layers

```mermaid
flowchart LR
    P["presentation<br/>Compose screens, ViewModels, navigation, theme"]
    D["domain<br/>models, repository interfaces, use cases"]
    DA["data<br/>repository impls, remote/local data sources, DTOs, reports"]
    C["core<br/>common, network, security, database, di, theme"]
    P --> D
    DA --> D
    P --> C
    DA --> C
    D --> C
```

**Intended rule.** Presentation depends on domain and core. Data implements domain interfaces and depends on core. Domain is pure Kotlin with no Android SDK and no dependency on data or presentation; the only core types it uses are the `Clock` and `NetworkMonitor` interfaces. Hilt modules in core are the only place that knows both an interface and its implementation.

**Modules** ([ADR 0008](adr/0008-pure-jvm-domain-module.md)). The layers live in two Gradle modules:

```mermaid
flowchart LR
    App[":app (Android application)<br/>presentation, data, core, Hilt modules"]
    Domain[":domain (Kotlin JVM library)<br/>domain/model, domain/repository, domain/usecase<br/>+ core/common/Clock, core/network/NetworkMonitor"]
    App -->|implementation| Domain
```

- `:domain` ([domain/build.gradle.kts](../domain/build.gradle.kts)) applies only the Kotlin JVM plugin. Its dependencies are `javax.inject` and `kotlinx-coroutines-core`, so the compiler enforces the domain's layer rule: no Android, AndroidX or Firebase class is on its classpath, and nothing in it can see `data` or `presentation`.
- `Clock` and `NetworkMonitor` moved into `:domain` because use cases need them; they keep their `core.common` and `core.network` packages, so every layer imports them as before. Their Android bindings (`ClockModule`, `NetworkModule`, `ConnectivityManagerNetworkMonitor`) stay in `:app`. The entries' no-future-dates rule is `domain/model/EntryDates`; `DateUtils` (display formatting and date-picker conversions) stays in `:app`.
- Packages did not change: the domain is still `com.fundcircle.app.domain.*`.
- There are no feature modules: at this size they would add build configuration without a matching gain.

These rules hold with no exceptions, and `ArchitectureTest` fails the build on a new violation; it covers the production code of both modules. Android platform helpers that screens call directly live in core, not data: `core/auth/GoogleAuthClient` (the Credential Manager picker) and `core/files/ReportFileManager` (the export cache and share URI). Report text is built behind the domain interface `ReportGenerator`, implemented by `data/reports/LedgerCsvGenerator`. The use cases (31 today) are the files in [domain/usecase/](../domain/src/main/kotlin/com/fundcircle/app/domain/usecase/); that folder is the list.

### 5.2 Dependency injection

Hilt, with every module in `SingletonComponent`. The use cases in `:domain` have `@Inject` constructors (`javax.inject`); `:domain` runs no annotation processor, and Dagger generates their factories when it compiles the Hilt components in `:app`. `ClockModule` (`core/common/`) provides `Clock.SYSTEM`. `core/di/` holds `AuthModule`, `FundModule`, `MemberModule` and `TransactionModule`, which `@Binds` each data source and repository implementation to its interface. Infrastructure modules sit beside what they provide: `DatabaseModule` (Firestore, Auth), `NetworkModule` (`NetworkMonitor`), `SecurityModule` (the Keystore `SessionCipher`, plain `@AppPreferences` prefs, `CredentialManager`), `SessionStoreModule` in `core/di/` (the encrypted session DataStore) and `DispatchersModule` (`@IoDispatcher`, `@DefaultDispatcher`, `@MainDispatcher`, and the `@ApplicationScope` coroutine scope).

### 5.3 MVI

Every screen ViewModel extends [BaseViewModel](../app/src/main/java/com/fundcircle/app/presentation/common/BaseViewModel.kt)`<State : UiState, Action : UiAction, Effect : UiEffect>`:

- state is a `StateFlow` updated through `setState { copy(...) }`;
- the screen sends intents to `onAction(action)`;
- one-shot effects (navigation, messages) go through a buffered `Channel`, exposed with `receiveAsFlow()`. A route carries them out with `CollectEffects` (`presentation/common/`), which takes them only while the screen is started, and shows messages through `ScreenWithSnackbar` (`presentation/components/`);
- the offline flag comes from `BaseViewModel.observeConnectivity`.

A screen folder normally holds three files: `XContract.kt` (State, Action and Effect types), `XViewModel.kt` and `XScreen.kt` (or `XSheet.kt` for bottom sheets). ViewModels emit `UiText`, never raw strings or `Context` (Invariant 6).

### 5.4 Navigation

- Routes are `@Serializable` types in [ScreenRoute.kt](../app/src/main/java/com/fundcircle/app/presentation/navigation/ScreenRoute.kt) (Navigation Compose type-safe routes). The open circle is a nested graph, `navigation<ScreenRoute.Circle>`, whose route holds the `fundId` once; it starts at Home, and the screens inside carry only their own IDs (Entry's `txId`, Member's `memberDocId`). Each screen in the graph is added with `circleScreen` ([CircleScope.kt](../app/src/main/java/com/fundcircle/app/presentation/navigation/CircleScope.kt)), which gives its ViewModels the graph's arguments as defaults. A ViewModel reads its arguments only with `savedStateHandle.toRoute<...>()` (the circle with `toRoute<ScreenRoute.Circle>()`), and route composables take none. Bottom sheets are not routes: the screen that opens one passes the circle in an `Open` action.
- [FundCircleNavHost.kt](../app/src/main/java/com/fundcircle/app/presentation/navigation/FundCircleNavHost.kt) builds the graph, starting at `Welcome`.
- [CircleNavigation.kt](../app/src/main/java/com/fundcircle/app/presentation/navigation/CircleNavigation.kt) owns the back-stack rule (Your circles, Home, circle screens, detail screens): inside a circle Back ends at Your circles, and Back from Your circles leaves the app. A cold start with a remembered circle puts Your circles under Home; switching circle clears the stack to Your circles alone.

---

## 6. Build and platform

| Item | Value |
| --- | --- |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37.2 (Compose needs 37.1+; targetSdk 37 is Android 17) |
| Java and JVM target | 17 |
| Kotlin | 2.4.21, compiled by AGP's built-in Kotlin (no `kotlin-android` plugin); KSP 2.3.15; `compilerOptions` DSL |
| Android Gradle Plugin | 9.5.3 (Gradle 9.9.3) |
| Compose BOM | 2026.12.00 |
| Firebase BoM | 35.2.0 (main modules; the `-ktx` artifacts are gone) |
| Hilt | 2.61, with KSP |
| Roborazzi | 1.81.0 (Robolectric 4.13, Android 14 runtime) |

Authoritative values: [gradle/libs.versions.toml](../gradle/libs.versions.toml), [app/build.gradle.kts](../app/build.gradle.kts) and [domain/build.gradle.kts](../domain/build.gradle.kts).

**Modules.** Two Gradle modules ([ADR 0008](adr/0008-pure-jvm-domain-module.md)): `:app`, the Android application, and `:domain`, a Kotlin JVM library (plugin `org.jetbrains.kotlin.jvm`, Java 17 bytecode) that `:app` depends on. The root build script puts the Kotlin Gradle plugin on the classpath at the catalog's Kotlin version, so `:domain` applies the plugin by ID without a version. `:domain` also applies `java-test-fixtures`: its test fixtures (`domain/src/testFixtures/`, the sample-data builders) are shared with `:app`'s tests through `testFixtures(project(":domain"))`. Lint runs on `:app` only.

**Secrets.** `WEB_CLIENT_ID`, `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` are resolved in this order: Gradle `-P` property, then environment variable, then the git-ignored `local.properties`. Nothing secret is committed.

**Firebase config.** `app/google-services.json` is git-ignored: developers download their own, CI copies `app/google-services.placeholder.json` (project `fund-circle-mock`), and `release.yml` decodes the real one from a secret. A build that needs it fails with setup steps if it is missing.

**Versions.** `VERSION_NAME` (Gradle `-P` property, then environment variable, then `local.properties`) sets the version. `release.yml` sets it to the `v*` tag it builds. `v1.4.2` gives `versionName` `1.4.2` and `versionCode` `10402` (MAJOR × 10000 + MINOR × 100 + PATCH, with MINOR and PATCH at most 99), so a higher tag always gets a higher code. Any other form fails at configuration. Without it, builds are `1` / `1.0.0-dev`.

**Release safety guards.** `bundleRelease` (the Play AAB) refuses to run with the placeholder config, an empty `WEB_CLIENT_ID`, no `VERSION_NAME`, or incomplete release signing. Without signing secrets, other release builds use the debug key so CI's `assembleRelease` can still exercise R8.

**R8.** Release has `isMinifyEnabled = true` and `isShrinkResources = true` (full mode, the AGP default). The libraries' own consumer rules cover Firebase, coroutines, Compose, Hilt, Navigation, kotlinx-serialization and Credential Manager. [app/proguard-rules.pro](../app/proguard-rules.pro) adds only what the app's own code needs: the Firestore DTOs in `data/dto/` (built and read by reflection, so their constructors, fields, getters, setters and annotations keep their names), the three Firestore annotations they use, and `SourceFile`/`LineNumberTable` for Crashlytics. The `@Serializable` routes need no rule of their own. The merged rules R8 applied are in `app/build/outputs/mapping/release/configuration.txt` after a release build. Release unit-test variants are disabled; the debug unit tests are the gate.

---

## 7. Security

**Firestore rules** ([firestore.rules](../firestore.rules)), top to bottom: a header comment with the assumed data model; helper functions for identity (`isMemberOf`, `isAdminOf`), the account-deletion exception (`isOnlyEverMine`), the five-circle count and value checks (`isWholeAmount`, `notInFuture`); `/funds/{fundId}`, where create must pass `validNewFund` and every update must match one named case, with `fundId`, `currency` and `createdAt` never changeable; nested matches for `members` (with `kyc`), `deposits` and `expenses`, where `delete` is allowed only under the account-deletion exception; top-level `circle_counts`, owner-only `users`, and the collection-group `members` read; and a final `match /{document=**}` that denies everything else.

**Session storage** ([ADR 0006](adr/0006-session-in-datastore-with-keystore-key.md)). The session (ID token, UID, email, display name, photo URL, active circle) is a DataStore file, `files/datastore/fc_session.json.enc`: JSON encrypted with AES-256-GCM by `KeystoreSessionCipher`, whose key lives in the Android Keystore (alias `fc_session_key`) and never leaves it. Each write uses a fresh IV, stored with the ciphertext. Data that can't be decrypted (a lost key) or decoded reads as "signed out" through a `ReplaceFileCorruptionHandler`; it never crashes the app. The file is excluded from backup and device transfer. `SessionLocalDataSourceImpl` keeps the session in memory, writes saves in the background on the `@ApplicationScope` scope, and waits for the write when it clears the session. The one-time migration from the old `EncryptedSharedPreferences` file was removed once no install needed it, together with `security-crypto`. Non-sensitive settings use plain `fc_app_prefs`.

**Network.** The main [network_security_config.xml](../app/src/main/res/xml/network_security_config.xml) forbids cleartext for every host and trusts only system CAs. The debug variant's copy in `app/src/debug/res/xml/` allows cleartext only to `10.0.2.2`, `localhost` and `127.0.0.1` (the emulator suite) and trusts user CAs under `debug-overrides`.

**Backup.** The manifest sets `android:allowBackup="false"`; `backup_rules.xml` and `data_extraction_rules.xml` exclude all shared preferences, the Firestore offline cache (the `database` domain) and the encrypted session file from cloud backup and from device-to-device transfer, which Android 12+ can run even with `allowBackup="false"`.

**Components.** Only `MainActivity` is exported (launcher). The `FileProvider` (`${applicationId}.fileprovider`) is not exported, grants URI permissions per share, and exposes only `cache/exports/` and `cache/reports/`.

**Play Data safety.** [PlayDataSafetyTest.kt](../app/src/test/java/com/fundcircle/app/PlayDataSafetyTest.kt) reads the merged manifest and classpath under Robolectric to check the build matches the Play declarations: no advertising ID permissions, no notification or push-messaging permission, no Firebase Analytics or Messaging classes on the classpath, and no activity that opens web links. The declarations themselves are in [docs/playstore/](playstore/).

---

## 8. Testing and CI

### 8.1 What exists

| Suite | Where | Notes |
| --- | --- | --- |
| Domain unit tests | `domain/src/test/` (models and use cases) | Plain JVM, no Robolectric: JUnit 4, MockK, Truth, coroutines-test. Run with `./gradlew :domain:test` |
| Shared test fixtures | `domain/src/testFixtures/` (`testutil/Fixtures.kt`) | `aCircle`, `aMember`, `aDeposit`, … and `FakeNetworkMonitor`, used by both modules' tests. App-only helpers (`Screenshots.kt`, the session fakes) stay in `app/src/test/…/testutil/` |
| JVM unit tests | `app/src/test/` (data, presentation, core) | JUnit 4, MockK, Turbine, Truth, coroutines-test |
| Compose UI tests | `app/src/test/` | Robolectric, offline against the runtime jar staged by `prepareRobolectricRuntime` |
| Screenshot regression | `*ScreenshotTest.kt` | Roborazzi compares each screen with its committed reference in `app/src/test/screenshots/` (`verifyRoborazziDebug`; re-record with `recordRoborazziDebug`). Tests run in UTC and en-US on every machine |
| Architecture tests | `architecture/ArchitectureTest.kt` (in `:app`) | Konsist, over the production and test code of both modules: layer imports, the domain living in `:domain`, `BaseViewModel` and a Contract per ViewModel, use-case shape, no floating-point money, `Clock` for time. Each allow-list of today's violations may only shrink |
| Wording and policy checks | `WordingTest.kt`, `PlayDataSafetyTest.kt` | `WordingTest` reads `strings.xml` for emoji, retired engineer words and all-caps labels |
| Firestore rules suite | [firestore-tests/](../firestore-tests/) | `node:test` + `@firebase/rules-unit-testing` on the emulator (port 8089); `npm test` runs `rules.test.mjs` and `hosting.test.mjs`. Locally: `npm run test:emulator` |
| Local gate (also CI) | [scripts/verify.sh](../scripts/verify.sh) | Money-type grep, no `delete()` outside `AccountRemoteDataSourceImpl.kt`, R8 on, [check_hardcoded_strings.py](../scripts/check_hardcoded_strings.py), then `:domain:test`, `verifyRoborazziDebug` and `lintDebug`. `--static` runs only the checks that don't need Gradle |
| Lint | `app/build.gradle.kts` `lint {}` | Warnings are errors; existing ones are in `app/lint-baseline.xml`; the version-freshness checks are off |

When you change a client write path or `firestore.rules`, update the matching case in `firestore-tests/rules.test.mjs` in the same change.

### 8.2 CI (`.github/workflows/ci.yml`, "CI & Invariant Guardrails")

Runs on push and pull request to `main`.

| Job | What it runs |
| --- | --- |
| `architecture-invariants` ("Verify Invariants & Code Hygiene") | `./scripts/verify.sh --static` |
| `firestore-rules-tests` ("Firestore Security Rules (Emulator)") | Node 22, JDK 17, `npm ci`, then `npx firebase --config ../firebase.json emulators:exec --only firestore --project demo-fundcircle "npm test"` |
| `android-build-and-test` ("Android Build & Quality Gates") | copies the placeholder Firebase config, then `./gradlew :domain:test verifyRoborazziDebug` (uploading the differences if it fails), `lintDebug`, `assembleDebug`, `assembleRelease` (all `--no-daemon`) |

### 8.3 Release (`.github/workflows/release.yml`, "Google Play Store Release Pipeline")

Runs on tags matching `v*`, with `VERSION_NAME` set to the tag for every job.

| Job | What it runs |
| --- | --- |
| `verify` ("Quality gate (scripts/verify.sh)") | copies the placeholder Firebase config, then `./scripts/verify.sh`: the static checks, `:domain:test`, `verifyRoborazziDebug` and `lintDebug` (uploading the screenshot differences if it fails) |
| `firestore-rules-tests` | the same rules suite as CI |
| `deploy` (needs both) | fail if any required secret is missing; decode the real `google-services.json`; decode the keystore; `./gradlew bundleRelease`; always delete the keystore and config; upload `app-release.aab` as a workflow artifact; then, only if `PLAY_CONSOLE_SERVICE_ACCOUNT_JSON` is set, upload to the Play `internal` testing track with `r0adkll/upload-google-play`, pinned by commit SHA (v1.1.5) |

No workflow deploys Firebase Hosting.
