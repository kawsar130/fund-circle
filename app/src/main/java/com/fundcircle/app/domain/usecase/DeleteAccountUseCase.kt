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
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor
) {

    /** [newAdmins]: circle id to the ACTIVE member chosen to take over, for every HAND_OVER circle. */
    suspend operator fun invoke(idToken: String, newAdmins: Map<String, CircleMember>): Result<Unit> = runCatchingCancellable {
        if (!networkMonitor.isOnline.first()) throw FundCircleError.Network.Offline
        accountRepository.reauthenticate(idToken).getOrThrow()
        val session = authRepository.userSession.first() ?: throw FundCircleError.Authorization.SessionExpired

        val plan = loadDeletionPlan().getOrThrow()
        // The chosen admin must still be active on the server, not just when the screen loaded.
        check(plan.none { it.case == DeletionCase.HAND_OVER && chosenAdmin(it, newAdmins) == null }) {
            "Choose who becomes admin of every circle you hand over, from its active members."
        }

        plan.forEach { handle(it, newAdmins, session.email) }

        // Your details go from every record with your email, including circles you left before.
        accountRepository.findMyMemberRecords(session.email).getOrThrow()
            .forEach { accountRepository.eraseMyDetails(it).getOrThrow() }

        accountRepository.deleteProfile(session.uid).getOrThrow()
        accountRepository.deleteCircleCount(session.email).getOrThrow()
        accountRepository.deleteSignInAccount().getOrThrow()
        // The account is gone; clearing the local session is best-effort and can't undo that.
        authRepository.signOut()
    }

    private fun chosenAdmin(item: CircleInDeletion, newAdmins: Map<String, CircleMember>): CircleMember? {
        val chosen = newAdmins[item.circle.id] ?: return null
        return item.candidates.firstOrNull { it.memberDocId == chosen.memberDocId }
    }

    private suspend fun handle(item: CircleInDeletion, newAdmins: Map<String, CircleMember>, email: String) {
        val circle = item.circle
        // A circle only ever yours needs no record of yours: a run that stopped part-way may already
        // have deleted it, with the circle's other documents, before the circle itself.
        if (item.case == DeletionCase.ONLY_YOURS) {
            accountRepository.deleteOnlyYoursCircle(circle.id, email).getOrThrow()
            return
        }
        val self = item.self ?: throw FundCircleError.Unexpected("deletion-no-own-member-record")
        when (item.case) {
            DeletionCase.ONLY_YOURS -> Unit
            DeletionCase.HAND_OVER -> {
                val next = chosenAdmin(item, newAdmins) ?: throw FundCircleError.Unexpected("deletion-no-new-admin")
                accountRepository.handOver(circle.id, self.memberDocId, next.memberDocId, next.email).getOrThrow()
                // You're a member now: leave as members do.
                leave(circle.id, self, email)
            }
            DeletionCase.LAST_ONE -> {
                item.pendingInvites.forEach { invite ->
                    accountRepository.cancelInvite(circle.id, invite.memberDocId, invite.email).getOrThrow()
                }
                accountRepository.leaveAsLastAdmin(
                    circle.id, self.memberDocId, email, MemberStatus.memberCountChange(self.status, MemberStatus.LEFT)
                ).getOrThrow()
            }
            DeletionCase.LEAVE -> leave(circle.id, self, email)
        }
    }

    private suspend fun leave(fundId: String, self: CircleMember, email: String) =
        accountRepository.leaveCircle(fundId, self.memberDocId, email, MemberStatus.memberCountChange(self.status, MemberStatus.LEFT)).getOrThrow()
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
