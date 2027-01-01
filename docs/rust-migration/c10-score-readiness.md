# C10 score readiness

**NOT SCORED.** No baseline/candidate result is available and this is not a score.

## Formula choices to freeze

- For latency percent change, use the frozen baseline p95 as denominator and publish the absolute delta too: improvement = `100 * (baseline_p95 - candidate_p95) / baseline_p95`; regression = `100 * (candidate_p95 - baseline_p95) / baseline_p95`.
- Agree whether p95 is computed per paired run or per variant over pooled valid samples. Define the confidence/noise method, confidence level and jank effect-size rule before capture.
- C01's ≥15% p95 improvement target and +3% p95 startup/frame/interaction, +5% PSS, +3% APK and +5% battery budgets are provisional until checked on baseline and agreed. “Noticeably lower jank” has no numeric definition.
- Preserve both absolute and percentage deltas. Percentage is not comparable with a zero/invalid baseline. Parity has no tolerated loss.

## Identity and evidence chain

Each C10 row must bind one scenario and contract revision to the same physical device, build profile, fixture digest/seed, cache/network/power/thermal conditions and effective refresh rate. Record baseline and candidate source commit/tree plus exact APK SHA-256 separately; include ABI/flavor, toolchain, run order, warmup, repetitions, valid/invalid counts and reasons. Keep raw samples/traces with hashes and parity receipt, then reference reviewer/date and the exact C01 rule applied.

The chain is currently incomplete: C04 has no device baseline trace; there is no confirmed APK pair; C06 has no D04 candidate or paired samples; C07–C09 lack bridge/profile/media measurement receipts; parity and J09 cross-gate receipts are also missing. Scoreboard rows remain `MISSING`; no overall gain or default-backend recommendation is supported.
