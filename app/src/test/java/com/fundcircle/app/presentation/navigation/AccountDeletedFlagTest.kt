package com.fundcircle.app.presentation.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AccountDeletedFlagTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun theRestartSaysItOnce() {
        AccountDeletedFlag.mark(context)

        assertThat(AccountDeletedFlag.consume(context, restored = false)).isTrue()
        assertThat(AccountDeletedFlag.consume(context, restored = false)).isFalse()
    }

    @Test
    fun aRotationOrRestore_doesNotSayIt_andForgetsIt() {
        AccountDeletedFlag.mark(context)

        assertThat(AccountDeletedFlag.consume(context, restored = true)).isFalse()
        assertThat(AccountDeletedFlag.consume(context, restored = false)).isFalse()
    }

    @Test
    fun anOrdinaryStart_saysNothing() {
        assertThat(AccountDeletedFlag.consume(context, restored = false)).isFalse()
    }
}
