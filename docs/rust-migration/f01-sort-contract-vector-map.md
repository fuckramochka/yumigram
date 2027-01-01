# F01 sort and row-vector map

Status: **source map only**. These cases define the minimum Java-first vectors needed before claiming row-projection parity. This file contains no generated expected rows and does not mark any vector as run.

## Source boundaries

- `DialogsActivity.getDialogsArray(account,type,folder,frozen)` selects the input family. The frozen branch returns `frozenDialogsList`; default All/unread uses `dialogsUnreadOnly`, ordinary default uses `getDialogs(folderId)`, widget/import-history uses server-only, and chooser routes use separate arrays. Custom filter types 7/8 choose filter dialogs or forward dialogs.
- `MessagesController.dialogComparator` orders folder rows ahead of normal dialogs, pinned ahead of unpinned, pinned rows by descending `pinnedNum`, and otherwise by effective message/draft date. Equal comparator keys return zero; there is no dialog-ID tie-breaker. Freeze the input order in a vector and assert stable preservation for equal keys instead of inventing a canonical order.
- `DialogsAdapter.updateItemList()` adds route/context rows around the input: reply/forward source rows, chatlist hints, request-peer requirements, add-user headers, online contacts, hints, community sections, empty/loading/footer rows, and hidden-undo removal.

## Java-first vector set

| Vector | Input variation | Projection/order invariants to capture |
| --- | --- | --- |
| SORT-01 folder and pin precedence | Folder row, two pinned peers, one unpinned peer; dates conflict with pin state | Folder first; pinned before unpinned; source comparator result retained. |
| SORT-02 pin rank | Two pinned peers with distinct `pinnedNum` and opposite dates | Descending pin rank wins over effective date. |
| SORT-03 equal pinned rank | Two pinned peers with equal `pinnedNum` and distinct IDs | Comparator tie; output preserves frozen Java input order. Do not use ID as an assumed tie-breaker. |
| SORT-04 effective date | Unpinned dialogs where one draft is newer than its last-message date, plus a later message on another dialog | Order follows `max(draft.date,last_message_date)` descending. Include equal effective dates to capture tie preservation. |
| SORT-05 regular vs filter pin | Same dialogs with `dialog.pinned` and selected filter `pinnedDialogs` disagreeing | Types 7/8 use selected filter pin state; default routes use dialog pin state. Capture both row pin flags and ordering inputs. |
| SORT-06 custom-filter overrides | Excluded-muted/read/archived flags plus `alwaysShow` and `neverShow` overlaps | Record inclusion/exclusion per exact input; freeze the filter configuration and pin map. |
| SORT-07 folder/unread | All-chats unread-only list containing only archive folder versus one real unread peer | Capture the folder-only `unreadOnlyEmpty` tail behavior separately from normal empty list behavior. |
| SORT-08 topic unread transition | Forum dialog before and after topics load; unread mention/count combinations including mono-forum | Capture pre-load and post-load arrays separately; topic identity stays distinct from parent dialog ID. |
| SORT-09 community grouping | Community peers in multiple sections, with one section empty and mixed peer input order | Non-empty section order is “chats you are in”, “can view”, “can join/request”, “other/hidden”; preserve controller order within section. |
| ROW-01 add-users headers | Channels/groups/add-user arrays with allow flags toggled and empty groups | Header only appears for a non-empty enabled section; capture header type and row sequence. |
| ROW-02 synthetic reply source | Reply target present in source list, then absent | Adapter inserts gray-section/source/gray-section; absent source becomes a synthetic dialog with requested ID. |
| ROW-03 synthetic forward source | Forward original channel present, then absent | Same three-row surround; absent channel uses a synthetic dialog carrying the original channel ID. |
| ROW-04 online contacts | Small completed default All list with self/existing contacts mixed in | Remove self and peers already in dialog dictionary; capture dialog rows, shadow/header, filtered contacts and trailing spacer. |
| ROW-05 load and empty tails | Non-terminal nonempty list, terminal empty list, request-peer empty list, unread-only folder-only list | Distinguish flicker + last-empty, empty, required-empty and last-empty outcomes. |
| ROW-06 hint and import routes | Hints enabled; import-history groups/users route | Capture recently-viewed/hint/divider rows and each import header/text combination. |

## Per-vector receipt fields

Each future run should pin source commit and dirty-tree hashes, route tuple `(account, dialogsType, folderId, filterId, frozen)`, input array order, dialog ID and kind, folder/pin/pinnedNum/message/draft dates, relevant filter flags and topic state, expected row sequence `(viewType, sourceDialogId, rowPayloadKey, displayedPinned, enabled/clickTarget)`, and Java/Rust command plus exit status. Keep adapter-local integer IDs out of cross-run equality: they are allocated locally and are not a portable identity. Keep fixture source identity distinct from dialog/peer identity.

## Known limits

- These vector descriptions are proposals from source inspection. No golden output was generated and no Java or Rust differential was run.
- `DialogsAdapter` includes more route-specific and transient row families than the sort comparator alone. Do not claim full F01 parity from SORT-01..08 without ROW-01..06 and caller/click checks.
- Equal comparator keys are not source-canonical. Only a fixed-input Java-first differential can establish what a specific source revision emitted.
