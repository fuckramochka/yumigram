# D03 — music worker snapshot design

Status: design only. C04 runtime trace is still unavailable because `adb devices -l` returned no attached device. Do not claim the worker change is justified or faster until C04 identifies actual cost on a fixture device.

## Current route (source evidence)

- `MusicLibraryDialog.load(name)` advances `MusicLibraryFilter.Loads` generation, clears `indexedSongs`, updates the loading UI, and requests `lib.load`. Its callback is accepted only while the same generation is current and lifecycle is started.
- Accepted callback currently calls `MusicLibraryFilter.snapshot(result, category, MessageObject::getMusicTitle, MessageObject::getMusicAuthor, this::album)` and then `filter()` on the callback thread. The source does not establish which thread `lib.load` uses for delivery; verify its implementation and callback executor before changing ownership.
- Search is debounced by 110 ms on `filterHost`; `filter()` projects rows, replaces `visibleRows`, computes `DiffUtil`, dispatches adapter changes and updates views. This whole path is UI-owned today and must remain so.
- `MusicLibraryFilter.snapshot` reads metadata into immutable `Entry` records, with album lookup through `lib.prefs`; artist/album categories sort the captured entries.
- `MusicLibraryFilter.Loads` has `start`, `stop` (generation increment), `next`, `accepts`; it is a lifecycle/list generation gate, not a thread-safe cancellation mechanism.

## Proposed ownership boundary (conditional on C04)

1. Capture immutable metadata inputs while on the existing owner thread: account/list generation, category, song references or stable keys, title, author, album string, and downloaded snapshot. Never access Views or mutable preferences from the worker.
2. Worker may build `Entry` snapshots, precomputed search terms, and category sort order from immutable values. Do not move `DiffUtil`, adapter mutation, `visibleRows`, playback queue actions, Android UI, or `MessageObject` methods to worker until their thread-safety is proven.
3. Post the result to the main thread. Apply only if dialog is started, list generation matches, query/category/group revision matches as needed, and account/list owner is unchanged. Latest result wins; stale work is discarded.
4. Keep `filter()` projection and UI application on main thread initially. A later measured change may move only pure `project` over immutable entries to worker, with query revision gating and a single main-thread apply.
5. On stop/dismiss, invalidate generation and discard deliveries. On account/list switch, increment owner revision before starting the next load. Worker tasks should be bounded/cancellable and must not retain the Dialog/View after dismissal.

## Thread/lifecycle test specification (D05 input)

- Callback delivered from main and background executors; assert all View/adapter mutations happen on main.
- Start list A then B; complete A after B and assert A cannot replace B.
- Stop/dismiss before completion, then complete callback; assert no row/UI mutation and no retained owner callback.
- Rapid query revisions complete out of order; only latest query projection applies.
- Switch account or playlist while snapshot/projection runs; stale generation cannot cross owner boundary.
- Rotate/recreate or reopen dialog while prior task is pending; new instance accepts only its own generation.
- Empty result, large synthetic corpus, duplicate stable track identity, null metadata and metadata change between loads; compare exact Java output and row order.
- Assert immutable captured data is sufficient: worker path performs no preference/View/MediaController reads.

## Open questions / gates

- Confirm callback executor and `MusicLibraryController`/library listener thread contract.
- C04 must measure snapshot and/or project cost plus end-to-end impact before implementation; no optimization is justified from this design alone.
- Decide whether album prefs and downloaded state are captured on main or whether their owners provide a thread-safe immutable snapshot API.
- Define bounded executor policy and cancellation without adding lifecycle leaks; inspect existing project executor conventions before implementation.
