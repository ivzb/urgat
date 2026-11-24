# UI thread jank analysis

Date: 2026-11-24 · Build: `benchmarkRelease` (R8, non-debuggable) · Device: `Urgat_phone_portrait` emulator (API 37.1)

## How it was measured

- Macrobenchmark `FrameTimingBenchmarks.scrollThroughTabs` (`baselineprofile` module): on every bottom tab it flings the
  list down/up and swipes through 3 pager pages, 5 iterations, `CompilationMode.DEFAULT`.
- Data: debug "Sample data" seeded, Finance/Library lists multiplied ~10x (≈150 expenses, todos, notes, etc.), DB copied
  into the release package via `adb root`.
- Perfetto traces analysed with the trace processor: janky frames from `actual_frame_timeline_slice` joined to
  `Choreographer#doFrame` on the main thread. One extra run with `androidx.compose.runtime:runtime-tracing` (temporary)
  to attribute time to composables.

> Emulator numbers are not representative of real devices (GC thread-suspension and RenderThread are amplified).
> Use them relatively and confirm on a physical device.

## Results

| Metric | P50 | P90 | P95 | P99 |
|---|---|---|---|---|
| `frameDurationCpuMs` | 15.0 | 28.0 | 29.8 | 57.3 |
| `frameOverrunMs` | 1.1 | 14.3 | 19.3 | 64.9 |

Worst individual frames: 100–300 ms. Main thread during janky frames was mostly `Running` (CPU-bound app work), not
blocked.

## Causes (ordered by impact)

### 1. Baseline profile barely covers app code (and is stale)

- The baseline profile **is** configured and shipped: `app/src/main/baseline-prof.txt` (committed in `27107f26`,
  2026-11-01), the `baselineprofile` plugin, `profileinstaller`, and the APK contains `assets/dexopt/baseline.prof`.
  The app installs as `speed-profile`.
- However, only **58 of ~10,950 rules** target `com/ivzb/...`; the rest are library (Compose, etc.) rules. The generator
  (`BaselineProfileGenerator` → `happyPathJourney`) only covers startup + tab switching, on a fresh install with an
  empty database, so list items, pages, charts and scrolling code are never recorded.
- Across the 5 benchmark iterations, **189 unique app methods were JIT-compiled (1.18 s of JIT time); 188 of them are
  not in the shipped profile.** Until JIT finishes, those methods run interpreted on the main thread.
- The profile is also stale: 28 commits touched `app/src/main/java` since it was generated.
- **Fix (applied):** `BaselineProfileGenerator.generateScrollThroughTabs` seeds sample data (via the "Sample data" drawer
  screen, enabled in `nonMinifiedRelease`/`benchmarkRelease` through `BuildConfig.SAMPLE_DATA_ENABLED`) and runs
  `scrollThroughTabsJourney()`. The regenerated profile lives in `app/src/release/generated/baselineProfiles/` and
  has **7,244 app rules** (was 58); the stale `app/src/main/baseline-prof.txt` was removed. `play_store_release.sh`
  regenerates it before every release.
- **Result:** JIT-compiled app methods per benchmark iteration dropped from ~189 to 1–10. Frame percentiles stayed
  about the same (CPU P50 15 ms / P90 30 ms / P99 57 ms), so the remaining jank comes from causes 2–5. (The re-run
  used the generator's sample data, which is smaller than the 10x data of the first run.)

### 2. Tab switch composes the whole screen in a single frame

- Every root tab owns its own `NavigationScreen`, so each tab switch builds `ModalNavigationDrawer` +
  `NavigationSuiteScaffold` + scaffold + `PagerContent` (tab row + `HorizontalPager`) + the first page's list in one
  frame.
- The drawer content (`NavigationDrawerContent`, `NavigationScreen.kt:85`) is composed on every tab switch even though
  the drawer is closed: ~10 ms per switch (with tracing on).
- Traces: `AndroidOwner:measureAndLayout` 60–128 ms full of `Compose:recompose` / `Compose:insertMovableContent`;
  `NavigationScreen.kt:88` and `PagerScreen.kt:154` (tab row) are the top app composables in these frames.
- **Fix ideas:** hoist the drawer / navigation suite above the per-tab destinations so it is shared, or compose the
  drawer sheet lazily (only when opening); keep first-page content light.

### 3. Expensive list rows (`ListItem`)

- `ui/components/ListItem.kt:57` uses `Modifier.height(IntrinsicSize.Min)`, which forces an intrinsic measurement pass
  and measures every `Text` twice.
- `ui/components/ListItem.kt:51` sets `shadowElevation = 2.dp` on every row's `Surface` (also `NotesScreen.kt:27`,
  `TodosScreen.kt:31` and the `*CategoriesPages.kt` / `InvestmentsScreen.kt` items), adding shadow rendering per row.
