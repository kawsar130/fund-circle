# 0010. Signing out erases the phone's copy of your circles

- Status: Accepted
- Date: 2026-12-09

## Context

Firestore keeps a 100 MB offline cache (Invariant 5), shared by every account that signs in on the phone. Signing out only cleared the session, so the last account's circles, amounts, member names and emails, and any identity details it opened in My details (National ID, phone, nominee), stayed on the phone. The rules kept the next account from reading them through the app, but they no longer had any use there, and this app is often used on phones a family shares. Deleting the account already erased the cache (`FirestoreLocalDataEraser`: exported CSVs, then `terminate` and `clearPersistence`, then a restart).

Erasing also deletes writes still waiting to sync. Signing out with those pending already put them at risk, since the server refuses them once no one is signed in, but it did so without saying anything.

## Decision

Sign-out erases the phone's copy the same way account deletion does, then restarts the app on Sign in (`SignOutUseCase`, `restartApp`). Before signing out it checks for changes still waiting to sync (`LocalDataEraser.hasUnsyncedChanges`, which waits up to 3 seconds on `waitForPendingWrites`). If any remain, or the check fails, it signs nothing out and Your circles asks "Sign out before your changes sync?" with "Sign out anyway" and "Cancel". Someone without internet can still sign out; they are told what they lose first.

## Consequences

- Nothing of a signed-out account stays on the phone: no cached circles, no exported CSVs, no remembered circle.
- Signing out takes a moment longer (the check, the erase and the restart), and the next sign-in downloads the circles again.
- An erase that fails after the sign-out succeeded is not reported: the person is signed out, and the next sign-in replaces the cache.
- `AuthUseCasesTest` covers the order (sign out, then erase), the stop on unsynced changes and "anyway"; `FirestoreLocalDataEraserTest` covers the check, including that a failed check counts as unsynced; `YourCirclesViewModelTest` and `YourCirclesScreenTest` cover the warning.
- The privacy policy says the copy is removed on sign-out; the hosted policy page must match it.
