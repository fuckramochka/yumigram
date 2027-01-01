# C01 statistical freeze review

**Status: protocol exists; statistical scoring is not frozen.** Read-only reconciliation of `PERFORMANCE.md`, `c01-protocol-completeness-audit.md`, `c06-score-formula-review.md`, and `c10-threshold-source-audit.md`. No measurements or tests were run.

## Already stated

- Initial improvement goal: at least 15% lower p95 end-to-end latency on one selected hot path, or a noticeable jank reduction.
- Provisional regression budgets: p95 startup/frame/interaction +3%, peak PSS +5%, APK size +3%, battery +5%. These require baseline validation and agreement before implementation.
- Repeat floor: 10 cold starts per variant, 20 UI iterations, and 30–50 for noisy scenarios. Preserve raw and invalidated samples.
- Use matched AB/BA runs with equal device/build/data/cache/network conditions. Report median/p95/p99 where relevant, spread or confidence interval, units, and valid sample count.
- Parity is binary for the selected oracle; performance cannot compensate for a parity failure.

## Must be frozen before candidate results are inspected

1. **Selected comparison:** one concrete slice, route, C01 scenario IDs, device row, release-like build profile, ABI/flavor, exact baseline and candidate APK digests, and oracle. Device class categories alone do not select a reproducible row.
2. **Dataset identity:** fixture generator/version, seed, immutable input/manifest digest, domain counts, and expected-output/oracle digest. A seed without generator and corpus hashes is not a stable identity. Keep immutable corpus provenance separate from run/sample policy.
3. **Paired sample construction:** state whether p95 is calculated over pooled variant samples or per-run paired values, what constitutes a matched AB/BA pair, and the minimum number of *valid pairs* after invalidation. The current protocol gives iteration floors but not this rule.
4. **Statistics:** name the dispersion/CI method and confidence level, outlier treatment, and the predeclared noise band or minimum effect size. Preserve excluded observations with an invalidation reason; do not discard or relabel them after seeing results.
5. **Metric formulas:** retain absolute deltas and define percentage denominator as the baseline value for latency/PSS/size/battery (or define an explicit absolute rule when a baseline is zero/invalid). The C06 plan currently records `candidate − baseline` milliseconds without a denominator, so it cannot yet be scored against percentage budgets.
6. **Jank and frame budgets:** define an exact jank signal and required effect size; “noticeably lower jank” is not numeric. Select the exact startup/frame/interaction metric covered by +3%; define dropped-frame treatment under variable refresh and how the effective refresh from traces is bound to each run.
7. **Drift/invalidation:** freeze measurable thermal, battery and CPU/governor limits, cooldown/warmup procedure, cache reset policy, AB/BA ordering, and how a drift-invalidated pair is rerun. Current docs require logging drift but do not give cutoffs.
8. **Other budget details:** define the battery observation window/workload, PSS sampling point/peak window, APK byte-count boundary, and whether budgets apply to point estimates or uncertainty bounds.

## Minimal scoreable receipt

Each sample set should bind: scenario/slice/route; source/tree and toolchain; baseline/candidate APK SHA-256; device/API/RAM/ABI/effective refresh; fixture generator/version/seed/counts/input+oracle hashes; cache/network/thermal/power state; warmup and AB/BA pair IDs/order; planned, valid and invalidated counts plus reasons; raw trace/sample paths and hashes; metric definitions/units; frozen formula, CI/noise/jank rules and budget version; binary parity receipt; reviewer and disposition.

Until those choices and C04 baseline, D02/D05 oracle, candidate integration and paired device receipts exist, C06/C10 remain not measured/not scored. No threshold was changed or result inferred here.
