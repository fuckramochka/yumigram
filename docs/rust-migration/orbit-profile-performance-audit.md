# E04 — Orbit/Profile render performance audit

Scope is source evidence only. No physical-device trace, frame timing, PSS/GC or CPU profile was available in this worktree, so this is a hotspot map and measurement recipe, not a claim that any path is slow or that an optimization is justified.

## Verified recurring work

| Path | Source evidence | Why measure |
|---|---|---|
| Profile gift frame prep | `ui/Stars/ProfileGiftsView.java:1649` `prepareGiftFrames()` resets per-gift frame flags/bounds, reads geometry and computes state; around 2010 it processes collisions/squash and removes finished gifts. It schedules `postInvalidateDelayed(34)` while visible gifts animate, attached, active and supported. | Main candidate for CPU cost and wakeups; record cost by visible gift count, expanded/collapsed state and animation mode. Static evidence does not show over-budget frames. |
| Gift canvas draw | `dispatchDraw()` (around 1529), light overlay and per-gift drawing (`Gift.draw`, ~850–1060) draw sticker/symbol/sparkles/glow and possibly shader-backed layers. | GPU/RenderThread cost may dominate; capture frame timeline and GPU counters where available, correlate shader fallback and gift count. |
| Gift liquid/sparkle simulation | `stepProfileGiftLiquidPull()` (~1081) and `stepProfileGiftSparkles()` (~1128) mutate per-gift state during frame preparation; fixed sparkle arrays of 16 are allocated per Gift object (around 641–655), not per iteration. | Measure Java CPU and allocation deltas; source indicates bounded arrays but does not prove zero allocation elsewhere in the full frame path. |
| Orbit math / collision | `ProfileGiftOrbit.step()` (source: `ui/Stars/ProfileGiftOrbit.java`) clamps dt, updates satellite springs and formation; `formation()`/`strike()` perform additional list work and sorting. | Isolate solver CPU by N and compare against whole view; only transfer a math kernel if it is material after UI/render costs. |
| Profile list/header | `ProfileActivity2` uses `UniversalRecyclerView`, `ProfileGalleryView`, `SharedMediaLayout`, snap handling and custom `dispatchDraw()` in nested container/header. | Trace scrolling and header collapse separately from gift animation; no evidence yet that profile list binding is a hotspot. |
| Music card | `ProfileMusicView.onDraw()` (~799), progress/palette and animation invalidate paths; `postInvalidateDelayed(16)` (~883) under a moving-bars condition. | Measure playback-active vs idle separately, including card visibility and frame invalidations. |

## Existing evidence and limits

- `Tools/check_profile_v2_gift_frame_allocations.py` has parity/benchmark code for a helper/extracted frame-allocation path. It is not an Android device trace and does not measure Canvas, RenderThread, JNI or end-to-end frame deadlines.
- `Tools/check_profile_v2_gift_light_arc.py` benchmarks synthetic light-arc math; it does not cover the complete Profile V2 render path.
- `Tools/profile-tests/check_profile_v2_gift_motion_wake.py`, `...visibility.py`, `...reduced_motion.py`, `...split_layer_sync.py` and related files verify source/lifecycle properties, not measured performance.
- No `Trace.beginSection`/`TraceCompat`, Macrobenchmark/FrameMetrics receipt or committed Perfetto capture was found for these target paths in the inspected files.

## Device measurement plan (next evidence)

1. Use a release-like baseline APK from a frozen revision and a physical supported ARM64 device; record model, Android build, refresh rate, thermal state, build variant, gift count, profile type and exact APK digest.
2. Capture Perfetto FrameTimeline + app main thread + RenderThread/GPU tracks for repeated scripted scenarios: profile open/settled, scroll/collapse, 1/4/12 gifts idle, orbit gesture/release collision, reduced motion, music playback, hidden background. Do cold and warm runs separately.
3. For each scenario report frame deadline misses/jank, p50/p90/p95 frame duration, main-thread prepare/draw cost, RenderThread/GPU duration where supported, CPU time, allocations/GC, PSS and invalidation/wakeup rate. Repeat enough runs to show variance; compare AB/BA on identical inputs.
4. Profile method-level CPU/allocation samples before adding trace sections. If a permanent trace hook is warranted, add a narrowly scoped async/section marker in an owned branch and verify it does not alter release behavior or materially perturb the path.
5. Tie any optimization to the measured dominant cost, then rerun visuals/gesture/reduced-motion parity and the exact same device trace. JNI/Rust is only a candidate if its total bridge/conversion cost is included and lower than the Java baseline.

## Audit disposition

Verified: recurring simulation/draw/update sites and existing narrow synthetic checks listed above. Unverified: an actual performance regression, the dominant CPU/GPU/GC cost, user-visible benefit, and whether any Rust migration is justified. E04 remains an analysis plan until real-device traces exist.
