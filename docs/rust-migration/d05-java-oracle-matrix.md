# D05 — Java oracle and lifecycle matrix

**Status: PARTIAL / NOT RUN.** The D05 backlog acceptance is “rotate/close/account switch/rapid queries, legacy stable; no leaked View.” This matrix distinguishes existing host test code from that integrated lifecycle requirement. The Java runner is blocked here because `java` is unavailable; D04 is not wired and there is no Android receipt.

| Case | Current source coverage | D05 gap / receipt needed |
|---|---|---|
| Projection baseline | Modified `MusicLibraryFilterTest` checks categories, album grouping/search, downloads and row-content equality. | Run D02 on JDK 17, preserve stdout/exit, freeze expected ordered identities and group counts. This is host helper coverage, not rendered UI parity. |
| Unicode/null/empty/duplicates | Host test includes Unicode case-insensitive match, null metadata, empty groups and duplicate source entries. | Run oracle; add missing supplementary/locale-sensitive fixtures only if Java source contract requires them. Tie each expected output to fixture hash. |
| Sort stability | Test creates equal-key entries but calls `snapshot(..., ALL)`, where artist sorting is disabled; the assertion therefore checks source order, not stable sorted ties. | Correct the fixture to use ARTISTS (and a distinct source order); execute it before claiming tie-sort coverage. |
| Rapid query/list generation | `Loads` helper tests rapid tab tokens, stop/restart and stale token rejection; one latest query is projected synchronously. | Deterministic delayed callbacks must deliver old list/query work after new work and prove no row, selection, loading, or empty-state overwrite in the actual dialog path. |
| Rotation/reopen/close | Helper test calls `stop()`, `start()` and a new token. | Android instrumentation must rotate, dismiss/close, reopen, then drain held work. Capture callback thread, stale apply rejection, view lifecycle and weak-reference/retention evidence. |
| Account switch/slot reuse | No account switch appears in the modified filter test. D03 documents controller `isCurrent(library)` checks on its async collection/delivery branch. | Switch account while a completion is pending; test cache-inline and IO→UI branches, slot reuse and old dialog closure against the exact candidate APK. Preserve owner/account identity in receipts. |
| Worker rejection/failure/fallback | No executor, worker failure or fallback case in the modified Java test; D03/D04 describe these as future contracts. | Once D04 exists, inject reject/throw/delay and verify legacy rendering remains stable, no permanent spinner, and no leaked dialog. Record request/result generations and callback thread. |
| View retention | No weak reference or retained-view assertion in the modified Java test. | Instrument queued work across stop/dismiss and assert the dialog/view can be collected after delivery is drained; record lifecycle receipt. |
| Legacy behavior | The test calls the Java projection helper only. It does not run a before/after packaged comparison. | Preserve current Java path and compare unchanged UI/data behavior on an exact APK pair before any offload; include playback actions and accessibility receipts from the owning gates. |

## Execution order

1. Provision JDK 17 and run `bash Tools/player-tests/run-library.sh`; this includes the host projection oracle and dialog parser, not an Android build. Save complete output and exit code.
2. Fix the ALL-versus-ARTISTS tie fixture, then rerun and freeze D02 outputs/hash.
3. Only after D04 specifies immutable input, owner/request generations, callback executor and failure behavior, add deterministic queued-callback tests for list/query/account/lifecycle races.
4. Run Android rotation, close/reopen, account-switch, worker-failure and weak-reference scenarios with a disposable account and exact APK identity. Keep source-only/helper passes separate from device receipts.

No tests, builds or device runs were performed for this matrix.
