// Allow/deny suite for the root firestore.rules, run against the Firestore emulator.
//
//   npm run test:emulator        (starts the emulator, runs the suite, stops it)
//   npm test                     (when an emulator is already running and
//                                 FIRESTORE_EMULATOR_HOST is set)
//
// "App flows" mirror the writes in app/src/main/java/com/fundcircle/app/data/datasource/remote/*Impl.kt
// and must stay ALLOWED. "Attacks" must stay DENIED. If you change a client write path, change the
// matching case here in the same commit.

import { readFileSync } from 'node:fs';
import { after, before, describe, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  arrayRemove, arrayUnion, collection, collectionGroup, deleteDoc, doc, getDoc, getDocs, increment, query,
  setDoc, setLogLevel, updateDoc, where, writeBatch,
} from 'firebase/firestore';

// Every DENY case makes the SDK log a PERMISSION_DENIED stream error; keep the report readable.
setLogLevel('silent');

const RULES = readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8');
const F = 'f1';
const NOW = () => Date.now();
const DAY = 86_400_000;

let env;

before(async () => {
  if (!process.env.FIRESTORE_EMULATOR_HOST) {
    throw new Error('FIRESTORE_EMULATOR_HOST is not set. Run `npm run test:emulator`, or start the emulator first.');
  }
  // Host and port come from FIRESTORE_EMULATOR_HOST, which `firebase emulators:exec` sets.
  env = await initializeTestEnvironment({ projectId: 'demo-fundcircle', firestore: { rules: RULES } });
});

after(async () => {
  await env?.cleanup();
});

// --- Identities -------------------------------------------------------------------------------

const as = (uid, email) => () => env.authenticatedContext(uid, { email, email_verified: true }).firestore();
const admin = as('adminUid', 'admin@x.com');
// The member was invited by email, so their member doc id ("invite-1") is not their uid.
const member = as('memberUid', 'member@x.com');
const stranger = as('strangerUid', 'stranger@x.com');
// Auth email with mixed case: the rules compare lower-cased emails.
const newbie = as('newUid', 'New.User@X.com');

// --- Fixtures ---------------------------------------------------------------------------------

async function seed(fundOverrides = {}, counts = { 'admin@x.com': 1, 'member@x.com': 1 }) {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [email, count] of Object.entries(counts)) {
      await setDoc(doc(db, 'circle_counts', email), { count, lastFundId: 'seed' });
    }
    await setDoc(doc(db, 'funds', F), {
      fundId: F, name: 'Circle', description: null, currency: 'BDT', adminId: 'adminUid', adminEmail: 'admin@x.com',
      memberEmails: ['admin@x.com', 'member@x.com'], memberCount: 2, totalDeposits: 1000, totalExpenses: 100,
      recordedBalance: 900, isLocked: false, createdAt: 1, updatedAt: 1, ...fundOverrides,
    });
    await setDoc(doc(db, `funds/${F}/members/adminUid`), {
      userId: 'adminUid', memberId: 'FC-001', email: 'admin@x.com', name: 'Admin', role: 'ADMIN', status: 'ACTIVE',
      totalContributed: 0, joinedAt: 1, lastActiveAt: 1,
    });
    await setDoc(doc(db, `funds/${F}/members/invite-1`), {
      userId: 'invite-1', memberId: 'FC-002', email: 'member@x.com', name: 'Member', phone: '01700000000',
      role: 'MEMBER', status: 'ACTIVE', totalContributed: 500, depositCount: 1, joinedAt: 1, lastActiveAt: 1,
    });
    await setDoc(doc(db, `funds/${F}/deposits/dep-old`), {
      depositId: 'dep-old', fundId: F, memberId: 'invite-1', memberEmail: 'member@x.com', memberName: 'Member',
      amount: 500, depositDate: 1, paymentMethod: 'Cash', note: null,
      isVoid: false, voidReason: null, voidedAt: null, voidedBy: null, createdAt: 1,
    });
    await setDoc(doc(db, `funds/${F}/expenses/exp-old`), {
      expenseId: 'exp-old', fundId: F, amount: 100, expenseDate: 1, category: 'Other', description: 'x',
      paymentMethod: 'Cash', paidBy: '', createdBy: 'adminUid', creatorEmail: 'admin@x.com',
      isVoid: false, voidReason: null, voidedAt: null, voidedBy: null, createdAt: 1,
    });
  });
}

/** Mutate seeded data with rules off, to set up a state the client could not reach itself. */
const unsafe = (path, data) => env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), path), data));

const depositDoc = (id, amount, extra = {}) => ({
  depositId: id, fundId: F, memberId: 'invite-1', memberEmail: 'member@x.com', memberName: 'Member', amount,
  depositDate: NOW() - 1000, paymentMethod: 'Cash', note: null,
  isVoid: false, voidReason: null, voidedAt: null, voidedBy: null, createdAt: NOW() - 1000, ...extra,
});

const expenseDoc = (id, amount, extra = {}) => ({
  expenseId: id, fundId: F, amount, expenseDate: NOW() - 1000, category: 'Other', description: 'Stationery',
  paymentMethod: 'Cash', paidBy: '', createdBy: 'adminUid', creatorEmail: 'admin@x.com',
  isVoid: false, voidReason: null, voidedAt: null, voidedBy: null, createdAt: NOW() - 1000, ...extra,
});

const newFundDoc = (id, overrides = {}) => ({
  fundId: id, name: 'Mine', description: null, currency: 'USD', adminId: 'newUid', adminEmail: 'new.user@x.com',
  memberEmails: ['new.user@x.com'], memberCount: 1, totalDeposits: 0, totalExpenses: 0, recordedBalance: 0,
  isLocked: false, createdAt: NOW(), updatedAt: NOW(), ...overrides,
});

// --- Client write paths (same shape as the Kotlin data sources) ---------------------------------

function recordDeposit(db, id, amount, {
  depositAmount = amount, memberAmount = amount, memberDoc = 'invite-1', touchMember = true, extra = {},
  balance = amount,
} = {}) {
  const b = writeBatch(db);
  b.set(doc(db, `funds/${F}/deposits/${id}`), depositDoc(id, depositAmount, extra));
  b.update(doc(db, 'funds', F), {
    totalDeposits: increment(amount), recordedBalance: increment(balance), updatedAt: NOW(), lastTxId: id,
  });
  if (touchMember) {
    b.update(doc(db, `funds/${F}/members/${memberDoc}`), {
      totalContributed: increment(memberAmount), depositCount: increment(1),
    });
  }
  return b.commit();
}

