# 0003. Money is a whole-number `Long`

- Status: Accepted
- Date: recorded 2026-12-06

## Context

Groups record money in BDT, USD or EUR. Floating-point types lose precision when amounts are summed. The groups this app serves don't track poisha or cents. Firestore rules can only check a number's type and range, so the server must be able to tell a valid amount from an invalid one.

## Decision

Every amount, total and balance is a `Long` in whole currency units. Every amount is ≥ 1. Decimals are rejected at input. `Double` and `Float` are never used for money, in Kotlin or in Firestore. The currency is chosen when the circle is created and can never change.

## Consequences

- Sums are exact, and the rules can check `amount is int && amount >= 1` (`isWholeAmount` in `firestore.rules`).
- Amounts are displayed with locale digit grouping and no decimals (`AmountFormatter`, `MoneyText`).
- Checked by: `scripts/verify.sh` and CI (a grep for `Double`/`Float` money fields), the mapper's `amount >= 1` checks, and the rules tests.
- Supporting fractional units later would mean storing minor units as a `Long`, migrating the data and changing the rules. That needs a new ADR.
