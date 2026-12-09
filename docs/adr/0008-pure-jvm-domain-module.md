# 0008. The domain layer is a pure-JVM `:domain` module; no feature modules

- Status: Accepted
- Date: 2026-12-09

## Context

The app was one Gradle module, `:app` (audit A10). The domain layer (models, repository interfaces, use cases) was kept free of Android and Firebase only by a Konsist test (`ArchitectureTest.domainIsPureKotlin`), and its tests ran in the Android unit-test task beside Robolectric and the screenshot suite.

Two splits were possible. A `:domain` module costs one build file and some moved files. Feature modules (`:feature:home`, `:feature:activity`, …) would also need shared UI, navigation and resource modules. The app has about 17k lines of main code, one developer and a build that is not slow, so feature modules would add configuration and cross-module plumbing without a matching gain.

## Decision

Move `com.fundcircle.app.domain.*` into a Kotlin JVM library module, `:domain` (`domain/src/main/kotlin/`), with the same packages. It applies only `org.jetbrains.kotlin.jvm` (Java 17 bytecode) and `java-test-fixtures`. Its dependencies are `javax.inject` and `kotlinx-coroutines-core`. `:app` depends on it with `implementation(project(":domain"))`.

- **Core types the use cases need.** The `Clock` and `NetworkMonitor` interfaces move into `:domain` but keep their packages (`com.fundcircle.app.core.common`, `com.fundcircle.app.core.network`). Both were already pure Kotlin, and keeping the names means no import changes anywhere else. Their Android bindings stay in `:app`: `ClockModule` (now its own file), `NetworkModule` and `ConnectivityManagerNetworkMonitor`. The use cases called one function from `DateUtils`, `isDateInFuture`. That rule moves to `domain/model/EntryDates.isInFuture`; the rest of `DateUtils` is display formatting and stays in `:app`.
- **Hilt.** The use cases keep their `@Inject` constructors. `:domain` runs no annotation processor: Dagger generates their factories when it compiles the Hilt components in `:app`.
- **Tests.** The domain tests move to `domain/src/test/` and run on the plain JVM (`./gradlew :domain:test`). The sample-data builders (`testutil/Fixtures.kt`) and `FakeNetworkMonitor` move to `domain/src/testFixtures/`; `:app`'s tests use them through `testImplementation(testFixtures(project(":domain")))`, with the same package, so no test import changed.
- **No feature modules.** Revisit that only if build times or the team grow.

## Consequences

- The compiler enforces the domain's layer rule: no Android, AndroidX or Firebase class is on `:domain`'s classpath, and it cannot see `data` or `presentation`. `ArchitectureTest` still states the rule, and now covers both modules. A new rule, `domainLivesInTheDomainModule`, keeps domain files out of `:app` and keeps `:domain` free of anything but the domain and the two core interfaces.
- The `core.common` and `core.network` packages are split across the two modules. This is harmless on the JVM, but a new pure-Kotlin core type the domain needs must go into `:domain` deliberately; the architecture rule above lists the allowed ones.
- Properties of domain classes are now in another module, so the app can't smart-cast them; copy one into a local first.
- `verifyRoborazziDebug` and `testDebugUnitTest` run only `:app`'s tests. `scripts/verify.sh` and CI add `:domain:test`.
- Lint runs on `:app` only; `:domain` has no Android lint.
