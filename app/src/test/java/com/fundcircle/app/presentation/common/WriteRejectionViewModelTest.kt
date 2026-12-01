package com.fundcircle.app.presentation.common

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.domain.model.WriteKind
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WriteRejectionViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val rejections = WriteRejections()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun refusedChanges_areShownOneAtATime_untilEachIsDismissed() = runTest(testDispatcher) {
        val viewModel = WriteRejectionViewModel(rejections)
        rejections.report(WriteKind.DEPOSIT)
        rejections.report(WriteKind.LEAVE)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.current).isEqualTo(UiText.StringResource(R.string.write_rejected_deposit))

        viewModel.onAction(WriteRejectionUiAction.Dismiss)
        assertThat(viewModel.uiState.value.current).isEqualTo(UiText.StringResource(R.string.write_rejected_leave))

        viewModel.onAction(WriteRejectionUiAction.Dismiss)
        assertThat(viewModel.uiState.value.current).isNull()
    }

    @Test
    fun nothingRefused_showsNothing() = runTest(testDispatcher) {
        val viewModel = WriteRejectionViewModel(rejections)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.current).isNull()
        viewModel.onAction(WriteRejectionUiAction.Dismiss)
        assertThat(viewModel.uiState.value.current).isNull()
    }

    @Test
    fun everyKindOfChange_hasItsOwnSentence() {
        val sentences = WriteKind.entries.map { WriteRejectionViewModel.noticeFor(it) }

        assertThat(sentences).containsNoDuplicates()
    }
}
