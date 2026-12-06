# 0002. No FCM, Analytics or notifications in v1

- Status: Accepted
- Date: recorded 2026-12-06

## Context

Firebase Cloud Messaging and Firebase Analytics both collect device identifiers. Adding either would change the Play Data safety answers and the privacy policy, and would need a notification permission on Android 13+. The app's promise is a quiet shared record. Members see changes when they open it, and Home shows what changed since their last visit.

## Decision

v1 ships without FCM, without Firebase Analytics, without deep links and without posting notifications. Live updates come from Firestore snapshot listeners while the app is open. Crashlytics is the only Firebase service in the build besides Auth and Firestore, and it is disclosed in the privacy policy.

`FundCircleApplication` creates a notification channel, but nothing posts to it.

## Consequences

- No `POST_NOTIFICATIONS` permission and no advertising ID. `PlayDataSafetyTest` fails if a notification or ad-ID permission, Analytics or Messaging appears.
- Members don't learn about a new entry until they open the app.
- To add notifications, write a new ADR. Update `docs/playstore/` (privacy policy and Data safety), `hosting/public/privacy.html` and `PlayDataSafetyTest` in the same PR.
