#!/bin/bash

set -e

handle_error() {
    echo "#############################"
    echo "## Urgat - $0 - An error occurred on line $1"
    echo "#############################"
    exit 1
}

trap 'handle_error $LINENO' ERR

DEVICE_TYPES=(
  -phone
  -tablet7
  -tablet10
)

MODES=(
  -light-mode
  -dark-mode
)

ORIENTATIONS=(
  -portrait
  -landscape
)

FOLDABLE_DEVICES=(
  "-foldable-1-1 -portrait"
  "-foldable-4-3 -landscape"
  "-foldable-4-3-folded -portrait"
)

pushd ..

screenshotsDir="screenshots"

if [ -d $screenshotsDir ]; then
  rm -r $screenshotsDir
fi

mkdir $screenshotsDir

popd

for device in "${DEVICE_TYPES[@]}"; do
  for mode in "${MODES[@]}"; do
    for orientation in "${ORIENTATIONS[@]}"; do
      echo "#############################"
      echo "## Urgat - Running screenshots tests $device $mode $orientation"
      echo "#############################"

      ./run_specific_screenshots_tests.sh "$screenshotsDir" "$device" "$mode" "$orientation"
    done
  done
done

for foldableDevice in "${FOLDABLE_DEVICES[@]}"; do
  device="${foldableDevice% *}"
  orientation="${foldableDevice#* }"

  for mode in "${MODES[@]}"; do
    echo "#############################"
    echo "## Urgat - Running screenshots tests $device $mode $orientation"
    echo "#############################"

    ./run_specific_screenshots_tests.sh "$screenshotsDir" "$device" "$mode" "$orientation"
  done
done
