package com.fundcircle.app.presentation.navigation

import android.content.Context
import android.content.Intent
import com.fundcircle.app.MainActivity

/**
 * After the account is deleted and Firestore's cache cleared (Firestore is then terminated), start the
 * app afresh on Sign in, saying the account was deleted.
 */
fun restartAfterAccountDeletion(context: Context) {
    AccountDeletedFlag.mark(context)
    restartApp(context)
}

/**
 * Starts the app afresh on Sign in and ends this process, so nothing reuses the terminated Firestore.
 * Used after signing out or deleting the account, which both erase the phone's copy (ADR 0010).
 */
fun restartApp(context: Context) {
    val intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
