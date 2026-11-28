# Urgat performance profiling report

**Build and device**
- Build: `benchmarkRelease` of `:app`, version 26.11.21. App ID `com.ivzb.urgat`. R8-minified, `<profileable android:shell="true">`, not debuggable. Compiled with `speed-profile` using the committed baseline profile.
- Device: Motorola Edge 30 (`dubai`), Android 14 / API 34, arm64, 90 Hz display (frame budget 11.1 ms). Physical device, USB-connected and charging.

**Data and tools**
- Sample data was seeded with `SeedSampleDataReceiver` (result -1). `POST_NOTIFICATIONS` was granted.
- Tools: Android CLI `profiler systemtrace` / `heapdump`, the Perfetto `record_android_trace` script for custom configs, and trace_processor v58.
- Traces, heap dumps and per-scenario analyses are kept locally in `tmp/profiling/` (not committed). Per-scenario detail, including all SQL, is in `analysis_startup.md`, `analysis_jank.md`, `analysis_heap.md` and `analysis_background.md`. The SQL files are in `startup_sql\` and `sql\`.

**Evidence tags**
- **[SQL]**: measured in a trace.
- **[INFERRED]**: from trace plus source reading.
- **[GAP]**: not measured.

> **Caveat:** scenarios 1, 2 and 4 were recorded while the device had **no network**. Finance quote fetches fail fast offline, so network-dependent cost there is under-represented. Scenario 3 was recorded with Wi-Fi.

## 1. Summary

| # | Scenario | Key metric (measured) | Verdict | Trace file(s) |
|---|---|---|---|---|
| 1 | Cold startup ×3 (+1 detail run) | TTID **179.6 / 182.1 / 288.2 ms** (median 182 ms; run 1 had a shader cache miss). Library content visible at **489 / 497 / 606 ms** (proxy; there is no `reportFullyDrawn`). First frame 67 ms; the content frame (20–24 ms) misses its deadline. | **Problem**: ~300 ms of avoidable delay to content | `startup_cold_1/2/3.perfetto-trace`, `startup_cold_detail.perfetto-trace` |
| 2 | Scroll and tab jank (4 tabs, flings, pager swipes) | 1083 frames, **27.6 % janky** (299). p50 6.7 / p90 11.0 / p99 23.4 / max **91.4 ms**. **100 % of tab-switch frames janky.** Finance shows its loader for **1.35 s**. | **Problem** for tab switches; **OK–warning** for steady scrolling | `jank_scroll_tabs.perfetto-trace` |
| 3 | Background widget refresh (tap + natural worker run) | Tap → refreshed widget **≈2.1 s**. Worker start → final content **≈3.24 s**, 22 HTTP calls (≤ 5 concurrent). **Glance session wakelock held 45.5 s** for about 3 s of work. 4 widget updates (Watchlist ×3). Longest main-thread block 137 ms. No DB or network on the main thread. | **Problem** (power); **warning** (latency) | `background_widget_refresh.perfetto-trace` (tap), `background_worker_refresh_due.perfetto-trace` (worker), `background_worker_refresh.perfetto-trace` (forced run, skipped by WorkManager) |
| 4 | Java heap after all tabs ×2 (+ rotation leak check) | Reachable app heap **3.57 MB**, flat after 4 rotations (3.56 MB). **0 leaked activities or ViewModels.** Largest bitmap 3.6 KB. | **OK** | `heap_after_tabs_x2.perfetto-trace`, `heap_after_rotations.perfetto-trace` |

## 2. Findings ordered by severity

### P2 — HIGH: Finance tab shows its loader for 1.1–1.35 s because it waits for live market prices from the network, then composes everything in one 48 ms frame
- **Evidence [SQL]**
  - Finance tab switch: **118 of 118 frames janky**.
  - Room bursts at +25…50 ms and +325…360 ms. The data-arrival frame (tok 828422) comes at **+1367 ms**, lasting **47.7 ms** (doFrame 43 ms).
  - Inside that frame: `measureAndLayout` 34 ms, `Compose:recompose` ×18 = 11.2 ms, `TextLayout:initLayout` ×153 = 8.3 ms.
  - During the 1.37 s wait, RenderThread used **685 ms CPU** and the main thread 285 ms, almost all on the loading animation.
  - A/B traces (§3.6): Room queries finish by **+55–77 ms**, but OkHttp (`ak3 Dispatcher` ×7) and DNS (`…finance.yahoo.com`) threads run from **+57 ms to +1.0–1.2 s**. The data frame comes right after the last network activity, in every cold visit of both builds.
- **Cause**
  - `DefaultInvestmentsRepository.toExternal()` (and the Watchlist equivalent) calls `marketPriceRepository.fetchPrice(name)` for every row and waits for all of them before emitting. The price cache is in memory only, so every cold start goes to the network. On this device and network that takes ~1.05 s.
  - `ObserveFinanceUiStateUseCase.kt:150-190` combines 12 flows, so the whole screen waits for the slowest one.
  - Contributing, but masked here: `DefaultInvestmentsRepository` and `DefaultWatchlistAssetsRepository` also applied `ensureMinRefreshDuration()` (`MIN_REFRESH_DURATION_MS = 1_000L`) to the first load. It overlaps with the network wait, so it only adds time when prices arrive in under 1 s. `DefaultTradesRepository.kt:29-43` already skipped the first load. (An earlier version of this report blamed the 1 s minimum as the main cause and listed Trades as affected; both were wrong.)
- **Fix**
  - Emit the Room rows immediately with the last known prices (persisted, for example in Room or DataStore), and re-emit when live prices arrive. [INFERRED: Finance content at ~+100 ms instead of ~+1.1 s.]
  - Let Finance render pages as their own data becomes ready.
  - Pass page-specific state to each page instead of the whole `FinanceUiState`.
- **Status: fixed by lazy per-page loading (§3.7).** The Finance tab keeps one `uiState`, but each page's data starts loading only when the user opens that page, so Expenses no longer waits for the price fetch. First Finance visit: settle **1,190 → 84 ms**, janky frames **98 → 5**, app CPU **1,085 → 101 ms**. Investments and Watchlist still wait for prices when opened; persisting last known prices remains a follow-up. (Skipping the 1 s minimum alone gave no gain and was reverted; see §3.6.)

### P3 — HIGH (power): Every widget refresh keeps a Glance session job and wakelock for 45.5 s, covering about 3 s of real work
- **Evidence [SQL]**
  - **Worker trace:** `*job*/…SystemJobService#21` was held for **45,537.7 ms** (25.91 → 71.45 s). That is about 13× the real work: from worker start to the last widget update took about 3.4 s.
    - Between 28.5 s and 70 s, the main thread used only about 75 ms of CPU.
    - The process stayed at oom_adj 250 (background, executing service) until 71.4 s, then dropped to 700. It never became cached during the trace.
  - **Tap trace:** job #12's wakelock was taken 228 ms after the tap and was still held when the trace ended (≥ 29.9 s). The useful work was done by +2.04 s.
