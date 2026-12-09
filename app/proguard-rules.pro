# ==============================================================================
# Fund Circle: R8 rules for the app's own code.
#
# Libraries ship their own consumer rules, which AGP merges in: kotlinx-serialization, coroutines,
# Compose, Hilt/Dagger, Navigation, Credential Manager and Firebase. The default
# proguard-android-optimize.txt already keeps the AnnotationDefault, EnclosingMethod, InnerClasses,
# RuntimeVisible*Annotations and Signature attributes. To see every rule R8 applied, read
# app/build/outputs/mapping/release/configuration.txt after ./gradlew assembleRelease.
#
# Add a rule here only for code that this app reaches by reflection, and say why.
# ==============================================================================

# Crashlytics: keep file names and line numbers so stack traces can be mapped back. The
# Crashlytics Gradle plugin uploads mapping.txt for release builds.
-keepattributes SourceFile,LineNumberTable

# Firestore DTOs (data/dto/*Dto). Firestore's CustomClassMapper builds them by reflection in
# toObject() and reads them by reflection in set(dto): it needs the no-arg constructor, the
# getters, setters and fields under their original names (it matches them to document fields by
# name), and the @PropertyName, @Exclude and @IgnoreExtraProperties annotations on them. The
# Firestore library ships no keep rules for app model classes, so without this rule R8 renames
# or removes them and reads come back empty and writes send the wrong field names.
-keep class com.fundcircle.app.data.dto.*Dto { *; }

# The Firestore annotations the DTOs use. CustomClassMapper refers to these classes in code, so R8
# probably keeps them anyway; kept explicitly because losing them would silently change the wire
# format (isPendingSync written, isVoid/isLocked under the wrong name).
-keep @interface com.google.firebase.firestore.PropertyName
-keep @interface com.google.firebase.firestore.Exclude
-keep @interface com.google.firebase.firestore.IgnoreExtraProperties

# Navigation routes (presentation/navigation/ScreenRoute.kt) need no rule here. Navigation looks up
# each route's serializer by reflection (KClass.serializer()), and kotlinx-serialization's own
# consumer rules keep what that lookup needs on every @Serializable class: the Companion field,
# serializer() and, for data objects, INSTANCE. Route names come from the serial names the
# compiler plugin writes as strings, so renaming the classes is safe.
