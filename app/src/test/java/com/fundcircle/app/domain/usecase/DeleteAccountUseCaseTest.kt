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
import com.fundcircle.app.domain.repository.MemberRecordRef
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
 * Runs DeleteAccountUseCase against an in-memory copy of the server: the circles, their members and
 * the person's count, all read and written through a fake AccountRepository. A step that fails
 * throws before it changes anything, except where a test says it fails part-way.
 */
class DeleteAccountUseCaseTest {

    private val me = "me@x.com"
    private val uid = "me-uid"

    private inner class World {
        val circles = linkedMapOf<String, FundCircle>()
        val members = mutableMapOf<String, MutableList<CircleMember>>()
        var myCount = 0
        val erased = mutableSetOf<MemberRecordRef>()
        var profileDeleted = false
        var countDeleted = false
        var accountDeleted = false
        var signedOut = false
        var signOutFails = false
        val failOnce = mutableSetOf<String>()
        val steps = mutableListOf<String>()

        fun step(name: String) {
            steps += name
            if (failOnce.remove(name)) throw IllegalStateException("$name failed")
        }

        fun myCircles() = circles.values.filter { me in it.memberEmails }

        fun setStatus(fundId: String, userId: String, status: MemberStatus) {
            val list = members.getValue(fundId)
            val i = list.indexOfFirst { it.memberDocId == userId }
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
    private val rahim = member("rahim", "rahim@x.com")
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

    private inner class FakeAccount(private val world: World) : AccountRepository {
        /** Fails the first delete of an only-yours circle after its children went, before the circle did. */
        var failPartWayOnce = false

        override suspend fun reauthenticate(idToken: String) = does("reauth") { check(idToken == "token") }
        override suspend fun loadMyCircles(email: String) = act("load") { world.myCircles() }
        override suspend fun loadMembers(fundId: String) = act("load") { world.members[fundId].orEmpty().toList() }
        override suspend fun handOver(fundId: String, currentAdminDocId: String, newAdminDocId: String, newAdminEmail: String) =
            does("transfer") {
                world.circles[fundId] = world.circles.getValue(fundId).copy(adminId = newAdminDocId, adminEmail = newAdminEmail)
            }
        override suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int) = does("leave") {
            check(world.circles.getValue(fundId).adminEmail != email) { "the admin can't leave this way" }
            world.setStatus(fundId, memberDocId, MemberStatus.LEFT)
            world.removeEmail(fundId, email)
            world.myCount--
        }
        override suspend fun cancelInvite(fundId: String, memberDocId: String, email: String) = does("cancelInvite") {
            world.setStatus(fundId, memberDocId, MemberStatus.LEFT)
            world.removeEmail(fundId, email)
        }
        override suspend fun deleteOnlyYoursCircle(fundId: String, email: String) = does("deleteOnlyYours") {
            if (fundId !in world.circles) return@does
            world.members.remove(fundId) // The children go first...
            if (failPartWayOnce) {
                failPartWayOnce = false
                throw IllegalStateException("connection lost before the circle itself")
            }
            world.circles.remove(fundId) // ...then the circle, with the count.
            world.myCount--
        }
        override suspend fun eraseMyDetails(record: MemberRecordRef) = does("erase") { world.erased += record }
        override suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int) =
            does("leaveAsLastAdmin") {
                world.setStatus(fundId, memberDocId, MemberStatus.LEFT)
                world.removeEmail(fundId, email)
                world.circles[fundId] = world.circles.getValue(fundId).copy(isLocked = true, adminId = "", adminEmail = "")
                world.myCount--
            }
        override suspend fun findMyMemberRecords(email: String) = act("findRecords") {
            world.members.flatMap { (fundId, list) -> list.filter { it.email == email }.map { MemberRecordRef(fundId, it.memberDocId) } }
        }
        override suspend fun deleteProfile(uid: String) = does("deleteProfile") { world.profileDeleted = true }
        override suspend fun deleteCircleCount(email: String) = does("deleteCount") {
            check(world.myCount == 0) { "count is ${world.myCount}" }
            world.countDeleted = true
        }
        override suspend fun deleteSignInAccount() = does("deleteAccount") { world.accountDeleted = true }

        private suspend fun does(name: String, block: suspend () -> Unit): Result<Unit> =
            runCatching { world.step(name); block() }

        private suspend fun <T> act(name: String, block: suspend () -> T): Result<T> =
            runCatching { world.step(name); block() }
    }

