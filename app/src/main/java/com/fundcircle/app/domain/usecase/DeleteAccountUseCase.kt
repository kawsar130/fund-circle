package com.fundcircle.app.domain.usecase

import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.AccountRepository
import com.fundcircle.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * Deletes the signed-in person's account (account deletion design, "Order of work").
 *
 * Every run starts from the circles as they are now, and each step skips what is already done,
 * so after a failure the same call finishes the job. Nothing changes before the fresh sign-in.
 */
class DeleteAccountUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val loadDeletionPlan: LoadDeletionPlanUseCase,
    private val transferAdminOwnership: TransferAdminOwnershipUseCase,
    private val toggleMemberStatus: ToggleMemberStatusUseCase,
    private val leaveCircle: LeaveCircleUseCase,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor
) {

    /** [newAdmins]: circle id to the ACTIVE member chosen to take over, for every HAND_OVER circle. */
    suspend operator fun invoke(idToken: String, newAdmins: Map<String, CircleMember>): Result<Unit> = runCatchingCancellable {
        if (!networkMonitor.isOnline.first()) throw FundCircleError.Network.Offline
        accountRepository.reauthenticate(idToken).getOrThrow()
        val session = authRepository.userSession.first() ?: throw FundCircleError.Authorization.SessionExpired

        val plan = loadDeletionPlan().getOrThrow()
        check(plan.none { it.case == DeletionCase.HAND_OVER && newAdmins[it.circle.id] == null }) {
            "Choose who becomes admin of every circle you hand over."
        }

        plan.forEach { handle(it, newAdmins, session.email) }

        // Your details go from every record with your email, including circles you left before.
        accountRepository.findMyMemberRecords(session.email).getOrThrow()
            .forEach { accountRepository.eraseMyDetails(it).getOrThrow() }

        accountRepository.deleteProfile(session.uid).getOrThrow()
        accountRepository.deleteCircleCount(session.email).getOrThrow()
        accountRepository.deleteSignInAccount().getOrThrow()
        authRepository.signOut().getOrThrow()
    }

    private suspend fun handle(item: CircleInDeletion, newAdmins: Map<String, CircleMember>, email: String) {
        val circle = item.circle
        val self = item.self ?: throw IllegalStateException("No member record of yours in ${circle.id}.")
        when (item.case) {
            DeletionCase.ONLY_YOURS -> accountRepository.deleteOnlyYoursCircle(circle.id, email).getOrThrow()
            DeletionCase.HAND_OVER -> {
                val next = newAdmins.getValue(circle.id)
                transferAdminOwnership(circle.id, self.userId, next.userId, next.email, circle).getOrThrow()
                // You're a member now: leave as members do.
                leaveCircle(circle.id, self, circle.copy(adminId = next.userId, adminEmail = next.email)).getOrThrow()
            }
            DeletionCase.LAST_ONE -> {
                item.pendingInvites.forEach { invite ->
                    toggleMemberStatus(circle.id, invite.userId, invite.email, invite.status, MemberStatus.LEFT).getOrThrow()
                }
                accountRepository.leaveAsLastAdmin(
                    circle.id, self.userId, email, MemberStatus.memberCountChange(self.status, MemberStatus.LEFT)
                ).getOrThrow()
            }
            DeletionCase.LEAVE -> leaveCircle(circle.id, self, circle).getOrThrow()
        }
    }
}

/** runCatching that lets cancellation through. */
internal inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
