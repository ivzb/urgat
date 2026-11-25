#!/bin/bash

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "#############################"
    exit 1
}

trap 'handle_error $LINENO' ERR

usage()
{
cat << EOF
usage:
    $0 [<file>]

    Fails when the generated baseline profile is missing, doesn't cover the app's code, or another profile file would be
    merged into the release build. When <file> is given, the profiles must also be newer than it (i.e. written by a
    generation that started after <file> was created).
EOF
}

if [[ $# -gt 1 ]]; then
    usage
    exit 1
fi

MARKER="$1"
APP_SRC="$SCRIPT_DIR/../app/src"
PROFILE_DIR="$APP_SRC/release/generated/baselineProfiles"
# The generated profile has ~7,000 app rules. Much fewer means a journey stopped covering the app
# (e.g. it failed to seed sample data or to open a tab).
MIN_APP_RULES=5000

fail() {
    echo "#############################"
    echo "## Urgat - Baseline profile verification failed: $1"
    echo "#############################"
    exit 1
}

for profile in "$PROFILE_DIR/baseline-prof.txt" "$PROFILE_DIR/startup-prof.txt"; do
    if [[ ! -s "$profile" ]]; then
        fail "$profile is missing or empty"
    fi

    if [[ -n "$MARKER" && ! "$profile" -nt "$MARKER" ]]; then
        fail "$profile was not updated by the generation"
    fi
done

appRules=$(grep -c "com/ivzb/urgat/" "$PROFILE_DIR/baseline-prof.txt" || true)

if [[ $appRules -lt $MIN_APP_RULES ]]; then
    fail "baseline-prof.txt has $appRules app rules, expected at least $MIN_APP_RULES"
fi

# Profiles in other source sets (e.g. a stale src/main/baseline-prof.txt) are merged into the release build too
strayProfiles=$(find "$APP_SRC" \( -name "baseline-prof.txt" -o -name "startup-prof.txt" \) \
    -not -path "*/release/generated/baselineProfiles/*")

if [[ -n "$strayProfiles" ]]; then
    fail "unexpected profile files: $strayProfiles"
fi

echo "#############################"
echo "## Urgat - Baseline profile verified: $appRules app rules"
echo "#############################"
