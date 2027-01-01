# F01 source freshness audit

Scope: read-only source cross-check of `dialog-list-contract.md` at `optimization` / `c350160e9`. No tests or runtime checks were run.

## Contract details confirmed

- `DialogsActivity.getDialogsArray` has more route families than the current contract enumerates: default/unread-only, widget/import-history, add-users, forward, users/channels/groups-only, custom filters, block, bot-share, and request-peer. Their backing collections and selection predicates differ; the method is in `TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java:11383`.
- Request-peer selection explicitly adds temporary `TLGen_Dialog_dialog` rows for eligible users/chats absent from `dialogs_dict` (`DialogsActivity.java:11480+`). Add-users selection also mixes `DialogsHeader` marker objects with dialogs (`:11395+`). A backend input model must preserve route provenance and distinguish these temporary/header rows from persisted controller dialogs.
- `DialogsAdapter.ItemInternal` keeps adapter-instance `LongSparseIntArray` IDs for peer/dialog/contact rows and title-keyed header IDs, but `setHasStableIds(true)` is commented out (`DialogsAdapter.java:171,379-516`). These integers are internal diff bookkeeping, not RecyclerView stable-ID API or cross-session identifiers.
- Diff equivalence for regular dialogs checks view type, dialog ID, folder bit, forum-cell bit, and selected-filter pin appearance (`DialogsAdapter.java:520-532`). Content fields are outside this predicate; list refresh/binding behavior needs separate parity coverage.
- Drag reordering is route-dependent: custom filter lists swap `pinnedDialogs` ranks; other lists swap `pinnedNum`; both then swap the visible collection and update the list (`DialogsAdapter.java:1368-1387`).

## Source-level risk to freeze as Java behavior

`ItemInternal.compare`'s recent-me-URL branch currently compares `recentMeUrl.url` to itself (`DialogsAdapter.java:533-535`) rather than to `itemInternal.recentMeUrl.url`. For a non-null current URL, that expression is always true. Record this as an observed source behavior and decide its intended treatment before using diff-equivalence as a Rust oracle; this audit does not change the Java implementation or claim a user-visible failure.

## F01 status

The existing inventory covers the main list/controller contracts, but it does not enumerate all chooser route semantics or this recent-URL diff predicate. F01 remains source inventory only: route-scoped Java golden outputs, mutations/notifications, account replacement, and runtime UI/accessibility evidence are still absent.
