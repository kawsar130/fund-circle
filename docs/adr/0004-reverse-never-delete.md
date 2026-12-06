# 0004. Reverse entries, never delete them

- Status: Accepted (exception approved 2026-12-04)
- Date: recorded 2026-12-06

## Context

The record is shared, and its value is that nobody can quietly change history. Earlier drafts allowed editing an amount or setting it to 0. Both hide what happened, and both make the stored totals hard to keep correct.

Google Play requires that a person can delete their account and the data tied to it ([account deletion design](../superpowers/specs/2026-12-04-account-deletion-design.md)).

## Decision

An entry is never edited or deleted. To correct one, an admin reverses it:
- set `isVoid = true`, with a `voidReason`, `voidedAt` and `voidedBy`;
- move the stored totals back with `FieldValue.increment(-amount)` in the same batch.

The amount itself never changes. A reversed entry stays in the record, shown struck through with the word "Reversed" and its reason.

**The one exception:** when a person deletes their account, any circle that only ever had that person as a member is deleted, entries included. No one else ever saw it. In circles shared with others, the person's entries stay and the person leaves. The owner approved this on 2026-12-04.

## Consequences

- The rules allow only the void fields to change on an entry (`validVoidUpdate`) They deny every delete of circle data, with one exception. When a circle never had another member, the rules allow deleting it: `isOnlyEverMine`, which checks `hadOtherMembers == false`.
- The only app code that deletes anything is `AccountRemoteDataSourceImpl`. `scripts/verify.sh` fails on a `.delete(` anywhere else.
- Mistakes stay visible. The UI shows the reason, so the group sees why the entry was reversed.