- **Cause**
  - `GlanceAppWidget.updateAll` / `update()` starts Glance's `SessionWorker` (WorkManager → JobScheduler) when no session is live. The session stays open until Glance's ~45 s initial timeout.
  - Call sites:
    - `RefreshWidgetPricesUseCase.kt:62` → `GlanceWidgetUpdater.kt:28-29`
    - `RefreshNetWorthAction.kt:25,37` (via `setRefreshing`, `:42-51`)
- **Impact [INFERRED]:** the worker runs every 30 min, so on battery this is up to about 36 min/day of partial wakelock per widget type, plus 45 s per tap.
- **Fix**
  - Both widgets use only `actionRunCallback` and `actionStartActivity` (no lambda actions), so they don't need a live session.
  - For worker and tap refreshes, render once with `GlanceAppWidget.runComposition(...)` (Glance ≥ 1.1; the app uses 1.2.0). Take the first RemoteViews and push them with `AppWidgetManager.updateAppWidget`.
  - At minimum, skip `updateAll` when the content didn't change.
  - Verify with a 120 s trace that no `*job*` wakelock outlives the work.

### P4 — HIGH: First-use GPU shader compiles block RenderThread for 63–80 ms. These are the worst frames in both traces
- **Evidence [SQL]**
  - **Jank trace:** 9 `shader_compile` slices (all cache misses) totalling **187 ms**.
    - Finance loader: `PathStencilCoverOp` **67.1 ms**, producing a **91.4 ms** frame. The next UI frame waits 79 ms in `postAndWait`.
    - Library tap: `CircleOp` **62.9 ms**, producing a 78.5 ms frame.
    - Pull-to-refresh indicator: `CircleOp` 7–10 ms ×4.
    - Wellbeing: `FillRectOp` 7.8 ms.
  - **Startup run 1:** 8 compiles (cache misses), **79.5 ms**, giving TTID 288 ms. Runs 2/3 hit the cache (2.8 ms).
- **Cause**
  - The `Canvas3d` loading animation (`ui\components\canvas3d\Canvas3d.kt:140-156`) allocates a new `Path()` per face and calls `drawPath(alpha=0.5)` every frame. It runs in an endless `withFrameNanos` loop (`:99-108`) and calls `textMeasurer.measure` each draw (`:177`). Skia renders this with the stencil-and-cover path pipeline, which has the most expensive shader.
  - The loader is shown by `LoadingState.kt:34` ← `UrgatScreen.kt:13` on every loading state.
- **Fix**
  - Replace the loader with a `CircularProgressIndicator` or a cheap drawable, or show it only after ~300–500 ms of loading.
  - If you keep Canvas3d, reuse one `Path` (`reset()`) and avoid overlapping semi-transparent filled faces.
  - Fixing P1 and P2 also stops the loader from appearing at all for fast loads.
  - The run-1 startup miss happens once per install or update. Keep the first screen visually simple.

