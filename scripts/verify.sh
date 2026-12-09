#!/usr/bin/env bash
# ==============================================================================
# Fund Circle quality gate. CI and the pre-push hook both run this script, so a
# check that passes here passes in CI.
#
#   ./scripts/verify.sh            static checks, then unit tests (with screenshot
#                                  comparison) and lint
#   ./scripts/verify.sh --static   static checks only (no Gradle; CI's first job)
#
# The layer rules themselves are unit tests: app/src/test/.../architecture/ArchitectureTest.kt.
# ==============================================================================
set -euo pipefail
cd "$(dirname "$0")/.."

STATIC_ONLY=false
[ "${1:-}" = "--static" ] && STATIC_ONLY=true

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

fail() {
    echo -e "${RED}❌ $1${NC}"
    [ -n "${2:-}" ] && echo "$2"
    exit 1
}

echo -e "${BLUE}Fund Circle quality gate${NC}"

# 1. Invariant 1: no Double or Float for money, in app, domain or test code.
echo -e "\n[1/5] Invariant 1: whole-number Long money"
FORBIDDEN_MONEY=$(grep -rnE '\b[a-zA-Z0-9_]*(amount|balance|deposit|expense|target|total)[a-zA-Z0-9_]*\s*:\s*(Double|Float)' app/src/ domain/src/ || true)
[ -z "$FORBIDDEN_MONEY" ] || fail "Invariant 1: Double or Float used for money:" "$FORBIDDEN_MONEY"
echo -e "${GREEN}✓ No Double/Float money.${NC}"

# 2. Invariant 4: no deletes. The one exception (AGENTS.md Invariant 4, ADR 0004) lives only in
#    AccountRemoteDataSourceImpl.kt, and the security rules allow nothing else.
echo -e "\n[2/5] Invariant 4: reverse, never delete"
FORBIDDEN_DELETE=$(grep -rnE '\.delete\(' app/src/main/ domain/src/main/ --exclude=AccountRemoteDataSourceImpl.kt || true)
[ -z "$FORBIDDEN_DELETE" ] || fail "Invariant 4: delete() outside the account-deletion exception:" "$FORBIDDEN_DELETE"
echo -e "${GREEN}✓ No deletes outside AccountRemoteDataSourceImpl.kt.${NC}"

# 3. Release hardening: rules, indexes and R8 must stay in place.
echo -e "\n[3/5] Release hardening"
for f in firestore.rules firestore.indexes.json firebase.json; do
    [ -f "$f" ] || fail "Missing $f."
done
grep -q "isMinifyEnabled = true" app/build.gradle.kts || fail "isMinifyEnabled is not on for release in app/build.gradle.kts."
echo -e "${GREEN}✓ Rules, indexes and R8 in place.${NC}"

# 4. Invariant 6: no hardcoded user-facing text in Compose code.
echo -e "\n[4/5] Invariant 6: text lives in strings.xml"
python3 scripts/check_hardcoded_strings.py || fail "Invariant 6: move the text above into res/values/strings.xml."
echo -e "${GREEN}✓ No hardcoded text.${NC}"

if [ "$STATIC_ONLY" = true ]; then
    echo -e "\n${GREEN}✓ Static checks passed (Gradle checks skipped with --static).${NC}"
    exit 0
fi

# 5. Unit tests (the :domain module's on the plain JVM, then the app's, including the architecture
#    tests and the screenshot comparison) and lint. verifyRoborazziDebug runs only :app's tests.
echo -e "\n[5/5] Unit tests, screenshots and lint"
if [ ! -f app/google-services.json ]; then
    fail "app/google-services.json is missing." "For a build that never talks to Firebase: cp app/google-services.placeholder.json app/google-services.json"
fi
./gradlew :domain:test verifyRoborazziDebug lintDebug
echo -e "${GREEN}✓ Unit tests, screenshots and lint passed.${NC}"

echo -e "\n${GREEN}✓ Quality gate passed.${NC}"