    private fun useCase(world: World, account: AccountRepository = FakeAccount(world), online: Boolean = true): DeleteAccountUseCase {
        val auth: AuthRepository = mockk()
        every { auth.userSession } returns flowOf(UserSession(uid, me, "Me", null, "id"))
        coEvery { auth.signOut() } answers {
            if (world.signOutFails) {
                Result.failure(IllegalStateException("credential state"))
            } else {
                world.signedOut = true
                Result.success(Unit)
            }
        }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(online) }
        return DeleteAccountUseCase(account, LoadDeletionPlanUseCase(account, auth), auth, network)
    }

    private val newAdmins = mapOf("shared" to nasrin)

    private fun World.assertFullyDeleted() {
        assertThat(myCircles()).isEmpty()
        assertThat(circles).doesNotContainKey("mine")
        assertThat(circles.getValue("shared").adminId).isEqualTo("nasrin")
        assertThat(circles.getValue("quiet").let { Triple(it.isLocked, it.adminId, it.adminEmail) }).isEqualTo(Triple(true, "", ""))
        assertThat(members.getValue("quiet").first { it.memberDocId == "inv" }.status).isEqualTo(MemberStatus.LEFT)
        assertThat(erased).containsAtLeast(
            MemberRecordRef("shared", uid), MemberRecordRef("quiet", uid), MemberRecordRef("theirs", "inv-me"), MemberRecordRef("old", "old-me")
        )
        assertThat(myCount).isEqualTo(0)
        assertThat(listOf(profileDeleted, countDeleted, accountDeleted)).containsExactly(true, true, true)
    }

    private fun World.writes() = steps.filterNot { it == "reauth" || it == "load" }

    @Test
    fun steps_runInTheSpecOrder() = runTest {
        val world = world()

        val result = useCase(world)("token", newAdmins)

        assertThat(result.isSuccess).isTrue()
        world.assertFullyDeleted()
        assertThat(world.signedOut).isTrue()
        val firsts = listOf("reauth", "load", "deleteOnlyYours", "transfer", "leaveAsLastAdmin", "findRecords", "deleteProfile", "deleteCount", "deleteAccount")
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
        assertThat(world.writes()).isEmpty()
    }

    @Test
    fun aChosenAdminNoLongerActive_changesNothing() = runTest {
        // Picked on the screen while active; deactivated on the server before Delete was pressed.
        val world = world().apply {
            circles["shared"] = circle("shared", emails = listOf(me, "nasrin@x.com", "rahim@x.com"))
            members["shared"] = mutableListOf(member(uid, me, role = MemberRole.ADMIN), nasrin, rahim.copy(status = MemberStatus.INACTIVE))
        }

        val result = useCase(world)("token", mapOf("shared" to rahim))

        assertThat(result.isFailure).isTrue()
        assertThat(world.writes()).isEmpty()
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
    fun aPartlyDeletedCircleOnlyEverYours_isFinishedOnTheNextRun() = runTest {
        // Its entries and your member record went, then the connection dropped before the circle did.
        val world = world()
        val account = FakeAccount(world).apply { failPartWayOnce = true }
        val useCase = useCase(world, account)

        val first = useCase("token", newAdmins)
        val second = useCase("token", newAdmins)

        assertThat(first.isFailure).isTrue()
        assertWithMessage("${second.exceptionOrNull()}").that(second.isSuccess).isTrue()
        world.assertFullyDeleted()
    }

    @Test
    fun aFailedSignOut_afterTheAccountIsGone_stillSucceeds() = runTest {
        val world = world().apply { signOutFails = true }

        val result = useCase(world)("token", newAdmins)

        assertThat(result.isSuccess).isTrue()
        world.assertFullyDeleted()
    }

    @Test
    fun resumesAfterAFailureAtEachStep() = runTest {
        val steps = listOf(
            "reauth", "load", "deleteOnlyYours", "transfer", "cancelInvite", "leaveAsLastAdmin", "leave", "findRecords", "erase",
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
