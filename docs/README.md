# Docs index

Start with [AGENTS.md](../AGENTS.md). It holds the invariants, the glossary, the code map, the recipes, the commands, and a table of which doc to read for which task. Load only the doc your task needs.

**The code is the truth for shapes.** Interfaces, fields, routes and versions are whatever the code says. These docs explain intent, the Firestore wire contract and decisions. If a doc is wrong, fix it in the same PR as the code.

## Active

| Doc | What it covers |
|---|---|
| [Fund_Circle_API_Specification_v1.0.md](Fund_Circle_API_Specification_v1.0.md) | The Firestore wire contract: collections, fields, write protocols, queries, errors, CSV export |
| [Fund_Circle_System_Architecture_and_Tech_Stack_v1.0.md](Fund_Circle_System_Architecture_and_Tech_Stack_v1.0.md) | Topology, data layout, totals pipeline, offline sync, client layers, build, security, testing and CI |
| [superpowers/specs/2026-11-30-redesign-direction-c-design.md](superpowers/specs/2026-11-30-redesign-direction-c-design.md) | Every screen, the components, the wording rules, navigation |
| [design/mockups/direction-c.html](design/mockups/direction-c.html) | Static mockup of Home, Activity and New entry |
| [Design_Tokens.md](Design_Tokens.md) | Colour roles (light and dark), type scale, spacing, shapes |
| [Fund_Circle_User_Flowcharts_v1.0.md](Fund_Circle_User_Flowcharts_v1.0.md) | Data flows and branching for the main user journeys |
| [superpowers/specs/2026-12-04-account-deletion-design.md](superpowers/specs/2026-12-04-account-deletion-design.md) | Account deletion, and the Invariant 4 exception |
| [adr/](adr/) | Architecture decision records: why things are the way they are |
| [features/](features/) | How to propose a new feature, and the feature template |
| [playstore/](playstore/) | Play listing, privacy policy, account deletion runbook, Data safety |
| [qa/](qa/) | Release test plan, user stories, test cases, review findings, the bug log and UX notes |
| [audits/2026-12-06-agentic-readiness-audit.md](audits/2026-12-06-agentic-readiness-audit.md) | Known debt and the phased improvement plan |

New plans go in [superpowers/plans/](superpowers/plans/). Once a plan is merged, it moves to [archive/plans/](archive/plans/).

## Archive

Everything under [archive/](archive/) is history: the original PRD, FSD/SRS and user stories, the old branding guide and wireframes, earlier UI audits, and merged plans. **It never guides work.** When it disagrees with an active doc, the active doc wins.

## Licences

[licenses/AnekBangla-OFL.txt](licenses/AnekBangla-OFL.txt) is the licence for the app's font.
