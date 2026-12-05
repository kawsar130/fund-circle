#!/usr/bin/env bash
# ==============================================================================
# Fund Circle — Local Fast-Verification & Quality Gate Script
# ==============================================================================
set -euo pipefail

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

echo -e "${BLUE}======================================================${NC}"
echo -e "${BLUE}  Fund Circle Pre-Flight Verification & Quality Gates ${NC}"
echo -e "${BLUE}======================================================${NC}\n"

# 1. Invariant 1: Whole-Integer Money (No Float or Double in financial entities/parameters/functions)
echo -e "🔍 [1/5] Checking Architectural Invariant 1 (64-bit Long monetary model)..."
if [ -d "app/src/main" ]; then
    FORBIDDEN_MONEY=$(grep -rnE '\b[a-zA-Z0-9_]*(amount|balance|deposit|expense|target|total)[a-zA-Z0-9_]*\s*:\s*(Double|Float)' app/src/main/ || true)
    if [ -n "$FORBIDDEN_MONEY" ]; then
        echo -e "${RED}❌ FAILED: Invariant 1 Violation! Found forbidden Double or Float monetary declarations:${NC}"
        echo "$FORBIDDEN_MONEY"
        exit 1
    fi
    echo -e "${GREEN}✓ Monetary invariant satisfied (Zero Double/Float in financial fields).${NC}"
else
    echo -e "${YELLOW}ℹ app/src/main directory not present yet. Skipping source scan.${NC}"
fi

# 2. Invariant 4: Zero Hard Deletes (Verify no delete() on transaction collections/batches/tx)
echo -e "\n🔍 [2/5] Checking Architectural Invariant 4 (Immutable Ledger / No Hard Deletes)..."
if [ -d "app/src/main" ]; then
    # The one exception (AGENTS.md Invariant 4, approved 2026-12-04): account deletion removes a circle
    # that only ever had its admin, the person's profile, count and sign-in account. Those deletes live
    # only in AccountRemoteDataSourceImpl.kt, and the security rules allow nothing else.
    FORBIDDEN_DELETE=$(grep -rnE '(\.delete\(|(batch|tx|transaction)\.delete\()' app/src/main/ \
        --exclude=AccountRemoteDataSourceImpl.kt || true)
    if [ -n "$FORBIDDEN_DELETE" ]; then
        echo -e "${RED}❌ FAILED: Invariant 4 Violation! Found physical document or batch delete() on transactions:${NC}"
        echo "$FORBIDDEN_DELETE"
        echo -e "${YELLOW}Transactions must use the Transaction Reversal Protocol (isVoid = true, FieldValue.increment(-amount)).${NC}"
        exit 1
    fi
    echo -e "${GREEN}✓ Ledger immutability satisfied.${NC}"
else
    echo -e "${YELLOW}ℹ app/src/main directory not present yet. Skipping source scan.${NC}"
fi

# 3. Security Rules & Production Hardening Checks
echo -e "\n🔍 [3/5] Checking Production Security Rules & Hardening artifacts..."
if [ ! -f "firestore.rules" ] || [ ! -f "firestore.indexes.json" ] || [ ! -f "firebase.json" ]; then
    echo -e "${RED}❌ FAILED: Missing required Firestore security rules or index configuration files!${NC}"
    exit 1
fi

if ! grep -q "isMinifyEnabled = true" app/build.gradle.kts; then
    echo -e "${RED}❌ FAILED: isMinifyEnabled is not enabled in app/build.gradle.kts!${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Production hardening configuration satisfied (firestore.rules, firestore.indexes.json, R8 minification).${NC}"

# 4. Invariant 6: No hardcoded user-facing strings in Compose code
echo -e "\n🔍 [4/5] Checking Architectural Invariant 6 (strings in strings.xml)..."
if ! python3 scripts/check_hardcoded_strings.py; then
    echo -e "${RED}❌ FAILED: Invariant 6 Violation! Move the text above into res/values/strings.xml.${NC}"
    exit 1
fi
echo -e "${GREEN}✓ Localization invariant satisfied.${NC}"

# 5. Gradle Quality Gates (Unit Tests & Lint)
echo -e "\n🔍 [5/5] Running Gradle Quality Gates..."
if [ -f "./gradlew" ]; then
    chmod +x ./gradlew
    echo -e "Running unit test suite..."
    ./gradlew testDebugUnitTest --no-daemon
    
    echo -e "Running Android lint..."
    ./gradlew lintDebug --no-daemon
    
    echo -e "${GREEN}✓ All Gradle unit tests and lint checks passed.${NC}"
else
    echo -e "${YELLOW}ℹ gradlew not found yet.${NC}"
fi

echo -e "\n${GREEN}======================================================${NC}"
echo -e "${GREEN}  ✓ Pre-Flight Verification Passed Successfully!     ${NC}"
echo -e "${GREEN}======================================================${NC}"