### P5 — MEDIUM: Widget refresh makes 22 separate quote requests, 5 at a time, then waits on cosmetic timers
- **Evidence [SQL]**
  - Both background traces make **22** separate Yahoo `v8/finance/chart/{symbol}` calls, at most 5 in flight, in 5 waves.
    - Tap: 922 ms of the 2.1 s end-to-end.
    - Worker: 1,204 ms, with an average of 247 ms per call.
  - The cold connection adds contention: Conscrypt `ProviderConfig.getProvider` 47 ms and Retrofit `parseHttpMethodAndPath` 77 ms.
  - During the tap, the app is held at **foreground priority for 1.69 s** (broadcast `goAsync`).
  - After the network finishes, timers add further waits:
    - The minimum refresh duration adds **≈245 ms** (tap) and holds the final Watchlist content until **1.87 s after the worker returned** (worker).
    - The 300 ms debounce (P1) and Glance's 200 ms frame clock add to it.
  - End-to-end: tap → refreshed widget **≈2.1 s**; worker start → final Watchlist content **≈3.24 s**.
- **Cause**
  - `data\marketPrice\YahooFinanceApi.kt:9` requests one symbol per call, called per symbol from `YahooFinanceMarketPriceRepository.kt:46-58`.
  - `di\NetworkModule.kt:23-27` uses the default `Dispatcher` (`maxRequestsPerHost = 5`).
  - `ensureMinRefreshDuration` is in the repository layer, so the widgets and worker pay the 1 s minimum too.
- **Fix**
  - Batch symbols into one request, or raise `maxRequestsPerHost` (HTTP/2 multiplexes anyway). [INFERRED: the network phase drops to about one wave, ~0.2–0.35 s.]
  - Move the minimum spinner duration out of the repository (P2).

### P6 — MEDIUM: Heavy first frames after a tab switch or page swipe (30–43 ms of main-thread CPU)
- **Evidence [SQL]**
  - Finance swipe → Investments: doFrame **34 ms** (measureAndLayout 27.9, TextLayout ×144 = 10.7 ms, plus 4.2 ms io-wait D-state).
  - Car data frame: **30.2 ms**. Car page swipe: 21.1 ms. Wellbeing data frame: 17.7 ms. Final Library tap: 20.3 ms.
  - All of these are ≥ 93 % Running, with no locks or binder.
  - Whole-trace main-thread totals: `measureAndLayout` 562 ms, `compose:lazy:prefetch:execute:urgent` 151 ms (prefetch did not finish in idle time), and `TextLayout:initLayout` 1906 calls.
- **Cause [INFERRED]**
  - `ui\components\screens\PagerScreen.kt:174` has `HorizontalPager` without `beyondViewportPageCount`, so the next page is composed during the swipe.
  - `PagerScreen.kt:58` reads `pagerState.currentPage` in composition.
  - The drawer and `NavigationSuiteScaffold` are rebuilt for every tab (`NavigationScreen.kt:83,91`).
  - There are about 130–150 text layouts per first frame from formatted currency and date rows.
- **Fix**
  - Set `beyondViewportPageCount = 1`.
  - Hoist the scaffold and drawer above `NavDisplay`.
  - Add `key` and `contentType` to LazyColumn items (e.g. `LibraryScreen.kt:209,267`).
  - Precompute formatted strings in the ViewModel.
  - Verify with `androidx.compose.runtime:runtime-tracing` [GAP: it is not in the build].

### P7 — MEDIUM: Startup first frame takes 67 ms, and the content frame misses its deadline
- **Evidence [SQL, runs 2/3 and detail trace]**
  - First `Choreographer#doFrame` is **67–68 ms**:
    - measure 18 ms, of which `TextLayout:initLayout` takes **11.6 ms**. Callstacks show this is ICU locale and line-breaker initialisation: `StaticLayout` → `LineBreaker` → `minikin::ICULineBreakerPoolImpl::acquire` → `uloc_forLanguageTag` → ICU `ures_*`.
    - draw 17.7 ms, including `Creating EGLContext` 11 ms (platform).
    - relayoutWindow 7 ms.
  - The Library content frame is **20–24 ms** (`measureAndLayout` 15–19 ms) and marked App Deadline Missed.
  - Runtime overhead is small: no GC, no VerifyClass, main-thread lock contention 0.47 ms, OpenDexFiles 8.5 ms. `Application.onCreate` takes about 3.4 ms of CPU, mostly `WorkManager.getInstance` → `Dispatchers.<clinit>`. Hilt does not appear in the samples (< 4 ms).
- **Fix**
  - Pre-warm the ICU line breaker on a background thread from `UrgatApplication.onCreate` (`UrgatApplication.kt:28`), e.g. build a throwaway `StaticLayout`. Expected about −10 ms of TTID [INFERRED].
  - Make sure the baseline profile covers the Library list items.
  - Add `reportFullyDrawn()` (or `ReportDrawnWhen`) once the list is shown, so TTFD becomes measurable.