function recordExpense(db, id, amount, { extra = {}, balance = -amount } = {}) {
  const b = writeBatch(db);
  b.set(doc(db, `funds/${F}/expenses/${id}`), expenseDoc(id, amount, extra));
  b.update(doc(db, 'funds', F), {
    totalExpenses: increment(amount), recordedBalance: increment(balance), updatedAt: NOW(), lastTxId: id,
  });
  return b.commit();
}

// Same shape as voidTransaction: one batch; for a deposit it also lowers the member's totals.
// `entry` adds fields to the entry's update; `totals` replaces the circle's totals move.
function reverse(db, coll, id, amount, voidedBy = 'admin@x.com', {
  touchMember = true, memberAmount = amount, entry = {}, totals = null,
} = {}) {
  const b = writeBatch(db);
  b.update(doc(db, `funds/${F}/${coll}/${id}`), {
    isVoid: true, voidReason: 'Duplicate entry', voidedBy, voidedAt: NOW(), ...entry,
  });
  totals ??= coll === 'deposits'
    ? { totalDeposits: increment(-amount), recordedBalance: increment(-amount) }
    : { totalExpenses: increment(-amount), recordedBalance: increment(amount) };
  b.update(doc(db, 'funds', F), { ...totals, updatedAt: NOW(), lastTxId: id });
  if (coll === 'deposits' && touchMember) {
    b.update(doc(db, `funds/${F}/members/invite-1`), {
      totalContributed: increment(-memberAmount), depositCount: increment(-1),
    });
  }
  return b.commit();
}

// One counter per email: how many circles it belongs to. It moves in the same batch as memberEmails.
const countUp = (db, b, email, fundId = F, by = 1) =>
  b.set(doc(db, 'circle_counts', email), { count: increment(by), lastFundId: fundId }, { merge: true });

function invite(db, id, email, { count = true, by = 1 } = {}) {
  const b = writeBatch(db);
  if (count) countUp(db, b, email, F, by);
  b.set(doc(db, `funds/${F}/members/${id}`), {
    userId: id, memberId: 'FC-003', email, name: 'Invitee', phone: '01711111111', role: 'MEMBER', status: 'ACTIVE',
    totalContributed: 0, joinedAt: NOW(), lastActiveAt: NOW(),
  });
  b.update(doc(db, 'funds', F), { memberCount: increment(1), memberEmails: arrayUnion(email), updatedAt: NOW() });
  return b.commit();
}

// Same shape as MemberRemoteDataSourceImpl.leaveCircle: the member document turns LEFT and stays,
// and in the same batch the email comes off memberEmails, so the circle leaves Your circles, and
// memberCount drops by one, so Your circles stops counting them.
function leave(db, memberDoc, email, {
  status = 'LEFT',
  fund = { memberEmails: arrayRemove(email), memberCount: increment(-1), updatedAt: NOW() },
  count = true,
} = {}) {
  const b = writeBatch(db);
  if (count) countUp(db, b, email.toLowerCase(), F, -1);
  b.update(doc(db, `funds/${F}/members/${memberDoc}`), { status, lastActiveAt: NOW() });
  if (fund) b.update(doc(db, 'funds', F), fund);
  return b.commit();
}

// Same shape as MemberRemoteDataSourceImpl.toggleMemberStatus: the status and memberCount move together.
function setStatus(db, memberDoc, status, countChange) {
  const b = writeBatch(db);
  b.update(doc(db, `funds/${F}/members/${memberDoc}`), { status, lastActiveAt: NOW() });
  b.update(doc(db, 'funds', F), { memberCount: increment(countChange), updatedAt: NOW() });
  return b.commit();
}

const kyc = (verifiedByAdmin) => ({
  userId: 'invite-1', nidNumber: '1234567890', nomineeName: 'N', nomineePhone: '01712345678',
  nomineeRelation: 'Spouse', verifiedByAdmin, updatedAt: NOW(),
});

// --- Cases ------------------------------------------------------------------------------------

const allow = (name, fn, setup = () => seed()) =>
  test(`ALLOW ${name}`, async () => { await setup(); await assertSucceeds(fn()); });
const deny = (name, fn, setup = () => seed()) =>
  test(`DENY  ${name}`, async () => { await setup(); await assertFails(fn()); });

