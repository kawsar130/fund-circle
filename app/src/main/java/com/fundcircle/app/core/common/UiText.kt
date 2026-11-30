package com.fundcircle.app.core.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * Invariant 6: Zero Hardcoded Strings / ViewModel Decoupling.
 * ViewModels emit typed UiText instead of raw strings or referencing Android Context.
 * Implements structural equality to prevent redundant Jetpack Compose recompositions.
 */
sealed interface UiText {
    data class DynamicString(val value: String) : UiText

    data class StringResource(
        @StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : UiText {
        constructor(@StringRes resId: Int, vararg args: Any) : this(resId, args.toList())

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is StringResource) return false
            return resId == other.resId && args == other.args
        }

        override fun hashCode(): Int {
            return 31 * resId + args.hashCode()
        }
    }

    fun asString(context: Context): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> context.getString(resId, *args.map { if (it is UiText) it.asString(context) else it }.toTypedArray())
        }
    }

    @Composable
    fun asString(): String {
        return when (this) {
            is DynamicString -> value
            is StringResource -> {
                // An argument may itself be a UiText, such as "Today" inside "Today at 15:45".
                val resolved = args.map { if (it is UiText) it.asString() else it }
                stringResource(resId, *resolved.toTypedArray())
            }
        }
    }
}
