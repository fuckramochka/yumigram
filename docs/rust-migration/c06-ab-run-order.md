# C06 — A/B measurement run order

**Disposition: BLOCKED / NOT MEASURED.** This is an execution sequence, not a result. It adds no thresholds and claims no runtime evidence.

## Entry conditions

Do not start paired timing until each item has a named artifact or receipt:

1. **Freeze the comparison (C01):** select one route/slice, scenario, release-like variant, supported ABI, physical ARM64 device and metric set. Freeze valid-pair minimum, AB/BA order, warmup/cache reset, thermal/cooldown invalidation, outlier/CI/noise, jank and percentage-denominator rules before inspecting candidate results. Preserve absolute deltas too.
2. **Resolve the benchmark target (C02):** validate the `com.android.test` module and AGP 9.5.2 DSL against the chosen target variant. `afatStandalone` is the current release-like source candidate, but it is not built or confirmed profileable; merged manifest, package ID, signer and shell profiling eligibility must be checked from the exact APK.
3. **Freeze inputs (C03):** generate and hash the immutable seeded bundle/profile and bind the domain pointer, generator source/version/arguments, seed/count and Java-oracle output hash. The proposed larger profiles are not generated; the current 128-record fixture is not a frozen benchmark corpus or oracle.
4. **Capture baseline first (C04):** on the chosen device and exact baseline APK, capture the same route with fixed settings, data, network, cache, power and workload. Save raw trace/sample hashes and per-stage plus end-to-end observations. No C04 physical trace exists yet.
5. **Pass correctness/lifecycle gates (D02/D05):** run and retain the Java reference output, then pass worker lifecycle cases for latest-query/list wins, close/reopen/rotation, account or playlist switch, callback thread, failure/rejection and fallback. D04 is not implemented; D02 and D05 receipts are absent. A failed parity or lifecycle case invalidates that scenario's timing.
6. **Bind candidate identity:** record candidate source/tree, toolchain/build inputs, package/version/variant/ABI/signer, APK SHA-256, device fingerprint and fixture/oracle digests. The exact candidate APK and a baseline/candidate pair are unavailable.

## Run sequence after entry conditions pass

1. Run the frozen fixture through the Java oracle and candidate correctness path. Save canonical outputs and row/content hashes; keep this receipt separate from performance samples.
2. Check device, build, app data, fixture and environmental state. Execute the predeclared warmup and cache/reset procedure. Reject the pair before timing if the APK, device, profile, route or input differs.
3. Execute randomized or preassigned matched AB/BA pairs on the same device, alternating baseline and candidate. Keep one pair ID per matched pair and preserve every raw iteration, including invalid samples and their reason. Do not relabel a failed or drifted iteration after seeing its timing.
4. Capture projection and end-to-end route costs separately, with queue/snapshot, projection, DiffUtil, UI apply, frame/jank and memory/GC signals where the frozen plan requires them. Retain trace/sample files and hashes, commands/exits, timestamps, thermal/power state and effective refresh rate.
5. Score only after the predeclared number of **valid pairs** is reached and the parity receipt passes. Publish per-variant distributions, paired deltas, units, denominator, uncertainty/noise method, invalidation counts and regression checks. A missing signal remains missing; do not substitute a host test or a single best run.

## Stop conditions

- **Stop before timing:** no exact APK or device identity; unbuilt/unprofileable benchmark target; fixture/oracle digest missing; baseline trace missing; settings/workload/cache/network mismatch; or C01 scoring controls not frozen.
- **Invalidate the scenario:** any Java/candidate output mismatch; stale result changes rows or UI state; owner/account generation mismatch; callback-thread violation; failure path does not preserve the Java route; or candidate and baseline do not use identical fixture and route.
- **Stop the paired block and retain raw evidence:** thermal/power/CPU drift outside predeclared limits, device/app restart, trace loss, background workload, incorrect APK, changed app data, or instrumentation perturbation. Re-run only under the previously frozen invalidation rule.
- **No improvement claim:** valid-pair floor not met, uncertainty overlaps the frozen noise/effect threshold, end-to-end result omits bridge/UI work, or any required unrelated regression budget is exceeded. Record `INCONCLUSIVE` or `REGRESSED`; do not promote the candidate.

## Current blockers

No JDK/Gradle/SDK or attached ADB device is available in this checkout; no C04 device baseline trace, confirmed C02 benchmark module, frozen C03 benchmark profile, D04 candidate, executed D02/D05 oracle/lifecycle receipts, or exact candidate APK pair exists. C06 therefore remains **NOT READY / NOT MEASURED** and cannot support a performance claim.