describe('app flows that must keep working', () => {
  allow('create circle batch (fund + creator member + user counter)', () => {
    const db = newbie();
    const b = writeBatch(db);
    b.set(doc(db, 'funds', 'f2'), newFundDoc('f2'));
    b.set(doc(db, 'funds/f2/members/newUid'), {
      userId: 'newUid', memberId: 'FC-001', email: 'new.user@x.com', name: 'N', role: 'ADMIN', status: 'ACTIVE',
      totalContributed: 0, joinedAt: NOW(), lastActiveAt: NOW(),
    });
    b.set(doc(db, 'users/newUid'), { createdCircleCount: increment(1) }, { merge: true });
    countUp(db, b, 'new.user@x.com', 'f2');
    return b.commit();
  });
  allow('query my circles (array-contains email)', () =>
    getDocs(query(collection(member(), 'funds'), where('memberEmails', 'array-contains', 'member@x.com'))));
  allow('member reads fund, members, deposits', async () => {
    const db = member();
    await getDoc(doc(db, 'funds', F));
    await getDocs(collection(db, `funds/${F}/members`));
    return getDocs(collection(db, `funds/${F}/deposits`));
  });
  allow('admin invites member (member doc + count + arrayUnion)', () => invite(admin(), 'invite-2', 'third@x.com'));
  allow('member records deposit with matching increment', () => recordDeposit(member(), 'dep-new', 250));
  allow('deposit for a member doc that has no depositCount yet', () =>
    recordDeposit(member(), 'dep-new', 250, { memberDoc: 'adminUid', extra: { memberId: 'adminUid' } }));
  allow('member records deposit with a written note', () =>
    recordDeposit(member(), 'dep-new', 250, { extra: { note: 'March share', paymentMethod: 'Bank Transfer' } }));
  allow('admin records expense', () => recordExpense(admin(), 'exp-new', 40));
  allow('admin records expense with every text field filled', () => recordExpense(admin(), 'exp-new', 40, {
    extra: { category: 'Office & Administration', paidBy: 'Admin', paymentMethod: 'Mobile Banking' },
  }));
  allow('admin reverses deposit (batch, member totals fall)', () => reverse(admin(), 'deposits', 'dep-old', 500));
  allow('admin reverses expense (transaction)', () => reverse(admin(), 'expenses', 'exp-old', 100));
  allow('admin toggles lock', () => updateDoc(doc(admin(), 'funds', F), { isLocked: true, updatedAt: NOW() }));
  allow('admin transfers ownership to invited member', () => {
    const db = admin();
    const b = writeBatch(db);
    b.update(doc(db, 'funds', F), { adminId: 'invite-1', adminEmail: 'member@x.com', updatedAt: NOW() });
    b.update(doc(db, `funds/${F}/members/adminUid`), { role: 'MEMBER', updatedAt: NOW() });
    b.update(doc(db, `funds/${F}/members/invite-1`), { role: 'ADMIN', updatedAt: NOW() });
    return b.commit();
  });
  allow('transferred admin (matched by email) records an expense', () => recordExpense(member(), 'exp-2', 10),
    () => seed({ adminId: 'invite-1', adminEmail: 'member@x.com' }));
  allow('invited member leaves: member doc LEFT and email off memberEmails in one batch', () =>
    leave(member(), 'invite-1', 'member@x.com'));
  allow('after leaving, Your circles no longer lists the circle', async () => {
    await leave(member(), 'invite-1', 'member@x.com');
    const mine = await getDocs(query(collection(member(), 'funds'), where('memberEmails', 'array-contains', 'member@x.com')));
    if (!mine.empty) throw new Error(`still listed: ${mine.docs.map((d) => d.id)}`);
  });
  allow('creator leaves after handing the admin role to an invited member', () => leave(admin(), 'adminUid', 'admin@x.com'),
    () => seed({ adminId: 'invite-1', adminEmail: 'member@x.com' }));
  allow('admin deactivates a member', () =>
    updateDoc(doc(admin(), `funds/${F}/members/invite-1`), { status: 'INACTIVE', lastActiveAt: NOW() }));
  allow('admin deactivates a member and memberCount drops in the same batch', () =>
    setStatus(admin(), 'invite-1', 'INACTIVE', -1));
  allow('admin reactivates a member and memberCount rises in the same batch', () =>
    setStatus(admin(), 'invite-1', 'ACTIVE', 1), async () => {
      await seed({ memberCount: 1 });
      await unsafe(`funds/${F}/members/invite-1`, { status: 'INACTIVE' });
    });
  allow('a deactivated member leaves without touching memberCount', () => leave(member(), 'invite-1', 'member@x.com',
    { fund: { memberEmails: arrayRemove('member@x.com'), updatedAt: NOW() } }));
  allow('invited member writes own KYC', () =>
    setDoc(doc(member(), `funds/${F}/members/invite-1/kyc/identity`), kyc(false), { merge: true }));
  allow('invited member reads own KYC', () => getDoc(doc(member(), `funds/${F}/members/invite-1/kyc/identity`)));
  allow('admin reads a member KYC', () => getDoc(doc(admin(), `funds/${F}/members/invite-1/kyc/identity`)));
});

// Same shape as FundRemoteDataSourceImpl.createCircle, as newbie (new.user@x.com).
function createCircle(db, id, { count = true, by = 1 } = {}) {
  const b = writeBatch(db);
  b.set(doc(db, 'funds', id), newFundDoc(id));
  b.set(doc(db, `funds/${id}/members/newUid`), {
    userId: 'newUid', memberId: 'FC-001', email: 'new.user@x.com', name: 'N', role: 'ADMIN', status: 'ACTIVE',
    totalContributed: 0, joinedAt: NOW(), lastActiveAt: NOW(),
  });
  if (count) countUp(db, b, 'new.user@x.com', id, by);
  return b.commit();
}

// Same shape as MemberRemoteDataSourceImpl.rejoinMember: the left member's own record turns ACTIVE,
// memberCount rises and, unless their email is still listed, it goes back on with their counter.
function rejoin(db, emailInCircle) {
  const b = writeBatch(db);
  b.update(doc(db, `funds/${F}/members/invite-1`), { status: 'ACTIVE', name: 'Member', phone: '01700000000', lastActiveAt: NOW() });
  b.update(doc(db, 'funds', F), emailInCircle
    ? { memberCount: increment(1), updatedAt: NOW() }
    : { memberCount: increment(1), memberEmails: arrayUnion('member@x.com'), updatedAt: NOW() });
  if (!emailInCircle) countUp(db, b, 'member@x.com');
  return b.commit();
}

// The member left on their own: record LEFT, email off the circle, counter back down.
const afterSelfLeave = (memberCount = 0) => async () => {
  await seed({ memberEmails: ['admin@x.com'], memberCount: 1 }, { 'admin@x.com': 1, 'member@x.com': memberCount });
  await unsafe(`funds/${F}/members/invite-1`, { status: 'LEFT' });
};

const atLimit = (email) => () => seed({}, { 'admin@x.com': 1, 'member@x.com': 1, [email]: 5 });

