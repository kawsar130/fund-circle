# Fund Circle

A shared money record for small groups, for Android.

A group — a savings club, a family pool, friends buying land together — keeps one record of what each member paid in and what the group spent. Everyone sees the same balance. Nothing can be quietly changed: a mistake is reversed, and the reversal stays visible with its reason.

- **Platform:** Android 8.0+ (min SDK 26, target SDK 36), Kotlin, Jetpack Compose, Material 3
- **Backend:** Firebase Auth and Cloud Firestore on the free Spark plan, with no server code ([ADR 0005](docs/adr/0005-client-only-firebase-backend.md))
- **Money:** whole numbers in BDT, USD or EUR ([ADR 0003](docs/adr/0003-whole-number-money.md))

## Screens

The screens are Sign in, Your circles, New circle, Home, Activity, Entry (and Reverse entry), New entry, Members, Member, Add member, My details, Circle settings and Delete account. They are specified in the [redesign spec](docs/superpowers/specs/2026-11-30-redesign-direction-c-design.md), with a static [mockup](docs/design/mockups/direction-c.html).

## Working on the code

**Read [AGENTS.md](AGENTS.md) first.** It holds the 7 invariants, the glossary, the code map, the recipes and the commands, for people and AI agents alike. The [docs index](docs/README.md) lists everything else.

Set up a fresh clone:

```bash
git config core.hooksPath .githooks
```

```bash
cp app/google-services.placeholder.json app/google-services.json
```

```bash
./scripts/verify.sh
```

The placeholder Firebase config is enough to build, run the tests and lint, but the app can't load any data with it. To run against a real project, download that project's `google-services.json` from the Firebase console (*Project settings → Your apps → `com.fundcircle.app`*). Save it as `app/google-services.json`, and set `WEB_CLIENT_ID` in `local.properties` (see [local.properties.example](local.properties.example)). If the file is missing, Gradle stops and lists both options. `bundleRelease` refuses the placeholder.

## Releases

Pushing a `v*` tag runs [release.yml](.github/workflows/release.yml). It runs the unit tests, builds a signed AAB with `./gradlew bundleRelease`, and uploads it to the Play internal track. Set these repository secrets (names only; never commit their values):

| Secret | Purpose |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Base64 of the upload keystore; decoded to `app/release-keystore.jks` (git-ignored). |
| `KEYSTORE_PASSWORD` | Keystore password. |
| `KEY_ALIAS` | Upload key alias. |
| `KEY_PASSWORD` | Upload key password. |
| `WEB_CLIENT_ID` | OAuth web client ID for Google sign-in through Credential Manager. |
| `GOOGLE_SERVICES_JSON_BASE64` | Base64 of the real `google-services.json`; decoded to `app/google-services.json` (git-ignored). Create it with `base64 -i app/google-services.json`. |
| `PLAY_CONSOLE_SERVICE_ACCOUNT_JSON` | *Optional.* Play Console service account JSON. Without it, the Play upload is skipped and the AAB is kept as a workflow artifact. |

Gradle resolves each value from `-P<NAME>`, then from the `<NAME>` environment variable, then from `local.properties`. To use a keystore other than `app/release-keystore.jks`, set `KEYSTORE_FILE`.

Without signing values, release builds fall back to the debug key so that `assembleRelease` still works in CI. `bundleRelease` fails straight away unless release signing, `WEB_CLIENT_ID` and a real (non-placeholder) `google-services.json` are all configured.

`versionCode` is still fixed at 1 in `app/build.gradle.kts`, so bump it by hand before each upload (audit item T5).

## Store listing and policy

The Play listing, the privacy policy, account deletion and the Data safety answers are in [docs/playstore/](docs/playstore/). The hosted privacy and account-deletion pages are in [hosting/public/](hosting/public/).

## License

Proprietary. All rights reserved.
