package com.fundcircle.app.core.common

import com.fundcircle.app.domain.model.WriteKind
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WriteRejectionsTest {

    @Test
    fun refusalsReportedBeforeAnyoneListens_areKept_andArriveInOrder() = runTest {
        val rejections = WriteRejections()

        rejections.report(WriteKind.DEPOSIT)
        rejections.report(WriteKind.MEMBER_STATUS)

        assertThat(rejections.rejected.take(2).toList()).containsExactly(WriteKind.DEPOSIT, WriteKind.MEMBER_STATUS).inOrder()
    }
}
