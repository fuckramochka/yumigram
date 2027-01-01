# C10 — Performance scoreboard

**Status: NOT SCORED.** This file defines the final comparison record. It contains no benchmark results. Populate a row only from a reproducible receipt with raw samples; do not infer device results from host tests or source audits.

## Required paired evidence

For every scenario, compare baseline and candidate on the same physical device and release-like configuration using the C01 AB/BA order. Keep fixture, seed, cache, network, refresh rate, power and thermal conditions matched. Preserve raw samples and invalidated runs. Report median, p95, p99, dispersion or confidence interval, and valid sample count. Include exact commit/tree and APK SHA-256 for both variants.

The scoreboard has three distinct evidence classes:

1. **Kernel:** direct pure-kernel cost on equivalent inputs.
2. **Bridge-inclusive:** snapshot, conversion, JNI, validation, kernel and result conversion.
3. **Whole app:** user action through correct rendered result, including frame deadlines, allocations, GC and memory where applicable.

Do not combine these classes or add stage percentiles to estimate an end-to-end percentile. Host-only results must be labeled separately and cannot establish Android UI benefit.

## Per-scenario row template

```text
scenario_id / route:
slice and contract revision:
evidence_class: kernel | bridge-inclusive | whole-app | host-only
baseline_commit_tree / baseline_apk_sha256:
candidate_commit_tree / candidate_apk_sha256:
device_model_ram / android_api / abi_flavor / observed_refresh_rate:
build_profile / compiler_tool_versions / thermal_power_network_cache:
fixture_id_seed_size / parity_fixture_digest:
warmup_count / repetitions / valid_count / invalidated_count_and_reasons:
AB_BA_order:
raw_samples_path_and_sha256:
baseline_median_p95_p99_dispersion_units:
candidate_median_p95_p99_dispersion_units:
frame_deadline_misses_or_ui_stall:
allocations_gc_pss_rss_or_playback_metrics:
parity_result_and_receipt:
conclusion_against_C01_thresholds:
reviewer_and_date:
```

Use `MISSING` for an uncollected field. Use `NOT APPLICABLE` only with a reason. No row may conclude a gain if parity failed, sample quality is insufficient, or the exact artifacts cannot be identified.

## Required scenario coverage

Map every applicable C01 B01–B14 scenario to one or more rows. At minimum retain separate results for startup, list scroll, long-chat/search, Profile V2/Orbit, music search/sort, playback, voice/round video, background delivery, account switching, settings import/upgrade, mixed-flow soak, idle and plugin callbacks. Include the relevant whole-app scenario even when a kernel result is available.

## Current state

- C01 protocol exists in `PERFORMANCE.md`; C05 and C07 contain capture plans, not measurements.
- C02 macrobenchmark setup is a recipe; no benchmark module build/device run is evidenced.
- C04 has no physical-device trace (`adb devices -l` was empty in the last check).
- No confirmed baseline/candidate APK pair, parity receipts, raw device samples or whole-app performance results are recorded.
- Therefore every scoreboard result is currently `MISSING`; performance improvement is unproven and no percentage claim is supported.

## Closeout gate

Do not score or recommend a Rust backend as default until the selected slice passes its Java differential oracle, bridge and fallback gates, and the paired device comparison meets the C01 acceptance rule without regressions outside agreed noise. Preserve the source receipts and raw artifacts alongside the final summary.
