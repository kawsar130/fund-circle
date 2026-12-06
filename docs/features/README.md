# Feature specs

Each new capability after v1 gets one file here, `feature_<name>.md`, copied from [FEATURE_TEMPLATE.md](FEATURE_TEMPLATE.md). Examples: voting, SMS import, more export formats.

## How a feature moves through the docs

1. **Propose.** Write `feature_<name>.md` with status `Draft`. Cover the user story and rules, the Firestore diff, the screens and wording, the rules diff, and the tests.
2. **Approve.** The owner sets the status to `Approved`. If the feature changes a lasting decision or an invariant, also add an [ADR](../adr/).
3. **Build.** Follow the recipes in [AGENTS.md](../../AGENTS.md) section 6. In the same PR as the code, update the active docs it changes:
   - new collections or fields go in the [API spec](../Fund_Circle_API_Specification_v1.0.md);
   - new screens and words go in the [UI spec](../superpowers/specs/2026-11-30-redesign-direction-c-design.md);
   - new tokens go in [Design_Tokens.md](../Design_Tokens.md).
4. **Close.** Set the status to `Implemented` and add the PR numbers. The feature file stays as the record of why the feature exists. From then on, the active docs and the code describe how it works.

To give an agent a feature to build, hand it `AGENTS.md`, the feature file, and the source files it will touch. Don't hand it the whole `docs/` folder.
