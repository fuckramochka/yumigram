# F05 immutable snapshot source crosswalk

Read-only cross-check of `f05-projection-contract-audit.md`, `f04-row-projection-readiness.md`, and current DialogsActivity/DialogsAdapter/DialogsCell sources. No code or tests changed.

## Mutable inputs at the Java owner boundary

`DialogsAdapter.updateItemList()` reads the current route list via `DialogsActivity.getDialogsArray(currentAccount, dialogsType, folderId, dialogsListFrozen)` (`DialogsAdapter.java:~1781`). The route result can be a controller-owned mutable collection or a cached chooser/filter list. A safe snapshot must copy values on the UI owner thread before worker dispatch; copying only the list of `TLGen_Dialog` references does not freeze dialog objects.

Projection-relevant inputs observed in source:

- **Route and account:** `currentAccount`, `dialogsType`, `folderId`, selected tab/filter identity, initial chooser type and route-specific permissions/options. `getDialogsArray` can switch among default/unread, server-only, chooser arrays, custom-filter arrays, and request-peer lists (`DialogsActivity.java:11383+`).
- **Identity and row structure:** signed 64-bit `dialog.id`, concrete dialog subtype/peer, `isFolder`, folder ID, forum/monoforum/chat classification, and any synthetic/header marker. Request-peer routes can manufacture dialog objects for peers missing from `dialogs_dict`; these are not persisted dialog records.
- **Ordering/presentation:** regular pin state and rank; selected custom filter's pin map; `last_message_date`; draft date/content used by `DialogObject.getLastMessageOrDraftDate` and `DialogCell`; muted/read/archive filter predicates; `alwaysShow`/`neverShow` overrides.
- **Unread/topic state:** unread mark/counts and mention counts; chat forum/monoforum and permissions; whether topics have loaded; topic-derived forum unread counts. `MessagesController.isDialogUnreadForList` changes its calculation based on live `TopicsController` state (`MessagesController.java:1348+`).
- **Live cell-only state:** selection/action mode, current UI resources, and other view state are owned by `DialogsActivity`/`DialogCell`, not suitable for Rust output. `DialogCell` also reads drafts and account-scoped media/controller state while binding, so projection output must not pretend to be a complete cell snapshot.

The exact copied fields should be narrowed to F04's accepted pure row schema. The list above is an input inventory, not an instruction to copy Android objects or every field into Rust.

## Existing stale-work guards and their limits

- `setDialogsListFrozen(true)` shallow-copies the current array into `frozenDialogsList` and makes `getDialogsArray(..., frozen=true)` return that array (`DialogsActivity.java:11327-11344,11383-11386`). This is a UI interaction freeze, not an immutable value snapshot: dialog objects remain shared/mutable. Ordinary visible-row updates are skipped while frozen, except reorder handling (`DialogsActivity.java:11644-11646`).
- `DialogsAdapter.updateList()` serializes concurrent diffs with `isCalculatingDiff` and a boolean `updateListPending`. For larger lists it computes DiffUtil work on `Utilities.searchQueue`, then applies it on the UI thread. The completion only checks `isCalculatingDiff`; it does not compare account, route, filter, folder, source revision, or a projection generation (`DialogsAdapter.java:653-717`). `notifyDataSetChanged()` clears the in-flight flag and rebuilds the list (`:719-727`).
- These guards manage UI diff scheduling, not an account/session generation contract. No shared monotonic token was found in these owners that a Rust projection could use to reject results after account replacement, filter change, dialog mutation, topics load, or fragment close.

## Required snapshot envelope before wiring

Capture an immutable value snapshot and envelope on the owning UI thread:

1. Stable account/session epoch, not account slot alone.
2. Route kind and route parameters: `dialogsType`, `folderId`, selected filter ID/revision (or explicit filter snapshot), chooser restrictions, and whether the source was an ephemeral/synthetic route.
3. Monotonic request generation incremented on every projection-relevant source change and on owner close/replacement.
4. Bounded list of copied records with signed 64-bit source identity and the exact F04 fields required for row kind, order, display badges/pins, and click target.
5. Any external dependencies used by the chosen projection (e.g. draft date or topic-unread snapshot) copied as values with a revision/loaded marker; never access controller maps, filter objects, topic controllers, or Android objects from the worker.

Apply only on the UI thread when the full envelope still matches. Position is not identity; output IDs must map back to the original route records. Recompute/keep Java rows when the snapshot is invalid or a result is stale. A04/A07 must assign a single owner for epoch advancement and fallback before F05 can claim this behavior exists.

## Disposition

F05's proposed snapshot/generation fields are requirements, not existing Java guarantees. `frozenDialogsList` is shallow and UI-specific; DiffUtil's queue guard is not route/session invalidation. No candidate is integrated, and Java remains authoritative until F04 vectors, an owner-approved snapshot schema, and A07 selector/fallback evidence exist.
