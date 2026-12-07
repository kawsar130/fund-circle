package com.fundcircle.app.presentation.common

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ErrorTextTest {

    @Test
    fun knownKinds_getTheirOwnWords() {
        assertThat(FundCircleError.Authorization.NotAuthorized.toUiText())
            .isEqualTo(UiText.StringResource(R.string.error_not_authorized))
        assertThat(FundCircleError.NotFound.ResourceNotFound.toUiText())
            .isEqualTo(UiText.StringResource(R.string.error_circle_not_found))
        assertThat(FundCircleError.Network.Timeout.toUiText())
            .isEqualTo(UiText.StringResource(R.string.error_network_retry))
    }

    @Test
    fun anythingElse_usesTheScreensFallback_neverTheMessage() {
        val sdkError = IllegalStateException("FAILED_PRECONDITION: The query requires an index")

        assertThat(sdkError.toUiText(R.string.activity_error_loading))
            .isEqualTo(UiText.StringResource(R.string.activity_error_loading))
        assertThat(FundCircleError.Unexpected("INTERNAL").toUiText())
            .isEqualTo(UiText.StringResource(R.string.error_unexpected))
    }
}
