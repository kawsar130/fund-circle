package com.fundcircle.app.presentation.screens.ledger

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.asUiText
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SearchLabelsTest {

    private fun shown(text: UiText): String = (text as UiText.StringResource).resId.toString()

    @Test
    fun searchLabels_coversEveryMethodAndCategory() {
        val labels = searchLabels(::shown)

        assertThat(labels.methods.keys).containsExactlyElementsIn(PaymentMethod.entries)
        assertThat(labels.categories.keys).containsExactlyElementsIn(ExpenseCategory.entries)
    }

    @Test
    fun searchLabels_useTheWordsEachOneShows() {
        val labels = searchLabels(::shown)

        PaymentMethod.entries.forEach { assertThat(labels.methods[it]).isEqualTo(shown(it.asUiText())) }
        ExpenseCategory.entries.forEach { assertThat(labels.categories[it]).isEqualTo(shown(it.asUiText())) }
    }
}
