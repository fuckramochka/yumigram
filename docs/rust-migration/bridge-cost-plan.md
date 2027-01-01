# C07 — Rust bridge cost: measurement plan

Status: **not measured**. This is a capture template and cost decomposition, not evidence that a bridge exists or improves performance. A06 defines only a proposed ABI; the first capability handshake and production bridge are still prerequisites.

## Gate before measurement

- Select one pure, bounded slice with a Java oracle and exact input/output fixtures. Do not choose a stateful API or repeat effects through fallback.
- Implement and review the versioned capability handshake and one batch bridge under the A06 contract. Keep legacy as the default.
- Confirm parity, invalid-input/overflow/short-buffer behavior, ownership/lifetime, cancellation and thread rules before collecting timings.
- Record baseline and candidate commits, exact APK digests, ABI, device/build configuration, dataset seed and toolchain. Use the C01 paired AB/BA protocol on the same physical device.

## Cost decomposition

Capture raw samples for each stage independently, then the complete user-visible operation. Warm up separately and report sample count, median, p95, p99, dispersion/confidence interval and invalidated runs.

| Stage | Measurement boundary | Required units / notes |
|---|---|---|
| Java oracle | Same immutable input through current Java implementation | ms/op, output parity digest; baseline cost |
| Input snapshot | Copy/normalize UI-owned data into immutable batch | ms and bytes/op; allocation count |
| Encoding/conversion | UTF-16↔UTF-8 or primitive packing as slice requires | ms, bytes copied, malformed-input count; do not combine with kernel |
| JNI dispatch | Empty/no-op capability call plus fixed batch call | ns or µs/call, separate cold library load from steady state |
| Native validation | Bounds, version, size and status checks | µs/op; include invalid-input cases separately |
| Rust kernel | Prebuilt equivalent input directly at Rust entry | µs/op; no JNI or conversion in this number |
| Output conversion/copy | Rust output buffer back to Java representation | ms, bytes and allocations/op |
| End-to-end bridge | Java snapshot through Rust result applied on UI owner | ms/op, allocations, GC pauses; same route and data as Java baseline |
| UI outcome | Input action to first correct rendered result | p50/p95/p99, missed frame deadlines and UI stall; physical device only |

## Receipt template

```text
slice / contract revision:
baseline commit + tree / APK SHA-256:
candidate commit + tree / APK SHA-256:
device / Android API / ABI / refresh rate / thermal state:
dataset seed / item count / payload bytes:
compiler, build profile, benchmark tool version:
warm-up count / valid sample count / AB-BA order:
java oracle: median / p95 / p99 / dispersion:
snapshot: median / p95 / allocation bytes:
conversion-in and conversion-out: median / p95 / bytes:
JNI dispatch: median / p95:
native validation: median / p95:
Rust kernel: median / p95:
end-to-end bridge: median / p95 / p99 / GC:
UI action-to-render: median / p95 / p99 / missed deadlines:
parity fixture digest and result:
invalidated runs + reason:
raw sample file paths:
conclusion against C01 thresholds:
```

## Reading the result

Do not add stage p95 values and call the sum an end-to-end p95; retain paired per-operation samples and calculate whole-path percentiles. Keep cold load, warm steady state and first call separate. A host microbenchmark cannot establish Android UI benefit. If JNI, copying, allocations or GC erase kernel gains, keep the Java path. No numeric result belongs in the scoreboard until the receipt includes reproducible raw samples and the parity/device gates above.

## Current evidence and limits

- A06 (`docs/rust-migration/adr/ffi.md`) proposes a versioned fixed-width batch bridge with explicit ownership, bounds and statuses; it does not approve concrete symbols or establish that a bridge has been built.
- C01 (`docs/rust-migration/PERFORMANCE.md`) supplies the paired device protocol and explicitly separates kernel, bridge-inclusive and whole-app results.
- Current isolated Rust candidates are not proof of a JNI bridge or application integration. No C07 timings, exact APK comparison, or device receipt are recorded here.
