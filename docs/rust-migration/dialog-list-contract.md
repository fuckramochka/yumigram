# F01 — dialog/list contract inventory

Scope: source inventory only, current checkout `optimization` at `c350160e9`. This records observed contracts; it is not yet a complete parity register or proof of behavior on device.

## Sources

- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java`
- `TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java`
- `TMessagesProj/src/main/java/org/telegram/ui/Adapters/DialogsAdapter.java`
- `TMessagesProj/src/main/java/org/telegram/ui/Cells/DialogCell.java`
- `TMessagesProj/src/main/java/org/telegram/messenger/DialogObject.java`
- `TMessagesProj/src/main/java/org/telegram/messenger/TopicsController.java`

## Observed contract

- **Identity:** `TLGen_Dialog.id` is the list-level key and is used for lookup/actions (`MessagesController.dialogs_dict`, adapter `findDialogPosition`, cell IDs). User dialogs use positive user IDs, chat/channel dialogs negative chat IDs, encrypted dialogs use the `0x4000...` encoding; folder IDs have their own encoding (`DialogObject`). Avoid narrowing signed 64-bit IDs or conflating folder rows with peers.
- **Stable adapter identity:** `DialogsAdapter.ItemInternal` assigns an integer stable ID from a persistent `LongSparseIntArray` keyed by dialog ID. Headers use title-keyed IDs. Dialog equality/diff also considers view type, folder status, forum status and pin state. It does not call `setHasStableIds(true)` (line ~171 is commented); stable IDs are nevertheless used internally by diff items. Confirm RecyclerView adapter semantics before reusing these IDs in a new backend.
- **Sources/routes:** `DialogsActivity.getDialogsArray(account,type,folder,frozen)` dispatches default folder lists to `MessagesController.getDialogs(folderId)`, default All+unread mode to `dialogsUnreadOnly`, custom filters (types 7/8) to `DialogFilter.dialogs` or `dialogsForward`, and other chooser routes to specialized arrays. Some chooser paths synthesize dialogs for peers not in `dialogs_dict`; these must not be confused with persisted dialog rows.
- **Ordering:** `MessagesController.dialogComparator` puts folder rows first, then pinned rows, pinned order by descending `pinnedNum`, then descending `DialogObject.getLastMessageOrDraftDate`. The date is `max(draft.date,last_message_date)` when draft date is at least the last-message date. Custom filter sorting uses `sortingDialogFilter.pinnedDialogs` then the same effective date. Equal timestamps compare as equal; source does not establish a deterministic tie-breaker.
- **Folders and pins:** folder membership is `dialog.folder_id`; regular pin is `dialog.pinned`/`pinnedNum`. Custom filters have independent `pinnedDialogs`; adapter computes pin appearance from the selected filter for types 7/8. Drag reordering updates the relevant pin positions and swaps the visible dialogs (`DialogsAdapter.moveDialogs`). Archive is folder 1 and has special UI behavior in `DialogsActivity`.
- **Unread:** `MessagesController` maintains `dialogsUnreadOnly` for All chats unread-only mode. A list-unread dialog means `unread_mark`, or applicable unread/mention counts; forum dialogs account for topic counts after topics load, with a fallback to dialog counters before load; mono-forum mention handling differs. Open unread dialogs can be retained in read-hiding lists via a kept-open set until release. Filter flags include exclude-muted, exclude-read, exclude-archived; filters also support `alwaysShow` and `neverShow` overrides.
- **Topics/forums:** topic read state and forum unread totals are supplied by `TopicsController` and used in dialog list unread decisions; the list is reordered/reloaded after topic state becomes available. Topic identity is not equivalent to the parent dialog ID; topic routes are separately handled by `TopicsFragment`.
- **Display:** adapter builds view items from dialog arrays, adds headers/empty/archive/community/forum rows, and binds each dialog via `DialogCell.setDialog(dialog,type,folderId)`. UI geometry/interaction remains owned by Android views.

## Gaps / follow-up evidence needed

- Enumerate every reachable filter predicate and dialog comparator call site, including server-provided filter pin ordering and all tie cases.
- Map `MessagesStorage` persistence/load/update behavior for folder membership, pin state, draft date and topic unread values; this file only covers UI/controller-facing semantics.
- Identify all mutation callbacks and notification ordering for pin/unpin, folder move, mark-read, draft edit/delete, topic load and account switch.
- Build synthetic golden fixtures for user/basic group/channel/encrypted/folder/community/monoforum/topic cases and compare current Java outputs before any Rust projection implementation.
- Confirm adapter stable-ID behavior under account replacement, row type transitions and header localization. Current IDs are adapter instance-local integers, not a cross-session API.
- Runtime UI, accessibility, RTL and visual parity remain unverified by this source inventory.