describe('five-circle limit', () => {
  allow('a signed-in user reads anyone\'s circle count', () => getDoc(doc(admin(), 'circle_counts', 'third@x.com')));
  deny('a signed-out visitor reads a circle count', () =>
    getDoc(doc(env.unauthenticatedContext().firestore(), 'circle_counts', 'member@x.com')));

  allow('add a member who is in four circles', () => invite(admin(), 'invite-2', 'third@x.com'),
    () => seed({}, { 'admin@x.com': 1, 'member@x.com': 1, 'third@x.com': 4 }));
  allow('add a member who has no counter yet (in no circles)', () => invite(admin(), 'invite-2', 'third@x.com'));
  deny('add a member who is already in five circles', () => invite(admin(), 'invite-2', 'third@x.com'),
    atLimit('third@x.com'));
  deny('add a member without raising their counter', () => invite(admin(), 'invite-2', 'third@x.com', { count: false }));
  deny('add a member and raise their counter by two', () => invite(admin(), 'invite-2', 'third@x.com', { by: 2 }));

  allow('create a circle while in four', () => createCircle(newbie(), 'f2'),
    () => seed({}, { 'new.user@x.com': 4 }));
  deny('create a sixth circle', () => createCircle(newbie(), 'f2'), atLimit('new.user@x.com'));
  deny('create a circle without raising the counter', () => createCircle(newbie(), 'f2', { count: false }));

  allow('leaving lowers the counter by one', () => leave(member(), 'invite-1', 'member@x.com'));
  deny('leave without lowering the counter', () => leave(member(), 'invite-1', 'member@x.com', { count: false }));

  deny('lower your own counter without leaving', () =>
    setDoc(doc(member(), 'circle_counts', 'member@x.com'), { count: increment(-1), lastFundId: F }, { merge: true }));
  deny('raise someone\'s counter without adding them', () =>
    setDoc(doc(admin(), 'circle_counts', 'third@x.com'), { count: increment(1), lastFundId: F }, { merge: true }));
  deny('reset a counter to zero', () =>
    setDoc(doc(member(), 'circle_counts', 'member@x.com'), { count: 0, lastFundId: F }));
  deny('delete a counter', () => deleteDoc(doc(member(), 'circle_counts', 'member@x.com')));

  allow('admin adds back someone who left, on their own record', () => rejoin(admin(), false), afterSelfLeave());
  deny('admin adds back someone who left and is now in five circles', () => rejoin(admin(), false), afterSelfLeave(5));
  allow('admin adds back someone they marked as left (email still listed)', () => rejoin(admin(), true), async () => {
    await seed({ memberCount: 1 });
    await unsafe(`funds/${F}/members/invite-1`, { status: 'LEFT' });
  });
});

// Same shape as MemberRemoteDataSourceImpl.toggleMemberStatus: the status, memberCount and, when the
// member crosses LEFT, their email on memberEmails and their circle counter all move in one batch.
function changeStatus(db, status, { countChange = 0, circleChange = 0, email = 'member@x.com', counter = circleChange } = {}) {
  const b = writeBatch(db);
  b.update(doc(db, `funds/${F}/members/invite-1`), { status, lastActiveAt: NOW() });
  const fund = { updatedAt: NOW() };
  if (countChange) fund.memberCount = increment(countChange);
  if (circleChange < 0) fund.memberEmails = arrayRemove(email);
  if (circleChange > 0) fund.memberEmails = arrayUnion(email);
  b.update(doc(db, 'funds', F), fund);
  if (counter) countUp(db, b, email, F, counter);
  return b.commit();
}

const deactivated = async () => {
  await seed({ memberCount: 1 });
  await unsafe(`funds/${F}/members/invite-1`, { status: 'INACTIVE' });
};

describe('admin marks a member as left, and reactivates them', () => {
  allow('mark left: email off the circle, member count and their counter drop', () =>
    changeStatus(admin(), 'LEFT', { countChange: -1, circleChange: -1 }));
  allow('mark a deactivated member as left: email off, member count unchanged', () =>
    changeStatus(admin(), 'LEFT', { circleChange: -1 }), deactivated);
  deny('mark left but keep their email on the circle', () =>
    changeStatus(admin(), 'LEFT', { countChange: -1 }));
  deny('mark left and take the email off without lowering their counter', () =>
    changeStatus(admin(), 'LEFT', { countChange: -1, circleChange: -1, counter: 0 }));
  deny('admin takes their own email off the circle', () => {
    const db = admin();
    const b = writeBatch(db);
    b.update(doc(db, 'funds', F), { memberEmails: arrayRemove('admin@x.com'), updatedAt: NOW() });
    countUp(db, b, 'admin@x.com', F, -1);
    return b.commit();
  });
  deny('admin takes two emails off at once', () => {
    const db = admin();
    const b = writeBatch(db);
    b.update(doc(db, 'funds', F), { memberEmails: arrayRemove('member@x.com', 'third@x.com'), updatedAt: NOW() });
    countUp(db, b, 'member@x.com', F, -1);
    return b.commit();
  }, () => seed({ memberEmails: ['admin@x.com', 'member@x.com', 'third@x.com'], memberCount: 3 },
    { 'admin@x.com': 1, 'member@x.com': 1, 'third@x.com': 1 }));

  allow('reactivate someone who left: email back on, member count and counter rise', () =>
    changeStatus(admin(), 'ACTIVE', { countChange: 1, circleChange: 1 }), afterSelfLeave());
  deny('reactivate someone who left without putting their email back', () =>
    changeStatus(admin(), 'ACTIVE', { countChange: 1 }), afterSelfLeave());
  deny('reactivate someone who left and is now in five circles', () =>
    changeStatus(admin(), 'ACTIVE', { countChange: 1, circleChange: 1 }), afterSelfLeave(5));
  allow('reactivate someone marked left before this fix (email still listed)', () =>
    changeStatus(admin(), 'ACTIVE', { countChange: 1 }), async () => {
      await seed({ memberCount: 1 });
      await unsafe(`funds/${F}/members/invite-1`, { status: 'LEFT' });
    });
  allow('deactivate and reactivate leave the email where it is', () =>
    changeStatus(admin(), 'ACTIVE', { countChange: 1 }), deactivated);
});

