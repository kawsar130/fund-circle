package com.fundcircle.app.presentation.navigation

import android.content.Context

/**
 * "Your account was deleted." is said once: on the fresh start after deleting, never after.
 *
 * The mark lives in the app's private storage, not in the restart's Intent: MainActivity is the
 * launcher, so any app can start it with any extras, and an extra could make Sign in claim the
 * account was deleted.
 */
object AccountDeletedFlag {
    private const val PREFS = "account_deleted_notice"
    private const val KEY = "show"

    /** Written just before the restart; commit() so it is on disk before the process ends. */
    fun mark(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, true).commit()
    }

    /** Reads and clears the mark; a restored activity (rotation, restore) never shows it. */
    fun consume(context: Context, restored: Boolean): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val marked = prefs.getBoolean(KEY, false)
        if (marked) prefs.edit().remove(KEY).apply()
        return marked && !restored
    }
}
