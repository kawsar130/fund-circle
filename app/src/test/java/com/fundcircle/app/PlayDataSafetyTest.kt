package com.fundcircle.app

import android.content.ComponentName
import android.content.pm.PackageManager
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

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

    // Declared but never asked for or used: the app posts no notifications yet.
    @Test
    fun noNotificationPermission() {
        assertThat(requestedPermissions()).doesNotContain("android.permission.POST_NOTIFICATIONS")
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
    // assetlinks.json. Members are added by their Gmail address (no email is sent), so the app opens no web links at all.
    @Test
    fun opensNoWebLinks() {
        val app = RuntimeEnvironment.getApplication()
        val activities = app.packageManager
            .getPackageInfo(app.packageName, PackageManager.GET_ACTIVITIES)
            .activities.orEmpty()
            .filter { it.packageName == app.packageName }
        assertThat(activities).isNotEmpty()

        val webFilters = activities.flatMap { activity ->
            shadowOf(app.packageManager)
                .getIntentFiltersForActivity(ComponentName(app, activity.name))
                .filter { filter ->
                    (0 until filter.countDataSchemes()).any { filter.getDataScheme(it) in setOf("http", "https") }
                }
                .map { activity.name }
        }
        assertThat(webFilters).isEmpty()
    }
}
