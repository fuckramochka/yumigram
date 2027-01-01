# D04 — music kernel integration readiness

**Disposition: NOT READY / NOT WIRED.** This is a read-only source crosswalk. It does not claim a measured bottleneck or Java/Rust parity. D04 remains gated by the D02 oracle and C04 baseline trace.

## Current owners and callback threads

- `MusicLibraryDialog.onStart/onStop/load` owns dialog lifecycle and list generation. `onStop` invalidates `MusicLibraryFilter.Loads`; `load` advances its token and accepts only the matching started generation (`TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryDialog.java:342-362,428-449`).
- `MusicLibraryController` owns account-scoped library access. Its static single-thread `IO` executor is also used by persistence/favorite operations, so using it for per-query filtering would mix latency-sensitive projection with storage work (`.../MusicLibraryController.java:13-18,60-100,203-269`).
- Delivery is branch-dependent. A cache-only, non-favorites load calls `callback.loaded(...)` inline from `load`; a local-favorites or storage-backed path uses `MusicLibraryDelivery.collect(IO, AndroidUtilities::runOnUIThread, ...)` (`.../MusicLibraryController.java:241-268`). Therefore the dialog callback cannot assume one executor contract from the interface alone.
- `MusicLibraryDelivery.collect` checks controller activity before work and again on UI delivery, but that activity check is library-instance ownership, not the dialog's load token or latest search request (`.../MusicLibraryDelivery.java:12-20`). The dialog applies its own load token before snapshotting.

## Current UI boundary

- The accepted callback reads `MessageObject` metadata and, for album sorting, `lib.prefs` through `album()`, then stores entries and calls `filter()` (`MusicLibraryDialog.java:439-449,452-454`). This boundary is not an immutable worker input.
- `filter()` reads the live query widget and `MessageObject.mediaExists`, creates rows, mutates `visibleRows`, runs `DiffUtil`, dispatches adapter updates, and changes views (`MusicLibraryDialog.java:456-483`). All those operations must stay on the UI owner until a separately proven immutable contract exists.
- `MusicLibraryFilter.Loads` documents main-thread use and tracks only `started/version`; it is not a thread-safe cancellation primitive (`MusicLibraryFilter.java:34-42`).
- Row identity and contents still retain `MessageObject` references (`MusicLibraryFilter.java:44-76`). Moving `snapshot` wholesale off-thread would call `MessageObject` accessors and preference lookup there. A future worker boundary needs values captured on the existing owner thread, plus explicit account/list/query generations and immutable result rows/keys.

## Missing before integration

1. D02 Java oracle execution and exact fixtures for row identities, ordering, grouping, empty/null metadata, playlist category behavior, and downloaded state.
2. C04 device trace showing snapshot/project cost and end-to-end benefit. No optimization is justified from source inspection alone.
3. A single documented callback-thread contract for each `MusicLibraryController.load` branch, including the inline path.
4. Account/list generation ownership and stale completion tests across list switch, account switch/slot reuse, stop/restart/dismiss, and out-of-order query results. Existing library-instance checks do not replace dialog/query revisions.
5. Immutable capture rules for account/user, stable track identity, metadata, album, and downloaded state. Confirm which owner thread may read each value; do not dereference preferences or `MessageObject` from the worker.
6. A bounded executor policy separate from the storage `IO` queue, cancellation/coalescing behavior, exception handling, and UI-thread-only application. Keep DiffUtil, adapter and playback queue operations on the UI owner.
7. Differential and lifecycle receipts tied to an exact candidate, then bridge-inclusive measurements under the C01 protocol.

No source wiring or test changes were made for D04.
