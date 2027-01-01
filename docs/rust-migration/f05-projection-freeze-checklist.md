# F05 — projection freeze checklist

**Status: NOT FROZEN.** Complete this checklist before implementing or wiring a Rust list adapter. Source inventory is in `f04-row-projection-readiness.md`; F09 scenarios and receipts are in `list-search-device-qa.md`.

| Freeze field | Snapshot contract to record | F09 evidence that consumes it |
|---|---|---|
| Owner and generation | Account ID, adapter/route generation, close/replacement token; stale result discard rule | Account switch and owner change: old result never appears; close/reopen: no callback or list mutation from prior generation |
| Route | `dialogsType`, folder, selected custom filter identity/version, chooser mode | Query/cancel and route changes: results stay within the active list/chooser; cancel restores current Java rows |
| Dialog identity | Full signed 64-bit source dialog ID, synthetic-peer provenance, row kind; no position-derived identity | Click identity: tap after reorder/filter update opens or selects the same peer represented by the row |
| Order inputs | Source sequence, effective draft/message date, regular and filter pin ranks, tie behavior | Search/update race and click test: reorder does not retarget a click; stable ordering matches Java golden vector |
| Visibility and flags | Filter include/exclude plus always/never overrides; unread/topic/forum inputs and displayed flags | Owner/filter change and query cancel: visible set and flags match the frozen Java expectations |
| Non-dialog rows | Explicit ownership and treatment for archive, headers, empty/loading, community, hints and chooser-only rows | Lifecycle, empty list, cancel and accessibility scenarios preserve row transitions and avoid phantom click targets |
| Bounds and validity | Maximum input/output rows/bytes, duplicate/unknown ID handling, malformed output behavior | Bounded-memory scenario: over-limit/invalid response is rejected and Java fallback remains usable |
| Fallback | Legacy default, disabled/unsupported/error/panic path, atomic discard of partial Rust output | All F09 flows run with Rust disabled and forced failure; visible rows and actions remain Java-equivalent |

## Freeze receipts

- Java oracle vectors and Rust outputs share a versioned schema and cover every field above.
- Adapter tests prove rapid query cancellation, account/filter replacement, close/reopen and stale callback rejection.
- F09 device receipt records exact APK SHA, device/OS, scenario, tapped row identity, expected and observed target, generation transitions, memory bound and fallback result.
- Projection output is applied atomically on the UI owner; Android view creation, callbacks and persistent mutations remain outside the Rust projection.

Until these fields and receipts are reviewed, keep the Java adapter authoritative and leave F05 NOT INTEGRATED.
