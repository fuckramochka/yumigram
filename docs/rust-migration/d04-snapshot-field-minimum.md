# D04 — minimum immutable worker snapshot

**Status: PROPOSAL ONLY / NOT APPROVED / NOT WIRED.** This field list is derived from the D03/D04/D07 source crosswalks. It does not establish Java parity, a measured bottleneck, or a safe production boundary.

## Capture ownership

Capture the request on the established Android owner thread after `MusicLibraryDialog` accepts the controller callback with its current `Loads` token. The cache-only controller branch can call back inline; storage/favorites branches deliver through IO then the UI queue. Normalize both branches to the same capture thread before reading mutable UI, `MessageObject`, or preference state.

Capture is a value-copy step. The worker input must not retain `MessageObject`, `MusicLibraryController`, `MusicLibraryDialog`, `UserConfig`, `SharedPreferences`, `Context`, `View`, adapter, storage, or a callback into those owners.

## Request envelope

| Field | Capture/validation rule |
|---|---|
| `schemaVersion` | Fixed candidate contract version; reject unknown versions before processing. |
| `accountSlot` | Copy the integer account slot from the owning controller. Do not substitute user ID for slot identity. |
| `userId` | Copy the current user ID for the slot at capture. |
| `controllerGeneration` | Owner-issued monotonic instance/session token, if the Java owner can provide one. A controller object identity or `isCurrent` check is not a lifecycle generation. If no token exists, the worker slice stays deferred until the owner contract is defined. |
| `loadGeneration` | Copy the accepted `MusicLibraryFilter.Loads` token. It fences list replacement and stop/restart only. |
| `filterGeneration` | New monotonic request ID incremented for every debounced query or group/category projection request. `Loads` does not fence newer filter requests. |
| `category`, `group`, `query` | Copy the exact accepted projection arguments; preserve Java null/empty semantics and ordering. `MusicLibraryDialog.filter()` supplies `search.getText().toString()`, so the accepted query is non-null (including the empty string); group may be null for the top-level grouped view. Do not read the EditText or dialog fields on the worker. |
| `entries[]` | Preserve source order and duplicate references. Each entry contains only copied values below. Bound count/bytes before dispatch. |

Each `entries[]` value needs:

| Field | Why it crosses the boundary |
|---|---|
| `sourceIndex` | Preserves stable source ordering and distinguishes duplicate refs. |
| `dialogId`, `messageId` | Reconstructs Java click identity together with `accountSlot`; do not deduplicate by message ID alone. |
| `title`, `author` | Store the post-snapshot Java values used by projection: `Objects.toString(sourceValue, "")`. Thus source null and source empty both become `""` in this worker snapshot; retain their raw distinction only in the D03 input fixture, not in this field. |
| `album` | For `ALBUMS`, capture `Objects.toString(albumAccessor(song), "")` on the owner thread; for every other category store `""` without calling the album accessor. Worker must not read `lib.prefs`. |
| `mediaExists` | Capture the value immediately before each projection request, not once for the lifetime of the loaded-song snapshot: `MusicLibraryDialog.filter()` passes `song -> song.mediaExists` into `project()` each time. The worker must consume this fresh copied value and never dereference a mutable `MessageObject`. If the adapter reuses an older value, invalidate/rebuild that request before applying it. |
| `sourceFlags` | Only primitive flags proven relevant to a requested category/group. Add a field only when the Java oracle specifies its meaning. |

Avoid copying payload bytes, audio, file handles, storage references, or playback objects. This proposal is for bounded metadata projection only.

## Result envelope

The result echoes `schemaVersion`, `accountSlot`, `userId`, `controllerGeneration`, `loadGeneration`, and `filterGeneration` unchanged. It returns ordered row values and source identities sufficient to reconstruct Java rows on the UI owner. It must not return native-owned pointers, references into freed buffers, Android objects, or worker callbacks.

For song rows, carry the source identity tuple `(accountSlot, dialogId, messageId)` and the display/category values required by the current row. For group rows, carry the exact group key used by Java plus ordered child/source identities. Preserve null/empty distinctions, row kind, enabled state, and click target semantics. Canonical result encoding and equality remain subject to D02/D05 Java oracle definition.

## Main-thread acceptance before mutation

Before changing `indexedSongs`, `visibleRows`, loading/empty/count labels, or adapter state, the UI owner must recheck, in order:

1. The dialog is still started and its owning account/controller remains current.
2. `accountSlot`, `userId`, and `controllerGeneration` still match the owner.
3. `loadGeneration` still matches the active `Loads` token.
4. `filterGeneration` is still the latest submitted projection request.
5. The returned schema/status is supported and all bounds/row identities are valid.

Reject a stale or malformed result without applying partial rows. Only the UI owner performs `DiffUtil`, adapter dispatch, label changes, click binding, or playback queue actions. Cancellation/coalescing can save work but cannot replace these acceptance checks.

## Gates still open

- Current source has no shared account-lifecycle generation contract; request-local counters cannot stand in for it.
- D02 Java oracle is unrun, and the Java/Rust shared output corpus is absent. D05 lifecycle and canonical-output receipts are also missing.
- Controller callback delivery is branch-dependent; one explicit capture/delivery thread contract is not in place.
- C04 has no device trace showing snapshot/projection is a material hot path. No worker implementation or wiring is justified by this proposal alone.
- Bounds, worker queue, error mapping, cancellation, fallback, ABI, and candidate identity must be fixed before an adapter can be reviewed.

No source code or tests were changed for this proposal.
