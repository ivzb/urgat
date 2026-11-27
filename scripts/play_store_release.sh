#!/bin/bash

set -e

usage()
{
cat << EOF
usage:
    $0 <version> [-skip-screenshots | --ss] [-skip-baseline-profile | --sbp] [-skip-journeys | --sj]

    Latest git tag: $(git describe --tags --abbrev=0)
EOF
}

##
# Step timings, printed at the end of the release (or when it fails)
##
STEP_NAMES=()
STEP_DURATIONS=()
CURRENT_STEP=""
STEP_START=0

format_duration() {
    printf '%dh %02dm %02ds' $(($1 / 3600)) $(($1 % 3600 / 60)) $(($1 % 60))
}

end_step() {
    if [[ -n "$CURRENT_STEP" ]]; then
        STEP_NAMES+=("$CURRENT_STEP")
        STEP_DURATIONS+=($((SECONDS - STEP_START)))
        CURRENT_STEP=""
    fi
}

start_step() {
    end_step
    CURRENT_STEP="$1"
    STEP_START=$SECONDS
}

print_timings() {
    end_step
    echo "#############################"
    echo "## Urgat - release timings"
    for i in "${!STEP_NAMES[@]}"; do
        printf '## %-26s %s\n' "${STEP_NAMES[$i]}" "$(format_duration "${STEP_DURATIONS[$i]}")"
    done
    printf '## %-26s %s\n' "Total" "$(format_duration "$SECONDS")"
    echo "#############################"
}

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "#############################"
    print_timings
    usage
    exit 1
}

trap 'handle_error $LINENO' ERR

if [[ $# -lt 1 ]]; then
    usage
    exit 1
fi

VERSION="$1"
shift

# Forwarded to play_store_publish.sh, which skips uploading screenshots when it is set
FLAG=""
SKIP_BASELINE_PROFILE=false
SKIP_JOURNEYS=false

for arg in "$@"; do
    case "$arg" in
        -skip-screenshots | --ss)
            FLAG="$arg"
            ;;
        -skip-baseline-profile | --sbp)
            SKIP_BASELINE_PROFILE=true
            ;;
        -skip-journeys | --sj)
            SKIP_JOURNEYS=true
            ;;
        *)
            usage
            exit 1
            ;;
    esac
done

SECONDS=0

if [[ "$SKIP_JOURNEYS" != true ]]; then
  start_step "Journeys credentials check"
  ./run_journeys.sh -check-credentials
fi

##
# Update build.gradle app version
# (before building, so the App Bundle below is built with the new version)
##
start_step "Update app version"
VERSION_NAME=$VERSION
VERSION_CODE=$(echo "$VERSION" | tr '.' '_')
APP_GRADLE=../app/build.gradle.kts

sed -i "s/versionCode = .*/versionCode = ${VERSION_CODE}/" "$APP_GRADLE"
sed -i "s/versionName = .*/versionName = \"${VERSION_NAME}\"/" "$APP_GRADLE"

##
# Regenerate the baseline profile on an emulator
# (before building, so the App Bundle below is built with a profile matching the current code)
##
if [[ "$SKIP_BASELINE_PROFILE" != true ]]; then
  start_step "Generate baseline profile"
  ./generate_baseline_profile.sh
fi

# Make sure the profile that goes into the App Bundle is usable (also when the generation was skipped)
start_step "Verify baseline profile"
./verify_baseline_profile.sh

##
# Run lint, ktlint, detekt, unit tests and build the signed App Bundle
# A single Gradle invocation runs independent tasks in parallel, so R8 shrinks the release build while the checks run.
# --continue reports failures from all checks, not only the first one.
##
start_step "Checks and App Bundle"
pushd ..

./gradlew clean lintRelease ktlintCheck detekt testDebugUnitTest bundleRelease --continue

popd

##
# Run ui tests
##
start_step "UI tests"
./run_ui_tests.sh

##
# Run smoke journeys (AI end-to-end tests), the full suite is run on demand with ./run_journeys.sh
##
if [[ "$SKIP_JOURNEYS" != true ]]; then
  start_step "Smoke journeys"
  ./run_journeys.sh -smoke
fi

##
# Generate play store screenshots
##
if [[ "$FLAG" != "-skip-screenshots" && "$FLAG" != "--ss" ]]; then
  start_step "Play Store screenshots"
  ./play_store_screenshots.sh
fi

##
# Generate play store release notes
##
start_step "Release notes"

# Write release notes to temp file
tmpfile=$(mktemp)

{
  printf "## Release notes %s\n\n" "$VERSION"
  ./play_store_release_notes.sh
} > "$tmpfile"

# Prepend tmpfile + existing file
cat ../RELEASE_NOTES.md >> "$tmpfile"
mv "$tmpfile" ../RELEASE_NOTES.md

pushd ..

##
# Copy the signed App Bundle
##
start_step "Copy App Bundle"
APP_BUNDLE=/tmp/app-release.aab

if [[ -f "$APP_BUNDLE" ]]; then
  rm -r $APP_BUNDLE
fi

cp app/build/outputs/bundle/release/app-release.aab $APP_BUNDLE

##
# Publish to Play Store
##
start_step "Publish to Play Store"
pushd scripts

./play_store_publish.sh $FLAG

popd

##
# Commit changes
##
start_step "Commit, tag and push"
git add .
git commit -m "Release $VERSION"
git tag $VERSION
git push origin master --tags

popd

print_timings
