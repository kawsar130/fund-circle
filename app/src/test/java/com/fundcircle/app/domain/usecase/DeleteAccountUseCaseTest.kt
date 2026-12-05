package com.fundcircle.app.domain.usecase

import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AccountRepository
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.repository.MemberRecordRef
import com.fundcircle.app.domain.repository.MemberRepository
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Runs DeleteAccountUseCase against an in-memory copy of the person's circles, with the real
 * hand-over, status and leave use cases on top. A step that fails throws before it changes anything.
 */
class DeleteAccountUseCaseTest {

    private val me = "me@x.com"
    private val uid = "me-uid"

    /** The circles, their members, and what has happened so far. */
    private inner class World {
        val circles = linkedMapOf<String, FundCircle>()
        val members = mutableMapOf<String, MutableList<CircleMember>>()
        var myCount = 0
        val erased = mutableSetOf<MemberRecordRef>()
        var profileDeleted = false
        var countDeleted = false
        var accountDeleted = false
        var signedOut = false
        val failOnce = mutableSetOf<String>()
        val steps = mutableListOf<String>()

        fun step(name: String) {
            steps += name
            if (failOnce.remove(name)) throw IllegalStateException("$name failed")
        }

        fun myCircles() = circles.values.filter { me in it.memberEmails }

        fun setStatus(fundId: String, userId: String, status: MemberStatus) {
            val list = members.getValue(fundId)
            val i = list.indexOfFirst { it.userId == userId }
            list[i] = list[i].copy(status = status)
        }

        fun removeEmail(fundId: String, email: String) {
            val c = circles.getValue(fundId)
            circles[fundId] = c.copy(memberEmails = c.memberEmails - email)
        }
    }

    private fun circle(id: String, admin: String = uid, adminEmail: String = me, emails: List<String>, shared: Boolean = true) =
        FundCircle(
            id = id, name = id, description = null, currency = Currency.BDT, adminId = admin, adminEmail = adminEmail,
            memberEmails = emails, memberCount = emails.size, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
            isLocked = false, createdAt = 1L, hadOtherMembers = shared
        )

    private fun member(userId: String, email: String, status: MemberStatus = MemberStatus.ACTIVE, role: MemberRole = MemberRole.MEMBER) =
        CircleMember(userId, "FC-$userId", email, userId, role = role, status = status, totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L)

    private val nasrin = member("nasrin", "nasrin@x.com")
    private val invited = member("inv", "inv@x.com", MemberStatus.PENDING)

    /** One circle of each case, plus a circle left earlier where my record still has my details. */
    private fun world() = World().apply {
        circles["mine"] = circle("mine", emails = listOf(me), shared = false)
        members["mine"] = mutableListOf(member(uid, me, role = MemberRole.ADMIN))
        circles["shared"] = circle("shared", emails = listOf(me, "nasrin@x.com"))
        members["shared"] = mutableListOf(member(uid, me, role = MemberRole.ADMIN), nasrin)
        circles["quiet"] = circle("quiet", emails = listOf(me, "off@x.com", "inv@x.com"))
        members["quiet"] = mutableListOf(member(uid, me, role = MemberRole.ADMIN), member("off", "off@x.com", MemberStatus.INACTIVE), invited)
        circles["theirs"] = circle("theirs", admin = "boss", adminEmail = "boss@x.com", emails = listOf("boss@x.com", me))
        members["theirs"] = mutableListOf(member("boss", "boss@x.com", role = MemberRole.ADMIN), member("inv-me", me))
        circles["old"] = circle("old", admin = "boss", adminEmail = "boss@x.com", emails = listOf("boss@x.com"))
        members["old"] = mutableListOf(member("boss", "boss@x.com", role = MemberRole.ADMIN), member("old-me", me, MemberStatus.LEFT))
        myCount = 4
    }

