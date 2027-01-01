# F04 — Rust row projection readiness

**Status: not implemented.** The available source inventory does not yet define a complete, reproducible row-projection contract. A partial comparator port would be easy to write but would imply parity that the current evidence cannot support.

## Confirmed pure behavior

- `MessagesController.dialogComparator` (`TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java`, around line 1492) orders folder rows first, then pinned before unpinned, pinned rows by descending `pinnedNum`, and remaining rows by descending effective date. Equal pin ranks or dates return equality; Java does not add a tie-breaker.
- Effective date is obtained through `DialogObject.getLastMessageOrDraftDate(dialog, draft)` and requires the current draft associated with the dialog ID. It is not a function of the dialog record alone.
- Adapter `ItemInternal` (`DialogsAdapter.java`, around line 448) computes displayed pin state differently for custom filters from `filter.pinnedDialogs`; diff identity also considers view type, folder/forum/pin state. The comparator alone therefore does not define displayed row projection.

## Inputs that are still missing from an exact projection contract

- Snapshot rules and ownership for `MediaDataController` drafts, selected `DialogFilter`, filter `alwaysShow`/`neverShow` overrides and filter pin ordering.
- Complete unread semantics, including topic read state, forum counts, mono-forum mentions, read-hiding kept-open rows and asynchronous topic loading/re-sort.
- Row generation and order for archive, empty, headers, community/forum, hints, chooser-only synthetic peers and every `dialogsType` route.
- Mutation/event ordering for pin changes, folder moves, draft changes, read state, topic loading, account replacement and stale callbacks.
- Stable adapter ID rules across row-type transitions, localized headers and adapter recreation.

## Required oracle before a Rust candidate

1. Capture synthetic input snapshots from the existing Java methods without user data.
2. Record Java outputs for folder/pin/date ordering, ties, draft-vs-message dates, custom-filter pin override, unread/topic modes, community/forum rows, empty/archive/header insertion and chooser-generated rows.
3. Include signed 64-bit dialog IDs, encrypted/folder encodings, duplicate IDs, absent drafts/topics and stale account generations.
4. Compare row sequence, row type, stable identity, displayed pin/unread flags and click target IDs—not just comparator output.
5. Run the same vectors in Java and Rust; keep all UI construction, callbacks and Android state ownership in the existing adapter.

Relevant source inventory: `docs/rust-migration/dialog-list-contract.md`; source points above are current checkout observations only. No production code, Rust code or Java fixtures were changed for F04. No list trace exists, so no performance claim is made.
