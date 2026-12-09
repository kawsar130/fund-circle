# 0007. App version comes from the release tag

- Status: Accepted
- Date: 2026-12-09

## Context

`versionCode` was hard-coded to 1, so Google Play would refuse the second upload (audit T5). Every release needs a higher code than the one before it. There were two candidates: the CI run number, or a number computed from the `v*` tag that `release.yml` builds. `release.yml` has never run and the repo has no tags, so the run number would start at 1. That would collide with a build already uploaded by hand with code 1, and nothing could move it past that.

## Decision

`release.yml` passes the tag to Gradle as `VERSION_NAME`. A tag `vMAJOR.MINOR.PATCH` (the `v` is optional) gives `versionName` `MAJOR.MINOR.PATCH` and `versionCode` `MAJOR × 10000 + MINOR × 100 + PATCH`; for example, `v1.4.2` gives 10402. MINOR and PATCH are at most 99. Gradle rejects a tag in any other form while it configures the build. Without `VERSION_NAME`, builds get code 1 and name `1.0.0-dev`, and `bundleRelease` refuses to run.

## Consequences

- The same tag always gives the same code, and the first tagged release (10000 or higher) is above any code uploaded by hand.
- Each new tag must be higher than the last. A tag whose build already reached Play can't be released again: fix forward with a new tag.
- A version above 99 in MINOR or PATCH needs a new scheme and a new ADR.
- The rule lives in `app/build.gradle.kts`, and the README's release section explains it.
