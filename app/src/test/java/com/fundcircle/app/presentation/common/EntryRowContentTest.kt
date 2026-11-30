package com.fundcircle.app.presentation.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.presentation.components.RowLeading
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class EntryRowContentTest {

    private val dhaka = TimeZone.getTimeZone("Asia/Dhaka")
    private fun at(day: Int): Long = Calendar.getInstance(dhaka).apply { clear(); set(2026, 10, day, 12, 0) }.timeInMillis
    private val now = at(30)

    private fun deposit(email: String, name: String, day: Int = 30, voidReason: String? = null) = TransactionItem(
        id = "d", fundId = "f", isExpense = false, title = name, amount = 5_000L, timestamp = at(day),
        paymentMethod = PaymentMethod.CASH, isVoid = voidReason != null, voidReason = voidReason, memberEmail = email
    )

    private fun expense(paidBy: String?, day: Int = 29) = TransactionItem(
        id = "e", fundId = "f", isExpense = true, title = "Land survey fee", amount = 8_500L, timestamp = at(day),
        paymentMethod = PaymentMethod.BANK_TRANSFER, isVoid = false, paidBy = paidBy
    )

    private fun TransactionItem.content() =
        toEntryRowContent(Currency.BDT, selfEmail = "ka@example.com", now = now, zone = dhaka, locale = Locale.US)

    @Test
    fun ownDeposit_isYou_withSelfAvatar() {
        val content = deposit("KA@example.com", "Kawsar Ahmed").content()

        assertThat(content.title).isEqualTo(UiText.StringResource(R.string.entry_title_you))
        assertThat(content.leading).isEqualTo(RowLeading.Person("KA", isSelf = true))
        assertThat(content.detail).isEqualTo(EntryDetail.Method(UiText.StringResource(R.string.date_today), PaymentMethod.CASH))
    }

    @Test
    fun othersDeposit_usesNameAndInitials() {
        val content = deposit("na@example.com", "Nasrin Akter", day = 24).content()

        assertThat(content.title).isEqualTo(UiText.DynamicString("Nasrin Akter"))
        assertThat(content.leading).isEqualTo(RowLeading.Person("NA", isSelf = false))
        assertThat(content.detail).isEqualTo(EntryDetail.Method(UiText.DynamicString("24 Nov"), PaymentMethod.CASH))
    }

    @Test
    fun expense_usesDescriptionAndIcon_andPaidBy() {
        val content = expense(paidBy = "Rahim").content()

        assertThat(content.title).isEqualTo(UiText.DynamicString("Land survey fee"))
        assertThat(content.leading).isEqualTo(RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade))
        assertThat(content.detail).isEqualTo(EntryDetail.PaidBy(UiText.StringResource(R.string.date_yesterday), "Rahim"))
    }

    @Test
    fun expense_withoutPaidBy_showsTheMethod() {
        assertThat(expense(paidBy = null).content().detail)
            .isEqualTo(EntryDetail.Method(UiText.StringResource(R.string.date_yesterday), PaymentMethod.BANK_TRANSFER))
    }

    @Test
    fun reversed_showsReason_andIsReversed() {
        val content = deposit("na@example.com", "Nasrin Akter", voidReason = "entered twice").content()

        assertThat(content.isReversed).isTrue()
        assertThat(content.detail).isEqualTo(EntryDetail.Reversed("entered twice"))
    }

    @Test
    fun amounts_areSignedByDirection() {
        assertThat(deposit("na@example.com", "Nasrin Akter").content().amount).isEqualTo("+৳5,000")
        assertThat(deposit("na@example.com", "Nasrin Akter").content().direction).isEqualTo(MoneyDirection.In)
        assertThat(expense(paidBy = null).content().amount).isEqualTo("−৳8,500")
        assertThat(expense(paidBy = null).content().direction).isEqualTo(MoneyDirection.Out)
    }
}