### P8 — MEDIUM: The crossfade between whole tab screens turns every tab switch into 33+ janky frames
- **Evidence [SQL]**
  - 274 of the 299 janky frames are Buffer Stuffing, concentrated in tab switches: Finance 116, Car 32, Wellbeing 32.
  - Each switch lasts 33 frames.
  - One late first frame (P1, P2, P4, P6) pushes every following frame of the fade.
- **Cause:** `navigation\UrgatNavGraph.kt:56-58` uses `fadeIn() togetherWith fadeOut()` for all routes, including top-level tabs, while the Canvas3d loader animates.
- **Fix:** use no transition, or a very short one, for top-level tab switches, and keep the fade for detail screens.

### P9 — MEDIUM: Watchlist widget is updated 3 times per refresh, with a 137 ms main-thread block
- **Evidence [SQL, worker trace]**
  - There are 4 `updateAppWidget` calls in one worker run: NetWorth ×1 and **Watchlist ×3** (loading, intermediate, final). Per-widget attribution is [INFERRED].
  - The final Watchlist update is one continuous main-thread block of about **137 ms**:
    - `Recomposer:recompose` 59.2 ms
    - about 61.3 ms of untraced RemoteViews translation
    - `updateAppWidget` binder 16.1 ms
  - This all ran on little cores (cpu0–3, ~1.2 GHz) because the process was in the background.
  - Other main-thread slices over 16 ms: recompose 21.8 / 25.0 / 28.1 ms and `Compose:onForgotten` 17.9 ms.
  - None of the DB or network work runs on the main thread.
- **Cause**
  - A new session starts from `collectAsState(initial = Async.Loading …)` (`WatchlistWidget.kt:81`) and re-runs the repository refresh flow, with its debounce and minimum duration, even though `RefreshWidgetPricesUseCase` already warmed the cache.
  - Each row builds a sparkline `Bitmap` during composition (`WatchlistWidget.kt:416-438` → `Sparkline.kt:17-38`).
  - `SizeMode.Responsive` (`WatchlistWidget.kt:69`; NetWorth `:65`) composes and translates once per size.
- **Fix**
  - Read the cached value in `provideGlance` before `provideContent` and use it as the initial state.
  - Precompute sparklines off the main thread, cached per asset and price.
  - Use fewer responsive sizes.

### P10 — MEDIUM: Widget, Glance and OkHttp code is missing from the baseline profile, so it is JIT-compiled on every background start
- **Evidence [SQL]**
  - The worker trace has 18 `JIT compiling` slices, **114 ms** in total, on the JIT pool. The main thread runs that code interpreted until the JIT finishes.
  - The largest:
    - OkHttp `CallServerInterceptor.intercept` 35.9 ms
    - Glance translation `tw2.O` 21 ms
    - `ApplyModifiersKt.applyModifiers` 18 ms
    - Glance protobuf 8 ms
- **Cause** [file grep]
  - `baseline-prof.txt` has 0 rules for `TranslateRemoteViewsKt`, `ApplyModifiersKt`, `SessionWorker` or `LayoutProto`, and none for widget `provideGlance`/content.
  - `baselineprofile\…\BaselineProfileGenerator.kt` exercises only in-app journeys.
- **Fix:** add a widget-update step to the generator, or add manual `HSPL` rules for `androidx/glance/**`, `com/ivzb/urgat/ui/widget/**` and the OkHttp HTTP/2 classes in `app/src/main/baseline-prof.txt`.

### P11 — MEDIUM: Downloadable font for system Roboto, and EmojiCompat loading after content
- **Evidence [SQL]**
  - The `fonts-androidx` thread spends 6–11 ms on GMS `FontProvider` queries during startup.
  - `EmojiCompatInit` runs `buildTypeface` for **35–39 ms** at 600–650 ms and triggers one more relayout frame. The "fully settled" proxy is at **666 ms**.
  - The heap shows EmojiCompat metadata (107 KB) and a FontProvider LruCache (21 KB, 51 typefaces).
- **Cause:** `ui\theme\Type.kt:9-27` uses `GoogleFont("Roboto")` via `com.google.android.gms.fonts`. Roboto is already the system font.
- **Fix**
  - Use `FontFamily.Default`.
  - If emoji compat isn't required on API 34+, remove `androidx.emoji2.text.EmojiCompatInitializer` from `InitializationProvider` (`tools:node="remove"`).

### P12 — MEDIUM/LOW: Pulling to refresh on Finance while offline refetches every symbol and compiles indicator shaders
- **Evidence [SQL]**
  - Finance fling_down: 27 of 89 frames janky, p99 23.4 ms. This is the worst fling bucket.
  - The `CircleOp` indicator shader compiles in 7–10 ms ×4.
  - Each pull runs 52–67 ms on DefaultDispatch and 13–15 ms on the OkHttp dispatcher.
