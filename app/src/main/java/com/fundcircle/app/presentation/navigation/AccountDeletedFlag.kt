package com.fundcircle.app.presentation.navigation

import android.content.Intent
import com.fundcircle.app.MainActivity

/** "Your account was deleted." is said once: on the fresh start after deleting, never after. */
object AccountDeletedFlag {
    /** Reads the restart's flag and removes it from [intent]; a restored activity (rotation, restore) never shows it. */
    fun consume(intent: Intent, restored: Boolean): Boolean {
        val deleted = intent.getBooleanExtra(MainActivity.EXTRA_ACCOUNT_DELETED, false)
        intent.removeExtra(MainActivity.EXTRA_ACCOUNT_DELETED)
        return deleted && !restored
    }
}
