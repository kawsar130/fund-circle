package com.fundcircle.app.data.datasource.remote

import androidx.credentials.exceptions.NoCredentialException
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GoogleAuthClientTest {

    private val context = RuntimeEnvironment.getApplication()

    // Google's sign-in also reports "no account found" when it can't reach Google (seen on a phone
    // whose Wi-Fi had no working DNS), so the message can't claim the phone has no account.
    @Test
    fun noCredential_asksToCheckTheInternetOrAddAnAccount() {
        val result = credentialFailure(NoCredentialException())

        val failure = result as GoogleSignInResult.Failure
        val text = failure.error.asString(context)
        assertThat(text).contains("internet")
        assertThat(text).contains("add a Google account")
        assertThat(text).doesNotContain("No Google account on this phone")
        assertThat(failure.cause).isInstanceOf(NoCredentialException::class.java)
    }
}
