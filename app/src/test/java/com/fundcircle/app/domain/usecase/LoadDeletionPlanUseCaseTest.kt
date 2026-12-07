package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.AccountRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LoadDeletionPlanUseCaseTest {

    @Test
    fun groupsMembersByCircle_andPassesTheSession() = runTest {
        fun circle(id: String, emails: List<String>) = FundCircle(
            id, id, null, Currency.BDT, "me-uid", "me@x.com", emails, emails.size, 0L, 0L, 0L, false, 1L, hadOtherMembers = id != "mine"
        )
        fun member(id: String, email: String) =
            CircleMember(id, "FC", email, id, role = MemberRole.MEMBER, status = MemberStatus.ACTIVE, totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L)
        // Read from the server, so a cached roster can't misclassify a circle.
        val account: AccountRepository = mockk {
            coEvery { loadMyCircles("me@x.com") } returns Result.success(listOf(circle("mine", listOf("me@x.com")), circle("shared", listOf("me@x.com", "n@x.com"))))
            coEvery { loadMembers("mine") } returns Result.success(listOf(member("me-uid", "me@x.com")))
            coEvery { loadMembers("shared") } returns Result.success(listOf(member("me-uid", "me@x.com"), member("n", "n@x.com")))
        }
        val auth: AuthRepository = mockk { every { userSession } returns flowOf(UserSession("me-uid", "me@x.com", "Me", null, "t")) }

        val plan = LoadDeletionPlanUseCase(account, auth)().getOrThrow()

        assertThat(plan.map { it.circle.id to it.case }).containsExactly("mine" to DeletionCase.ONLY_YOURS, "shared" to DeletionCase.HAND_OVER).inOrder()
        assertThat(plan.last().candidates.map { it.memberDocId }).containsExactly("n")
    }
}