- **Cause:** the `PullToRefreshBox`es at `ui\finance\FinancePages.kt:105,161,302` call `clearCache()` (`YahooFinanceMarketPriceRepository.kt:112-117`). That also clears the failure backoff, so every symbol is refetched even when there is no connectivity. Room is then re-queried through `refreshFlow`.
- **Fix:** skip the network refresh when offline and keep the backoff. Re-map prices without re-querying Room.

### P13 — MEDIUM/LOW: GPU-bound 14–19 ms scroll frames from per-row shadows
- **Evidence [SQL]**
  - 78 `eglSwapBuffersWithDamageKHR` calls took over 5 ms each (**510 ms** total; mostly D-state waiting on the GPU).
  - Draw ops: `ShadowCircularRRectOp` **23,400 ops / 206 ms** (about 20 per frame), `FillRectOp` 40,090 ops / 473 ms.
- **Cause:** `shadowElevation = 2.dp` on every list row:
  - `ui\components\ListItem.kt:51`
  - `TodosScreen.kt:31`
  - `NotesScreen.kt:27`
  - `InvestmentsScreen.kt:303`
  - `ExpensesCategoriesPages.kt:259`
  - `FuelConsumptionCategoriesPages.kt:241`
  - `SavingsCategoriesPages.kt:201`
  - `TradesCategoriesPages.kt:201`
- **Fix:** use tonal elevation or an outline for list rows. GPU frequency was not recorded [GAP].

### P14 — MEDIUM/LOW: Widget refresh runs the full data pipeline twice, with 6 query rounds per table and about 950 ms of app CPU
- **Evidence [SQL, tap trace]**
  - The NetWorth tables (investments, savings, expenses, trades, budgets) are each queried 6 times.
  - Opening the DB contends with other threads: `SynchronizedLazyImpl` blocked behind `Linux.open` for up to 17.5 ms, and `waitForConnection` for 19.4 ms.
  - The app used **948 ms of CPU** on 27 DefaultDispatcher threads, 7 OkHttp threads and 4 disk threads. The worker run used 835 ms on 32 threads.
- **Cause:** `RefreshQuotesUseCase.kt:54-73` clears the caches and collects its own `observeNetWorthUseCase()`, in addition to the widget's collector (`NetWorthWidget.kt:77-78`). Each `refreshFlow` emission re-runs the `flatMapLatest` in each repository.
- **Fix:** have the use case fetch only prices for the needed symbols, or share one `stateIn` pipeline. Limit fan-out parallelism.

### P15 — LOW: Periodic widget work is re-enqueued with `UPDATE` on every process start
- **Evidence**
  - [SQL] `enqueueUniquePeriodic_refresh_widget_prices_work` takes 4.4 ms on DefaultDispatch at every launch, plus a WAL checkpoint. A background cold start (widget tap) also pays `ReschedulingWork` 10.7 ms and enqueue 7.2 ms.
  - [dumpsys] The JobScheduler job ID changed on every process start: 12 → 13 → 14 → 16 → 19.
- **Cause:** `UrgatApplication.kt:59-63` uses `ExistingPeriodicWorkPolicy.UPDATE` at line 61. The weight reminder at line 42 uses `KEEP`.
- **Fix:** use `KEEP`, or `UPDATE` only when the spec version changes. Optionally enqueue after the first frame.

### P16 — LOW: In-app update check on every start and resume
- **Evidence**
  - [SQL] The `AppUpdateService` thread uses 3.3 ms of CPU at startup.
  - [heap SQL] Play Core binder callback stubs grow 2 → 6 across 4 rotations. Remote binder references hold them; the app does not leak them.
- **Code:** `ui\inAppUpdate\InAppUpdateViewModel.kt:37-40, 54-66`, `InAppUpdateSnackbarHost.kt:36-38`.
- **Fix:** throttle to once per process or once every N hours, and run it after content is shown.

### P17 — INFO: Memory is healthy
- **Evidence [SQL]**
  - No Activity, ViewModel, Compose or coroutine leak. After 4 rotations, 1 of 5 `MainActivity` instances is reachable, and dumpsys shows 1 Activity after GC.
  - The 4 tab ViewModels and their state are retained by design: **93 KB** (Car 43 KB, Finance 41 KB).
  - okio SegmentPool 140 KB. 7 small bitmaps of 3.6 KB each.
- **Optional:** `WhileSubscribed(5_000, replayExpirationMillis = 0)` if datasets grow large.


## 3. Per-scenario notes

### 3.1 Cold startup
| Metric | Run 1 | Run 2 | Run 3 | Detail |
|---|---|---|---|---|
| TTID (`android_startups`) | 288.2 | 179.6 | 182.1 | 201.5 (heavier tracing) |
| bindApplication | 27.1 | 29.5 | 27.4 | |
| First doFrame | 158.2 (shader miss) | 68.3 | 67.2 | |
| Time-to-content proxy | 606.4 | 496.8 | 488.8 | 515.2 |
| TTFD | [GAP] no `reportFullyDrawn` | | | |

