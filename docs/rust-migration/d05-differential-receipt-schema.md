# D05 — differential receipt schema

Purpose: capture enough information to compare the current Java dialog path and a future D04 candidate for the same immutable input, owner, request ordering and UI lifecycle. This is a receipt format only; it does not assert that D04 exists or that any scenario passed.

## One run record

Store one JSON object per scenario with these top-level fields:

| Field | Meaning |
|---|---|
| `scenario_id` | Stable case key, such as `query_old_finishes_last` or `account_slot_reused`. |
| `implementation` | `java_legacy` or a named candidate/backend revision. |
| `git_head`, `apk_sha256`, `build_variant` | Exact code and artifact identity; host-only runs use `apk_sha256: null` and identify the runner instead. |
| `fixture_id`, `fixture_sha256` | Frozen input name and content hash. Never regenerate under the same ID. |
| `device_api`, `locale`, `theme`, `density` | Device/config context, or `null` for host-only. |
| `account_slot`, `account_user_id_hash`, `controller_generation` | Owner identity without exposing a raw account identifier. `controller_generation` must be supplied by the implementation if it has one; absence is recorded as `null`, not inferred. |
| `events` | Ordered request, lifecycle and completion events described below. |
| `final_state` | Final visible row IDs/order, groups, selection, loading/empty state and lifecycle state. |
| `stdout`, `stderr`, `exit_code`, `receipt_timestamp` | Raw execution evidence and result. Keep timings separate from correctness assertions. |

## Ordered event rows

Each event includes `seq` (strictly increasing within a run), `event`, `thread`, and `monotonic_ns`. Use `request_id` to connect submission and completion; never use completion order as the request identity.

| Event | Required fields |
|---|---|
| `request_submitted` | `request_id`, `load_generation`, `filter_generation`, `account_slot`, `controller_generation`, `catalog_name`, `category`, `group_key`, `query_raw`, `query_normalized`, `fixture_id`, `fixture_sha256`. |
| `snapshot_captured` | `request_id`, `load_generation`, `filter_generation`, `snapshot_sha256`, `entry_count`, `capture_thread`, `metadata_fields`, `download_state_captured`. The digest must represent the exact ordered immutable projection input, not object addresses. |
| `request_completed` | `request_id`, all submitted generations, `result_generation`, `callback_thread`, `outcome` (`success`, `error`, `rejected`, `cancelled`), `candidate_revision`. |
| `result_applied` | `request_id`, `applied` boolean, `reject_reason` when false, `apply_thread`, `lifecycle_started`, current load/filter/account generations, `rows_sha256`. Record stale completion even when correctly rejected. |
| `lifecycle` | `action` (`start`, `stop`, `rotate_destroy`, `rotate_create`, `dismiss`, `reopen`, `account_switch`), old/new owner identifiers and generations, and whether queued work was still outstanding. |
| `view_retention_check` | `request_id`, `check_point`, `weak_reference_cleared`, `queue_drained`, `elapsed_ms`; use `null` if not measured. |

`load_generation` identifies a catalog load. `filter_generation` identifies a query/group/category projection. They are distinct: D03 notes that the existing `Loads` token protects list loads, not arbitrary delayed filter work. For Java, record the token if observable. For a candidate, record its concrete token. Do not synthesize a token that the implementation does not expose.

## Ordered row identity

For each final projected row, persist an ordered record with `position`, `kind` (`song` or `group`), `stable_id`, and `content_sha256`.

- Song `stable_id`: tuple `(account_slot, message_id, dialog_id)`. Include the owner generation alongside, not inside the base stable ID, so owner reuse cannot silently compare equal.
- Group `stable_id`: tuple `(kind=group, exact_group_name)` with the name encoded as UTF-8. Preserve empty group names as a real value.
- `content_sha256`: hash canonical visible content: title, author, album/group label, group count, downloaded indicator, and any displayed selection state. Encode strings as UTF-8 with explicit lengths; distinguish null from empty where the UI can distinguish them.
- `rows_sha256`: hash the ordered canonical row records, including position and stable ID. Keep a separate content digest so a matching identity with changed visible state is detected.

For every fixture, compare Java and candidate outputs by `stable_id` sequence, group sequence/count, content digest, selected category/group, loading/empty state, and applied/rejected completion decisions. Report the first differing path (for example `rows[3].stable_id.dialog_id` or `final_state.loading`) rather than only a single aggregate hash.

## Correctness and lifecycle verdict

Record per-scenario booleans `identity_match`, `order_match`, `content_match`, `group_match`, `ui_state_match`, `stale_result_rejected`, `owner_match`, and `view_released`. A host projection scenario may use `view_released: null`; it cannot satisfy the Android lifecycle case. Overall D05 passes only when all required cases have paired Java/candidate receipts, stale results are rejected, the legacy UI/data path remains stable, and the lifecycle/view checks have device evidence tied to an exact APK. The current Java test’s equal-artist fixture uses `ALL`, so it does not exercise artist sorting; correct it to `ARTISTS` before using it as that oracle.
