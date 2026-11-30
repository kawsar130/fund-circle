package com.fundcircle.app.presentation.common

import com.fundcircle.app.domain.model.Currency
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MoneyTextTest {

    @Test
    fun plain_putsTheSymbolBeforeTheGroupedNumber_withNoSpace() {
        assertThat(MoneyText.plain(86_500, Currency.BDT)).isEqualTo("৳86,500")
        assertThat(MoneyText.plain(250_000, Currency.USD)).isEqualTo("$250,000")
        assertThat(MoneyText.plain(0, Currency.EUR)).isEqualTo("€0")
    }

    @Test
    fun signed_moneyIn_hasPlus() {
        assertThat(MoneyText.signed(5_000, Currency.BDT, MoneyDirection.In)).isEqualTo("+৳5,000")
    }

    @Test
    fun signed_moneyOut_hasARealMinusSign() {
        assertThat(MoneyText.signed(8_500, Currency.BDT, MoneyDirection.Out)).isEqualTo("−৳8,500")
    }

    @Test
    fun plain_negativeBalance_putsAMinusSignBeforeTheSymbol() {
        assertThat(MoneyText.plain(-500, Currency.BDT)).isEqualTo("\u2212৳500")
    }
}
