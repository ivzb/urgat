#!/bin/bash

set -e

# Validate environment variables
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/env.sh"

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "## Journeys report: app/build/reports/tests/testDebugJourneysTestDefaultTestSuite/index.html"
    echo "#############################"
    exit 1
}

trap 'handle_error $LINENO' ERR

# The journeys engine authenticates with Google Application Default Credentials (ADC)
if [[ -n "$APPDATA" ]]; then
  ADC_FILE="$APPDATA/gcloud/application_default_credentials.json"
else
  ADC_FILE="$HOME/.config/gcloud/application_default_credentials.json"
fi

if [[ -z "$GOOGLE_APPLICATION_CREDENTIALS" && ! -f "$ADC_FILE" ]]; then
  echo "#############################"
  echo "## Urgat: Google Application Default Credentials are not configured."
  echo "## Run 'gcloud auth application-default login' or set GOOGLE_APPLICATION_CREDENTIALS"
  echo "#############################"
  exit 1
fi

# Lets play_store_release.sh fail fast before its long-running steps
if [[ "$1" == "-check-credentials" ]]; then
  exit 0
fi

device="-phone"
mode="-light-mode"
orientation="-portrait"

echo "#############################"
echo "## Urgat - Running journeys $device $mode $orientation"
echo "#############################"

./start_emulator.sh "$device" "$mode" "$orientation"

pushd ..

./gradlew :app:testDebugJourneysTestDefaultTestSuite

popd

./stop_emulator.sh
