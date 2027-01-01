# C08 capture contract review

**Disposition: NOT RUN / NOT SATISFIED.** This review binds the existing C08 capture recipe to C01 controls, C04 route markers, and the proposed C05 event/clock schema. No trace, benchmark, or device check was run.

## Capture contract that is already specified

- **C01** supplies the series controls: same release-like profile/device/build, frozen fixture identity, cache/network state, warmup, paired AB/BA order, repeat and invalidation counts, raw artifact hashes, and per-run power/thermal logging. Drift and cooldown cutoffs remain unresolved and must stay marked `UNRESOLVED` until frozen.
- **C04** supplies the music-route intervals and fields: route/load/snapshot, debounce/project, diff/UI apply, bind/render, plus input/output row counts, frame results, and raw trace/sample hashes. These are candidate source markers, not emitted markers.
- **C05** supplies causal event envelopes, privacy-safe synthetic owner labels, process epochs, and monotonic-clock synchronization pairs. No such markers or clock pairs currently exist.
- **C08** names the Profile V2/Orbit and music targets, FrameTimeline, app main thread, RenderThread, CPU scheduling/frequency, memory/GC, method samples, replay cases, and bridge-inclusive/end-to-end cost.

## Captures unavailable in this workspace

The current host has `/usr/bin/adb` and `/usr/bin/perf`. It has no `perfetto`, `simpleperf`, or `atrace` executable, and `adb devices -l` reports no attached device. Host `perf` cannot replace Android FrameTimeline, target CPU scheduling/frequency, GPU tracks, or device thermal receipts. Device-side `adb shell perfetto` is therefore unavailable here as well.

Missing evidence includes:

1. A supported physical Android device, exact installed release-like APK SHA, device/API/build/ABI, observed refresh rate, and app/test variant identity.
2. Raw Perfetto trace with FrameTimeline, app main thread, RenderThread, CPU scheduling/frequency, process memory/GC, and GPU only where exposed by that device. Unsupported GPU signals must be recorded `UNAVAILABLE`, not inferred.
3. Source-method timing and call counts for the named `ProfileGiftOrbit`/`ProfileGiftsView` or `ProfileMusicView` paths, captured in a measurement build or with a documented, overhead-checked trace marker.
4. C04 stage samples and exact route/replay/fixture identity. Wall-clock or UI callback timestamps cannot be mixed with trace timestamps without a measured clock mapping.
5. C05 marker stream, paired source/trace clock sync samples, process epoch, mapping residual, and counts of unattributed events.
6. C01 warmup and valid/invalidated paired run counts, AB/BA order, cache/network/power state, thermal/CPU drift samples, raw sample hashes, and a predeclared noise/decision rule. The numeric drift/cooldown rule is still open.

## Receipt fields to require together

Keep one receipt per scenario, variant, and iteration. Bind it to commit/tree, APK SHA, device fingerprint/API/ABI/refresh, fixture manifest and oracle hashes, route/replay ID, cache/network/power/thermal state, tool versions and clock domain, warmup/order, validity reason, and hashes for the raw trace, frame samples, marker stream, and clock-sync pairs. Report target-method CPU/calls, main-thread, RenderThread, frame p50/p90/p95/p99 and deadline misses, memory/GC/PSS, and available GPU metrics as separate measured fields. Kernel, bridge-inclusive, and whole-app results must remain separate evidence classes.

Until these captures exist, C08 is preparation only: no hotspot, timing baseline, parity, or speedup is established.
