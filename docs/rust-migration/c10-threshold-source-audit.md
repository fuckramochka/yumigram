# C10 threshold/source cross-check

**Disposition: NOT SCORED / NOT SATISFIED.** This is a source cross-check only. No measurements were run and no numeric threshold is met by current evidence.

## Thresholds actually specified

| Rule | Source | Reading / unresolved choice |
|---|---|---|
| First-wave target: at least 15% lower p95 end-to-end latency **or** noticeably lower jank on one selected hot path | `PERFORMANCE.md` “Критерії читання результатів”; Masterplan §8, lines 252 onward | The p95 branch is numeric; “noticeably lower jank” has no numerical effect-size rule. The slice and scenario must be named before scoring. |
| Other scenarios must not regress beyond statistical noise | `PERFORMANCE.md`; Masterplan §8 | Neither document defines the statistical test, confidence level, noise band, or minimum effect-size rule. Agree those before candidate results exist. |
| Initial regression budgets: p95 startup/frame/interaction ≤ +3%; peak PSS ≤ +5%; APK ≤ +3%; battery ≤ +5% | `PERFORMANCE.md`; Masterplan §8 | These are provisional budgets, explicitly “verify on baseline and agree before implementation.” Denominators, exact startup/frame/interaction metrics, battery window and measurement tolerance remain to freeze. |
| Functional parity has no tolerated percentage loss | `PERFORMANCE.md`; Masterplan §8 | A parity failure blocks scoring regardless of performance gain. The domain oracles and exact parity receipt still need to be selected per slice. |
| Cold starts: ≥10 iterations per variant; repeatable UI: ≥20 iterations; noisy cases: 30–50 | `PERFORMANCE.md` “Повтори та звіт”; Masterplan §8, lines 249 | `PERFORMANCE.md` says 20 UI iterations; Masterplan says 20+; use ≥20 unless the protocol is formally revised. Warmup is separately labeled. |
| Matched AB/BA paired runs; raw samples, spread/confidence interval and valid sample count retained | `PERFORMANCE.md`; Masterplan §8, lines 249–250 | AB/BA sequence is defined, but pair construction, confidence method/level and invalidation cutoffs for thermal/CPU/battery drift are not. Preserve invalidated samples. |
| Frame budgets at 60/90/120 Hz: 16.67/11.11/8.33 ms; evaluate missed deadlines and p95/p99, not average FPS | `PERFORMANCE.md` “Метрики та сценарії” | Nominal budget values are explicit. Effective refresh must come from trace; treatment of variable refresh and dropped frames across refresh changes is not specified. |

## C10 scoreboard fields and blockers

`performance-scoreboard.md` has separate evidence classes (kernel, bridge-inclusive, whole-app, host-only) and requires exact baseline/candidate commit/tree and APK hashes, device/API/ABI/flavor, matched fixture/cache/network/thermal/power conditions, warmup/repetitions/valid and invalidated counts, AB/BA order, raw sample path/hash, median/p95/p99 plus dispersion, relevant app metrics and parity receipt. It requires scenario coverage mapped to C01 B01–B14 and explicitly says every row is `MISSING` today.

The C10 backlog criterion (`AB/BA results against frozen baseline, confidence/noise, no unsupported claims`) is therefore aligned with the scoreboard, but the task is `NOT_STARTED` and cannot be completed by filling the template or quoting thresholds. C04 has no device trace; C07–C09 have no bridge/device measurements; J09 and the exact baseline/candidate APK identity remain blocking dependencies. No candidate has a complete Java parity receipt.

## Freeze before a scored run

1. Name one slice, one route and the applicable C01 scenario IDs; identify the Java parity oracle.
2. Freeze the baseline APK/commit/tree and candidate APK/commit/tree, device, build profile, dataset digest, cache/network profile and effective refresh.
3. Record agreement on the jank improvement effect-size rule, statistical method/confidence level, noise/regression band, metric denominators and drift invalidation criteria.
4. Use at least 10 cold starts per variant and at least 20 UI repetitions (30–50 for noisy scenarios), preserve raw/invalidated samples, and keep kernel, bridge-inclusive and whole-app results separate.
5. Score only after parity passes and paired device evidence is complete; report the outcome against each frozen budget and retain all raw receipts.

No threshold values were changed by this audit.
