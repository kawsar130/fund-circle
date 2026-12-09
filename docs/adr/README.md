# Architecture decision records

An ADR records one lasting decision: what was decided, why, and what it costs. ADRs are short and they are never rewritten. To change a decision, write a new ADR that supersedes the old one, then set the old one's status to "Superseded by NNNN".

Write an ADR when a choice would surprise a new contributor, or when undoing it later would be expensive. Examples: a new dependency, a change to the data model, an exception to an invariant, or a service you chose not to use.

| # | Decision | Status |
|---|---|---|
| [0001](0001-on-device-csv-export.md) | Export as CSV built on the device | Accepted |
| [0002](0002-no-fcm-or-analytics.md) | No FCM, Analytics or notifications in v1 | Accepted |
| [0003](0003-whole-number-money.md) | Money is a whole-number `Long` | Accepted |
| [0004](0004-reverse-never-delete.md) | Reverse entries, never delete them (one exception: account deletion) | Accepted |
| [0005](0005-client-only-firebase-backend.md) | Client-only Firebase backend on the Spark plan | Accepted |
| [0006](0006-session-in-datastore-with-keystore-key.md) | Keep the session in DataStore, encrypted with an Android Keystore key | Accepted |
| [0007](0007-version-from-release-tag.md) | The app version comes from the release tag | Accepted |
| [0008](0008-pure-jvm-domain-module.md) | The domain layer is a pure-JVM `:domain` module; no feature modules | Accepted |
| [0009](0009-circle-navigation-graph.md) | The open circle is a nested navigation graph | Accepted |
| [0010](0010-sign-out-erases-the-phones-copy.md) | Signing out erases the phone's copy of your circles | Accepted |

## Template

```markdown
# NNNN. Title in a few words

- Status: Proposed | Accepted | Superseded by NNNN
- Date: YYYY-MM-DD

## Context
What forces are at play: the problem, the constraints, the options.

## Decision
What we do, in one or two short paragraphs.

## Consequences
What gets easier, what gets harder, and what must now stay true (and how that is checked).
```
