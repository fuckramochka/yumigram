# F05/F09 — row identity from snapshot to click

Status: contract sketch only. The current Java adapter remains authoritative; no Rust adapter or device receipt exists.

## Identity path

`DialogsActivity.getDialogsArray(account, dialogsType, folderId, frozen)` supplies the ordered source array. `DialogsAdapter` wraps it with route-specific and synthetic rows, binds some dialog rows through `DialogCell` and chooser/request-peer rows through `ProfileSearchCell`, then routes clicks back through `DialogsActivity`.

The existing UI freeze is a shallow copy of the list, so its `TLGen_Dialog` objects can still mutate. Adapter `stableId` values are bookkeeping while RecyclerView stable IDs are disabled. Current diff comparison uses `viewType` plus `equals()`; `ItemInternal` has no `equals()` override, and content comparison only checks `viewType`. Therefore none of these mechanisms is a sufficient cross-request identity contract for an asynchronous Rust result.

## Proposed receipt identity tuple

For each projection request, capture on the UI owner thread:

`(accountSlot, sessionEpoch, routeKind, routeParams, sourceRevision, requestGeneration, filterRevision, sourceRows[])`

Each source row needs:

`(sourceDialogId:i64, sourceKind, subtype/peer, originalIndex, copied F04 values)`

Each projected row receipt needs:

`(requestGeneration, rowKind, sourceDialogId:i64 | syntheticKey, sectionKey?, rowOrdinal, enabled, clickTargetKind, clickTargetId:i64?)`

`syntheticKey` must be deterministic within the request and distinguish route-owned headers, hints, empty/archive rows, and community sections. A displayed position is never an identity. A synthetic row must not invent a persisted dialog ID. Click target data must refer to the original route owner and record, not a Rust-held callback or Android object.

## Apply and click guards

1. Increment `requestGeneration` for every source, route, filter, folder, topic-load, account/session, or fragment-lifecycle change that can affect projection.
2. Apply a result only on the UI thread and only when its complete envelope still matches the current account/session, route, source, filter and generation.
3. Bind each visible row with its receipt identity and preserve the exact Java click dispatch target. Before dispatch, resolve the target against the current route/source state; reject stale generations and fall back to a Java recompute when that owner cannot prove identity.
4. Keep visibility/enabled-state rules separate from identity. A row can retain the same source identity while its enabled state, content, pin presentation or click eligibility changes.

These are proposed requirements. The inspected Java code does not currently expose a shared session epoch or request generation for this purpose; it has a shallow `frozenDialogsList`, serialized diff work and an `updateListPending` flag. A04/A07 still need to assign epoch ownership, selector and fallback rules.

## F09 scenarios to bind to this tuple

- **F09-01/04:** route and filter replacement while a list request is pending; compare ordered row receipts and ensure stale results cannot replace current rows.
- **F09-02/03:** query changes and UTF-16 highlight output; preserve the source row ID while validating highlight spans separately.
- **F09-05:** account logout/login with slot reuse; require a changed session epoch even if `accountSlot` is reused.
- **F09-06/07:** row click after reorder, insert/remove, or list replacement; verify stable source/click target, not prior position.
- **F09-08:** close/reopen or owner replacement; reject old callbacks and results.

The existing `list-search-device-qa.md` receipt fields should record the exact candidate APK SHA, fixture/oracle hashes, old and new envelopes, per-row identities, click target, stale-result disposition, owner result and device/run identity. All F09 scenarios remain **NOT RUN** because no device, candidate APK or integrated F05 adapter is available.

## Closure evidence

Freeze a versioned Java oracle for every row kind and route family first. Then produce source-vs-candidate receipts for ordering, identity, enabled state and click routing, including archive/header/community/request-peer synthetic rows, equal sort keys, filter pin overrides, draft dates, topic-unread changes and account-slot reuse. A source-only tuple or isolated Rust unit result does not close F05/F09.
