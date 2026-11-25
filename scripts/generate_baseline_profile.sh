#!/bin/bash

set -e

# Validate environment variables
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/env.sh"

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "#############################"
    exit 1
}

trap 'handle_error $LINENO' ERR

device="-phone"
mode="-light-mode"
orientation="-portrait"
# Macrobenchmark refuses to run on an emulator unless this error is suppressed
testArguments="-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR"

echo "#############################"
echo "## Urgat - Generating baseline profile $device $mode $orientation"
echo "#############################"

"$SCRIPT_DIR/start_emulator.sh" "$device" "$mode" "$orientation"

# The verification checks that the profiles are newer than this file, i.e. written by this generation
startMarker=$(mktemp)

# Close the emulator also when the generation fails
trap 'rm -f "$startMarker"; "$SCRIPT_DIR/stop_emulator.sh"' EXIT

pushd "$SCRIPT_DIR/.."

./gradlew :app:generateReleaseBaselineProfile $testArguments

popd

"$SCRIPT_DIR/verify_baseline_profile.sh" "$startMarker"
