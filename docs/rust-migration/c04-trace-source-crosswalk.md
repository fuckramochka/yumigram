# C04 source-to-trace crosswalk

**Disposition: NOT RUN / NOT SATISFIED.** This is a source map for `music-baseline-trace.md`; it contains no measured timings. `adb devices -l` has no attached device, and `TMessagesProj_AppTests` is not a Macrobenchmark module. `Tools/player-tests/run-library.sh` is host Java coverage and cannot produce C04 UI/frame receipts.

## Route and marker map

| Trace interval | Current source boundary | What to capture |
|---|---|---|
| Entry to music library | `DialogsActivity` opens `MusicLibraryDialog`; `ChatActivity` has an add-to-library path; `YumiMusicPlayer` opens library/list dialogs. These routes are not interchangeable. | Record entry route, activity state, account slot, dialog cold/warm state, and start/end marker IDs. Use the same route for every compared iteration. |
| Library load and snapshot | `MusicLibraryDialog` calls `MusicLibraryController.load`; its callback rejects stale `MusicLibraryFilter.Loads` sequence, then calls `MusicLibraryFilter.snapshot`. | Separate controller/load wait from snapshot time; capture returned song count, category, group/list route, account slot, and stale callback drops. |
| Search debounce and projection | Search text changes remove the queued filter callback and post it after 110 ms. `filter()` calls `MusicLibraryFilter.project`. | Capture keystroke timestamp, debounce callback start, query length/content class (empty/representative long; do not retain personal query text), category/group, input and output row counts, and project duration. |
| Diff and visible-list update | `filter()` copies old rows, replaces `visibleRows`, calls `DiffUtil.calculateDiff`, dispatches adapter updates, and updates visibility/count labels. | Time row projection, diff calculation, dispatch, and UI state update as separate intervals; capture old/new row counts and emitted insert/remove/move/change counts. |
| Binding/render | `LibraryAdapter.onBindViewHolder` reads row state, playback state, formatted duration and binds artwork palette. | Capture bind count, visible row range, frame timeline and missed-frame/jank counters. Do not fold artwork/cache warmup into projection time. |
| Category/group/playlist interaction | `MusicLibraryFilter.categoryFor/selectedTab` update route state; group rows are projections and clicking group/track follows different branches. Playlist entry is routed through `YumiMusicPlayer`. | Record category and group transition separately, playlist identity class, rows before/after, and whether selected row starts playback. |

Source facts above identify marker candidates only. They do not establish worker thread duration or runtime frame behavior. In particular, a single end-to-end open measurement must not be presented as the cost of `snapshot`, `project`, or `DiffUtil` individually.

## Required run receipt

- **Build identity:** repo commit/tree, exact installed APK SHA-256, app variant/flavor, ABI, application ID, build type, and test account setup.
- **Device state:** model/RAM, Android version/API/build fingerprint, refresh rate, battery/power, thermal state before/after, and tool versions/clock domain.
- **Corpus:** synthetic fixture ID, seed, count, metadata distribution, manifest SHA-256, and confirmation that no personal library is present.
- **Scenario:** route (DialogsActivity/ChatActivity/player), cold or warm state, query class, category, group/playlist route, playback/cache state, and iteration order.
- **Samples:** warm-up count; measured, invalidated and retained iteration counts with reasons; per-stage and end-to-end duration samples; median, p90 and spread; frame misses/jank; CPU/memory where captured.
- **Artifacts:** raw Perfetto trace and frame timeline paths plus SHA-256, command/log receipt, corpus manifest, summary output, reviewer/date, and explicit `NOT CAPTURED` reasons for unavailable signals.

The existing C04 plan proposes at least ten measured iterations per scenario. Keep that as the local capture floor; paired baseline/candidate claims must also satisfy C01's stronger comparison protocol. No trace was recorded during this crosswalk.
