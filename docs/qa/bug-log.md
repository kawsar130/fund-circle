# Bug log

Every problem found during release testing, logged when it is found. Severity and priority are defined in [test-plan.md](test-plan.md#9-defects). Evidence files live in `docs/qa/evidence/<bug ID>/`, which is not committed (it can show emails and identity details); this log describes what they show.

## Summary

| ID | Title | Severity | Priority | Status | Found by | Fix |
|---|---|---|---|---|---|---|
| | | | | | | |

## Entry format

Copy this block for each new bug, with the next number.

```markdown
### BUG-001 · <What goes wrong, in one line>

| Field | Value |
|---|---|
| Severity | Critical / High / Medium / Low |
| Priority | P1 / P2 / P3 |
| Status | New / Confirmed / Fixed / Verified / Won't fix / Not a bug |
| Found by | TC-XXX-000 (or "exploratory") |
| Area | Suite name, screen |
| Build | versionName, commit |
| Device | D1 (Motorola, Android 16) / D2 (Pixel 4a, Android 13) |
| Role and account | e.g. Member, Account B |
| Network | Online / Offline / Slow |
| Frequency | Always / 3 of 5 tries / Once |
| Found on | YYYY-MM-DD |

**Steps to reproduce**
1. …

**Expected:** what the checkpoint says should happen.

**Actual:** what happened, with exact on-screen text.

**Stored data:** relevant document fields before and after, if the bug touches money or membership.

**Evidence:** `evidence/BUG-001/…` (what each file shows).

**Logs:** the relevant `adb logcat` lines.

**Suspected cause:** file and line, if known. Mark it as a guess until confirmed.

**Workaround:** if any.

**Fix:** PR link. **Verified:** date, by which test case.
```

## Bugs

_None yet._
