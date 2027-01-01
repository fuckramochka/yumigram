# J05 — minimum candidate-bound receipt set

**Current verdict: NOT RUN / NOT SATISFIED.** This checklist reduces J05 to the smallest evidence bundle that still covers its backlog acceptance rule: D05 correctness and lifecycle, C06 objective gain and regression review, J04 baseline regressions, full candidate build, unchanged UI/data, and smoke. A source inventory, plan, or isolated Rust test does not satisfy a receipt.

## One immutable candidate identity

Every receipt below must reference the same `candidate_id` and APK SHA-256. Baseline measurements and install checks also bind a separate `baseline_id` and APK SHA-256. At minimum, each identity record includes:

| Field | Required value |
|---|---|
| Source | Commit SHA, clean-tree or dirty-tree digest, changed/untracked input digests, recursive gitlink SHAs |
| Build | Toolchain/container identity, build command and exit status, variant, package, version, signer certificate, ABI, APK size and SHA-256 |
| Workload | Frozen fixture/profile ID, generator/source version, seed/counts, input and expected-output digests |
| Device | Model, build fingerprint, Android API, ABI, refresh rate, settings, network state, and run ID |

Do not combine receipts when any bound identity differs. Hashes described as reported values remain distinct from values recomputed from APK bytes.

## Minimum receipt bundle

| Receipt ID | Acceptance it must prove | Minimum retained contents | Current disposition |
|---|---|---|---|
| J05-ID | One reviewed candidate and baseline identity | Both identity records above; APK provenance; exact candidate SHA used by every later receipt | **NOT RUN** — exact candidate APK bytes/SHA absent |
| J05-D05 | Correctness and lifecycle | Exact source/fixture hashes; Java oracle and candidate commands, tool versions, exit codes; per-case expected/observed rows and result; callback thread; stale-result rejection; stop/reopen; account/list replacement; failure/fallback cases; raw output hashes | **NOT RUN** — Java runner and integrated worker/device evidence unavailable |
| J05-C06 | Objective gain and no material regression | Same eligible physical ARM64 device, candidate/baseline APK IDs, same fixture; paired AB/BA order; all sample values and invalidated samples with reason; raw Perfetto traces and hashes; per-scenario correctness, p50/p95, frame/jank and allocation/GC observations; predeclared objective threshold and calculation | **NOT RUN** — no C04 trace, candidate, device, or paired samples |
| J05-J04 | Baseline regressions | Frozen source/tree/toolchain identity; suite name, exact command, tool version, start/run ID, exit code, raw output path/hash, and known failures for each applicable host/JVM/instrumentation/device suite | **NOT RUN** — inventory only; required Android toolchain/device absent |
| J05-BUILD | Full candidate build | Exact candidate source/tree/gitlink identity, toolchain, variant, command, exit status, produced APK identity, package/version/signer/ABI and native library inventory | **NOT RUN** — no candidate build receipt |
| J05-SMOKE | Unchanged UI/data and device smoke | Install and launch the exact candidate APK above; device/API/ABI; disposable synthetic fixture/account ID; open/search/category/group/playlist/navigation observations; expected/observed row and action hashes; logs with private fields redacted; failures and output hashes | **NOT RUN** — no exact candidate APK or attached device |

## Verdict rule

J05 may pass only when all six receipt IDs are complete, use the same candidate APK identity, and show D05 correctness, C06 objective gain without material regressions, J04 baseline status, full build, and same-APK smoke. A missing, mismatched, or unexecuted item stays `NOT RUN`; an observed failure stays `FAIL`. Do not infer success from document presence or a build alone.

## Evidence references

- [`wave1-independent-gate.md`](wave1-independent-gate.md) defines the D05/C06/J04 inputs and full build/smoke criteria.
- [`j05-wave1-execution-readiness.md`](j05-wave1-execution-readiness.md) records the current dependency blockers.
- [`j09-apk-identity-crosswalk.md`](j09-apk-identity-crosswalk.md) defines the artifact provenance and same-SHA binding.
- [`d05-differential-receipt-schema.md`](d05-differential-receipt-schema.md) defines lifecycle and output comparison fields.
- [`c06-ab-run-order.md`](c06-ab-run-order.md) defines the correctness-first paired-run sequence.

No build, test, device run, or release action is claimed by this checklist.
