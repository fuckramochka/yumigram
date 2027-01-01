# D05 — music worker offload lifecycle QA

Status: D04 default-off source candidate and scoped synthetic host checks now exist; see [implementation receipt](d04-music-worker-implementation.md). C04 has no device trace. This plan does not establish that offload is needed or faster; runtime gate remains pending.

## Existing host coverage

- `Tools/player-tests/MusicLibraryFilterTest.java` and `run-library.sh`: pure filter/projection checks; runner requires Java 17 and parses `MusicLibraryDialog.java` but does not typecheck the Android app.
- `MusicLibraryOwnerTest.java`: stale account slot, logout/relogin and cleared registry ownership cases.
- `MusicLibraryDeliveryTest.java`: worker collection followed by UI delivery, logout before collection, and stale rejection after collection.
- `MusicLibraryFilter` / `MusicLibraryDialog`: `Loads` generation gate, debounce, snapshot and current callback lifecycle. D03 notes that `Loads` is not itself a thread-safe cancellation primitive.

The helpers cover policy decisions with queued executors, not actual executor thread identity, Android rotation, View retention, frame timing or device behavior. Confirm helper files are included in `run-library.sh` before treating them as run coverage.

## Required scenario matrix (after D04)

| Scenario | Controlled sequence | Required observation | Evidence |
|---|---|---|---|
| Main-thread callback | Deliver load callback on UI executor, enqueue snapshot/projection | No worker assumption leaks; all view/adapter writes remain main-thread | Host executor test + Android thread assertion |
| Background callback | Deliver callback from non-UI executor | Immutable capture follows documented owner; UI writes post to main | Host executor test + Android thread assertion |
| New list wins | Start A, then B; finish B then A | A cannot replace B or restore A's selected tab/group | Deterministic fake executor test |
| Stop/dismiss | Start work, stop/dismiss, then finish queued tasks | No row/UI mutation; task cannot retain or call dismissed dialog | Weak-reference/lifecycle host test and Android rotation/close smoke |
| Rapid query | Submit q1/q2/q3; complete projection out of order | Only newest query revision is applied | Deterministic executor test on synthetic fixture |
| Account change | Start A work, switch owner/account, finish A; load B | No cross-account rows, prefs, album metadata or callbacks | `MusicLibraryOwnerTest` extension + disposable-account device run |
| Rotation/reopen | Keep old work pending, recreate dialog, then complete old/new work | Only new instance's generation is accepted | Activity/dialog recreation instrumentation |
| Playlist/category switch | Pending Favorites then open named playlist / switch Artists | Stale result cannot change list identity, category or order | Filter test + delivery lifecycle test |
| Empty/large/duplicate/null | Exercise empty results, seeded corpus, duplicate IDs and null metadata | Stable Java row identity/order; bounded work and no crash | Host differential oracle; timing is reported separately |

For each async test, assert state both before and after draining worker and UI queues. Record generation, owner identity, query revision, callback executor, applied result and rejected result. Avoid sleeps: use deterministic queued executors/latches so completion order is controlled.

## Gate and receipts

1. D04 documents the chosen capture owner, immutable snapshot, executor, cancellation policy and main-thread apply boundary.
2. Extend host tests around those production helpers; run `bash Tools/player-tests/run-library.sh` with Java 17. Record exact command/output. Current environment previously reported no `java`, so passing status must be demonstrated in the environment that has the JDK.
3. Build the relevant Android test variant and run rotation/close/account-switch instrumentation on a disposable fixture account. Record APK SHA, device/API, account fixture IDs (synthetic labels only), and test output; never record real account data.
4. Compare output with Java oracle on empty, seeded, Unicode, duplicate, malformed and stale-generation inputs. A timing result is separate from correctness and must use C01's release-like protocol.

The linked implementation receipt records scoped Java host checks. C04 device trace, Android instrumentation, paired A/B and release-like build/smoke evidence remain outstanding.
