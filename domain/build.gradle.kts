// The domain layer: models, repository interfaces and use cases, in plain Kotlin (ADR 0008).
// No Android or Firebase: the compiler enforces the layer rule, and the tests run on the plain JVM.
plugins {
    // No version here: the root build script already puts the Kotlin Gradle plugin on the classpath
    // at the catalog's Kotlin version (libs.kotlin.gradle.plugin), and Gradle refuses a second one.
    id(libs.plugins.kotlin.jvm.get().pluginId)
    // Sample-data builders (testutil/Fixtures.kt) shared with the app's tests.
    `java-test-fixtures`
}

// Bytecode for Java 17, like :app. A target rather than a toolchain, so any JDK 17 or newer
// builds it without downloading another one.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // @Inject on the use cases. Hilt in :app builds them; this module runs no annotation processor.
    api(libs.javax.inject)
    // Flow in the repository interfaces.
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.google.truth)
}

tasks.withType<Test>().configureEach {
    // The same time zone and locale as the app's tests (and CI), so dates and formats don't
    // depend on the machine.
    systemProperty("user.timezone", "UTC")
    systemProperty("user.language", "en")
    systemProperty("user.country", "US")
}
