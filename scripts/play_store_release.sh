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

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "#############################"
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

if [[ "$SKIP_JOURNEYS" != true ]]; then
  ./run_journeys.sh -check-credentials
fi

##
# Update build.gradle app version
# (before building, so the App Bundle below is built with the new version)
##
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
  ./generate_baseline_profile.sh
fi

# Make sure the profile that goes into the App Bundle is usable (also when the generation was skipped)
./verify_baseline_profile.sh

##
# Run lint, ktlint, detekt, unit tests and build the signed App Bundle
# A single Gradle invocation runs independent tasks in parallel, so R8 shrinks the release build while the checks run.
# --continue reports failures from all checks, not only the first one.
##
pushd ..

./gradlew clean lintRelease ktlintCheck detekt testDebugUnitTest bundleRelease --continue

popd

##
# Run ui tests
##
./run_ui_tests.sh

##
# Run smoke journeys (AI end-to-end tests), the full suite is run on demand with ./run_journeys.sh
##
if [[ "$SKIP_JOURNEYS" != true ]]; then
  ./run_journeys.sh -smoke
fi

##
# Generate play store screenshots
##
if [[ "$FLAG" != "-skip-screenshots" && "$FLAG" != "--ss" ]]; then
  ./play_store_screenshots.sh
fi

##
# Generate play store release notes
##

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
APP_BUNDLE=/tmp/app-release.aab

if [[ -f "$APP_BUNDLE" ]]; then
  rm -r $APP_BUNDLE
fi

cp app/build/outputs/bundle/release/app-release.aab $APP_BUNDLE

##
# Publish to Play Store
##
pushd scripts

./play_store_publish.sh $FLAG

popd

##
# Commit changes
##
git add .
git commit -m "Release $VERSION"
git tag $VERSION
git push origin master --tags

popd
