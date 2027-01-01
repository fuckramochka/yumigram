# C05 marker correlation schema

**Status:** proposed receipt schema only. No device trace, marker emission, or clock calibration was performed.

## Marker envelope

Every marker should carry this common envelope; omit a value only with an explicit `UNAVAILABLE` reason:

```text
trace_run_id       stable synthetic run label
scenario_id        B01..B14
lane               action | profile_ui | account | network | storage | playback | file_io | decoder | frame | memory | lifecycle
event_id           unique within trace_run_id
span_id            shared by the begin/end events for one measured interval; null for point events
parent_event_id    causal parent, or ROOT / UNATTRIBUTED
owner_label        source component/queue label, not a user identity
account_label      synthetic slot label, or GLOBAL / NOT_APPLICABLE / UNAVAILABLE
operation_label    source operation ID, or UNAVAILABLE with reason
fixture_label      synthetic fixture ID, or NOT_APPLICABLE
phase              begin | end | point | error
trace_clock_ns     timestamp normalized to the trace's monotonic clock
source_clock_ns    original monotonic timestamp when available
source_clock_kind  perfetto_boottime | elapsed_realtime_nanos | other named monotonic clock
```

IDs are opaque labels local to the trace. They must not contain dialog IDs, usernames, message text, phone numbers, network tokens, filesystem paths with personal data, or auth/session values.

`event_id` identifies one emitted record and is never reused. A measured interval has two distinct records (`phase=begin` and `phase=end`) with the same non-null `span_id`; `span_id` is unique within `trace_run_id` and process epoch. Point and error records without a paired interval use a null `span_id`. A begin without an end remains an incomplete span and must be counted as such in the receipt; do not infer its duration from a later unrelated event. This keeps nested/repeated calls with the same `operation_label` unambiguous.

## Lanes and correlation rules

| Lane | Marker examples | Parent/correlation rule |
|---|---|---|
| `action` | tap, search submit, seek, switch account, rotate, background/foreground | Root for the user/script action. Use `action_id` as `event_id`; all resulting lane events point to it or its child. |
| `profile_ui` | ProfileActivity entry, bind/render request, visible frame handoff | Parent is initiating action; include current synthetic account label and UI owner label. A UI event must not stand in for the network callback or frame presentation. |
| `account` | slot activation/deactivation, logout/login phase | Use distinct from/to synthetic account labels on a transition. Do not invent a shared generation token; record the real exposed token or `UNAVAILABLE`. |
| `network` | request enqueue, callback begin/end, error | Parent is the action/profile event that issued the request. Include account label and request owner. Use only a source-provided request ID; otherwise add a local correlation ID and mark source ID unavailable. |
| `storage` | queue enqueue/start/end, read/write completion | Parent is the request or action that scheduled it. Record queue label, not database content. |
| `playback` | play/pause/seek/queue transition | Parent is the action or profile event; include synthetic media fixture label and global playback owner. Keep account label only if the source operation carries it. |
| `file_io` / `decoder` | load begin/end, range available, decode begin/end/error | Parent is the playback event when linked. Preserve a source operation ID if exposed; otherwise record a local ID plus `source_operation_id=UNAVAILABLE`. |
| `frame` | frame presented, deadline miss, jank sample | Link to the active action/gesture or playback only when instrumentation observes that relation; otherwise `parent_event_id=UNATTRIBUTED`. |
| `memory` | PSS/RSS/heap sample, GC interval | Mark scope `PROCESS`; use a causal lifecycle/event parent only when observed. Never label a process-wide sample as account-specific. |
| `lifecycle` | background/foreground, rotate, restart, surface replaced/destroyed | Own event with timestamp and state. Downstream events refer to it when the instrumentation can establish causality. |

## Clock alignment

1. Use the trace processor's monotonic clock as the canonical `trace_clock_ns` for all Perfetto-native events.
2. For app-emitted markers, record the original monotonic source clock and its kind. Capture paired synchronization markers `(source_clock_ns, trace_clock_ns)` at trace start and end; use additional pairs after long runs or process restart. Do not use wall-clock UTC to order events.
3. For a source clock with a stable affine mapping, record the mapping as `trace = scale * source + offset`, with scale, offset, fit interval, pair count, and maximum residual in the receipt. If the tool already translates the source clock, record the tool-provided clock ID and transformation instead of applying a second transform.
4. Never correlate events across a process restart by assuming the app's elapsed clock continues unchanged. Start a new process epoch and include `process_epoch_id`; link epochs only via an observed restart marker in the trace.
5. Retain unconverted source timestamps and raw sync pairs with hashes. Mark clock alignment `UNAVAILABLE` if no defensible transform can be produced; do not infer order for events closer than the measured residual.

## Required run receipt additions

Add `process_epoch_id`, `clock_sync_pairs_path + sha256`, `clock_mapping`, `clock_fit_residual_ns`, `marker_schema_version`, `marker_stream_path + sha256`, and a count of events with `UNATTRIBUTED` or `UNAVAILABLE` owner/operation IDs. Include these with the existing C05 APK/device/fixture/trace/sample metadata. The schema does not authorize new instrumentation or claim that these IDs are currently emitted.
