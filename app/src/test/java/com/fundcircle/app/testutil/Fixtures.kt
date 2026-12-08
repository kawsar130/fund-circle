package com.fundcircle.app.testutil

import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.model.Reversal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * Sample domain objects for tests: the one place that builds them.
 *
 * Each builder takes the model's own parameters, in the model's order, with a default for every
 * one. A test names only the fields it is about, and a new field on a model means a new default
 * here, not an edit in every test. Defaults describe one small circle: an admin, a member, a
 * deposit and an expense.
 */

const val FUND_ID = "fund-1"

/** 14 Nov 2023, 22:13 UTC: a fixed "now" for dates. */
const val NOW = 1_700_000_000_000L

const val ADMIN_UID = "admin-uid"
const val ADMIN_EMAIL = "admin@example.com"
const val MEMBER_DOC_ID = "member-1"
const val MEMBER_EMAIL = "member@example.com"

fun aCircle(
    id: String = FUND_ID,
    name: String = "Green Valley",
    description: String? = null,
    currency: Currency = Currency.BDT,
    adminId: String = ADMIN_UID,
    adminEmail: String = ADMIN_EMAIL,
    memberEmails: List<String> = listOf(adminEmail, MEMBER_EMAIL),
    memberCount: Int = memberEmails.size,
    totalDeposits: Long = 0L,
    totalExpenses: Long = 0L,
    recordedBalance: Long = totalDeposits - totalExpenses,
    isLocked: Boolean = false,
    createdAt: Long = NOW,
    hadOtherMembers: Boolean = true,
) = FundCircle(
    id, name, description, currency, adminId, adminEmail, memberEmails, memberCount,
    totalDeposits, totalExpenses, recordedBalance, isLocked, createdAt, hadOtherMembers,
)

fun aMember(
    memberDocId: String = MEMBER_DOC_ID,
    memberCode: String = "FC-002",
    email: String = MEMBER_EMAIL,
    name: String = "Rahim Uddin",
    phone: String = "",
    role: MemberRole = MemberRole.MEMBER,
    status: MemberStatus = MemberStatus.ACTIVE,
    totalContributed: Long = 0L,
    depositCount: Long = 0L,
    joinedAt: Long = NOW,
    lastActiveAt: Long = NOW,
) = CircleMember(
    memberDocId, memberCode, email, name, phone, role, status, totalContributed, depositCount, joinedAt, lastActiveAt,
)

/** The circle's creator: document ID = uid, code FC-001, ADMIN. */
fun anAdmin(
    memberDocId: String = ADMIN_UID,
    memberCode: String = CircleMember.FIRST_CODE,
    email: String = ADMIN_EMAIL,
    name: String = "Kawsar Ahmed",
) = aMember(memberDocId = memberDocId, memberCode = memberCode, email = email, name = name, role = MemberRole.ADMIN)

fun aDeposit(
    id: String = "deposit-1",
    fundId: String = FUND_ID,
    memberDocId: String = MEMBER_DOC_ID,
    memberEmail: String = MEMBER_EMAIL,
    memberName: String = "Rahim Uddin",
    amount: Long = 1_000L,
    depositDate: Long = NOW,
    paymentMethod: PaymentMethod = PaymentMethod.CASH,
    note: String? = null,
    isReversed: Boolean = false,
    reversal: Reversal? = null,
    isPendingSync: Boolean = false,
    createdAt: Long = 0L,
) = Deposit(
    id, fundId, memberDocId, memberEmail, memberName, amount, depositDate, paymentMethod, note,
    isReversed, reversal, isPendingSync, createdAt,
)

fun anExpense(
    id: String = "expense-1",
    fundId: String = FUND_ID,
    amount: Long = 500L,
    expenseDate: Long = NOW,
    category: ExpenseCategory = ExpenseCategory.OTHERS,
    description: String = "Office supplies",
    paymentMethod: PaymentMethod = PaymentMethod.CASH,
    paidBy: String = ADMIN_EMAIL,
    createdBy: String = ADMIN_UID,
    creatorEmail: String = ADMIN_EMAIL,
    isReversed: Boolean = false,
    reversal: Reversal? = null,
    isPendingSync: Boolean = false,
    createdAt: Long = 0L,
) = Expense(
    id, fundId, amount, expenseDate, category, description, paymentMethod, paidBy, createdBy, creatorEmail,
    isReversed, reversal, isPendingSync, createdAt,
)

fun aTransactionItem(
    id: String = "deposit-1",
    fundId: String = FUND_ID,
    isExpense: Boolean = false,
    title: String = "Rahim Uddin",
    amount: Long = 1_000L,
    timestamp: Long = NOW,
    paymentMethod: PaymentMethod = PaymentMethod.CASH,
    isReversed: Boolean = false,
    category: ExpenseCategory? = null,
    reversalReason: String? = null,
    isPendingSync: Boolean = false,
    memberEmail: String? = null,
    paidBy: String? = null,
    createdAt: Long = 0L,
    reversedAt: Long? = null,
    note: String? = null,
) = TransactionItem(
    id, fundId, isExpense, title, amount, timestamp, paymentMethod, isReversed, category, reversalReason,
    isPendingSync, memberEmail, paidBy, createdAt, reversedAt, note,
)

/** Signed in as the admin unless told otherwise. */
fun aSession(
    uid: String = ADMIN_UID,
    email: String = ADMIN_EMAIL,
    displayName: String = "Kawsar Ahmed",
    photoUrl: String? = null,
    idToken: String = "id-token",
    activeCircleId: String? = null,
) = UserSession(uid, email, displayName, photoUrl, idToken, activeCircleId)

fun aKyc(
    memberDocId: String = MEMBER_DOC_ID,
    nidNumber: String = "1234567890",
    maskedNid: String = "******7890",
    nomineeName: String = "Nasrin Akter",
    nomineePhone: String = "01711111111",
    nomineeRelation: String = "Spouse",
    verifiedByAdmin: Boolean = false,
    updatedAt: Long = 0L,
) = MemberKyc(memberDocId, nidNumber, maskedNid, nomineeName, nomineePhone, nomineeRelation, verifiedByAdmin, updatedAt)

/** A NetworkMonitor whose connection a test switches with [online]. */
class FakeNetworkMonitor(startOnline: Boolean = true) : NetworkMonitor {
    val online = MutableStateFlow(startOnline)
    override val isOnline: Flow<Boolean> = online
}
