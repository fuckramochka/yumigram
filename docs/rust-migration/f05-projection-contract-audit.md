# F05 — list projection integration audit

**Status: blocked / not integrated.** Backlog F05 depends on F04 and A07. The current F04 report says there is no complete reproducible row-projection contract, and A07 is still an ADR with no verified selector/fallback implementation. There is therefore no owner-approved Rust projection adapter to wire.

## Existing Java boundary

- `DialogsAdapter` owns `itemInternals` and `oldItems`, obtains the live route array from `DialogsActivity.getDialogsArray(...)`, and builds non-dialog rows around it. The adapter still decides view types, binds `DialogCell`, and handles empty/archive/community/header and chooser-only entries. A Rust result cannot replace the adapter or construct Android views.
- `ItemInternal` carries row-specific identity and comparison data. For dialog rows the source includes the `TLGen_Dialog` plus view type; compare/diff behavior also observes row type, folder/forum state and pin appearance. Adapter IDs are integer mappings maintained in the adapter, while RecyclerView stable-ID mode is commented out. Do not substitute a backend index or narrowed/truncated dialog ID for click identity.
- `DialogsActivity` routes clicks and selection actions through the bound `DialogCell` and its `getDialogId()`. A projected row must preserve the original signed 64-bit target ID and route semantics, including synthetic chooser peers and folder rows; position alone is unsafe after an update.
- Projection inputs are mutable controller/filter/topic state, not only a dialog vector. Draft dates, selected filter pins and overrides, unread/topic state, archive state, and account generation can change while asynchronous work is outstanding. A snapshot needs explicit ownership and generation; apply only a result matching the current adapter/account/route generation.

## Required contract before wiring

1. F04 freezes the pure input/output schema and produces Java golden vectors covering row sequence, row kind, stable identity, displayed pin/unread flags, and click target IDs. Include folder/pin/date ties, draft dates, custom filter pins and overrides, topic/forum unread modes, empty/archive/header/community rows, chooser routes, duplicate or absent records, and 64-bit IDs.
2. The adapter captures an immutable bounded snapshot on its owner thread. No Rust worker reads controller maps, Android objects, mutable filters, or SQLite. Snapshot metadata includes account, route/filter, folder, and monotonically changing generation.
3. Adapter retains responsibility for synthetic/UI-only rows, `DialogCell` binding, callbacks, selection, and fallback. Rust output maps back to stable source identities; it never returns UI positions as identity.
4. On response, discard stale generation/account/route results and results after close/replacement. Preserve the current Java list immediately when the optional backend is absent, disabled, errors, panics, or returns invalid/oversized output. No partial application.
5. A07 defines and verifies the default-legacy backend selector, per-backend flag, safe failure path, and generation behavior before adapter wiring. Then compare Java and Rust outputs on the same immutable vectors and add adapter-level tests for click identity, rapid updates, close, account/filter switch, and fallback.
6. End-to-end device QA in F09 must cover typing/cancel, owner changes, bounded memory, and actual list interactions on an exact APK. Performance must include snapshot conversion, JNI, diff/application and whole UI cost before enabling the Rust path.

## Disposition

No adapter wiring or source change is justified yet. Keep Java authoritative and default. F05 can reopen when F04 has parity vectors and schema, A07 has a verified selector/fallback, and a bounded owner-approved snapshot API is specified. Passing isolated Rust candidate tests would not establish the stale-result, click-identity, or Android fallback guarantees required by F05.
