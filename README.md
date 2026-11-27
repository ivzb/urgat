### Prerequisites

- JDK 21 — Gradle runs on JDK 21 (`gradle/gradle-daemon-jvm.properties`) and downloads it automatically if it isn't installed
- Android SDK (via Android Studio)
- Android SDK Command-line Tools — install from Android Studio → SDK Manager → SDK Tools → "Android SDK Command-line Tools (latest)"
- ImageMagick — `brew install imagemagick` / `sudo apt install imagemagick` / `winget install ImageMagick.ImageMagick`
- jq — `brew install jq` / `sudo apt install jq` / `winget install jqlang.jq`
- gcloud CLI — `brew install google-cloud-sdk` / `sudo apt install google-cloud-cli` / `winget install Google.CloudSDK`

### Environment setup (Linux / Git Bash on Windows)

The scripts require `JAVA_HOME` and `ANDROID_HOME` to be exported in your shell.
Add the following to `~/.bashrc`:

```bash
export JAVA_HOME="/c/Program Files/Java/jdk-21"
export ANDROID_HOME="/c/Users/<your-username>/AppData/Local/Android/Sdk"
```

Then reload your shell:

```bash
source ~/.bashrc
```

### Configuration for release
To publish app bundle to Google Play store, you need to configure gcloud CLI with the following command:

1. Add release shortcut to .bashrc (optional)

```shell
release() {
  pushd ~/android/urgat/scripts/ > /dev/null
  ./play_store_release.sh $@
  popd > /dev/null
}
```

2. Copy `urgat.jks` file to the main project directory
3. Create `keystore.properties` file in the main project directory with the following content:

```
storeFile=<path to urgat.jks>
keyAlias=<alias>
keyPassword=<password>
storePassword=<password>
```

4. Install gcloud CLI and initialize it:

```shell
# macOS
brew install google-cloud-sdk

# Linux
sudo apt install google-cloud-cli

# Windows: download from https://cloud.google.com/sdk/docs/install

gcloud init
```

5. Authenticate via browser
6. Pick cloud project to use: urgat

### Play Store release
Use the following command to publish app bundle to Google Play store:

```bash
./play_store_release.sh 25.12.0
./play_store_release.sh 25.12.0 -skip-screenshots
./play_store_release.sh 25.12.0 --sbp
./play_store_release.sh 25.12.0 --ss -skip-baseline-profile
./play_store_release.sh 25.12.0 --sj
./play_store_release.sh 25.12.0 -skip-journeys
````

At the end (or when a step fails) the script prints how long each step and the whole release took.

### Run ktlint:
Use the following commands to check and auto-format Kotlin code style:

```bash
./gradlew ktlintCheck
./gradlew ktlintFormat
````

### Run detekt:
Use the following command to run static code analysis. Rules are configured in `config/detekt/detekt.yml`
on top of detekt's default config, and reports are generated in `<module>/build/reports/detekt/`:

```bash
./gradlew detekt
````

### Run unit tests:
Use the following command to run unit tests:

```bash
./run_unit_tests.sh
````

### Run ui tests:
Use the following command to run ui tests:

```bash
./run_ui_tests.sh
````

### Run all screenshot tests:
Use the following command to run all screenshot tests:

```bash
./run_all_screenshots_tests.sh screenshots-dir 
````

### Run specific screenshot tests:
Use the following command to run specific screenshot tests:

