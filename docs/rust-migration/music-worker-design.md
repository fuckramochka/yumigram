# D03 — Music library worker snapshot plan

Status: design only, derived from current source. No thread behavior or performance result is claimed. D04 is gated on resolving D02's Java oracle and obtaining a real baseline trace for C04; do not move projection to Rust as part of D03.

## Current path

- `MusicLibraryDialog.onStart()` starts `loads` and calls `load(list)`; `onStop()` invalidates the load token and removes the debounced filter callback (`TMessagesProj/src/main/java/org/telegram/ui/music/MusicLibraryDialog.java`).
- `load(name)` clears the current projection, obtains a `Loads.next()` token, and calls `MusicLibraryController.load`. A callback accepted by `loads.accepts(sequence)` snapshots `MessageObject` title/author/album metadata, then calls `filter()`.
- Search input debounces `filterRunnable` by 110 ms on the view. `filter()` reads `search`, `category`, `group`, and `mediaExists`, projects rows, mutates `visibleRows`, calculates `DiffUtil`, and updates the adapter. These are UI-owned objects/operations.
- `MusicLibraryController.load` reads ordered references and cache, may batch a storage lookup, constructs `MessageObject`s, resolves media paths and assembles ordered results. Some branches use its `IO` executor and deliver via `AndroidUtilities.runOnUIThread`; other branches call back inline. Do not assume callback thread uniformity without tracing all branches.
- `MusicLibraryFilter.snapshot/project` are pure-looking helpers, but their inputs include `MessageObject` and `downloaded` invokes `song.mediaExists`; this is not an immutable snapshot contract yet.

## Candidate ownership protocol for a later Java offload

1. UI thread captures an immutable request value: account identity/generation, dialog load token, monotonically increasing filter request ID, category, group, raw query, and a bounded list of already-resolved immutable metadata entries. Capture `mediaExists` as a boolean per entry on the UI/owner thread; worker must not dereference `MessageObject`, `View`, `Context`, prefs, storage, or controller.
2. A single owned executor performs only metadata string normalization, search/category/group/download filtering, ordering/group-count projection and immutable row-key generation. Keep exact Java semantics from D02 oracle (including Java `String`/UTF-16 behavior where relevant); do not move `DiffUtil` or adapter mutation to the worker.
3. Worker returns an immutable result carrying the original `(accountGeneration, loadToken, requestId)`. UI accepts only if the dialog is started, account generation and load token still match, and this request ID is the latest. Reject stale results before touching `visibleRows` or adapter.
4. UI thread alone computes `DiffUtil`, swaps `visibleRows`, changes loading/empty labels and notifies adapter. Stop/dismiss cancels pending work where possible and always invalidates generation; cancellation is an optimization, token validation is the safety rule.
5. Bound input and output sizes and query length only if the existing behavior contract permits it; otherwise keep exact current limits/behavior. Avoid per-keystroke unbounded queues: coalesce/cancel prior filter requests, keeping only the latest pending request.

This is a candidate boundary, not an approved implementation. Account generation may need to be supplied by the existing dialog/controller owner; inventing a parallel account/session owner is out of scope.

## Required lifecycle/thread tests before D04

- Oracle parity: exact visible song identities and group rows for every D02 fixture, including duplicate references, empty metadata, playlist/category behavior, equal sort keys and malformed/null values.
- Latest query wins: delay request N, submit N+1, deliver N last; N must not replace rows or clear N+1's loading state.
- Load replacement: switch All/Recent/Favorites/playlist while an older load is pending; stale load cannot publish its snapshot.
- Stop/restart/dismiss: deliver callbacks after `onStop`, after dismiss, and after restart with reused dialog; stopped generation is rejected and new generation accepts only its own work.
- Account switch: switch account while load and filter work are pending; no cross-account rows may render. Test account slot reuse if existing owner exposes generation.
- Main-thread assertions: snapshot capture and every `MessageObject`/View/adapter access happen on the documented owner thread; pure worker receives only immutable values.
- Queue/lifecycle: rapid typing coalesces pending tasks; executor shuts down or releases work on dialog stop according to chosen owner; no retained Activity/View after dismiss.
- Failure path: worker exception or rejected task leaves legacy projection available and produces the same empty/error UI behavior; no silent permanent spinner.
- Measure end-to-end latency and allocations on seeded C03 data using C01 protocol; include queue wait, snapshot conversion, projection, result conversion and UI diff separately.

## Open evidence

- D02's new Java fixtures have not been executed in the current environment because Java is unavailable.
- C04 has no capture yet: `adb devices -l` reported no connected device.
- Existing controller callback branches and account-owner generation need a focused trace before implementation. No claim is made that projection itself is the bottleneck; C01/C04 evidence is required.
