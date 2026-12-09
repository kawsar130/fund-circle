package com.fundcircle.app.presentation.screens.activity

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.asUiText
import com.fundcircle.app.presentation.common.rowUiText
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

        PaymentMethod.entries.forEach { assertThat(labels.methods[it]).contains(shown(it.asUiText())) }
        ExpenseCategory.entries.forEach { assertThat(labels.categories[it]).isEqualTo(shown(it.asUiText())) }
    }

    @Test
    fun searchLabels_holdTheRowAndEntryWordsForEachMethod() {
        val labels = searchLabels(::shown)

        // Entry shows "Bank transfer"; the row's detail line says "bank transfer" from its own strings.
        PaymentMethod.entries.forEach { method ->
            assertThat(labels.methods[method]).containsAtLeast(shown(method.asUiText()), shown(method.rowUiText()))
        }
    }

    @Test
    fun searchLabels_holdTheRowsWordForYou() {
        assertThat(searchLabels(::shown).you).isEqualTo(shown(UiText.StringResource(R.string.entry_row_you)))
    }
}
