# C06 — A/B readiness audit

**Disposition: NOT READY / NOT MEASURED.** The capture recipe in `music-java-offload-ab-plan.md` is sound as a plan, but no candidate or paired measurements exist. Backlog C06 requires D04 and C04, and the masterplan additionally requires lifecycle correctness, actual end-to-end comparison, and no unrelated regressions before calling the offload beneficial.

## Dependency state

| Dependency | Evidence now | What must be true before C06 |
|---|---|---|
| C03 dataset | Synthetic corpus generator and manifest exist. | Freeze one fixture seed/hash and use the identical corpus for every paired run. |
| C04 baseline | `music-baseline-trace.md` says ADB has no attached device and no trace was captured. | Capture baseline route/timing on the physical ARM64 device, with APK/source/build identity and raw trace. |
| D02 oracle | Fixtures were added, but Java execution was not verified (`java` unavailable in the recorded environment). | Run the actual Java reference fixtures successfully and retain expected/observed identities, order, groups, category, and empty/loading states. |
| D03 design | `music-worker-design.md` describes ownership/generation boundaries. | Confirm implementation contract and trace boundaries against the actual route. |
| D04 worker | Not implemented; the candidate must be Java worker offload (B06), not a Rust bridge. | Implement behind default-off selector; immutable snapshot, owner/account and generation validation, bounded worker, latest-result-wins, UI-only apply, and failure fallback. Preserve existing UI/data behavior. |
| Device and artifacts | No attached device, baseline/candidate APK pair, or raw device trace recorded. | Same eligible physical ARM64 device, release-like profile, settings, fixture, and cache protocol; preserve both APK hashes and exact source/build identity. |
| D05 lifecycle QA | Plan exists; no complete lifecycle receipt. | Prove rapid query, close/reopen, rotation, and account-switch stale-result rejection before timing is considered valid. |

## Capture and acceptance order

1. Establish C04 baseline on the chosen device and freeze the fixture, build profile, settings, cache protocol, thermal band, and run order.
2. Pass D02 Java-oracle fixtures and D05 lifecycle correctness on the candidate. A mismatch invalidates that scenario's performance result.
3. Capture baseline and D04 candidate in randomized/alternating AB/BA pairs on the same device. Keep raw traces and invalidated iterations with reasons.
4. Report per-scenario projection and end-to-end distributions, sample counts, median/p95/spread or interval, frame/jank, allocation/GC, and paired deltas. Include queue, snapshot, projection, diff, and UI apply costs; do not substitute host timings or a single best run.
5. Claim improvement only if correctness matches, objective gain is beyond measurement noise under a predeclared policy, and no unrelated scenario materially regresses. Otherwise mark inconclusive/regressed and retain legacy as default.

## Missing receipt fields

The blank receipt in `music-java-offload-ab-plan.md` is appropriate. At present it has no baseline/candidate APK digests, device details, source/tree identities, raw trace paths, commands/exits, correctness result, valid/invalid sample counts, paired metrics, thermal exclusions, or regression review. Do not fill these with estimates. Until the dependencies above are satisfied, C06 remains `NOT_STARTED` in the backlog and no performance claim is supported.
