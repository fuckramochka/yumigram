# G03 source-to-model audit

Status: source comparison only. The Python model is a deterministic regression sketch, not a differential or Android lifecycle test.

## Mapping

| Model behavior | Android source behavior | Model limit |
| --- | --- | --- |
| Open sets operation, offset, and remaining bytes | `FileStreamLoadOperation.open()` validates `DataSpec.position`, derives the account/document from URI data, starts `FileLoader.loadStreamFile`, and bounds `bytesRemaining` by requested length (`FileStreamLoadOperation.java:91-145`) | Model has no URI/account/document, requested-length bound, FileLoader ownership, descriptor open/seek, or completed-local-file branch. |
| Available bytes advance offset and reduce remaining | `read()` queries the current operation for a contiguous downloaded range, opens/switches `RandomAccessFile`, reads that range, and updates byte counters (`:169-255`) | Model's single `available` counter is not range/offset based and cannot model gaps, file contents, short reads, rename, or descriptor replacement. |
| No available bytes enters WAITING; notify wakes | Source installs a one-shot `CountDownLatch` before querying availability, rechecks after a replacement, awaits at most one second, and clears only its own latch (`:169-204`, `:278-285`, `:335-340`) | `notify_data(operation)` accepts an operation ID for event labeling, but does not filter on it. `newDataAvailable()` has no operation parameter; a late callback racing listener removal may wake the current latch. The model represents this extra wake, but not the source loop's subsequent range recheck. |
| Replace operation | Source asks `FileLoader` for a replacement at the current offset, detaches old listener and swaps under `fileLock`, then rechecks range on the replacement (`:181-201`) | Model swaps integer IDs only; no listener detach, lock, replacement failure, range recheck, or concurrent close race. |
| Finished-file-missing eventually fails | Source begins a 5-second deadline only while the current operation is finished and no readable file is available, resets it while active, and throws `IOException` at expiry (`:260-278`) | Model tracks a caller-provided clock but doesn't represent whether a real temp/final path exists or whether operation state changes between polls. |
| Close prevents future reads/wakes waiter | Source marks `opened=false` while synchronized, wakes waiter, removes the listener, closes the descriptor, clears URI/current file, and unregisters by `(document.id, this)` (`:308-326`) | Model only changes state and clears an integer operation; no lock, descriptor, listener, registration, or callback race. |
| Player error generation ownership | `VideoPlayer.onPlayerError` captures player + generation, posts recovery to UI thread, and rechecks ownership before recovery/delegate calls (`VideoPlayer.java:1840-1880`) | Model tests an ID/generation predicate only; it doesn't model UI dispatch, release/prepare lifecycle, texture ownership, retry, or codec callbacks. |

## What can be claimed

The recorded Python fixtures cover selected simulator transitions. They do not prove matching behavior in `FileStreamLoadOperation`, `FileLoader`, Media3, or a device build. Source callbacks do not carry operation identity into `newDataAvailable()`, so a late callback may cause an extra wake. Safety depends on the source loop re-reading the current operation and checking `opened` under the existing lock boundaries, not on callback-origin filtering.

The Android implementation also has real I/O and lifecycle behavior absent from the model: requested-length semantics, account-scoped FileLoader lookup, file rename/final-path handoff, descriptor ownership, interruption propagation, transfer-listener notifications, and failure handling. A model pass therefore supports only a design checklist; it cannot establish byte parity, thread safety, or media playback behavior.

## Required next evidence

1. Freeze an explicit event/expected-result corpus from the Java owner for open bounds, requested length, range gaps, replacement, completion/rename, close during wait, interruption, and failure.
2. Differentially compare a Rust candidate against that corpus before proposing any bridge. Keep the existing Android/FileLoader and Media3 lifecycle owners authoritative.
3. Add candidate-bound Android lifecycle receipts for exact APK/device identity, including close/release races, slow/failed download, final-path publication, and stale player errors.
4. Measure bridge-inclusive latency and memory only after byte and lifecycle parity; no runtime result is established by this source audit.
