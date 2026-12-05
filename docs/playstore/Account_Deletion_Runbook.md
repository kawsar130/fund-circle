# Account deletion by email: owner runbook

For requests sent to `kawsarahmed130m+fundcircle@gmail.com` with the subject "Delete my account". Not published. The app does the same steps itself (`DeleteAccountUseCase`); this is the manual version, in the Firebase console of project `fund-circle-app`. Complete every request within **30 days**.

## 1. Verify the request

- Act only on a request **sent from the account's own email address**.
- Reply to that address: "We received your request to delete the Fund Circle account for <email>. Reply 'Yes, delete it' to confirm." Wait for that reply from the same address.
- Note the date received and the date confirmed.
- In **Authentication → Users**, search for the email, note the **User UID**, and choose **Disable account**, so a phone still signed in can't write while you work. Every query below uses the lower-cased email, as the app stores it.

## 2. Ask about circles they manage

- In Firestore, query `funds` where `memberEmails` contains the email. They manage a circle when its `adminEmail` is their email or its `adminId` is their UID. For each one where another member is `ACTIVE`, ask who should become admin.
- With no answer within **14 days**, treat that circle as "no active member left" (step 3, case C).

## 3. Each circle they are in (same rules as the app)

A. **Only ever theirs** (`memberEmails == [email]` and `hadOtherMembers == false`): delete its `deposits`, `expenses`, `audit_logs`, each member's `kyc/identity`, the `members`, then the circle. Lower `circle_counts/{email}.count` by 1.

B. **They manage it and chose a new admin:** set `adminId` and `adminEmail` to the new admin's member doc ID and email; set the old admin's member `role` to `MEMBER` and the new one's to `ADMIN`. Then as in D.

C. **They manage it and no member is active** (or 14 days passed with no answer; any `ACTIVE` members are left as they are and keep read-only access to the locked circle): set each `PENDING` member to `LEFT` and remove their email from `memberEmails` (lower `memberCount` by 1 and their `circle_counts` by 1 each). Then set their own member `status` to `LEFT`, remove their email from `memberEmails`, set `isLocked = true`, `adminId = ""`, `adminEmail = ""`, lower `memberCount` by 1 and their `circle_counts` by 1.

D. **Someone else manages it:** set their member `status` to `LEFT`, remove their email from `memberEmails`, lower `memberCount` by 1 (if they were `ACTIVE` or `PENDING`) and their `circle_counts` by 1.

## 4. Erase their details everywhere

Query the `members` collection group where `email` is theirs (includes circles they left earlier). On each record set `name` and `phone` to `""`. If `kyc/identity` exists, set `nidNumber`, `nomineeName`, `nomineePhone` and `nomineeRelation` to `""` and `verifiedByAdmin` to `false`.

## 5. Delete the rest

- `users/{uid}` and its `invitations` subcollection.
- `circle_counts/{email}` (its count should now be 0).
- Their user in **Authentication → Users** (disabled in step 1), last.

## 6. Close the request

Reply to confirm the account is deleted, and note the completion date. Entries in shared circles stay, as the privacy policy explains.
