# E09 — Resume criteria and bounded candidate

Status: **not ready to implement**. This crosswalk maps the current E08 source audit and E09 disposition to the evidence needed before an isolated candidate can be selected. It does not authorize app wiring or assert a performance defect.

## Current gate state

| Gate | Current evidence | E09 consequence |
|---|---|---|
| E02 capability and ownership inventory | Static Profile V2 inventory; server/account/permission values and Android route behavior are not fully runtime-verified. | Do not project or re-own server values, permissions, routes, localized labels, or view controls. |
| E04 source performance audit | Hotspot map only. No physical-device trace, measured dominant cost, allocation/GC evidence, or user-visible regression. | A source-plausible helper alone is insufficient to pick a candidate. |
| E08 projection audit | `prepareGiftFrames()` mixes mutable gift state, layout, interaction, animation, and render-facing values. The proposed numeric frame projection is explicitly conditional and lacks a complete oracle. | Do not extract the whole method or create a parallel state owner. First capture the exact bounded data flow. |
| C08 device timing | Recipe only; no trace, raw samples, or completed receipt. | E09's `E08,C08` dependencies are not met. |

## Evidence threshold to resume

Before implementing a helper, C08 must provide a reviewable capture set for the exact profile scenario and build under comparison:

1. A supported physical ARM64 device, release-like APK revision and SHA-256, Android build/API, ABI, observed refresh rate, fixture and seed, and thermal/power state.
2. Raw Perfetto/FrameTimeline and frame samples for the selected scenario, with app main-thread and RenderThread tracks; GPU evidence where supported. Preserve unsupported metrics as unavailable rather than inferred.
3. At least 20 repeatable UI iterations per variant for the primary estimate; use 30–50 if the scenario is noisy. Warm-up is separate. Use paired AB/BA order, retain invalidated runs and reasons, and report distribution/variance or confidence intervals.
4. Frame deadline misses and p50/p90/p95/p99 frame duration, target method CPU and calls, whole main-thread cost, allocations/GC, PSS, and invalidation/wakeup rate. Include the surrounding end-to-end user operation.
5. A written finding that identifies the dominant cost and shows it is material against the agreed C01/C08 criteria. The master plan's initial target is at least 15% improvement in p95 end-to-end latency or a meaningful reduction in jank beyond noise, with other scenarios not regressing outside noise; these are target criteria, not measured results. Establish the baseline and agree tolerances before implementation.

If capture does not isolate a material cost, close this pass with no candidate. Do not use host microbenchmarks or static checks to substitute for this gate.

## Bounded candidate if the gate opens

The only candidate shape currently supported by E08 is a numeric gift-frame projection, conditionally scoped after tracing the source:

```text
projectGiftFrames(immutableSnapshot) -> ordered numeric Frame rows
```

The snapshot may include only explicitly traced, immutable values required by the measured formula: stable gift indices, resolved orbit parameters and center, already-resolved density constants, opening/expand progress, and interaction inputs that affect branch decisions. The output may contain only numeric position/depth/scale plus discrete visibility/order fields proven necessary by the source. This signature is a design sketch, not an approved contract.

Keep View, Canvas, Drawable/Shader, localization, account/network lookups, storage, callbacks, lifecycle scheduling, permission decisions, and server-owned profile data outside the helper. Keep hit testing consistent with the existing projected geometry. Do not copy a small formula such as ring selection or crowd scaling unless C08 shows that exact formula is material in the measured end-to-end path.

## Implementation prerequisites after threshold

1. Trace `prepareGiftFrames()` callers and every read/write of relevant `Gift` fields; record branch conditions, list ordering, clamps, clipping/drop behavior, held/dragged behavior, and float/double conversions.
2. Build a test-only Java oracle over immutable synthetic snapshots from the current implementation. Cover zero, one, and many gifts; opening modes; expansion endpoints and intermediates; tilt/roll; held/dragged inputs; clipping/drop; unusual dimensions; and stable ordering.
3. Add only the bounded isolated helper and differential tests. Compare discrete fields exactly and numeric fields with tolerances justified from observed Java behavior. Do not wire it into the Android path in E09.
4. Preserve the Java path as oracle/fallback. Any later adapter or user-visible change needs its own bridge, parity, lifecycle, and visual/accessibility gates, including E07/E10 where applicable.

This document complements `profile-candidate-slice.md`: current disposition remains blocked until the evidence threshold above is met.
