package com.fundcircle.app

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * What the build collects must match the Play Data safety form in
 * docs/playstore/Play_Store_Listing_and_Policy_Guide.md and the privacy policy: no analytics, no
 * Advertising ID, no push messaging. Robolectric reads the merged (debug) manifest, so a library that
 * adds a permission shows here.
 */
@RunWith(RobolectricTestRunner::class)
class PlayDataSafetyTest {

    private fun requestedPermissions(): List<String> {
        val app = RuntimeEnvironment.getApplication()
        return app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()
    }

    /** Looks the class up without running its static initialiser, so a throwing one can't pass as absent. */
    private fun onClasspath(name: String) =
        runCatching { Class.forName(name, false, javaClass.classLoader) }.isSuccess

    @Test
    fun noAdvertisingIdPermissions() {
        assertThat(requestedPermissions().filter { "AD_ID" in it || "ADSERVICES" in it }).isEmpty()
    }

    @Test
    fun noPushMessagingPermission() {
        assertThat(requestedPermissions()).doesNotContain("com.google.android.c2dm.permission.RECEIVE")
    }

    @Test
    fun noFirebaseAnalyticsOrMessaging() {
        assertThat(onClasspath("com.google.firebase.analytics.FirebaseAnalytics")).isFalse()
        assertThat(onClasspath("com.google.firebase.messaging.FirebaseMessaging")).isFalse()
    }

    // The app once claimed https://fundcircle.app/invite links it never handled, on a domain with no
    // assetlinks.json. People are invited by email, so the app opens no web links.
    @Test
    fun opensNoWebLinks() {
        val app = RuntimeEnvironment.getApplication()
        val link = Intent(Intent.ACTION_VIEW, Uri.parse("https://fundcircle.app/invite/abc"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
            .setPackage(app.packageName)

        assertThat(app.packageManager.queryIntentActivities(link, 0)).isEmpty()
    }
}
