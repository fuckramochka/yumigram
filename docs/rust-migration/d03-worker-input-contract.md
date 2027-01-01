# D03 — proposed immutable worker input contract

**Status: PROPOSAL ONLY / NOT APPROVED / NOT WIRED.** This contract describes a possible boundary after D02 parity and C04 measurement. It does not authorize offloading or alter current Java ownership.

## Request captured by current owner

Create the request on the existing UI/controller owner thread. Copy values; never pass mutable `MessageObject`, `SharedPreferences`, `View`, `Context`, controller, or adapter objects to the worker.

| Field | Captured value | Owner / reason |
|---|---|---|
| owner identity | account slot, user ID, controller/library instance token or explicit owner generation | Controller currently checks user and instance identity; slot alone can be reused. |
| list identity | list name/key plus `Loads` token and dialog lifecycle generation | Rejects old list work after replacement, stop, restart, or dismiss. |
| filter identity | monotonically increasing request ID, query revision, category, group, raw query | `Loads` does not gate search/group requests; latest request must win. |
| tracks | ordered copied records, preserving duplicate/reference ordering rules from D02 | Do not reorder or collapse by guessed identity. |
| per-track values | stable account/dialog/message/document keys; title, author, album strings; `mediaExists` boolean | Read `MessageObject` accessors, prefs, and media state before handoff. These values are mutable/source-owned today. |
| contract version | explicit schema/version for the worker request and result | Prevents mismatched fields as the candidate evolves. |

Treat nullable Java values according to the D02 oracle; do not silently invent defaults beyond the established Java behavior. Preserve UTF-16/string ordering semantics, stable tie order, playlist/category rules, and the exact downloaded predicate. Album preference values must be copied before worker submission. A new capture must be made when relevant metadata or media state changes.

## Worker restriction

Worker receives only immutable scalars, strings, and copied ordered collections. It may compute normalized search terms, category ordering, filtering, and group counts only after D02 establishes parity. It must not call Android, storage, preferences, playback, `MessageObject`, or lifecycle APIs. Do not share arrays/lists that remain mutable by the dialog.

## Result returned to main owner

Return an immutable result with:

- request schema/version;
- the complete owner identity and owner generation from input;
- list token and lifecycle generation;
- filter request ID/revision and captured category/group;
- immutable ordered rows carrying stable row keys, group metadata where applicable, copied display strings, and copied downloaded state;
- explicit success/failure status, with no partially applied result.

Before applying, main thread rechecks that the dialog is started, controller/user/instance owner still matches, list and lifecycle tokens match, and filter request ID is still latest. Reject stale/error results before changing `visibleRows`, loading labels, or adapter. The UI owner alone maps accepted stable row keys back to current playback objects, computes `DiffUtil`, swaps rows, and mutates views. If a row key no longer resolves to the same owner, reject the result and use the existing Java path.

## Open gates

- D02 must define exact copied values and equality/ordering behavior with an executed Java oracle.
- C04 must show a real measured cost and benefit for capture + worker + return + UI diff.
- D03 race checklist and D05 lifecycle/account/query tests must pass on the exact candidate.
- Decide owner-generation source and callback executor contract for every `MusicLibraryController.load` branch.
- Specify bounded queue/coalescing, rejection, and exception behavior without retaining the dialog after dismissal.

Until those gates close, the current synchronous Java projection and existing controller/library owners remain authoritative.