    private fun useCase(world: World, online: Boolean = true): DeleteAccountUseCase {
        val fundRepository: FundRepository = mockk()
        every { fundRepository.observeUserCircles() } answers { flowOf(world.myCircles()) }
        every { fundRepository.observeCircle(any()) } answers { flowOf(world.circles.getValue(firstArg())) }
        coEvery { fundRepository.transferAdminRole(any(), any(), any(), any()) } answers {
            world.step("transfer")
            val fundId = firstArg<String>()
            world.circles[fundId] = world.circles.getValue(fundId).copy(adminId = thirdArg(), adminEmail = arg(3))
            Result.success(Unit)
        }

        val memberRepository: MemberRepository = mockk()
        every { memberRepository.observeMembers(any()) } answers { flowOf(world.members.getValue(firstArg()).toList()) }
        coEvery { memberRepository.toggleMemberStatus(any(), any(), any(), any(), any(), any()) } answers {
            world.step("cancelInvite")
            val fundId = firstArg<String>()
            world.setStatus(fundId, secondArg(), arg(3))
            if (arg<MemberStatus>(3) == MemberStatus.LEFT) world.removeEmail(fundId, thirdArg())
            Result.success(Unit)
        }
        coEvery { memberRepository.leaveCircle(any(), any(), any(), any()) } answers {
            world.step("leave")
            world.setStatus(firstArg(), secondArg(), MemberStatus.LEFT)
            world.removeEmail(firstArg(), thirdArg())
            world.myCount--
            Result.success(Unit)
        }

        val account = object : AccountRepository {
            override suspend fun reauthenticate(idToken: String) = act("reauth") { check(idToken == "token") }
            override suspend fun deleteOnlyYoursCircle(fundId: String, email: String) = act("deleteOnlyYours") {
                if (world.circles.remove(fundId) != null) world.myCount--
            }
            override suspend fun eraseMyDetails(record: MemberRecordRef) = act("erase") { world.erased += record }
            override suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int) =
                act("leaveAsLastAdmin") {
                    world.setStatus(fundId, memberDocId, MemberStatus.LEFT)
                    world.removeEmail(fundId, email)
                    world.circles[fundId] = world.circles.getValue(fundId).copy(isLocked = true, adminId = "", adminEmail = "")
                    world.myCount--
                    Unit
                }
            override suspend fun findMyMemberRecords(email: String) = act("findRecords") {
                world.members.flatMap { (fundId, list) ->
                    list.filter { it.email == email && fundId in world.circles }.map { MemberRecordRef(fundId, it.userId) }
                }
            }
            override suspend fun deleteProfile(uid: String) = act("deleteProfile") { world.profileDeleted = true }
            override suspend fun deleteCircleCount(email: String) = act("deleteCount") {
                check(world.myCount == 0) { "count is ${world.myCount}" }
                world.countDeleted = true
            }
            override suspend fun deleteSignInAccount() = act("deleteAccount") { world.accountDeleted = true }

            private fun <T> act(name: String, block: () -> T): Result<T> =
                runCatching { world.step(name); block() }
        }

