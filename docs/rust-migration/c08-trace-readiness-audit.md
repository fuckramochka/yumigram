# C08 — Trace readiness audit

**Disposition: NOT RUN / NOT SATISFIED.** `orbit-profile-timing-capture.md` is a detailed capture recipe. It contains no trace, sample, timing, or thermal receipt. No bottleneck or speedup is established.

## Scope checked

- Backlog C08 requires actual B04/B05 Orbit/Profile traces with frame deadlines, hidden work, and thermal conditions; it depends on C05 and E07.
- The capture recipe names Profile Gifts preparation/update/draw, `ProfileGiftOrbit.step/formation/strike`, profile list/header, and Profile Music draw paths. It specifies FrameTimeline, main/RenderThread, CPU scheduling/frequency, memory/GC, calls, frame percentiles, replay cases, AB/BA, and a receipt with artifact hashes.
- `PERFORMANCE.md` and `performance-scoreboard.md` correctly require exact APK/tree identity, raw samples, repeat counts, matched conditions, and no host-to-device inference. Scoreboard rows remain MISSING.
- Masterplan B04 asks for a 30-second Profile V2/NFT gesture trace; B05 asks for Yumior Depth Orbit drag/fling/cancel/rotation with frame time and render output. C08's Orbit/Profile route list is aligned, but visual parity remains E07's separate gate.

## Environment and evidence boundary

At this audit, `adb` and Linux `perf` are present; `adb devices -l` reports no attached devices. Host `perfetto`, `simpleperf`, and `atrace` executables were not found. Android Perfetto could still be used through a future connected device, but that path is currently unavailable. No APK pair, trace files, raw frame samples, device/build identity, observed refresh rate, thermal record, or repeat/variance data is present in the checked C08 materials.

The host tools do not make C08 executable end-to-end: `perf` cannot supply Android FrameTimeline or target-device thermal evidence. Existing `FrameMetrics`/`WidgetStressRunner` examples and source-linked methods are instrumentation guidance only.

## Next evidence needed

1. Provide a supported physical Android device and exact release-like baseline APK; record APK SHA-256, build/device/API/ABI, observed refresh, power and thermal state.
2. Complete C05 prerequisites and E07 gesture/visual acceptance setup; freeze synthetic fixture and replay identifiers.
3. Capture B04 and B05 baseline traces using the documented run order, preserve raw trace and frame samples with hashes, record valid/invalidated repeats and required percentiles/deadline misses.
4. Capture a candidate only after a measured dominant cost justifies one, on the same device/configuration, then compare AB/BA. Until then C08 and C10 stay unscored.

No benchmark or test was run for this audit.