```bash
./run_specific_screenshots_tests.sh screenshots-dir -phone -light-mode -portrait
./run_specific_screenshots_tests.sh screenshots-dir -phone -light-mode -portrait -Pandroid.testInstrumentationRunnerArguments.class=com.ivzb.urgat.suites.PlayStoreScreenshotTestSuite
````

### Run journeys (AI end-to-end tests):
[Journeys](https://developer.android.com/studio/gemini/journeys) are natural-language end-to-end flows in `app/src/journeysTest/*.journey.xml`, executed by an AI agent on a device or emulator. They complement, not replace, unit/ui/screenshot tests.

- **Android Studio (Rabbit 3+)**: right-click a journey file or the `journeysTest` folder and select **Run Journey(s) with Agent**, or click **Run** in the journey editor.
- **Android Studio (Rabbit 2 and earlier, Studio Labs → Journeys)**: journeys run as the `journeysTest` AGP test suite configured in `app/build.gradle.kts` (`testOptions.customSuites`, enabled by `android.experimental.testSuiteSupport=true` in `gradle.properties`). Open a journey and click **Run Journey**; Studio runs `:app:testDebugJourneysTestDefaultTestSuite` with your Gemini credentials. The suite targets the `debug` variant only; add other variants to `targetVariants` if needed.
- **Script**: starts the emulator and runs the Gradle suite. The full suite takes about an hour; `-smoke` runs only `SMOKE_JOURNEYS` from the script (one journey per main area, ~15 minutes), which `play_store_release.sh` runs unless `-skip-journeys` / `--sj` is passed. Outside Studio the journeys engine authenticates with Google Application Default Credentials, so run `gcloud auth application-default login` once (or set `GOOGLE_APPLICATION_CREDENTIALS`). Use a Google Cloud project without billing enabled to avoid charges.

```bash
./run_journeys.sh
./run_journeys.sh -smoke
```
- **Command line**: install [Android CLI](https://developer.android.com/tools/agents/android-cli) (Windows: download and run `https://dl.google.com/android/cli/latest/windows_x86_64/install.cmd`; it installs `android.exe` to `%USERPROFILE%\AppData\AndroidCLI` and adds it to `PATH`), run `android init` to install the `android-cli` agent skill, start the emulator with `scripts/start_emulator.sh`, then ask your terminal agent to run the journeys in `app/src/journeysTest/`. The agent drives the app with `android layout`, `android screen capture` and `adb shell input`, and writes a Markdown report per journey.

Each journey creates its own uniquely named (`Journey ...`) data and deletes it at the end. Every step is a call to Google's Gemini backend, which occasionally times out under load (`AGENT_TIMED_OUT`); rerunning the journey resolves it. See `.skills/Journeys.md` for writing conventions.

### Generate Play Store screenshots
Use the following command to generate screenshots for app release to Google Play store:

```bash
./play_store_screenshots.sh
```

### Generate baseline profile
Regenerate the baseline profile before every release (`play_store_release.sh` does it automatically unless
`-skip-baseline-profile` / `--sbp` is passed), so new and changed code is AOT-compiled instead of JIT-compiled during
startup and scrolling. The script starts a phone emulator, generates the profile and closes the emulator (~20 minutes):

```bash
./generate_baseline_profile.sh
```

Or, with an already connected device / running emulator:

```bash
./gradlew :app:generateReleaseBaselineProfile
```

The generator (`baselineprofile/.../BaselineProfileGenerator.kt`) seeds sample data and scrolls and swipes through
every tab. Commit the output in `app/src/release/generated/baselineProfiles/`.

`generate_baseline_profile.sh` then runs `./verify_baseline_profile.sh`, which fails when the profiles weren't updated,
cover fewer than 5,000 app rules (a journey stopped covering the app), or another profile file (e.g. a stale
`app/src/main/baseline-prof.txt`) would be merged into the release build. Run it manually after generating with Gradle.

Measure frame timing (jank) of the release build with the generated profile:

```bash
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.ivzb.baselineprofile.FrameTimingBenchmarks
```

Add `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR` when running on an emulator.

### Generate Play Store release notes
Use the following command to generate release notes for app release to Google Play store.
`./play_store_release_notes.sh` script accepts two arguments: start and end git tags.

```bash
./play_store_release_notes.sh v25.11.0 v25.12.1
```

To include release notes for a feature, improvement, or bug fix on the Google Play Store, 
add the following format to your commit message:

- What's new example: 
```
<new>
Notes: Add titles and tags to organize your thoughts better.
Expenses: Track recurring expenses automatically for smarter budgeting.
To-Dos: Create subtasks and set priorities for easier task management.
</new>
```

- What's new template:
```
<new>

</new>
```

- Improvements example:
```
<improved>
Faster app startup and smoother navigation throughout the app.
Enhanced search functionality across Notes, To-Dos, and Expenses.
</improved>
```

- Improvements template:
```
<improved>

</improved>
```

- Bug fixes example:
```
<fixed>
Fixed an issue where some notifications were not appearing.
</fixed>
```

- Bug fixes template:
```
<fixed>

</fixed>
```

The following release notes will be generated:

```
New
- Notes: Add titles and tags to organize your thoughts better.
- Expenses: Track recurring expenses automatically for smarter budgeting.
- To-Dos: Create subtasks and set priorities for easier task management.

Improved
- Faster app startup and smoother navigation throughout the app.
- Enhanced search functionality across Notes, To-Dos, and Expenses.

Fixed
- Fixed an issue where some notifications were not appearing.
```

## License

Copyright 2025–2026 Ivan Zahariev

Licensed under the [Apache License, Version 2.0](LICENSE).