# C08 — Orbit/Profile timing capture

**Status: capture recipe only.** No supported physical device, Perfetto trace, Macrobenchmark result or numeric timing was available during this audit. Do not interpret this file as evidence of a bottleneck or speedup.

## Source-linked targets

| Scenario | Target / marker | Capture |
|---|---|---|
| Gift animation | `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java`: `prepareGiftFrames()` (around 1649), collision/squash/removal loop (around 2010), `dispatchDraw()` (around 1529), `stepProfileGiftLiquidPull()` (~1081), `stepProfileGiftSparkles()` (~1128) | Main thread CPU sample for prepare/update; FrameTimeline for deadline misses; RenderThread/GPU for draw; invalidation/wakeup rate; allocation/GC delta. Record visible gift count and expanded/collapsed state. |
| Orbit solver | `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftOrbit.java`: `step()`, `formation()`, `strike()` | Method CPU samples and call counts against the same recorded input replay; compare solver time with whole-view time. Keep any replay marker outside the hot loop. |
| Profile list/header | `ProfileActivity2`, nested profile container `dispatchDraw()`, recycler scroll/snap and `ProfileGalleryView` | FrameTimeline and main/RenderThread tracks during a fixed scroll/collapse sequence; record list size and visible rows. |
| Music card | `ProfileMusicView.onDraw()` (~799) and 16 ms invalidation path (~883) | Separate playback-active and idle-visible runs; frame timing, wakeups and CPU. |

## Clock and trace alignment

- Use Perfetto/system trace timestamps as the authoritative cross-thread clock. Keep the trace clock domain and device build in the receipt.
- UI frame callback timestamps from `Choreographer.FrameCallback.doFrame(frameTimeNanos)` are vsync frame timestamps, not method start/end clocks. Record `System.nanoTime()` around a whole target call only in a measurement build; do not subtract timestamps from an unverified clock domain.
- Prefer existing Android `FrameMetrics` for per-window layout/draw/sync/command/swap and GPU duration (GPU metric only where the platform exposes it). `WidgetStressRunner` demonstrates a local collector pattern (`FrameMetrics` listener and `Choreographer` callback), but does not instrument Profile V2 and is not itself C08 evidence.
- For Perfetto, retain FrameTimeline, app main thread, RenderThread, CPU scheduling/frequency, process memory and GC tracks. GPU tracks/counters are device-dependent; mark unavailable instead of estimating them.
- If adding temporary `Trace.beginSection`/`endSection` markers, use bounded names such as `Yumi/ProfileGift/prepare` and `Yumi/ProfileGift/draw`, balance in `finally`, and compare marker-enabled overhead with an uninstrumented run. Do not put per-gift identifiers or account/message data into trace labels.

## Replay and run order

Use the same release-like baseline APK, synthetic account, profile type, fixture, display mode and recorded gesture script for baseline and candidate. Follow C01 for repeat counts, AB/BA order, thermal invalidation and variance; follow C05 B04/B05/B06 for the mixed-flow context. Required cases: settled profile; fixed scroll/header collapse; gift counts 1/4/12 in idle and active animation; gesture drag/release/collision; reduced motion; music playback active/idle. Cold and warm entry are separate runs.

For each valid iteration preserve raw Perfetto trace and frame samples. Report frame deadline misses and p50/p90/p95/p99 frame duration, target method CPU p50/p95 and call count, main-thread total, RenderThread/GPU where available, CPU frequency/thermal state, allocations/GC, PSS, and invalidation/wakeup rate. Do not report average FPS as the sole result. A Rust/JNI candidate must include conversion, bridge and end-to-end UI cost.

## Receipt template

```text
run_id:
scenario: settled | scroll | gifts-1 | gifts-4 | gifts-12 | gesture | reduced-motion | music-active | music-idle
variant: baseline | candidate
commit/tree:
apk_sha256:
device/model/RAM:
Android build/API/ABI/flavor:
refresh rate observed:
power/thermal/network/cache:
synthetic fixture + seed + count:
gesture replay identifier:
trace tool/version + clock domain:
trace path + SHA-256:
iterations total/valid/invalidated + reasons:
frame p50/p90/p95/p99; deadline misses:
prepare/update CPU p50/p95 + calls:
draw CPU p50/p95 + calls:
main / RenderThread / GPU (mark unsupported metrics):
allocation / GC / PSS / invalidation rate:
raw sample path + SHA-256:
reviewer and notes:
```

## Current evidence and gates

E04 identifies source-level candidate paths and existing narrow helper checks only. C05 contains scenario definitions but no traces or measurements. Existing helper benchmarks and source audits do not establish end-to-end frame cost. C08 remains incomplete until a physical-device capture has raw trace/sample artifacts, repeat/variance evidence and the full receipt above. Only then can a measured dominant cost justify an optimization candidate; visual and accessibility parity remain separate gates.
