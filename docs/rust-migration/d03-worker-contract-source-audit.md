# D03 — Worker contract source audit

**Disposition: design is directionally consistent; callback-thread and owner guarantees remain partly implicit.** This is a read-only source audit. No tests or thread instrumentation were run.

## Current owners and delivery route

- `MusicLibraryDialog` owns UI state: `list`, `category`, `group`, `search`, `indexedSongs`, `visibleRows`, adapter, loading/empty/count labels and quick actions. `onStart()` calls `loads.start()` then `load(list)`; `onStop()` calls `loads.stop()` and removes the debounced filter runnable. `load()` advances the `Loads` token before clearing/projecting and starts a controller request.
- A controller callback in `MusicLibraryDialog.load()` first checks `loads.accepts(sequence)`, then changes the empty label, snapshots metadata, removes the pending debounce runnable and calls `filter()`. `filter()` reads the EditText, projects rows, mutates `visibleRows`, calculates/dispatches `DiffUtil`, and updates views. This callback currently needs to execute on the main thread.
- `MusicLibraryController` is account/user scoped. `isCurrent(library)` checks the account slot's current user and controller instance. The controller calls this before work and `MusicLibraryDelivery.collect()` checks its active supplier before collection and again before UI delivery. Delayed account-slot reuse is therefore rejected at the controller delivery boundary when it goes through `collect`.
- Thread behavior is branch-dependent. When missing refs require storage work, or local favorites require disk collection, controller uses the singleton `IO` executor and `MusicLibraryDelivery.collect(IO, AndroidUtilities::runOnUIThread, ...)`; `callback.loaded` then runs on the main queue. For a cache-only non-favorites result, the controller invokes `callback.loaded(...)` inline. In the dialog this is initiated by UI lifecycle/tab callbacks, but the controller callback interface itself does not enforce or document a main-thread executor. Keep it on the UI owner or make that contract explicit before changing callers.
- The controller callback closes over the dialog. It is token-checked before UI access, but stop/dismiss does not cancel the executor job. A queued job may retain the dialog until it finishes and its delivery runnable is discarded. `Loads.stop()` invalidates the token; it is not cancellation.

## Race and mutation boundaries

1. **Stale list load:** `load()` increments `Loads.version`; a prior callback is rejected unless its token equals the current version and the dialog is started. This protects list replacement at callback application. Do not read `category` or other mutable dialog fields on a new worker after request submission; capture a request snapshot or validate a revision.
2. **Stop/restart:** `stop()` increments the version, so callbacks from the earlier started interval fail even after `start()` toggles `started` true again. The dialog-local token does not itself cancel controller/storage work.
3. **Query/group changes:** the 110 ms `filterRunnable` is posted/removed on `filterHost`; search projection and row/UI mutation are synchronous in `filter()` today. Group selection calls `filter()` directly. If projection is offloaded, add a monotonically increasing query/group revision so delayed projection cannot overwrite newer input; `Loads` tracks list loads, not filters.
4. **Account/user ownership:** dialog holds a final controller instance for its constructor account and observes that account's playback notifications. Controller's current-instance gate protects its asynchronous collection path. A future worker result should carry the account and user/controller generation and be rejected on main before any `MessageObject` or UI mutation. `Loads` alone is not an account-generation token.
5. **Mutable values:** `MusicLibraryFilter.snapshot()` invokes title/author methods on `MessageObject`; for Albums it calls `this::album`, which reads `lib.prefs`. `project()` currently receives `MessageObject` and its Downloads predicate reads `song.mediaExists`. These are not immutable worker inputs. Capture title, author, album and downloaded state on the established owner thread, then pass plain immutable values/keys to a worker. Keep `DiffUtil`, visible rows, adapters, playback actions, Views, `Context`, storage and prefs on their current Android owners.
6. **Load assembly:** controller's IO collection can construct/cache `MessageObject`s and resolve file paths before handing results to the UI executor. This is existing controller-owned loading work; it does not prove that dialog snapshot/projection or `MessageObject` access is safe on an arbitrary worker.

## ThreadUtil check

`androidx.recyclerview.widget.ThreadUtil` / `MessageThreadUtil` are used by `AsyncListUtil` for its tile-loading main/background proxies. The music library dialog does not use `AsyncListUtil` or `ThreadUtil`; its row list uses `DiffUtil` and a normal RecyclerView adapter. The ThreadUtil queue/generation pattern is not evidence for this dialog's callback contract and should not be silently adopted as an ownership model.

## Contract to settle before D04

- State and enforce that `MusicLibraryController.load` callbacks arrive on main for both inline and asynchronous branches, or marshal every branch through one documented UI executor.
- Capture a worker request with account/user/controller generation, load token, filter revision, category/group/query and immutable per-track metadata/download state. No dialog/controller `MessageObject`, preferences or Android object should cross into projection work.
- On main, apply only when lifecycle is started and every captured generation/revision still matches. Keep `Loads` lifecycle/list invalidation; add a separate filter revision for latest-query-wins.
- Define bounded/coalesced work and dismissal retention behavior. Token rejection is the correctness guard; cancellation and executor lifecycle are separate resource decisions.
- Before D04, add Java oracle comparisons and delayed/out-of-order callbacks for list replacement, query replacement, stop/restart, account slot reuse, and worker failure, then measure C04 snapshot/project/end-to-end cost. Current source inspection does not show a measured bottleneck or justify offloading.
