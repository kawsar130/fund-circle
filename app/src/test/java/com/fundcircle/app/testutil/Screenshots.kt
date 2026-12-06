package com.fundcircle.app.testutil

import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions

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

/**
 * Pass to every capture. macOS and Linux anti-alias edges slightly differently: the largest
 * difference measured between the two was 3/255 in one colour channel, which Roborazzi's default
 * per-pixel tolerance (0.007) rejects. This tolerance accepts up to about 5/255, which no visible
 * change stays under (a moved label, a new colour or a different token all differ by far more),
 * and the number of differing pixels allowed is still zero.
 */
@OptIn(ExperimentalRoborazziApi::class)
val SCREENSHOT_OPTIONS = RoborazziOptions(
    compareOptions = RoborazziOptions.CompareOptions(
        imageComparator = SimpleImageComparator(maxDistance = 0.02F),
    ),
)
