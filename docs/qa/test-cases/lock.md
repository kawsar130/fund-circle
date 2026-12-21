# Lock (P1)

**Setup:** S3 With entries; B also signed in on D2.

| ID | P | Who · where | Steps | Checkpoint | Story | RF | Result |
|---|---|---|---|---|---|---|---|
| TC-LCK-001 | P1 | A · D1 | Circle settings → "Lock circle". | Dialog "Lock this circle?" / "No one can add entries or members until it is unlocked."; confirming shows "Circle locked." and the row now reads "Unlock circle". **DB:** `isLocked` true. | US-LCK-01 | | ☐ |
| TC-LCK-002 | P1 | A · D1 | Open Home. | The line "This circle is locked. No new entries."; no "Add entry". | US-LCK-01, 02 | | ☐ |
| TC-LCK-003 | P1 | A · D1 | Lock an empty circle (no entries) and open its Home. | "No entries yet" / "Nothing was recorded before the circle was locked.", with no "Add the first entry". | US-LCK-02 | | ☐ |
| TC-LCK-004 | P1 | A · D1 | Open Activity and an Entry. | Activity: the locked line, no "Add entry". Entry: no "Reverse entry". | US-LCK-01 | | ☐ |
| TC-LCK-005 | P1 | A · D1 | Open Members and B's page. | No "Add member"; no member actions. | US-LCK-01 | | ☐ |
| TC-LCK-006 | P2 | A · D1 | Look at Members, an Entry and Circle settings. | Note whether each says the circle is locked. Home and Activity do. | US-LCK-02 | RF-39 | ☐ |
| TC-LCK-007 | P1 | B · D2 | B has Home open when A locks. | Within 5 seconds B sees the locked line. B's Your circles row reads "…, locked". | US-LCK-02 | | ☐ |
| TC-LCK-008 | P0 | A · D1, A · D2 | D1: open Add member and fill it in for C. D2: lock the circle. D1: tap "Add member". | Expected: refused, since the lock says no one can add members. Fails if C is added. | US-LCK-01 | RF-02 | ☐ |
| TC-LCK-009 | P0 | A · D1, A · D2 | D1 offline: add C. D2: lock. D1: go online. | Expected: C isn't added and D1 shows "A member you added wasn't saved." Fails if C is added to the locked circle. | US-LCK-01 | RF-02 | ☐ |
| TC-LCK-010 | P1 | A · D1, B · D2 | While locked: transfer the admin role to B and back; B saves My details; B exports a CSV; B leaves. | Each works (the lock stops money and membership additions only). _Confirm with the owner that leaving and transferring while locked are intended._ | US-LCK-01 | | ☐ |
| TC-LCK-011 | P1 | A · D1 | "Unlock circle". | "Unlock this circle?" / "Entries and members can be added again."; "Circle unlocked."; "Add entry" is back; a deposit saves. | US-LCK-01 | | ☐ |
| TC-LCK-012 | P1 | B · D2 | As member B, open Circle settings. | No lock or unlock row. | US-LCK-01; US-SEC-01 | | ☐ |
| TC-LCK-013 | P1 | A · D1 | "Lock circle" → Cancel. | Still unlocked. | US-LCK-01 | | ☐ |
