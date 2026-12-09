import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.roborazzi)
}

// -----------------------------------------------------------------------------
// Build secrets: resolved from (1) Gradle -P properties, (2) environment
// variables (CI), (3) the git-ignored local.properties (developer machines).
// No secret value is ever committed to the repository.
// -----------------------------------------------------------------------------
val localProperties = Properties().apply {
    val localPropsFile = rootProject.file("local.properties")
    if (localPropsFile.exists()) {
        localPropsFile.inputStream().use { stream -> load(stream) }
    }
}

fun buildSecret(name: String): String? =
    (project.findProperty(name) as? String)?.takeIf { it.isNotBlank() }
        ?: System.getenv(name)?.takeIf { it.isNotBlank() }
        ?: localProperties.getProperty(name)?.takeIf { it.isNotBlank() }

val webClientId: String = buildSecret("WEB_CLIENT_ID").orEmpty()

// Release keystore: defaults to app/release-keystore.jks (decoded by release.yml),
// overridable with KEYSTORE_FILE (path relative to the app module or absolute).
val releaseKeystoreFile: File = file(buildSecret("KEYSTORE_FILE") ?: "release-keystore.jks")
val releaseKeystorePassword: String? = buildSecret("KEYSTORE_PASSWORD")
val releaseKeyAlias: String? = buildSecret("KEY_ALIAS")
val releaseKeyPassword: String? = buildSecret("KEY_PASSWORD")
val hasReleaseSigning: Boolean = releaseKeystoreFile.isFile &&
    releaseKeystorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null

// App version: from VERSION_NAME, which release.yml sets to the v* tag it builds (v1.4.2 or 1.4.2;
// pass -PVERSION_NAME=1.4.2 for a local release build). versionCode is MAJOR*10000 + MINOR*100 +
// PATCH (v1.4.2 -> 10402), so every higher tag gets a higher code, the same tag always gets the
// same code, and no tag collides with a hand-bumped code below 10000. Without VERSION_NAME (debug
// builds, tests, ci.yml) the version is 1 / "1.0.0-dev", and bundleRelease refuses to run below.
val releaseVersionName: String? = buildSecret("VERSION_NAME")?.trim()?.removePrefix("v")
val releaseVersionCode: Int? = releaseVersionName?.let { name ->
    val parts = Regex("""(\d{1,5})\.(\d{1,2})\.(\d{1,2})""").matchEntire(name)?.destructured?.toList()
        ?.map { it.toInt() }
        ?: throw GradleException(
            "VERSION_NAME '$name' is not MAJOR.MINOR.PATCH (MINOR and PATCH at most 99), for example v1.4.2."
        )
    val (major, minor, patch) = parts
    (major * 10_000 + minor * 100 + patch).also { code ->
        if (code < 1) throw GradleException("VERSION_NAME '$name' gives versionCode $code; it must be at least 0.0.1.")
    }
}

// Firebase config: app/google-services.json is git-ignored. Developers copy their own file
// from the Firebase console, CI copies the placeholder, and release.yml decodes a secret.
val googleServicesFile: File = file("google-services.json")
val placeholderFirebaseProjectId = "fund-circle-mock"
val usesPlaceholderFirebaseConfig: Boolean = googleServicesFile.isFile &&
    Regex(""""project_id"\s*:\s*"$placeholderFirebaseProjectId"""").containsMatchIn(googleServicesFile.readText())

android {
    namespace = "com.fundcircle.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.fundcircle.app"
        minSdk = 26
        targetSdk = 37
        versionCode = releaseVersionCode ?: 1
        versionName = releaseVersionName ?: "1.0.0-dev"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "WEB_CLIENT_ID", "\"$webClientId\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Real upload key when the keystore + credentials are present; otherwise the
            // debug key so secret-less CI (`assembleRelease` in ci.yml) can still verify R8.
            // A debug-signed build is never publishable: bundleRelease rejects it below.
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                logger.warn("Fund Circle: release signing secrets not found; signing release with the debug key.")
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            // Compose UI tests and screenshots run on Robolectric and need the merged resources.
            isIncludeAndroidResources = true
        }
    }

    // Any new lint warning fails the build. Warnings that existed when this was turned on are
    // listed in lint-baseline.xml; fix them and regenerate with ./gradlew updateLintBaseline.
    // The "newer version available" checks are off: they depend on what has been released since, so
    // they would fail builds that changed nothing. Upgrades are tracked as audit item T4.
    // OldTargetApi is on: targetSdk is the newest Android (37), so lint passes. When a newer platform
    // reaches lint (an AGP or SDK update), raise targetSdk as its own change, tested on a device.
    lint {
        warningsAsErrors = true
        abortOnError = true
        baseline = file("lint-baseline.xml")
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "NewerVersionAvailable")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
        }
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "kotlinx.coroutines.ExperimentalCoroutinesApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

// Release builds run the same code as debug; the debug unit tests (CI and verify.sh) are the gate.
// The Compose tests need the ui-test manifest, which only the debug variant has, so no release
// unit-test variant is created.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant ->
        (variant as com.android.build.api.variant.HasHostTestsBuilder)
            .hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]
            ?.enable = false
    }
}

