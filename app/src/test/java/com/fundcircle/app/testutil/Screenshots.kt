package com.fundcircle.app.testutil

/**
 * Where the Roborazzi reference images live (relative to the app module, which is the test
 * working directory). They are committed, and `./gradlew verifyRoborazziDebug` (run by
 * scripts/verify.sh and CI) fails when a screen no longer matches its image.
 *
 * After an intended UI change, re-record and commit the new images with the code:
 *   ./gradlew recordRoborazziDebug
 * Differences from a failed comparison are written to app/build/outputs/roborazzi/.
 */
const val SCREENSHOTS = "src/test/screenshots"
