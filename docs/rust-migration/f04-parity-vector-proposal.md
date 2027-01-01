# F04 — Java/Rust parity vector proposal

Use synthetic immutable snapshots and record the Java result before comparing a Rust projection. Every vector should assert ordered rows with `(position, kind, source key, dialog ID, view type, enabled, click target, displayed pinned/forum flags)`. Keep `null` click targets explicit. This is a proposal only: no fixture or test was created.

| Vector | Input variation | Assertions |
|---|---|---|
| V01 comparator basics | Folder, pinned/unpinned, differing pin ranks and dates | Folder first; pinned rank descending; effective date descending; original IDs retained. |
| V02 comparator ties | Equal pin ranks and equal effective dates, with two input permutations | Comparator returns ties; capture actual Java stable-sort output for each input order. Do not invent an ID tie-breaker. |
| V03 draft date | Message date older/newer than associated draft, absent draft, equal result | Java output order and the draft key used for each dialog. |
| V04 custom filter pin | Same dialog records under types 7 and 8 with filter pin map differing from `dialog.pinned` | Row order, displayed pin bit, filter identity; do not conflate comparator pin with filter display pin. |
| V05 synthetic reply/forward target | Target present versus absent in source array | Gray section positions, synthetic target row, target dialog ID, route and click destination. |
| V06 headers and mode | `dialogsType` add-users, import-history, forward, default, collapsed and transition | Exact sequence of header/dialog rows and row view type; preserve base array order. |
| V07 community sections | Peers in all four sections, then remove one section and use forward route | Fixed section ordering, omitted empty headers, peer IDs and selected route binding. |
| V08 empty/archive/loading | Empty archive, empty normal folder, loading empty, unread-only archive-only list, nonempty loading list | Exact empty/archive/flicker/shadow/header/last-empty sequence and enabled bits. |
| V09 hints/contacts | Recent hints on/off; online contacts on/off; 10 versus 11 dialogs | Recently-viewed rows, contacts/header rows, new-chat hint threshold, dialog sequence. |
| V10 requirements and history | Request-peer types, import-history groups/users, forward-as-stories enabled/disabled | Requirements/text/stories row positions and their disabled/enabled states. |
| V11 filtered hidden row | Hidden-by-undo ID among visible dialogs; replace/remove it | Removed row position, surrounding order and remaining click IDs. |
| V12 route binding | Same user/chat identity in ordinary, add-users and bot-request modes; migrated chat target | DialogCell versus ProfileSearchCell kind, resolved peer and click target. |
| V13 identity across recompute | Recreate identical inputs, reorder rows, change dialog to folder/forum type, change localized header | Separate `stableId`, diff-item identity and content assertions; characterize Java behavior without treating `getItemId()` as enabled RecyclerView stable IDs. |
| V14 disabled row matrix | One representative of each excluded type plus dialog/user/community rows | `isEnabled()` result by row kind; record route-specific click handling separately. |
| V15 account replacement/stale result | Begin projection for account A, replace with B before publish, reuse same numeric IDs | No A rows/click targets in B result; generation/account key is part of the proposed snapshot contract. |

Before implementation, define a compact snapshot schema for draft dates, filter pins, peers, route flags, contacts/hints, and account generation. Have the Java owner capture the expected sequence first. Compare sequence, identity, enablement and click semantics—not just comparator output. The current adapter’s diff identity uses `viewType + equals()` while `ItemInternal` has no `equals()` override; include this as an observed Java behavior but keep proposed Rust row identity explicit and separately reviewed.