- Main-thread slices over 16 ms: `bindApplication` (27–29 ms), first doFrame (67–158 ms), content doFrame (20–24 ms).
- Blocking I/O on main: 7.7 ms D-state in run 1 only (first font read). 0–0.02 ms in runs 2/3.
- Main-thread binder: 90 transactions / 36.5 ms inside TTID, about 85 % platform lifecycle (`attachApplication` 9.5 ms). App-attributable calls take under 4 ms.

### 3.2 Jank
| Tab | Frames | Janky | p99 (ms) | Max (ms) |
|---|---|---|---|---|
| Library | 229 | 46 | 18.3 | 78.5 |
| Finance | 421 | 158 | 24.9 | 91.4 |
| Car | 262 | 44 | 19.6 | 33.6 |
| Wellbeing | 168 | 50 | 18.7 | 30.3 |

- There was no CPU contention: Runnable time was ≤ 2 ms in every bad frame.
- GC never blocked the UI thread. HeapTaskDaemon had bursts of about 35 ms; GC slices are [GAP] because the `dalvik` category was not recorded.

### 3.3 Background widget refresh
| Metric | Tap (`RefreshNetWorthAction`, cold process) | Worker (`RefreshWidgetPricesWorker`, warm process) |
|---|---|---|
| Trigger | launcher PendingIntent → broadcast; app at oom 0 for 1.69 s | WorkManager in-process timer (GreedyScheduler; no JobScheduler job or wakelock for the worker itself [INFERRED]) |
| Process start | bindApplication 57.8 ms (18.3 ms D-state: odex/app image) | already alive |
| HTTP | 22 calls / 922 ms | 22 calls / 1,204 ms |
| End-to-end to final content | ≈2.10 s | ≈3.24 s |
| `updateAppWidget` | 2 (scrim + content) | 4 (NetWorth ×1, Watchlist ×3) |
| Main-thread Running | 183 ms; longest slice 28 ms (recompose) | 267 ms; longest block ≈137 ms |
| App CPU | 948 ms (78 % little cores) | 835 ms (100 % little cores) |
| Session wakelock | job #12, ≥ 29.9 s (trace ended) | job #21, **45.5 s** |
| Binder from app | 47 sync calls / 48.8 ms on main | 55 sync calls / 89.4 ms |

- **Wake locks:** the only app wakelocks are the JobScheduler `*job*` wakelocks of Glance's `SessionWorker` (P3). Kernel `wakeup_source` and suspend events could not be recorded (37 ftrace setup errors) [GAP].
- **Forced run:** `cmd jobscheduler run -f` before the work was due went START→STOP in 11 ms, and the worker body did not run (`background_worker_refresh.perfetto-trace`). WorkManager skips periodic work that is not yet due. The natural run was captured instead.
- **Job ID churn:** each process start (including the widget tap) re-enqueued the periodic work with a new JobScheduler ID (P15).

### 3.4 Memory
See P17 and `analysis_heap.md`.

### 3.5 A/B verification of the P1 fix (debounce only search typing)
- **Method:** I built `benchmarkRelease` twice, once from HEAD ("before") and once with the fix ("after"); nothing else differed. Both builds were force-compiled `speed-profile` with the baseline profile, on the same device, data and network, with the screen kept on.
- **Startup:** 8 cold starts per build (`am start -W`).
- **Tabs:** a tap-only session, Finance → Car → Wellbeing → Library × 2, 7 s apart, so the 5 s `WhileSubscribed` timeout expires between visits.
- **Metrics [SQL]:**
  - *Time-to-content:* end of the `Choreographer#doFrame` that first lays out the list (`compose:lazy:cache_window*`).
  - *Tab settle:* end of the last frame before the main thread goes idle for ≥ 150 ms, after the loader and fade are done.
  - *Fresh data:* end of the last `executeForCursorWindow SELECT` after the tap.
- **Traces:** `tmp/profiling/ab/{before,after}_{startup,tabs}.perfetto-trace`. `before_startup_run0` is an earlier "before" run; its median of 540 ms confirms the "before" numbers.

| Cold startup (median of 8) | Before | After | Δ |
|---|---|---|---|
| TTID (`am start` / startup slice) | 188 ms | 195 ms | ≈ 0 (noise) |
| **Time-to-content** | **521 ms** (468–536) | **251 ms** (235–287) | **−270 ms (−52 %)** |
| App frames in first 3 s (loader animation) | 34–35 | 8–10 | −25 frames |
| App CPU in first 1.5 s | 386 ms | 282 ms | −104 ms (−27 %) |
| RenderThread CPU in first 1.5 s | 103 ms | 54 ms | −49 ms (−48 %) |

