#!/bin/bash

set -e

usage()
{
cat << EOF
usage:
    $0 <version> [-skip-screenshots | --ss]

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
FLAG="$2"

if [ "$FLAG" != "" ] && [ "$FLAG" != "-skip-screenshots" ] && [ "$FLAG" != "--ss" ]; then
    usage
    exit 1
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
# Regenerate the baseline profile (requires a connected device / running emulator)
# (before building, so the App Bundle below is built with a profile matching the current code)
##
pushd ..

./gradlew :app:generateReleaseBaselineProfile

popd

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
