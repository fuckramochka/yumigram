# C07 latency accounting review

Status: **schema review only**. No measurements were taken. This review checks whether a future C07 receipt can distinguish queueing, JNI, native work, and UI application instead of reporting one blended latency.

## Per-operation timing points

Record timestamps against one monotonic clock and keep the operation/request ID on every event. Capture each stage per operation; do not add stage percentiles to estimate the total.

| Stage | Start → end | Receipt fields | Boundary to preserve |
| --- | --- | --- | --- |
| Queue wait | request enqueued → worker starts | `queue_wait_ms`, queue name, queue depth at enqueue/start | Excludes work performed by the worker; record rejected/canceled requests separately. |
| Snapshot and marshalling | worker start → immutable input ready | `snapshot_ms`, `marshal_ms`, input item/byte counts | Keep source snapshot construction separate from serialization or native-layout preparation. |
| Input copies | each copy begins → copy completes | `input_copy_count`, `input_copy_bytes`, `input_copy_ms` | Count copies explicitly; do not infer copy time from input size. |
| JNI dispatch | immediately before call → native entry | `jni_dispatch_ms`, call count, cold-load status | Separate library load/class lookup from steady-state dispatch. |
| Native validation | native entry → kernel entry | `native_validate_ms`, accepted/rejected status | Includes ABI, length, bounds, and capability checks only. |
| Rust kernel | kernel entry → kernel return | `kernel_ms` and work/input size | Keep this kernel microbenchmark separate from JNI and app timing. |
| Native return and output copies | kernel return → managed result available | `native_return_ms`, `output_copy_count`, `output_copy_bytes`, `output_copy_ms` | Include status translation and output materialization; report copies as explicit events. |
| UI apply | managed result ready → main-thread apply complete | `ui_apply_queue_wait_ms`, `ui_apply_ms`, stale/canceled/rejected counts | Distinguish waiting for the UI executor from diff/model application. |
| Render outcome | UI apply complete → correct frame rendered | `apply_to_frame_ms`, missed deadline/jank | This is a whole-app result and must bind to the rendered route and device refresh rate. |

For compatibility with the current receipt, keep its `bridge_total_ms` as a separate **direct per-operation timer** from before the bridge request is submitted through managed result delivery. Keep `ui_action_to_correct_render_ms` as the wider whole-app timer. Capture both directly; neither should be derived by summing component percentiles.

## Suggested raw event shape

```text
run_id, operation_id, request_generation, thread_or_executor,
event_name, monotonic_start_ns, monotonic_end_ns,
item_count, input_bytes, output_bytes, copy_count, copy_bytes,
result_status, canceled, stale, artifact_sha256, fixture_id
```

Use opaque synthetic IDs in receipts. Keep payload contents out of traces. Store raw samples and hash the raw file; calculate p50/p95/p99 only after pairing baseline and candidate by the same fixture, operation class, build/device identity, and run order.

## What existing C07 fields cover and what they miss

`c07-bridge-receipt-fields.md` already names conversion, encoding/packing, JNI dispatch, native validation, Rust kernel, output conversion, direct bridge total, allocation/GC, and UI outcome. It does not give a distinct queue-wait field, separates output conversion from native return/copy timing only implicitly, and does not split UI-executor wait from UI apply. Add these subfields while retaining the existing aggregate timers for comparable C01/C07 reporting.

`PERFORMANCE.md` requires separate kernel, full bridge, and whole-app CSVs, actual frame pacing, raw samples, and exact commit/APK/fixture identity. The event fields above bind the bridge stages to that requirement; they do not themselves prove parity or a performance gain.

## Current disposition

C07 remains **NOT MEASURED / NOT SATISFIED**. The queue, marshalling, copy, JNI, kernel, return, and UI boundaries are a proposed accounting schema only. Exact slice/ABI, Java differential, a working Android toolchain, exact APK pair, and attached device receipts are still missing.
