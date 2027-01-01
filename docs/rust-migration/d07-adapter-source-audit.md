# D07 — adapter boundary against the current music dialog

Status: source crosswalk only. No adapter or JNI wiring is present, and no tests or device checks were run.

## Source path observed

- `MusicLibraryDialog.load()` owns the dialog load token (`MusicLibraryFilter.Loads`), resets category/list state, then calls `MusicLibraryController.load()`. The callback checks `loads.accepts(sequence)` before taking the current result, building `indexedSongs`, and filtering (`MusicLibraryDialog.java:428-451`). `Loads.stop()` invalidates the token on `onStop`; `start()` marks it live again (`MusicLibraryFilter.java:34-41`).
- `MusicLibraryController.load()` resolves ordered refs, cached or storage-backed `MessageObject`s, local favorites, and `mediaExists`. It first checks whether this controller instance still owns the account (`isCurrent`). Disk-backed branches route through `MusicLibraryDelivery`; that helper checks `active` before work and again on the UI executor before delivery. Some all-cached branches call the callback inline, so the current callback thread is branch-dependent (`MusicLibraryController.java:205-307`, `MusicLibraryDelivery.java:10-20`).
- The existing owner condition compares the controller's captured `user` with the currently configured user and requires the captured controller instance to still be registered (`MusicLibraryOwner.java:7-10`). This rejects replacement-account work, but it is not a monotonic account-generation token exposed for a future Rust request tuple.
- Search input currently debounces `filter()` by 110 ms on the dialog view. `filter()` reads `indexedSongs`, category, group, current query and each `MessageObject.mediaExists`, mutates `visibleRows`, computes and dispatches `DiffUtil`, and updates loading/empty/count/action UI (`MusicLibraryDialog.java:168-176,456-489`). All of that remains UI-owned.
- `MusicLibraryController.snapshot` inputs are not yet an owned immutable candidate buffer: they retain `MessageObject` references in `MusicLibraryFilter.Entry.song`, while metadata is captured in strings. The downloads predicate dereferences `song.mediaExists` during projection. `album()` reads preferences as part of snapshot creation (`MusicLibraryDialog.java:445-454`, `MusicLibraryFilter.java:43-92`).

## Adapter requirements derived from source

1. Capture a bounded request on the established UI/owner thread. Copy account slot and owner identity, dialog load token, a separate monotonically increasing filter request ID, category/group/query, stable source identity `(account, dialogId, message id)`, metadata strings, and `mediaExists` into owned values. Do not pass `MessageObject`, preferences, storage, controller, Activity, View, or adapter references across the boundary.
2. Preserve current owner checks and add result fencing at delivery: dialog still started, captured controller/user owner still current, load token matches, and filter request ID is still the newest. The existing `Loads` token changes on list load/stop, not on each debounced query, so it cannot by itself reject an older asynchronous filter result after a newer query.
3. Snapshot all fields whose getters or prefs access can observe mutation before worker dispatch. Return row keys and group data sufficient to reconstruct rows without dereferencing Rust-owned memory or worker-held Android objects. Keep duplicate source refs and Java ordering exactly as the oracle defines.
4. On the UI thread only, reject stale results before changing `indexedSongs`, `visibleRows`, empty/loading labels, or adapter state; then perform `DiffUtil` and preserve row click identity. The song identity currently compares account + message ID + dialog ID; group identity compares group name.
5. Keep list loading/storage resolution and playback queue actions in Android owners. Candidate work is limited to pure metadata projection. Load callback branches are not uniformly asynchronous, so any new scheduling must state which executor owns capture and delivery and must not assume the callback always arrives on UI or IO.
6. Cancellation/coalescing may reduce wasted work, but request tokens remain the safety condition. On stop/dismiss/account replacement or worker failure, preserve the legacy projection and existing loading/empty behavior.

## Unproven gates

- D02 Java oracle has not run; exact UTF-16/case folding, sorting, duplicate, grouping, metadata and `mediaExists` parity is unverified.
- D05 lifecycle/latest-request-wins and account-switch behavior is not exercised against an integrated adapter.
- A07 selector and B05 handshake are not implemented; A06 ABI is still a proposal.
- C04 baseline and C01 end-to-end comparison are missing. No evidence establishes that projection dominates snapshot conversion, queue wait, result conversion, or UI diff cost.

This audit does not approve a Rust adapter or establish a performance gain.
