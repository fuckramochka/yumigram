# C01 device controls checklist

Use this checklist to prepare a comparable baseline/candidate series. It restates existing protocol controls and leaves unspecified values unresolved; it introduces no thresholds. **No measurements were run.**

## Hardware and OS

- [ ] Record physical device model, RAM, Android/API/build, ABI, and whether the series is physical or emulator. Never combine those series.
- [ ] Record display mode and effective refresh rate from the trace. Keep low/mid ARM64 and 90/120 Hz ARM64 rows separate.
- [ ] Record battery state, power mode, thermal state/temperature, CPU/governor conditions, and network profile for each run.
- [ ] Use the same device and Android build for both variants in a paired comparison.
- [ ] Keep API 24 and newer-version emulator smoke rows separate from physical-device performance results; record 16 KB page-size smoke separately.

## Build identity

- [ ] Use the same release-like profile for both variants; no debugger. Do not compare debug with release.
- [ ] Record source commit/tree, build/toolchain pins, build type/profile, benchmark APK relationship, flavor, ABI, package/version, and APK SHA-256 for each variant.
- [ ] Keep baseline and candidate APK identities immutable throughout a series. A changed artifact starts a new series.
- [ ] Record app/test variant and actual resolved target; do not treat an unverified Gradle task name as evidence.

## Workload and external state

- [ ] Use the same frozen synthetic fixture and record generator/version, seed, domain counts, and input/manifest digest. Record oracle-output digest separately when available.
- [ ] Use synthetic test accounts and local test media. Do not use real private messages or media, and do not generate real RPCs to create load.
- [ ] Record cache state per iteration and apply the same reset/warm state to both variants. The current protocol requires matched cache state but does not specify a universal reset command.
- [ ] For networked scenarios, use the same controlled offline/slow/delay/reconnect fixture and record its profile. Do not compare different network states.
- [ ] Record route and exact scenario/fixture for every run; do not silently skip loaders or animations.

## Run sequence and environment control

- [ ] Mark warmup separately from measured runs.
- [ ] Run matched AB/BA order on the same device, build conditions, dataset and cache state; retain pair IDs and sequence.
- [ ] Meet the existing iteration floors: at least 10 cold starts per variant and 20 UI iterations; use 30–50 iterations for noisy scenarios.
- [ ] Record planned, valid and invalidated run counts. Preserve raw invalidated samples and their reasons.
- [ ] Log thermal, battery and CPU/governor drift during the series. The current protocol asks for drift logging and reruns when significant, but exact cutoffs and cooldown duration remain unresolved; mark them `UNRESOLVED` until frozen.
- [ ] Record actual display refresh from trace and keep trace/sample artifacts with hashes.

## Per-series receipt

- [ ] Capture raw traces and samples, their paths and hashes, units, sample count, metric definitions, fixture/build/device identities, cache/network/power/thermal state, warmup, AB/BA order, and valid/invalidated counts.
- [ ] Keep kernel microbenchmark, bridge-inclusive cost, and whole-app scenario results in separate evidence classes.
- [ ] Record the frozen statistical decision rule and parity receipt before scoring. Do not backfill thresholds after viewing candidate results.

## Values still to agree, not assumed by this checklist

- Exact device models/builds for the physical matrix.
- Cache reset/priming procedure for each scenario.
- Numeric thermal/CPU/battery drift cutoffs and cooldown/warmup duration.
- Valid paired-run minimum after invalidation and noise/CI method.

Until those values are set and the exact APK/device receipts exist, this checklist is preparation only; it does not satisfy C01 or claim a baseline/candidate result.
