# 0005. Client-only Firebase backend on the Spark plan

- Status: Accepted
- Date: recorded 2026-12-06

## Context

The app is built and run by one person, and it should cost nothing to host. It needs sign-in, a shared real-time record, offline use, and a server that enforces the money rules even against a modified client.

## Decision

- **No server code.** The app talks straight to Firebase Auth (Google sign-in through Credential Manager) and Cloud Firestore on the free Spark plan. There are no Cloud Functions.
- **The security rules are the server.** `firestore.rules` checks who may read or write, the shape of every document, whole-number amounts, no future dates, and that each total moves in the same batch as the entry that justifies it.
- **Firebase Hosting** serves only two static pages, `privacy.html` and `delete-account.html`, from `hosting/public/`.
- **Each circle lives under `/funds/{fundId}`.** Membership is checked against the circle's `memberEmails` array, so rules rarely need an extra read.

## Consequences

- The project has no server to run, and it stays at zero cost within Spark quotas.
- Every invariant that matters must be enforceable in rules. Logic that rules can't express, such as a scheduled job or a cross-circle query, needs a new ADR, a paid plan or Cloud Functions.
- Rules are code: change them only together with `firestore-tests/rules.test.mjs`, which CI runs against the emulator.
- Totals are kept by the clients (`FieldValue.increment` in a batch), and the rules check each move. No server recomputes them.
