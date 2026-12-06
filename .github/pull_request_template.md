## Summary
<!-- 2–3 sentences: what changed and why. -->

## Links
- Spec / feature / ADR: <!-- e.g. docs/features/feature_x.md, UI spec §6.4, ADR 0004 -->
- Issue or audit item: <!-- e.g. audit B2 -->

## Checklist (AGENTS.md sections 2 and 9)
- [ ] `./scripts/verify.sh` passes (invariant greps, string check, unit and architecture tests, screenshot comparison, lint).
- [ ] No allow-list entry added to `ArchitectureTest` and no new entry in `app/lint-baseline.xml`; screenshots re-recorded only for intended UI changes.
- [ ] Money is `Long`, whole units, ≥ 1; no `Double`/`Float`.
- [ ] Totals move in the same batch as the entry (`FieldValue.increment`), and Home still reads them from one document.
- [ ] Circle data stays under `/funds/{fundId}`; nothing is deleted (reversal only).
- [ ] No hardcoded text; ViewModels emit `UiText`; wording follows UI spec §7.
- [ ] Colours and shapes from theme tokens; touch targets ≥ 40 dp (48 dp primary).
- [ ] No new copy of a pattern listed under "Known violations" in AGENTS.md §5.
- [ ] Contract changes are reflected in the docs (API spec, UI spec, tokens) and, for rules, in `firestore-tests/`.

## Verification
<!-- Commands run and their results; screenshots for UI changes. -->