| Tab tap | Before | After | Δ |
|---|---|---|---|
| Finance, first visit (settle) | 1,428 ms | 1,217 ms | −211 ms. The 1 s minimum refresh (P2) remains. |
| **Car, first visit (settle)** | **387 ms**, 34 frames | **105 ms**, 9 frames | **−282 ms** |
| **Wellbeing, first visit (settle)** | **394 ms**, 34 frames | **95 ms**, 8 frames | **−299 ms** |
| Revisits (Library, Finance, Car, Wellbeing): fresh data ready | 370–425 ms | 60–87 ms | about −310 ms |
| Revisits: settle | 80–115 ms | 77–122 ms | ≈ 0. Cached state was already shown immediately. |

- **Slow frames are unchanged:** 1–2 frames over 11.1 ms per tap in both builds. The content frame cost (P6/P7) is not affected by this fix.
- **Tests:** `ObserveUseCaseTest` passes, and ktlint is clean.

### 3.6 A/B verification of the P2 change (no 1 s minimum on first loads; reverted)

Physical device (Motorola Edge 30), `benchmarkRelease`, speed-profile compiled. "Before" is commit 785f1bf1; "after" adds the P2 change. Each build: 2 traces × 3 iterations of cold start → Finance → Library → Finance (6 first visits and 6 revisits). Traces: `tmp/profiling/ab/p2before_finance{1,2}.perfetto-trace`, `p2after_finance{1,2}.perfetto-trace`; script `ab_p2.ps1`, analysis `p2_analyze.py`.

| Finance tap (median of 6) | Before | After | Δ |
|---|---|---|---|
| First visit: settle | 1,150 ms (1,109–1,224) | 1,173 ms (1,101–1,222) | ≈ 0 (noise) |
| First visit: frames / janky | 103 / 98 | 104 / 98 | ≈ 0 |
| First visit: main / RenderThread CPU | 252 / 378 ms | 254 / 399 ms | ≈ 0 |
| Revisit: settle | 99 ms | 87 ms | ≈ 0 (noise) |

- **Why there is no gain:** Room finishes by +55–77 ms, but the market price requests run until +1.0–1.2 s, and the content frame follows them. The removed 1 s minimum was hidden behind that network wait. See the corrected P2.
- **Outcome:** the change was reverted.

### 3.7 A/B verification of lazy per-page Finance loading

Same device, build type and script as §3.6. "Before" is 2bf13fa6. "Per-page flows" is ec4527b8, which used one `StateFlow` per page. "Single flow" is the current version, which keeps one `uiState` and loads a page's data only once that page is opened. Traces: `tmp/profiling/ab/lazybefore_finance{1,2}.perfetto-trace`, `lazyafter_finance{1,2}.perfetto-trace` (per-page flows), `lazysimple_finance{1,2}.perfetto-trace` (single flow); analysis `lazy_analyze.py`.

**Change (single flow)**
- `FinanceViewModel` keeps one `uiState` and a `MutableStateFlow<Set<Page>>` of opened pages. `NavigationPagerScreen` reports the pager's target page (`onPageOpened` → `FinanceIntent.PageOpened`), so a tab click loads only the destination, not the pages it scrolls past.
- `ObserveFinanceUiStateUseCase` takes `openedPagesFlow`. Each page flow (`whenOpened`) emits a loading placeholder (`XUiState(isLoading = true)`, including the new `ReportUiState` and `FiReUiState`) until its page is opened and its data arrives. So Investments prices are fetched only when the user opens Investments. Pages that are already open when the flow starts go straight to their data.
- Behaviour changes:
  - While a newly opened page loads (about 1 s for Investments, Watchlist, Report and FIRE, because they need prices), only that page shows the loader (`FinancePage` in `FinancePages.kt`, and `UrgatScreen` around Report/FIRE in `FinanceScreen.kt`). The tabs and top bar stay visible, and no empty state flashes before the loader.
  - The Report tab is always shown (empty state without a budget), because its data isn't loaded until it is opened.

| Finance tap (median of 6) | Before | Per-page flows | Single flow |
|---|---|---|---|
| First visit: settle | 1,190 ms (1,102–1,350) | 81 ms (77–88) | **84 ms (79–92)** |
| First visit: frames / janky | 106 / 98 | 8 / 5 | 8 / 5 |
| First visit: main / RenderThread / app CPU | 258 / 414 / 1,085 ms | 69 / 18 / 100 ms | 70 / 20 / 101 ms |
| Revisit: settle | 78 ms | 87 ms | 90 ms |
| Revisit: app CPU | 68 ms | 115 ms | 118 ms |

