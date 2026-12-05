package com.fundcircle.app.presentation.navigation

import android.content.Context
import android.content.Intent
import com.fundcircle.app.MainActivity

/**
 * After the account is deleted and Firestore's cache cleared (Firestore is then terminated), start the
 * app afresh on Sign in, saying the account was deleted, and end this process so nothing reuses the
 * terminated Firestore.
 */
fun restartAfterAccountDeletion(context: Context) {
    val intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .putExtra(MainActivity.EXTRA_ACCOUNT_DELETED, true)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