- Traces: `ListItem` / `ListItemLeftTexts` / `ListItemRightTexts` appear in ~105 janky frames; `Constructing
  StaticLayout` ran ~3,300 times inside janky frames; single prefetched items took up to 41 ms
  (`compose:lazy:prefetch:measure`).
- **Fix ideas:** replace `IntrinsicSize.Min` (e.g. draw the category color bar with `drawBehind` or a fixed-height
  layout), drop or reduce per-row shadow elevation, add `key`/`contentType` to lazy lists if missing.

### 4. GC pauses from allocation churn

- 8–10 GCs per ~50 s journey (`Background (young) concurrent mark compact GC`, up to 165 ms each).
- Each one suspends the main thread for ~38 ms (`FullSuspendCheck` ← `ThreadListFlip` / `FlipThreadSuspension`),
  landing in the worst frames (e.g. 295 ms frame with 95 ms GC suspend).
- The suspend duration is emulator-amplified, but the allocation rate during scrolling/recomposition is real.
- **Fix ideas:** capture a Java heap profile / allocation trace on a physical device to find the main allocators;
  reducing recomposition and text re-measurement (causes 2, 3, 5) also reduces garbage.

### 5. FAB recomposes on every scroll-direction change

- `NavigationScreen.kt:245` → `listState?.isScrollingUp()` (`util/LazyListState.kt:32`) toggles `ScrollAwareFAB`
  (`FloatingActionsButtons.kt:22`), whose `AnimatedVisibility` removes and recreates `FloatingActionButtonContent`
  (including a nested `AnimatedVisibility` + `Text`) on every hide/show.
- Traces: `ScrollAwareFAB` in 48 janky frames, `FloatingActionButtonContent` in 30.
- **Fix ideas:** keep the FAB composed and animate with `graphicsLayer` (alpha/translation) or use Material3
  `ExtendedFloatingActionButton(expanded = …)` instead of re-entering composition.

### Minor

- `NavigationState.toEntries` (`NavigationState.kt:85`) ~6 ms per tab switch.
- First open of the Finance tab: `financeEntry` (`FinanceEntry.kt:27`) ~40 ms exclusive (ViewModel/screen setup).

## Reproducing

Quick run (seeds the generator's sample data automatically; Gradle reinstalls the app):

```
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.ivzb.baselineprofile.FrameTimingBenchmarks -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR
```

With a larger, custom data set:

1. Boot a `google_apis` emulator (or connect a rooted/physical device) and `adb root`.
2. Build and install: `./gradlew :app:assembleDebug :app:assembleBenchmarkRelease :baselineprofile:assembleBenchmarkRelease`,
   then `adb install -r` all three APKs.
3. Seed data in the debug app (Menu → Sample data → Add sample data), copy
   `/data/data/com.ivzb.urgat.debug/databases/Urgat` to `/data/data/com.ivzb.urgat/databases/` (fix owner + SELinux
   context).
4. Run without Gradle (Gradle would uninstall the app and wipe the data):

   ```
   adb shell am instrument -w -r -e class com.ivzb.baselineprofile.FrameTimingBenchmarks -e targetAppId com.ivzb.urgat -e androidx.benchmark.suppressErrors EMULATOR com.ivzb.baselineprofile/androidx.test.runner.AndroidJUnitRunner
   ```

   (`suppressErrors` is only needed on an emulator.)
5. Pull traces from `/storage/emulated/0/Android/media/com.ivzb.baselineprofile/` and open them in
   https://ui.perfetto.dev.
