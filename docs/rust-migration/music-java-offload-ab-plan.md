# C06 — Java worker offload A/B capture

Status: **blocked / not measured**. This file is an executable capture recipe and blank receipt, not a result. D04 is not implemented, and C04 has no physical-device baseline trace (`adb devices -l` returned no device). Do not label a candidate faster until both variants run on the same fixture and device.

## Gate before capture

- D02 oracle fixtures pass on the exact Java baseline; preserve the command, output, commit and fixture hash.
- D04 exists behind a default-off selector, with immutable snapshot, request generation, owner, executor, failure fallback and UI-thread apply boundary recorded in its change receipt.
- C04 baseline trace exists for the same device, APK/build profile and seeded corpus used by the candidate.
- Device is physical ARM64, connected over ADB, thermally stable and reserved for this run. Use only synthetic fixture data and a disposable test account.
- Baseline and candidate differ only in the Java worker-offload change. Same release-like build profile, dataset, app settings and cache protocol.

## Paired run

1. Install baseline APK; record APK SHA-256, source SHA/tree, device/API/ABI, refresh rate, build fingerprint, battery/thermal state and C03 fixture seed/hash/record counts. Note whether test data/cache is cold or warm.
2. Run the C04 scenarios: dialog open/load, representative search, empty-result search, category/group changes, playlist route and rapid query sequence. Mark trace sections around load/snapshot, projection, diff, UI apply and whole interaction. Save raw Perfetto trace and unedited command/log output.
3. Warm up once, then capture at least 20 measured iterations per UI scenario; use 30–50 for noisy paths. Alternate baseline/candidate order in AB/BA pairs. Repeat each pair only while device thermal/battery conditions remain within the predeclared band. Never mix devices or fixture hashes.
4. Repeat steps 1–3 for candidate APK. Measure both pure projection time and end-to-end interaction. Include queue wait, snapshot conversion, projection, result conversion, `DiffUtil`, UI apply/bind, allocations/GC, frame p50/p95/p99 and missed deadlines/jank.
5. Reject and label a run invalid if thermal throttling, refresh-rate change, unrelated foreground work, fixture/hash mismatch or build-profile mismatch occurs. Keep the invalid raw evidence and reason; do not silently replace it.
6. Compare paired distributions and report sample counts, median, p95, spread/CI and candidate-minus-baseline. A host test or a single fastest run is not a performance result. If the result is within noise, inconclusive, or regresses another scenario, keep legacy as default.

## Required correctness receipt

For each D02 fixture, record expected and observed row identities, order, groups, selected category and empty/loading state. Also record request generation/owner and whether intentionally stale callbacks were rejected. Timing is invalid if any result differs from the Java oracle or if account/list ownership changes across a pair.

## Blank run receipt

```text
status: NOT RUN — blocked by D04 implementation and missing C04 device trace
baseline_source_sha/tree:
candidate_source_sha/tree:
baseline_apk_sha256 / candidate_apk_sha256:
device_model / RAM / Android_API / ABI / refresh_rate:
build_profile / app_settings / thermal_band:
fixture_seed / fixture_sha256 / counts:
cache_protocol:
scenario:
raw_baseline_trace_path / raw_candidate_trace_path:
commands_and_exit_codes:
correctness_oracle_result:
baseline_iterations / candidate_iterations / invalidated_iterations:
projection_ms_median_p95 / end_to_end_ms_median_p95:
snapshot_ms / queue_ms / diff_ms / UI_apply_ms:
frame_p50_p95_p99 / missed_deadlines / jank:
allocations / GC / PSS:
paired_delta_and_interval:
thermal_or_other_exclusions:
conclusion: NOT ASSESSED
```

## Current evidence and limits

- `docs/rust-migration/music-worker-design.md` specifies the candidate ownership/generation protocol and says D04 is gated on D02 and C04.
- `docs/rust-migration/music-offload-qa-plan.md` lists lifecycle/thread correctness checks; it does not report a worker implementation or device test.
- `docs/rust-migration/music-baseline-trace.md` records the missing attached device and capture split. `docs/rust-migration/PERFORMANCE.md` supplies the cross-scenario protocol.
- No APK, device trace, baseline/candidate pair, raw samples or A/B timing was observed for this task. Therefore C06 remains not run and no improvement or regression is claimed.