        val auth: AuthRepository = mockk()
        every { auth.userSession } returns flowOf(UserSession(uid, me, "Me", null, "id"))
        coEvery { auth.signOut() } answers { world.signedOut = true; Result.success(Unit) }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(online) }

        return DeleteAccountUseCase(
            accountRepository = account,
            loadDeletionPlan = LoadDeletionPlanUseCase(fundRepository, memberRepository, auth),
            transferAdminOwnership = TransferAdminOwnershipUseCase(fundRepository),
            toggleMemberStatus = ToggleMemberStatusUseCase(memberRepository, fundRepository),
            leaveCircle = LeaveCircleUseCase(memberRepository),
            authRepository = auth,
            networkMonitor = network
        )
    }

    private val newAdmins = mapOf("shared" to nasrin)

    private fun World.assertFullyDeleted() {
        assertThat(myCircles()).isEmpty()
        assertThat(circles).doesNotContainKey("mine")
        assertThat(circles.getValue("shared").adminId).isEqualTo("nasrin")
        assertThat(circles.getValue("quiet").let { Triple(it.isLocked, it.adminId, it.adminEmail) }).isEqualTo(Triple(true, "", ""))
        assertThat(members.getValue("quiet").first { it.userId == "inv" }.status).isEqualTo(MemberStatus.LEFT)
        assertThat(erased).containsAtLeast(
            MemberRecordRef("shared", uid), MemberRecordRef("quiet", uid), MemberRecordRef("theirs", "inv-me"), MemberRecordRef("old", "old-me")
        )
        assertThat(myCount).isEqualTo(0)
        assertThat(listOf(profileDeleted, countDeleted, accountDeleted, signedOut)).containsExactly(true, true, true, true)
    }

    @Test
    fun steps_runInTheSpecOrder() = runTest {
        val world = world()

        val result = useCase(world)("token", newAdmins)

        assertThat(result.isSuccess).isTrue()
        world.assertFullyDeleted()
        val firsts = listOf("reauth", "deleteOnlyYours", "transfer", "leaveAsLastAdmin", "findRecords", "deleteProfile", "deleteCount", "deleteAccount")
            .map { world.steps.indexOf(it) }
        assertThat(firsts).isInOrder()
        assertThat(world.steps.indexOf("cancelInvite")).isLessThan(world.steps.indexOf("leaveAsLastAdmin"))
        assertThat(world.steps.last()).isEqualTo("deleteAccount")
    }

    @Test
    fun offline_changesNothing() = runTest {
        val world = world()

        val result = useCase(world, online = false)("token", newAdmins)

        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Network.Offline)
        assertThat(world.steps).isEmpty()
    }

    @Test
    fun cancelledSignIn_changesNothing() = runTest {
        val world = world().apply { failOnce += "reauth" }

        val result = useCase(world)("token", newAdmins)

        assertThat(result.isFailure).isTrue()
        assertThat(world.steps).containsExactly("reauth")
        assertThat(world.myCount).isEqualTo(4)
    }

    @Test
    fun aMissingNewAdmin_changesNothing() = runTest {
        val world = world()

        val result = useCase(world)("token", emptyMap())

        assertThat(result.isFailure).isTrue()
        assertThat(world.steps).containsExactly("reauth")
    }

    @Test
    fun lastOne_cancelsPendingInvites_beforeLeaving() = runTest {
        val world = world()

        useCase(world)("token", newAdmins)

        assertThat(world.steps.indexOf("cancelInvite")).isLessThan(world.steps.indexOf("leaveAsLastAdmin"))
        assertThat(world.circles.getValue("quiet").memberEmails).containsExactly("off@x.com")
    }

    @Test
    fun onlyYours_isDeleted_notLeft() = runTest {
        val world = world()

        useCase(world)("token", newAdmins)

        assertThat(world.circles).doesNotContainKey("mine")
        assertThat(world.erased.map { it.fundId }).doesNotContain("mine")
    }

    @Test
    fun formerCircles_areErased_too() = runTest {
        val world = world()

        useCase(world)("token", newAdmins)

        assertThat(world.erased).contains(MemberRecordRef("old", "old-me"))
    }

    @Test
    fun resumesAfterAFailureAtEachStep() = runTest {
        val steps = listOf(
            "reauth", "deleteOnlyYours", "transfer", "cancelInvite", "leaveAsLastAdmin", "leave", "findRecords", "erase",
            "deleteProfile", "deleteCount", "deleteAccount"
        )
        for (failing in steps) {
            val world = world().apply { failOnce += failing }
            val useCase = useCase(world)

            val first = useCase("token", newAdmins)
            val second = useCase("token", newAdmins)

            assertWithMessage("first run failing at $failing").that(first.isFailure).isTrue()
            assertWithMessage("second run after $failing: ${second.exceptionOrNull()}").that(second.isSuccess).isTrue()
            world.assertFullyDeleted()
        }
    }
}
