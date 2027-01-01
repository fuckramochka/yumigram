# E04 — trace receipt controls

**Status: capture controls only; NOT MEASURED.** Compared `orbit-profile-performance-audit.md` and `orbit-profile-timing-capture.md` with the masterplan's performance protocol (AB/BA order, equal build/cache state, thermal invalidation, device-only evidence, distinct kernel/bridge/end-to-end results, exact APK and sample metadata). No trace or benchmark was collected for this review.

## Required controlled input

For every baseline/candidate pair, freeze and record the release-like APK SHA, commit/tree, profile type, synthetic account/fixture and seed, display mode and observed refresh rate, gift count, and the exact scroll/gesture replay ID. Separate cold and warm entry. Run settled profile, fixed scroll/header collapse, gifts 1/4/12 idle and active, drag/release/collision, reduced motion, music active and music idle. Keep scenario order AB/BA and repeat counts identical; invalidate runs for thermal/frequency/power drift or other predeclared interruptions, with reason and raw data retained.

## Capture and report fields

- Device/model/RAM, Android build/API/ABI/flavor, power/network/cache state, refresh rate, thermal/CPU frequency, trace tool/version and clock domain.
- Raw Perfetto path and SHA-256 with FrameTimeline, app main, RenderThread, CPU scheduling/frequency, process memory and GC; GPU data only when exposed by the device. Keep aligned raw frame samples and their path/hash.
- Per valid iteration: p50/p90/p95/p99 frame time, missed deadlines/jank, target prepare/update and draw CPU p50/p95 plus call counts, total main-thread time, RenderThread/GPU time when supported, allocations/GC, PSS and invalidation/wakeup rate.
- Iteration totals, valid/invalidated counts and reasons; reviewer and notes. Average FPS alone is not an acceptance metric.
- For any native proposal, report kernel microbenchmark, `bridge_total`, and whole-app result separately in the same declared units with sample count, then include conversion/JNI and end-to-end UI cost in the paired comparison.

## Trace integrity controls

Use Perfetto clock timestamps for cross-thread alignment. `Choreographer` frame timestamps are vsync times and must not be treated as method start/end time; only use `System.nanoTime()` around a whole target call in a measurement build with its clock domain identified. If temporary trace sections are introduced, use bounded non-sensitive labels, balance them in `finally`, and quantify instrumentation overhead against an uninstrumented run. Mark unsupported metrics unavailable instead of estimating them.

## Current missing proof

The audit and recipe supply target paths, scenarios, metrics, and a receipt template. The worktree has no physical-device trace, matching APK/device receipt, raw samples, iteration variance, method profile, or baseline/candidate comparison. The source audit and host helper checks cannot establish a dominant end-to-end cost. E04/C08 remains **NOT MEASURED / NOT PASSED**, so the masterplan's optimization thresholds are targets only and no performance benefit or Rust slice is established.