describe('attacks that must be denied', () => {
  describe('fund document', () => {
    deny('member overwrites recordedBalance', () => updateDoc(doc(member(), 'funds', F), { recordedBalance: 999999 }));
    deny('member makes self admin', () =>
      updateDoc(doc(member(), 'funds', F), { adminId: 'memberUid', adminEmail: 'member@x.com' }));
    deny('member adds an email to memberEmails', () =>
      updateDoc(doc(member(), 'funds', F), { memberEmails: arrayUnion('evil@x.com') }));
    deny('member bumps totals with no deposit doc', () => updateDoc(doc(member(), 'funds', F),
      { totalDeposits: increment(100), recordedBalance: increment(100), lastTxId: 'ghost' }));
    deny('member bumps totals pointing at an existing deposit', () => updateDoc(doc(member(), 'funds', F),
      { totalDeposits: increment(500), recordedBalance: increment(500), lastTxId: 'dep-old' }));
    deny('admin deletes the circle', () => deleteDoc(doc(admin(), 'funds', F)));
    deny('admin changes currency', () => updateDoc(doc(admin(), 'funds', F), { currency: 'USD' }));
    deny('create circle with unsupported currency', () =>
      setDoc(doc(newbie(), 'funds', 'f3'), newFundDoc('f3', { currency: 'GBP' })));
    deny('create circle with preloaded balance', () =>
      setDoc(doc(newbie(), 'funds', 'f3'), newFundDoc('f3', { recordedBalance: 5000 })));
  });

  describe('deposits and expenses', () => {
    deny('member creates deposit without touching totals', () =>
      setDoc(doc(member(), `funds/${F}/deposits/d9`), depositDoc('d9', 100)));
    deny('deposit amount differs from increment', () => recordDeposit(member(), 'd9', 100, { depositAmount: 5 }));
    deny('deposit created already voided', () => recordDeposit(member(), 'd9', 100, { extra: { isVoid: true } }));
    deny('deposit with decimal amount', () => recordDeposit(member(), 'd9', 10.5));
    deny('deposit dated in the future', () =>
      recordDeposit(member(), 'd9', 100, { extra: { depositDate: NOW() + DAY } }));
    deny('deposit while circle is locked', () => recordDeposit(member(), 'd9', 100), () => seed({ isLocked: true }));
    deny('member records an expense', () => recordExpense(member(), 'e9', 10));
    deny('edit a deposit amount', () => updateDoc(doc(admin(), `funds/${F}/deposits/dep-old`), { amount: 1 }));
    deny('delete a deposit', () => deleteDoc(doc(admin(), `funds/${F}/deposits/dep-old`)));
    deny('edit an expense amount', () => updateDoc(doc(admin(), `funds/${F}/expenses/exp-old`), { amount: 1 }));
    deny('delete an expense', () => deleteDoc(doc(admin(), `funds/${F}/expenses/exp-old`)));
  });

  describe('reversals', () => {
    deny('member reverses a deposit', () => reverse(member(), 'deposits', 'dep-old', 500, 'member@x.com'));
    deny('reverse an already-reversed deposit (double decrement)', async () => {
      await unsafe(`funds/${F}/deposits/dep-old`, { isVoid: true });
      return reverse(admin(), 'deposits', 'dep-old', 500);
    });
    deny('un-reverse a deposit', async () => {
      await unsafe(`funds/${F}/deposits/dep-old`, { isVoid: true, voidReason: 'Duplicate entry' });
      return updateDoc(doc(admin(), `funds/${F}/deposits/dep-old`), { isVoid: false });
    });
    deny('reverse with decrement != original amount', () => reverse(admin(), 'deposits', 'dep-old', 50));
    deny('reverse while circle is locked', () => reverse(admin(), 'deposits', 'dep-old', 500),
      () => seed({ isLocked: true }));
    deny('deposit without raising the member totals', () =>
      recordDeposit(member(), 'd9', 100, { touchMember: false }));
    deny('member total rises by a different amount', () =>
      recordDeposit(member(), 'd9', 100, { memberAmount: 1000 }));
    deny('deposit credited to another member', () => recordDeposit(member(), 'd9', 100, { memberDoc: 'adminUid' }));
    deny('member bumps own totalContributed directly', () =>
      updateDoc(doc(member(), `funds/${F}/members/invite-1`), { totalContributed: increment(10000) }));
    deny('member bumps totals next to an existing deposit', async () => {
      await unsafe(`funds/${F}`, { lastTxId: 'dep-old' });
      return updateDoc(doc(member(), `funds/${F}/members/invite-1`),
        { totalContributed: increment(500), depositCount: increment(1) });
    });
    deny('reverse a deposit without lowering the member totals', () =>
      reverse(admin(), 'deposits', 'dep-old', 500, 'admin@x.com', { touchMember: false }));
    deny('reverse lowers member total by a different amount', () =>
      reverse(admin(), 'deposits', 'dep-old', 500, 'admin@x.com', { memberAmount: 50 }));
    deny('reverse without touching totals', () => updateDoc(doc(admin(), `funds/${F}/deposits/dep-old`),
      { isVoid: true, voidReason: 'Duplicate entry', voidedBy: 'admin@x.com', voidedAt: NOW() }));
  });

  // Every case below is a full app batch with matching totals, so the field check is the only
  // reason it fails.
  describe('allowed fields and types on entries', () => {
    deny('deposit with an extra unknown field', () =>
      recordDeposit(member(), 'd9', 100, { extra: { approved: true } }));
    deny('deposit with a correctionHistory field', () =>
      recordDeposit(member(), 'd9', 100, { extra: { correctionHistory: [] } }));
    deny('expense with an extra unknown field', () =>
      recordExpense(admin(), 'e9', 10, { extra: { approved: true } }));
    deny('deposit with a number for memberName', () =>
      recordDeposit(member(), 'd9', 100, { extra: { memberName: 42 } }));
    deny('deposit with a number for note', () =>
      recordDeposit(member(), 'd9', 100, { extra: { note: 7 } }));
    deny('deposit with a string for createdAt', () =>
      recordDeposit(member(), 'd9', 100, { extra: { createdAt: 'today' } }));
    deny('deposit with a number for memberEmail', () =>
      recordDeposit(member(), 'd9', 100, { extra: { memberEmail: 5 } }));
    deny('expense with a number for description', () =>
      recordExpense(admin(), 'e9', 10, { extra: { description: 123 } }));
    deny('expense with null for createdBy', () =>
      recordExpense(admin(), 'e9', 10, { extra: { createdBy: null } }));
    deny('expense with a bool for paymentMethod', () =>
      recordExpense(admin(), 'e9', 10, { extra: { paymentMethod: true } }));
    deny('reversal that also edits the deposit note', () =>
      reverse(admin(), 'deposits', 'dep-old', 500, 'admin@x.com', { entry: { note: 'changed' } }));
    deny('reversal that also edits the deposit payment method', () =>
      reverse(admin(), 'deposits', 'dep-old', 500, 'admin@x.com', { entry: { paymentMethod: 'Bank Transfer' } }));
    deny('reversal that also edits the expense description', () =>
      reverse(admin(), 'expenses', 'exp-old', 100, 'admin@x.com', { entry: { description: 'Something else' } }));
    deny('reversal that adds an unknown field', () =>
      reverse(admin(), 'expenses', 'exp-old', 100, 'admin@x.com', { entry: { approved: true } }));
    deny('reversal with a string for voidedAt', () =>
      reverse(admin(), 'expenses', 'exp-old', 100, 'admin@x.com', { entry: { voidedAt: 'now' } }));
  });

  // One case per row of isTotalsMove's table that the cases above don't already pin.
  describe('totals move the right way', () => {
    deny('deposit that lowers the balance', () => recordDeposit(member(), 'd9', 100, { balance: -100 }));
    deny('expense that raises the balance', () => recordExpense(admin(), 'e9', 10, { balance: 10 }));
    deny('member reverses an expense', () => reverse(member(), 'expenses', 'exp-old', 100, 'member@x.com'));
    deny('expense reversal that lowers the balance', () => reverse(admin(), 'expenses', 'exp-old', 100, 'admin@x.com',
      { totals: { totalExpenses: increment(-100), recordedBalance: increment(-100) } }));
    deny('deposit reversal that raises the balance', () => reverse(admin(), 'deposits', 'dep-old', 500, 'admin@x.com',
      { totals: { totalDeposits: increment(-500), recordedBalance: increment(500) } }));
    deny('expense reversal that moves totalDeposits instead', () => reverse(admin(), 'expenses', 'exp-old', 100, 'admin@x.com',
      { totals: { totalDeposits: increment(-100), recordedBalance: increment(100) } }));
    deny('reverse an expense while the circle is locked', () => reverse(admin(), 'expenses', 'exp-old', 100),
      () => seed({ isLocked: true }));
  });

  describe('membership and strangers', () => {
    deny('stranger plants ADMIN member doc in a circle', () =>
      setDoc(doc(stranger(), `funds/${F}/members/strangerUid`), {
        userId: 'strangerUid', memberId: 'FC-099', email: 'stranger@x.com', name: 'S', role: 'ADMIN',
        status: 'ACTIVE', totalContributed: 0, joinedAt: 1, lastActiveAt: 1,
      }));
    deny('stranger reads circle', () => getDoc(doc(stranger(), 'funds', F)));
    deny('stranger writes audit_logs (no longer allowed)', () => setDoc(doc(stranger(), `funds/${F}/audit_logs/l1`), { action: 'x' }));
    deny('member writes audit_logs (no longer allowed)', () =>
      setDoc(doc(member(), `funds/${F}/audit_logs/l1`), { action: 'x', actorEmail: 'member@x.com' }));
    deny('member marks another member LEFT', () =>
      updateDoc(doc(member(), `funds/${F}/members/adminUid`), { status: 'LEFT', lastActiveAt: NOW() }));
    deny('member changes own role to ADMIN', () =>
      updateDoc(doc(member(), `funds/${F}/members/invite-1`), { role: 'ADMIN' }));
    deny('admin leaves without transferring', () =>
      updateDoc(doc(admin(), `funds/${F}/members/adminUid`), { status: 'LEFT', lastActiveAt: NOW() }));
    deny('admin leaves without transferring (full leave batch)', () => leave(admin(), 'adminUid', 'admin@x.com'));
    deny('admin who received the role leaves without transferring', () => leave(member(), 'invite-1', 'member@x.com'),
      () => seed({ adminId: 'invite-1', adminEmail: 'member@x.com' }));
    deny('member marks self LEFT but keeps access', () => leave(member(), 'invite-1', 'member@x.com', { fund: null }));
    deny('member takes another email off memberEmails', () =>
      updateDoc(doc(member(), 'funds', F), { memberEmails: arrayRemove('admin@x.com'), updatedAt: NOW() }));
    deny('leaving member takes two off memberCount', () => leave(member(), 'invite-1', 'member@x.com',
      { fund: { memberEmails: arrayRemove('member@x.com'), memberCount: increment(-2), updatedAt: NOW() } }));
    deny('leaving member raises memberCount', () => leave(member(), 'invite-1', 'member@x.com',
      { fund: { memberEmails: arrayRemove('member@x.com'), memberCount: increment(1), updatedAt: NOW() } }));
    deny('member lowers memberCount without leaving', () =>
      updateDoc(doc(member(), 'funds', F), { memberCount: increment(-1), updatedAt: NOW() }));
    deny('former member reads the circle after leaving', async () => {
      await leave(member(), 'invite-1', 'member@x.com');
      return getDoc(doc(member(), 'funds', F));
    });
    deny('invite with uppercase email', () => invite(admin(), 'invite-3', 'Bob@x.com'));
    deny('invite with a preloaded deposit count', async () => {
      const db = admin();
      const b = writeBatch(db);
      b.set(doc(db, `funds/${F}/members/invite-3`), {
        userId: 'invite-3', memberId: 'FC-003', email: 'c@x.com', name: 'C', phone: '', role: 'MEMBER',
        status: 'ACTIVE', totalContributed: 0, depositCount: 5, joinedAt: NOW(), lastActiveAt: NOW(),
      });
      b.update(doc(db, 'funds', F), { memberCount: increment(1), memberEmails: arrayUnion('c@x.com'), updatedAt: NOW() });
      return b.commit();
    });
    deny('admin deletes a member doc', () => deleteDoc(doc(admin(), `funds/${F}/members/invite-1`)));
    deny('write into another user profile', () => setDoc(doc(member(), 'users/adminUid'), { createdCircleCount: 0 }));
  });

  describe('KYC', () => {
    deny('member self-verifies KYC', () =>
      setDoc(doc(member(), `funds/${F}/members/invite-1/kyc/identity`), kyc(true)));
    deny('member reads another member KYC', () => getDoc(doc(member(), `funds/${F}/members/adminUid/kyc/identity`)));
  });
});