- **Evidence [SQL]:** in the 6 single-flow runs (each one Finance visit plus a revisit on Expenses), no OkHttp `Dispatcher` or DNS thread is scheduled at all. Before the change, there were 416 + 68 slices within 3 s of the tap. Screenshots (`noflash_*.png`) confirmed the Expenses data, the per-page loader with tabs visible right after tapping Investments (and while FI/RE loads), and the data about 1 s later. The timings above were measured before the per-page loader change, which affects only unopened pages; they were not re-measured.
- **Trade-off:** a revisit costs ~50 ms more app CPU than before (both lazy versions).
- **Tests:** 86 finance tests pass, including the new "observes a page only once it is opened" test. 41 of them were already failing on 2bf13fa6 ("Detected use of different schedulers"); the test base now calls `Dispatchers.setMain`. ktlint is clean.
- **Trade-off:** a revisit costs ~50 ms more app CPU than before (both lazy versions).
- **Tests:** 86 finance tests pass, including the new "observes a page only once it is opened" test. 41 of them were already failing on 2bf13fa6 ("Detected use of different schedulers"); the test base now calls `Dispatchers.setMain`. ktlint is clean.

## 4. Quick wins and larger refactors

**Quick wins** (each is a few lines; expected effect in brackets)
1. ✅ *Done:* remove the debounce on the first emission (`DefaultObserveUseCase.kt`). [Measured −270 ms time-to-content at startup and −280 to −300 ms on first tab visits; see §3.5.]
2. ~~Skip the 1 s minimum refresh duration on first loads (Investments, Watchlist).~~ Tried and reverted: no measurable gain, because the ~1.05 s price fetch hides it (§3.6).
3. Replace or delay the Canvas3d loader (`LoadingState.kt:34`). [Removes the 67 ms shader compile and 90 fps loading frames.]
4. Turn off the crossfade for top-level tabs (`UrgatNavGraph.kt:56-58`). [Removes most Buffer Stuffing.]
5. Set `beyondViewportPageCount = 1` on the pager (`PagerScreen.kt:174`). [Removes 20–34 ms swipe frames.]
6. Use `FontFamily.Default` instead of `GoogleFont("Roboto")` (`Type.kt:9-27`). Consider dropping `EmojiCompatInitializer`. [About 40 ms less background CPU and one fewer relayout.]
7. Use `KEEP` for the widget work (`UrgatApplication.kt:61`). Throttle the in-app update check.
8. Add `reportFullyDrawn` and `androidx.compose.runtime:runtime-tracing` (benchmark builds) so TTFD and per-composable cost become measurable.
9. Remove `shadowElevation` from list rows.
10. Raise OkHttp `maxRequestsPerHost` (`NetworkModule.kt:23-27`). [Widget network phase about 1 s → about 0.3 s.]
11. Use the cached value as the widget's initial state (`WatchlistWidget.kt:81`, `NetWorthWidget.kt:78`). [Removes the loading and intermediate widget updates.]
12. Add Glance, widget and OkHttp rules to the baseline profile. [Removes about 114 ms of JIT per background start.]

**Larger refactors**
1. ✅ *Done:* Finance page data loads lazily when a page is first opened, still through one `uiState` (§3.7). [Measured first-visit settle 1,190 → 84 ms.] Follow-up: persist the last known prices so Investments and Watchlist render without waiting for the network.
2. Navigation shell: hoist the drawer and scaffold out of per-tab content. Decide on warm tab retention: keep tabs composed, or keep flows alive while a tab is in the back stack.
3. List rows: precomputed display models (formatted strings), `key`/`contentType`, and lighter text layout.
4. Pre-warm the ICU line breaker and shaders at startup. Measure with a Macrobenchmark (≥ 10 iterations, first run reported separately).
5. Offline-aware market data refresh (connectivity check, keep the backoff, no Room re-query on price refresh).
6. Widgets without long-lived Glance sessions: render once with `runComposition` and push the RemoteViews yourself (P3). Precompute sparkline bitmaps off the main thread.
7. Batched quote API (one request for all symbols), and a price-only refresh path for the worker instead of collecting the full UI pipeline (P5, P14).

## 5. What was not measured
- **TTFD:** the app does not call `reportFullyDrawn`. A content-frame proxy is used instead.
- **Per-composable cost:** no `runtime-tracing` in the build. Compose attribution is [INFERRED].
- **Network:** scenarios 1, 2 and 4 ran offline. Online quote fetch cost during startup and tabs is not measured.
- **Jank trace coverage:** no `dalvik`, binder or GPU-frequency data (GC slices and GPU clocks are [GAP]). `traced_flushes_failed = 27` (minor). The startup detail trace did add dalvik, binder and callstacks.
- **Device power:** power rails are not supported on this device. Logcat could not be captured by Perfetto. Kernel `wakeup_source` and suspend events failed to set up, so device suspend behaviour is [GAP]. The device was USB-powered, so Doze and battery-saver behaviour were not measured.
- **Native and graphics memory:** 46 MB Graphics and 27 MB native are not covered by a Java heap dump. Bitmap dimensions are unavailable in the proto heap dump.
- **Emulator:** not used; all numbers are from the physical device.
- **Baseline profile:** `generateBaselineProfile` was not re-run. The committed profile from today's release was used.
