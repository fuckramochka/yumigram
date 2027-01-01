# A02 parity-table integrity check

Read-only structural check of `FEATURE_PARITY.csv` and `feature-parity-route-additions.csv` (2027-01-01).

## Confirmed

- Primary table: 44 records. Additions: 23 records, contiguous `ROUTE-21` through `ROUTE-43`. Both parse as 13-column CSV, have no blank cells or exact duplicate rows, and keep every record `NOT VERIFIED`.
- Combined IDs are unique. No `TMessagesProj/...` source reference in either table was missing from the current checkout.
- Every checkpoint token is a defined `G0`–`G9` label; no unknown checkpoint token found.

## Scope overlaps to keep explicit

Repeated source paths are not duplicate IDs or exact duplicate records, but several additions expand rows that already name the same broad entry points:

- ROUTE-29 reuses `MainTabsActivity` from ROUTE-02 for feed surfaces.
- ROUTE-32 reuses `LoginActivity` and `LaunchActivity` from ROUTE-01 for deep-link dispatch.
- ROUTE-40 reuses contacts route classes covered by ROUTE-05.
- ROUTE-41 overlaps notification/privacy surfaces named by ROUTE-10 and ROUTE-11.
- ROUTE-42 spans appearance, storage, and media paths that overlap ROUTE-12, ROUTE-13, and MEDIA-03.
- ROUTE-43 includes VoIP call history/feedback also within ROUTE-09.

These look like intentional route expansions, not structural collisions. The separate CSV should remain separately consumable until each overlapping row has a precise sub-route boundary or an explicit parent/child link; otherwise a consumer may count the same user flow twice. Dependency and checkpoint reuse is common by design. The check found no malformed checkpoint reference, but it does not prove dependency coverage or route completeness.

No shared CSV was edited. No application source or tests were changed or run.