// --- Account deletion: circles only ever yours ----------------------------------------------------

/** The admin's own circle that never had anyone else in it: one deposit, expense and KYC. */
async function seedOnlyMine(fundOverrides = { hadOtherMembers: false }) {
  await seed({ memberEmails: ['admin@x.com'], memberCount: 1, ...fundOverrides }, { 'admin@x.com': 1 });
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await deleteDoc(doc(db, `funds/${F}/members/invite-1`));
    await setDoc(doc(db, `funds/${F}/members/adminUid/kyc/identity`), { ...kyc(false), userId: 'adminUid' });
  });
}

/** Same shape as AccountRemoteDataSourceImpl.deleteOnlyYoursCircle: children first, then the circle and count. */
async function deleteOnlyMine(db) {
  const children = writeBatch(db);
  for (const path of [`deposits/dep-old`, `expenses/exp-old`, `members/adminUid/kyc/identity`, `members/adminUid`]) {
    children.delete(doc(db, `funds/${F}/${path}`));
  }
  await children.commit();
  const last = writeBatch(db);
  last.delete(doc(db, 'funds', F));
  countUp(db, last, 'admin@x.com', F, -1);
  return last.commit();
}

describe('account deletion: only-ever-yours circles', () => {
  allow('admin deletes the deposit, expense, kyc, member, then the circle with circle_counts -1',
    () => deleteOnlyMine(admin()), () => seedOnlyMine());
  deny('delete of a circle whose hadOtherMembers is missing',
    () => deleteDoc(doc(admin(), `funds/${F}/deposits/dep-old`)), () => seedOnlyMine({}));
  deny('delete of the circle itself when hadOtherMembers is missing',
    () => deleteDoc(doc(admin(), 'funds', F)), () => seedOnlyMine({}));
  deny('delete of a circle whose hadOtherMembers is true',
    () => deleteDoc(doc(admin(), `funds/${F}/deposits/dep-old`)), () => seedOnlyMine({ hadOtherMembers: true }));
  deny('delete by a non-admin', () => deleteDoc(doc(member(), `funds/${F}/deposits/dep-old`)),
    () => seed({ hadOtherMembers: false }));
  deny('delete while another email is on memberEmails', () => deleteDoc(doc(admin(), `funds/${F}/deposits/dep-old`)),
    () => seed({ hadOtherMembers: false }));
  deny('delete after every other member was marked Left', () => deleteDoc(doc(admin(), `funds/${F}/expenses/exp-old`)),
    () => seedOnlyMine({ hadOtherMembers: true }));
  allow('create a circle with hadOtherMembers false', () => {
    const db = newbie();
    const b = writeBatch(db);
    b.set(doc(db, 'funds', 'f2'), newFundDoc('f2', { hadOtherMembers: false }));
    b.set(doc(db, 'funds/f2/members/newUid'), {
      userId: 'newUid', memberId: 'FC-001', email: 'new.user@x.com', name: 'N', role: 'ADMIN', status: 'ACTIVE',
      totalContributed: 0, joinedAt: NOW(), lastActiveAt: NOW(),
    });
    countUp(db, b, 'new.user@x.com', 'f2');
    return b.commit();
  });
  deny('create a circle with hadOtherMembers true', () => {
    const db = newbie();
    const b = writeBatch(db);
    b.set(doc(db, 'funds', 'f2'), newFundDoc('f2', { hadOtherMembers: true }));
    countUp(db, b, 'new.user@x.com', 'f2');
    return b.commit();
  });
  allow('invite sets hadOtherMembers true', () => {
    const db = admin();
    const b = writeBatch(db);
    countUp(db, b, 'third@x.com', F);
    b.set(doc(db, `funds/${F}/members/invite-2`), {
      userId: 'invite-2', memberId: 'FC-003', email: 'third@x.com', name: 'Invitee', role: 'MEMBER', status: 'ACTIVE',
      totalContributed: 0, joinedAt: NOW(), lastActiveAt: NOW(),
    });
    b.update(doc(db, 'funds', F), { memberCount: increment(1), memberEmails: arrayUnion('third@x.com'), hadOtherMembers: true, updatedAt: NOW() });
    return b.commit();
  }, () => seedOnlyMine());
  deny('invite that leaves hadOtherMembers false', () => invite(admin(), 'invite-2', 'third@x.com'), () => seedOnlyMine());
  deny('any update setting hadOtherMembers back to false',
    () => updateDoc(doc(admin(), 'funds', F), { hadOtherMembers: false, updatedAt: NOW() }),
    () => seed({ hadOtherMembers: true }));
});

