# C01 — protocol completeness audit

**Disposition: protocol scaffold exists; C01 is not verified complete.** Compared the C01 backlog definition (fixed devices, Hz, variance, repeat count, data size, release-like variants) with `PERFORMANCE.md`. No measurements were run.

## Covered in `PERFORMANCE.md`

- Device classes are named (physical low/mid ARM64 and separate 90/120 Hz ARM64); actual refresh rate must come from trace, and emulator results are kept separate.
- Seeded dataset sizes are listed for dialogs (100/1k/10k), music (1k/10k/50k), and other workload classes.
- Release-like/no-debugger profile is required, with benchmark APK and synthetic account/data.
- Repeat guidance is present: 10 cold starts, 20 UI iterations, 30–50 noisy-scenario runs; report valid count, spread or confidence interval.
- Candidate target and provisional regression budgets are labeled as goals/baseline checks, not measured results.

## Fields still unresolved before a run is comparable

1. **Frozen device matrix:** categories are specified, but exact device model/build/API/RAM and refresh-rate target per series are not selected. Keep separate rows for each physical device and emulator; record actual refresh from trace as already required.
2. **Fixed variants:** “release-like” is not an immutable build identity. Freeze build type/profile, benchmark-vs-production APK relationship, ABI, flavor, compiler/toolchain pins, and candidate/baseline APK digests for each paired run. C01 already asks to record most of these; make the selected values part of the run manifest.
3. **Run cardinality and variance rule:** minimum repeats exist, but the protocol does not say how many valid paired AB/BA pairs are required after invalidations, how outliers are handled, or which interval/statistic determines “beyond noise.” Record planned and valid/invalid counts and the predeclared noise decision method; do not discard invalidated raw samples.
4. **Dataset identity:** sizes and seed are requested, but freeze the fixture generator/version and content digest alongside seed, per-scenario counts, and cache state. Seed alone is not enough if generator behavior changes.

## Threshold labels to freeze before implementation comparison

- **Primary improvement:** “at least 15% p95 end-to-end latency or noticeable jank reduction” leaves the jank metric and magnitude undefined. Name the exact scenario/metric and minimum accepted change before collecting candidate results. If no numerical jank threshold is agreed, mark that branch of the gate unresolved.
- **Regression/noise:** “outside statistical noise” and “material regression” need a declared comparison rule and per-metric pass threshold. The provisional +3% p95, +5% PSS, +3% APK, and +5% battery values must remain explicitly provisional until baseline validation and owner agreement.
- **Parity:** correctly has no tolerated percentage loss; state as a binary oracle pass for each selected slice, separate from performance thresholds.

A compact immutable run manifest should identify scenario, device/build, variant/APK hashes, fixture generator/version/seed/hash/counts, cache/network state, AB/BA order, planned and valid sample counts, raw trace paths, metric units, and the predeclared decision thresholds. Keep fields blank or `UNRESOLVED` until chosen; do not backfill choices after viewing candidate results.