// -----------------------------------------------------------------------------
// Robolectric runtime: Gradle downloads the Android runtime jar as a normal dependency (cached
// and retried like any other), and the tests run Robolectric offline against it. Left to itself,
// Robolectric fetches the jar from Maven Central mid-test, outside Gradle's cache, which fails
// on CI whenever that download does.
// -----------------------------------------------------------------------------
val robolectricRuntime: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

val prepareRobolectricRuntime = tasks.register<Sync>("prepareRobolectricRuntime") {
    from(robolectricRuntime)
    into(layout.buildDirectory.dir("robolectric-runtime"))
}

tasks.withType<Test>().configureEach {
    dependsOn(prepareRobolectricRuntime)
    // Screenshot comparison holds three full-size images per screen; the default 512 MB runs out on CI.
    maxHeapSize = "2g"
    systemProperty("robolectric.offline", "true")
    // Same time zone and locale on every machine (CI's defaults), so dates and number
    // formatting in tests and committed screenshots don't depend on where they ran.
    systemProperty("user.timezone", "UTC")
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
    // The committed screenshot references are an input: changing one must re-run the comparison.
    inputs.dir("src/test/screenshots")
        .withPropertyName("roborazziReferences")
        .withPathSensitivity(PathSensitivity.RELATIVE)
        .optional()
    systemProperty(
        "robolectric.dependency.dir",
        layout.buildDirectory.dir("robolectric-runtime").get().asFile.absolutePath
    )
}

// -----------------------------------------------------------------------------
// Build guards, checked before any task runs:
// 1. Any build that processes Firebase config needs app/google-services.json;
//    fail with setup steps instead of the plugin's generic "file is missing".
// 2. `bundleRelease` produces the AAB uploaded to Google Play, so refuse it if it
//    would use the placeholder Firebase config, be debug-signed, ship an empty
//    WEB_CLIENT_ID (Google Credential Manager sign-in would be broken), or have no
//    VERSION_NAME (versionCode 1, which Play accepts only once).
// Debug builds, unit tests and ci.yml's `assembleRelease` are unaffected by (2).
// -----------------------------------------------------------------------------
gradle.taskGraph.whenReady {
    val needsFirebaseConfig = allTasks.any { it.project == project && it.name.contains("GoogleServices") }
    if (needsFirebaseConfig && !googleServicesFile.isFile) {
        throw GradleException(
            "app/google-services.json is missing (it is git-ignored, so each machine supplies its own).\n" +
                " - To run against your Firebase project: Firebase console > Project settings > Your apps > " +
                "com.fundcircle.app > download google-services.json into app/.\n" +
                " - For a build that never talks to Firebase (CI, quick compile checks): " +
                "cp app/google-services.placeholder.json app/google-services.json"
        )
    }

    if (allTasks.any { it.project == project && it.name == "bundleRelease" }) {
        val problems = buildList {
            if (usesPlaceholderFirebaseConfig) {
                add(
                    "app/google-services.json is the placeholder ($placeholderFirebaseProjectId); the app would " +
                        "not reach Firebase. Use the real config (release.yml decodes GOOGLE_SERVICES_JSON_BASE64)."
                )
            }
            if (releaseVersionCode == null) {
                add(
                    "VERSION_NAME is not set, so versionCode would be 1 (release.yml sets it from the v* tag; " +
                        "locally pass -PVERSION_NAME=1.4.2)."
                )
            }
            if (webClientId.isBlank()) {
                add("WEB_CLIENT_ID is empty (set the WEB_CLIENT_ID env var, -PWEB_CLIENT_ID, or local.properties).")
            }
            if (!hasReleaseSigning) {
                add(
                    "Release signing is not configured: need ${releaseKeystoreFile.path} plus " +
                        "KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD (env vars, -P, or local.properties)."
                )
            }
        }
        if (problems.isNotEmpty()) {
            throw GradleException(
                "bundleRelease refused to build a non-publishable bundle:\n - " + problems.joinToString("\n - ")
            )
        }
    }
}

dependencies {
    // The domain layer: models, repository interfaces and use cases, in plain Kotlin (ADR 0008).
    implementation(project(":domain"))

    // Core AndroidX & Splash Screen API (API 26-37)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose BOM & Material 3 UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Dependency Injection (Hilt)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Coroutines & Serialization
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.kotlinx.serialization.json)

    // Firebase (100% Client BaaS — Spark Free Tier)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.crashlytics)

    // Google Identity (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.id)

    // Session storage: DataStore, encrypted with an Android Keystore key (ADR 0006)
    implementation(libs.androidx.datastore)

    // Unit & Integration Testing
    // Sample domain objects (aCircle, aMember, ...) and FakeNetworkMonitor: domain/src/testFixtures.
    testImplementation(testFixtures(project(":domain")))
    testImplementation(libs.junit)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.google.truth)
    testImplementation(libs.robolectric)
    robolectricRuntime(libs.robolectric.android.all)
    testImplementation(libs.androidx.navigation.testing)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.konsist)
    testImplementation(libs.differ)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // UI Instrumentation Testing
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
}