// --- Account deletion: the last admin leaves, erasing your own details, your empty count ---------

/** A shared circle where only the admin is active; the other member is deactivated and stays listed. */
async function seedLastOne() {
  await seed({ memberEmails: ['admin@x.com', 'member@x.com'], memberCount: 1, hadOtherMembers: true });
  await unsafe(`funds/${F}/members/invite-1`, { status: 'INACTIVE' });
}

/** Same shape as AccountRemoteDataSourceImpl.leaveAsLastAdmin. */
function lastOneLeave(db, { email = 'admin@x.com', memberDoc = 'adminUid', fund = {} } = {}) {
  const b = writeBatch(db);
  b.update(doc(db, 'funds', F), {
    memberEmails: arrayRemove(email), memberCount: increment(-1), isLocked: true, adminId: '', adminEmail: '',
    updatedAt: NOW(), ...fund,
  });
  b.update(doc(db, `funds/${F}/members/${memberDoc}`), { status: 'LEFT', lastActiveAt: NOW() });
  countUp(db, b, email, F, -1);
  return b.commit();
}

const erase = (db, memberDoc, fields = {}) =>
  updateDoc(doc(db, `funds/${F}/members/${memberDoc}`), { name: '', phone: '', updatedAt: NOW(), ...fields });

const blankKyc = (db, memberDoc) => setDoc(doc(db, `funds/${F}/members/${memberDoc}/kyc/identity`), {
  userId: memberDoc, nidNumber: '', nomineeName: '', nomineePhone: '', nomineeRelation: '', verifiedByAdmin: false,
  updatedAt: NOW(),
});

