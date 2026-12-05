package com.fundcircle.app

import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * What the build collects must match the Play Data safety form in
 * docs/playstore/Play_Store_Listing_and_Policy_Guide.md, which declares no analytics and no
 * Advertising ID. Robolectric reads the merged manifest, so a library that adds a permission shows here.
 */
@RunWith(RobolectricTestRunner::class)
class PlayDataSafetyTest {

    @Test
    fun noAdvertisingIdPermissions() {
        val app = RuntimeEnvironment.getApplication()
        val requested = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()

        assertThat(requested).containsNoneOf(
            "com.google.android.gms.permission.AD_ID",
            "android.permission.ACCESS_ADSERVICES_AD_ID",
            "android.permission.ACCESS_ADSERVICES_ATTRIBUTION"
        )
    }

    @Test
    fun noFirebaseAnalytics() {
        val loaded = runCatching { Class.forName("com.google.firebase.analytics.FirebaseAnalytics") }
        assertThat(loaded.isFailure).isTrue()
    }
}
