package com.fundcircle.app.presentation.common

import androidx.annotation.StringRes
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError

/**
 * The words for a failure a screen has no specific message for. Map the cases your screen cares
 * about first, then fall back to this.
 *
 * It never shows [Throwable.message]: domain errors carry English for logs, and SDK messages are
 * neither translated nor meant for people (Invariant 6). The ArchitectureTest rule
 * `presentationNeverShowsThrowableMessages` keeps it that way.
 */
fun Throwable.toUiText(@StringRes fallback: Int = R.string.error_unexpected): UiText = UiText.StringResource(
    when (this) {
        is FundCircleError.Authorization -> R.string.error_not_authorized
        is FundCircleError.NotFound -> R.string.circle_error_not_found
        is FundCircleError.Network -> R.string.error_network_retry
        else -> fallback
    }
)
