# E04 — Profile/orbit measurement controls to freeze

**Status: planning only.** This review combines the E04 source audit, C01 protocol audit, and C08 capture recipe. No trace or benchmark was run. E04 has not identified a measured hotspot, and this checklist does not justify an optimization by itself.

## Pre-register before collecting candidate data

| Control | Freeze in the run manifest |
|---|---|
| Target surface | Name exactly one first: ProfileGiftsView frame prep/draw, ProfileGiftOrbit solver, ProfileActivity2 list/header, ProfileMusicView, or the separate Yumior Depth Orbit route. Do not pool distinct surfaces. |
| Primary question | Name one primary metric and scenario (for example p95 `prepareGiftFrames` CPU or end-to-end frame duration for a fixed gesture). List secondary metrics separately. |
| Device | Exact model, RAM, Android build/API, ABI, physical-device identity alias, observed refresh rate and power mode. Keep each device and refresh class in a separate result. |
| Build pair | Baseline and candidate commit/tree, release-like variant, toolchain pins, package/version, APK size/SHA-256 and signer. Candidate and baseline must have the same app/device configuration. |
| Input | Fixture generator/version/source hash, profile type, visible gift count, gesture replay, reduced-motion state, music active/idle state, network/cache state and data seed/count. Keep cold-entry and warm-entry as separate cases. |
| Run order | Use paired AB and BA ordering. Declare warm-up count, measured iterations, cache reset policy and the minimum valid pairs before starting. Keep invalidated samples and record why they were excluded. |
| Trace | Preserve raw Perfetto trace and frame samples with hashes; record trace tool/version and clock domain. Capture FrameTimeline, app main thread, RenderThread, CPU scheduling/frequency, memory/GC and thermal tracks; label unsupported GPU counters unavailable. |
| Noise and threshold | Declare the statistic, paired comparison rule, confidence/noise method, outlier policy and pass/fail budget before inspecting candidate results. Do not tune these after seeing results. |

## Scenario set

Keep scenarios separate: settled profile open; fixed scroll/header collapse; 1, 4 and 12 visible gifts with animation idle/active; orbit drag/release/collision; reduced motion; music active and idle. Cold and warm entry are separate. Record the actual visible object count and route for each iteration.

Use the `PERFORMANCE.md` repeat guidance as the starting plan: 10 cold starts, 20 UI iterations, and 30–50 runs for noisy scenarios. Those are planned counts, not a statistical pass rule. C01 still needs the minimum number of *valid paired* AB/BA observations and the invalidation/noise procedure frozen for each scenario.

## Required measurements

Record frame deadline misses and p50/p90/p95/p99 frame duration; target method CPU and call count; main-thread total; RenderThread/GPU duration where available; CPU frequency and thermal state; allocation/GC, PSS and invalidation/wakeup rate. Preserve raw samples. If temporary trace markers are added, use balanced bounded names, compare marker-enabled overhead with uninstrumented runs, and keep identifiers/content out of labels.

## Unresolved scoring rules

- The primary improvement goal says at least 15% p95 end-to-end latency **or** noticeable jank reduction. The jank metric and minimum effect size are not defined.
- Provisional regression budgets (+3% p95, +5% PSS, +3% APK size, +5% battery) are not final acceptance thresholds.
- C06 records absolute candidate-minus-baseline deltas but does not define their percentage denominator. The proposed denominator is baseline p95/value; an owner must freeze it.
- Paired versus pooled p95, confidence/noise rule, outlier handling, thermal drift/cooldown invalidation and minimum valid AB/BA pairs remain open.
- Perfetto system timestamps are the cross-thread clock. Do not combine them with unverified `nanoTime`/vsync domains. A Java helper or synthetic benchmark is not an Android frame receipt.

## Gate

Do not call E04 a hotspot until an exact baseline artifact and device trace show a repeatable dominant cost. A candidate comparison must use the same device and frozen input, include bridge/conversion and whole-app cost, and pass separate visual/gesture/accessibility parity gates. Until those receipts exist, E04/C08 remain unmeasured and C10 stays unscored.
