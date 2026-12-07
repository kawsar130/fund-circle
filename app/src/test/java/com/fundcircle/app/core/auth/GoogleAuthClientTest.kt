package com.fundcircle.app.data.datasource.remote

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.fundcircle.app.R
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GoogleAuthClientTest {

    private val context = RuntimeEnvironment.getApplication()

    private fun messageOf(result: GoogleSignInResult) = (result as GoogleSignInResult.Failure).error.asString(context)

    // Google's sign-in also reports "no account found" when it can't reach Google (seen on a phone
    // whose Wi-Fi had no working DNS), so the message can't claim the phone has no account.
    @Test
    fun noCredential_asksToCheckTheInternetOrAddAnAccount() {
        val result = credentialFailure(NoCredentialException())

        val text = messageOf(result)
        assertThat(text).startsWith("Couldn't reach Google or find an account.")
        assertThat(text).contains("internet")
        assertThat(text).contains("add a Google account")
        assertThat((result as GoogleSignInResult.Failure).cause).isInstanceOf(NoCredentialException::class.java)
    }

    // Play services puts English developer text in these; the person sees the plain sign-in message.
    @Test
    fun otherCredentialFailures_showThePlainMessage_notPlayServicesText() {
        val raw = "16: [28433] Account reauth failed. Developer console is not set up correctly."
        for (e in listOf(GetCredentialUnknownException(raw), GetCredentialProviderConfigurationException(raw))) {
            val result = credentialFailure(e)
            assertThat(messageOf(result)).isEqualTo(context.getString(R.string.auth_error_sign_in_failed))
            assertThat((result as GoogleSignInResult.Failure).cause).isSameInstanceAs(e)
        }
    }

    @Test
    fun cancelling_isNotAFailure() {
        assertThat(credentialFailure(GetCredentialCancellationException())).isEqualTo(GoogleSignInResult.Cancelled)
    }

    @Test
    fun unexpectedErrors_showThePlainMessage() {
        val e = IllegalStateException("Unexpected type of credential: com.google.android.libraries.identity.googleid.Foo")
        val result = unexpectedFailure(e)
        assertThat(messageOf(result)).isEqualTo(context.getString(R.string.auth_error_sign_in_failed))
        assertThat((result as GoogleSignInResult.Failure).cause).isSameInstanceAs(e)
    }
}