/** The member left earlier (record LEFT, email off the circle) and had saved their National ID. */
const afterLeavingWithKyc = async () => {
  await afterSelfLeave()();
  await env.withSecurityRulesDisabled((ctx) =>
    setDoc(doc(ctx.firestore(), `funds/${F}/members/invite-1/kyc/identity`), kyc(true)));
};

describe('account deletion: leaving, erasing, counts', () => {
  allow('last-one leave: admin alone (plus a deactivated member) removes own email, locks, clears admin, count -1',
    () => lastOneLeave(admin()), seedLastOne);
  deny('last-one leave that keeps adminEmail', () => lastOneLeave(admin(), { fund: { adminEmail: 'admin@x.com' } }), seedLastOne);
  deny('last-one leave that does not lock', () => lastOneLeave(admin(), { fund: { isLocked: false } }), seedLastOne);
  deny('last-one leave that removes another email',
    () => lastOneLeave(admin(), { fund: { memberEmails: arrayRemove('admin@x.com', 'member@x.com') } }), seedLastOne);
  deny('last-one leave by a non-admin', () => lastOneLeave(member(), { email: 'member@x.com', memberDoc: 'invite-1' }), seedLastOne);
  deny("admin update by the old admin's email after a last-one leave", () => {
    const back = as('freshUid', 'admin@x.com')();
    return updateDoc(doc(back, `funds/${F}/members/invite-1`), { status: 'LEFT', updatedAt: NOW() });
  }, async () => {
    await seedLastOne();
    await unsafe(`funds/${F}`, { memberEmails: ['member@x.com'], memberCount: 0, isLocked: true, adminId: '', adminEmail: '' });
  });
  allow('a former member erases name and phone on their own record', () => erase(member(), 'invite-1'), afterSelfLeave());
  allow('a current member erases name and phone on their own record', () => erase(member(), 'invite-1'));
  deny("erase of another person's member record", () => erase(member(), 'adminUid'), afterSelfLeave());
  deny('erase that sets a non-empty name', () => erase(member(), 'invite-1', { name: 'Still me' }), afterSelfLeave());
  deny('erase that also changes status', () => erase(member(), 'invite-1', { status: 'ACTIVE' }), afterSelfLeave());
  allow('a former member blanks their own kyc/identity', () => blankKyc(member(), 'invite-1'), afterLeavingWithKyc);
  allow('a former member reads their own kyc/identity', () => getDoc(doc(member(), `funds/${F}/members/invite-1/kyc/identity`)),
    afterLeavingWithKyc);
  deny("blanking someone else's kyc", () => blankKyc(member(), 'adminUid'), afterLeavingWithKyc);
  allow('collection-group query on members where email == own email',
    () => getDocs(query(collectionGroup(member(), 'members'), where('email', '==', 'member@x.com'))), afterSelfLeave());
  deny('that query for another email',
    () => getDocs(query(collectionGroup(member(), 'members'), where('email', '==', 'admin@x.com'))), afterSelfLeave());
  allow('delete own circle_counts at 0', () => deleteDoc(doc(member(), 'circle_counts', 'member@x.com')), afterSelfLeave(0));
  deny('delete own circle_counts at 1', () => deleteDoc(doc(member(), 'circle_counts', 'member@x.com')), afterSelfLeave(1));
  deny("delete someone else's circle_counts",
    () => deleteDoc(doc(member(), 'circle_counts', 'admin@x.com')), () => seed({}, { 'admin@x.com': 0, 'member@x.com': 0 }));
});

describe('account deletion: review findings', () => {
  // Finding 1: an only-ever-yours circle is deleted, never left orphaned with its entries.
  deny('last-one leave of a circle that only ever had you', () => lastOneLeave(admin()), () => seedOnlyMine());
  // Finding 2: deleting the circle must lower your count in the same write, or it can never reach 0.
  deny('deleting an only-ever-yours circle without lowering the count', async () => {
    const db = admin();
    const children = writeBatch(db);
    for (const path of [`deposits/dep-old`, `expenses/exp-old`, `members/adminUid/kyc/identity`, `members/adminUid`]) {
      children.delete(doc(db, `funds/${F}/${path}`));
    }
    await children.commit();
    return deleteDoc(doc(db, 'funds', F));
  }, () => seedOnlyMine());
  // Finding 3: an active member left in a circle with no admin can still leave it.
  allow('a member leaves a circle whose admin left as the last one', () => leave(member(), 'invite-1', 'member@x.com'),
    async () => {
      await seed({ memberEmails: ['member@x.com'], memberCount: 1, isLocked: true, adminId: '', adminEmail: '' },
        { 'admin@x.com': 0, 'member@x.com': 1 });
    });
  deny('a member still cannot take memberCount to 0 while the circle has an admin',
    () => leave(member(), 'invite-1', 'member@x.com'), () => seed({ memberCount: 1 }));
  // Finding 4: pin each condition on its own.
  deny('any update setting a missing hadOtherMembers to false',
    () => updateDoc(doc(admin(), 'funds', F), { hadOtherMembers: false, updatedAt: NOW() }));
  deny('delete by a non-admin who is the only email on the circle', () => deleteDoc(doc(member(), `funds/${F}/deposits/dep-old`)),
    () => seed({ memberEmails: ['member@x.com'], memberCount: 1, hadOtherMembers: false }));
  deny('last-one leave that keeps adminId', () => lastOneLeave(admin(), { fund: { adminId: 'adminUid' } }), seedLastOne);
  deny('last-one leave that leaves memberCount alone', () => lastOneLeave(admin(), { fund: { memberCount: 1 } }), seedLastOne);
  deny('last-one leave without lowering the circle count', () => {
    const db = admin();
    const b = writeBatch(db);
    b.update(doc(db, 'funds', F), {
      memberEmails: arrayRemove('admin@x.com'), memberCount: increment(-1), isLocked: true, adminId: '', adminEmail: '', updatedAt: NOW(),
    });
    b.update(doc(db, `funds/${F}/members/adminUid`), { status: 'LEFT', lastActiveAt: NOW() });
    return b.commit();
  }, seedLastOne);
  deny('last-one leave that removes nothing', () => lastOneLeave(admin(), { fund: { memberEmails: ['admin@x.com', 'member@x.com'] } }), seedLastOne);
});
