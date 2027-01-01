# F09 — user-visible receipt fields

Status: **schema proposal / NOT RUN**. Extend `list-search-device-qa.md`; do not treat this schema as evidence. F05 is not integrated and no candidate APK or device receipt is available.

## Identity envelope

Each visible observation binds to one run and one immutable input set:

```yaml
run_id: TODO
scenario_id: F09-01..F09-08
apk_sha256: TODO
build_variant: TODO
device_fingerprint_api_abi: TODO
fixture_sha256: TODO
java_oracle_output_sha256: TODO
backend_flags: TODO
account_slot_alias: synthetic-only
session_epoch: TODO
route_kind_and_params: TODO
source_revision: TODO
filter_revision: TODO
request_generation: TODO
query_revision: TODO
```

Use a synthetic account alias. Do not include a real user ID, query containing private data, message text, or server identifier.

## Per-observation fields

Record one row for each visible/apply/click/a11y observation. Preserve event order and connect every row to the request and source identity that produced it.

```yaml
event_id: TODO
parent_event_id: TODO
event_kind: submit|apply|render|click|accessibility|fallback|reject|lifecycle
monotonic_time_ns: TODO
request_generation: TODO
session_epoch: TODO
route_key: TODO
source_revision: TODO
filter_revision: TODO
query_revision: TODO
source_row_kind: dialog|header|archive|hint|chooser|empty|loading|other
source_row_key: synthetic-alias-or-nonsecret-fixture-key
source_row_id: TODO # synthetic fixture ID only; never infer identity from adapter position
projected_row_key: TODO
row_ordinal: TODO # presentation position, separate from identity
enabled_and_clickable: TODO
display_state: label_key_or_screenshot_ref # stable resource/key, not private rendered content
highlight_spans_utf16: []
visible_accessibility: TODO # role/label resource key/actions/bounds summary
click_target_kind: TODO
click_target_key: TODO # synthetic fixture target key
click_dispatched: TODO
click_result_key: TODO
result_disposition: applied|rejected_stale|rejected_owner|fallback_java|no_op|error
fallback_phase_and_reason: TODO
java_oracle_row_key: TODO
candidate_row_key: TODO
semantic_match: pass|fail|not_run
evidence_refs: [] # screenshot, trace, hierarchy, raw event log paths + hashes
```

`source_row_id`, `projected_row_key`, and `click_target_key` must be deterministic fixture identities. `row_ordinal` is diagnostic only; it is never a substitute for identity. Store screenshots and view hierarchies only for synthetic fixtures, and hash each retained file.

## Scenario-specific visible checks

| Scenarios | Required observation |
|---|---|
| F09-01 | Scroll/fling viewport, ordered visible row keys, pin/unread/topic state keys, frame or jank trace reference. Capture the same fixture revision for Java and candidate. |
| F09-02 | Ordered query revisions, visible projected keys after each settled query, empty-state resource key, stale apply rejection. |
| F09-03 | Synthetic Unicode fixture key, UTF-16 highlight ranges, clipping/surrogate-safe rendering observation, RTL layout direction, screenshot/hierarchy hashes. |
| F09-04/05 | Synthetic account alias/session epoch, partition key, capacity policy and fixture key, owner acceptance/rejection, bounded-memory sample references. |
| F09-06 | Pre-click row key and target key, current generation at dispatch, post-click target key; compare target identity rather than adapter position. |
| F09-07 | Lifecycle event sequence, generation/epoch before and after each event, visible row keys after reopen, rejected stale callback, leak/crash evidence ref. |
| F09-08 | Locale/direction/theme/font-scale, stable label/resource keys, target bounds summary, accessibility role/actions, TalkBack/device evidence ref. |

## Fallback and stale-result recording

For a candidate failure, record whether the result was rejected or the Java path was selected, the phase, reason code, input identity, and whether the same still-live request token was reused. A stale account/request, semantic mismatch, or install-policy failure is a terminal rejection for that event; do not label it as a successful fallback. Any fallback must preserve the same input revision and user-visible target behavior. Keep total bridge and whole-screen latency as direct measurements; do not add component p95 values to estimate either total.

**Validator coverage gap:** `Tools/rust-migration/validate_f09_receipt.py` currently does not require or validate `fallback_phase_and_reason`, although this schema lists it. For any `fallback` or `reject` observation, populate that field with a sanitized phase/reason code and input-token reuse disposition; a structurally valid validator result does not establish that this requirement was met. Other event kinds may use `null` when no fallback/rejection applies.

## Status rule

The schema alone remains **NOT RUN**. A populated row requires the exact artifact, device, fixture, oracle output, command/exit, and referenced evidence files. A screenshot or accessibility observation cannot pass search or row-identity parity by itself; the source/candidate semantic row and click keys must also match for the same request envelope. F09 remains blocked until F05 integration, F04/F07/F08 oracle work, and J03/J04/B09 execution prerequisites are satisfied.
