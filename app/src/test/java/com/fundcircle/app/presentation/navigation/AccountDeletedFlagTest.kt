package com.fundcircle.app.presentation.navigation

import android.content.Intent
import com.fundcircle.app.MainActivity
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AccountDeletedFlagTest {

    private fun restartIntent() = Intent().putExtra(MainActivity.EXTRA_ACCOUNT_DELETED, true)

    @Test
    fun theRestartSaysItOnce_andTheIntentForgetsIt() {
        val intent = restartIntent()

        assertThat(AccountDeletedFlag.consume(intent, restored = false)).isTrue()
        assertThat(AccountDeletedFlag.consume(intent, restored = false)).isFalse()
    }

    @Test
    fun aRotationOrRestore_doesNotSayItAgain() {
        assertThat(AccountDeletedFlag.consume(restartIntent(), restored = true)).isFalse()
    }

    @Test
    fun anOrdinaryStart_saysNothing() {
        assertThat(AccountDeletedFlag.consume(Intent(), restored = false)).isFalse()
    }
}
