package com.fundcircle.app.presentation.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.presentation.components.RowLeading
import java.util.Locale
import java.util.TimeZone

/** The second line of an entry row. */
sealed interface EntryDetail {
    /** "Today, cash" */
    data class Method(val date: UiText, val method: PaymentMethod) : EntryDetail
    /** "Yesterday, paid by Rahim" */
    data class PaidBy(val date: UiText, val paidBy: String) : EntryDetail
    /** "Reversed: entered twice", or "Reversed" without a reason. */
    data class Reversed(val reason: String?) : EntryDetail
}

/** Everything an [com.fundcircle.app.presentation.components.EntryRow] shows for one entry. */
data class EntryRowContent(
    val title: UiText,
    val detail: EntryDetail,
    val amount: String,
    val direction: MoneyDirection,
    val leading: RowLeading,
    val isReversed: Boolean,
    val isPendingSync: Boolean
)

/**
 * How an entry reads in a list (spec 6.3): the signed-in member's own deposits are "You", other
 * deposits show the member's name, expenses show what the money was for.
 */
fun TransactionItem.toEntryRowContent(
    currency: Currency,
    selfEmail: String?,
    now: Long,
    zone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): EntryRowContent {
    val isSelf = !isExpense && selfEmail != null && memberEmail?.equals(selfEmail, ignoreCase = true) == true
    val title: UiText = when {
        isSelf -> UiText.StringResource(R.string.entry_row_you)
        isExpense && title.isBlank() -> category?.asUiText() ?: UiText.DynamicString(title)
        else -> UiText.DynamicString(title)
    }
    val leading = if (isExpense) {
        RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade)
    } else {
        RowLeading.Person(extractInitials(this.title), isSelf = isSelf)
    }
    val date = RelativeDate.format(timestamp, now, zone, locale)
    val payer = paidBy // a local: TransactionItem is in :domain, so its property can't be smart-cast here
    val detail = when {
        isReversed -> EntryDetail.Reversed(reversalReason)
        isExpense && payer != null -> EntryDetail.PaidBy(date, payer)
        else -> EntryDetail.Method(date, paymentMethod)
    }
    val direction = if (isExpense) MoneyDirection.Out else MoneyDirection.In
    return EntryRowContent(
        title = title,
        detail = detail,
        amount = MoneyText.signed(amount, currency, direction),
        direction = direction,
        leading = leading,
        isReversed = isReversed,
        isPendingSync = isPendingSync
    )
}

@Composable
private fun PaymentMethod.lowercaseLabel(): String = rowUiText().asString()

/** The detail line as display text. */
@Composable
fun EntryDetail.asText(): String = when (this) {
    is EntryDetail.Method -> stringResource(R.string.entry_row_method, date.asString(), method.lowercaseLabel())
    is EntryDetail.PaidBy -> stringResource(R.string.entry_row_paid_by, date.asString(), paidBy)
    is EntryDetail.Reversed -> if (reason.isNullOrBlank()) {
        stringResource(R.string.entry_row_reversed)
    } else {
        stringResource(R.string.entry_row_reversed_reason, reason)
    }
}
