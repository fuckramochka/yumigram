# C06 score formula review

**Status: NOT SCORED.** This review identifies an unresolved denominator and does not calculate a result.

`music-java-offload-ab-plan.md` asks for paired distributions, p95 and `candidate-minus-baseline`, and says a result within noise or a regression is inconclusive. `c06-ab-readiness-audit.md` likewise requires gain beyond noise and no material unrelated regression. Neither document gives a normalized formula or explicitly applies the provisional C01 percentage budgets.

`PERFORMANCE.md` defines the provisional first-wave target as ≥15% better p95 end-to-end latency on the selected hot path, and regression budgets of at most +3% for p95 startup/frame/interaction, +5% peak PSS, +3% APK size and +5% battery. Masterplan §8 repeats these as initial budgets to check against baseline and agree before implementation. These are not measured results or automatically frozen policy.

## Unresolved formula

The C06 receipt's raw candidate-minus-baseline value is in milliseconds; by itself it cannot be compared to the C01 percent budgets. For latency, an explicit denominator is needed. A candidate formula to agree before scoring is:

```text
latency_improvement_percent =
  100 * (baseline_p95_ms - candidate_p95_ms) / baseline_p95_ms

latency_regression_percent =
  100 * (candidate_p95_ms - baseline_p95_ms) / baseline_p95_ms
```

Both use the baseline p95 as denominator. Report the absolute delta in milliseconds alongside the percentage. For PSS, APK size and battery, use the corresponding baseline value as denominator and preserve the absolute delta with units. Do not calculate percentage when the baseline denominator is zero or invalid; mark that metric not comparable and define a domain-appropriate absolute rule first.

Still to freeze: whether the p95 comparison is formed from the pooled per-variant samples or from paired per-run p95 values; how CI/noise is calculated for that difference; and the exact interaction/frame metric represented by the +3% budget. Do not use the 15% target as the regression budget or treat “noticeably lower jank” as numerically defined. Jank needs its own predeclared absolute/relative rule.

Until these choices, D02 parity, C04 baseline, D04 candidate, D05 lifecycle receipt and valid paired device samples are present, C06 remains **NOT MEASURED**. No threshold was modified here.
