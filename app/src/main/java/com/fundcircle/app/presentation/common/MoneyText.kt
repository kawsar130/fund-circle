package com.fundcircle.app.presentation.common

import com.fundcircle.app.core.common.AmountFormatter
import com.fundcircle.app.domain.model.Currency

/** Which way money moved. Money in is shown in green; money out is ink with a minus sign. */
enum class MoneyDirection { In, Out }

/**
 * Display text for whole-unit amounts (Invariant 1): the currency symbol, then the grouped number,
 * with no space. Lists add `+` or a real minus sign (U+2212).
 */
object MoneyText {

    private const val PLUS = "+"
    private const val MINUS = "−"

    /** "৳86,500"; a negative balance reads "−৳500", with the minus sign before the symbol. */
    fun plain(amount: Long, currency: Currency): String =
        if (amount < 0) MINUS + currency.symbol + AmountFormatter.format(-amount)
        else currency.symbol + AmountFormatter.format(amount)

    fun signed(amount: Long, currency: Currency, direction: MoneyDirection): String {
        val sign = if (direction == MoneyDirection.In) PLUS else MINUS
        return sign + plain(amount, currency)
    }
}
