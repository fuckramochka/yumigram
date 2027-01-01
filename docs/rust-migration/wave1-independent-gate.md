# J05 — independent Wave 1 gate

**Verdict: NOT RUN.** This report defines the independent acceptance gate and maps it to the existing D05, C06 and J04 evidence. It does not approve Wave 1 or claim a performance gain. The required lifecycle, paired device measurement, full build and smoke receipts are not present.

## Gate inputs and current disposition

| Input | Exact evidence source | What it must establish | Current evidence / disposition |
|---|---|---|---|
| D05 lifecycle correctness | [`music-offload-qa-plan.md`](music-offload-qa-plan.md), especially “Required scenario matrix” and “Gate and receipts” | D04 production offload boundary is documented; host lifecycle tests plus Android thread/lifecycle checks cover callback thread, latest request wins, stop/dismiss, rapid query, account switch, recreation, category/list switch and empty/large/duplicate/null data. No stale or cross-account result; no retained UI object. | Plan only. It states D04 is not implemented, the host tests do not prove actual executor identity or device behavior, and Java 17/device receipts are outstanding. **NOT SATISFIED.** |
| C06 paired A/B measurement | [`music-java-offload-ab-plan.md`](music-java-offload-ab-plan.md), including gate, paired run, correctness receipt and blank run receipt; baseline context in [`music-baseline-trace.md`](music-baseline-trace.md) | Same physical ARM64 device, build profile and synthetic fixture for baseline and Java worker candidate; valid paired runs, raw traces and commands; correctness oracle equality; objective end-to-end/UI-path gain with scenario distributions and no material regressions. | Capture recipe only. D04 is not implemented, C04 baseline trace is absent and no device is attached per C04. There are no APKs, raw traces, paired samples or timing results. **NOT SATISFIED.** |
| J04 baseline regression sweep | [`baseline-regression-sweep.md`](baseline-regression-sweep.md) | Exact source/tree and command/exit receipts for repository-prescribed baseline suites, with static, JVM, instrumentation and device coverage distinguished; known failures recorded without claiming a green baseline from test presence alone. | Inventory only; no suite execution receipt. Java/device-dependent checks are unavailable in the recorded environment. **NOT SATISFIED.** |

## Independent acceptance criteria

All criteria below are required. Mark each `PASS`, `FAIL` or `NOT RUN` only from the linked receipts and the same candidate identity.

| Criterion | Required proof | Result |
|---|---|---|
| Lifecycle and thread safety (D05) | D04 design/change receipt, exact host test output, Android thread assertions and lifecycle instrumentation/device output for the D05 matrix. Include both pre-drain and post-drain state for async cases. | NOT RUN |
| Output/data equivalence | Expected and observed row identities/order, groups, selected category, empty/loading state and stale rejection for each D02 fixture and C06 scenario. Synthetic fixture hash/seed and oracle version must be recorded. | NOT RUN |
| Objective gain (C06 / B06) | Paired baseline/candidate measurements on one eligible device and identical fixture, raw Perfetto traces, sample counts and paired median/p95 (and spread/interval), projection and end-to-end metrics, frame/jank and allocation/GC results. State the predeclared objective threshold; if none exists, report the measurement without inventing a pass threshold and leave the gain criterion unresolved. | NOT RUN |
| No material regressions | C06 scenario-level paired results for all captured routes, correctness parity, frame deadlines/jank and reliability. Any invalidated iteration remains listed with its reason. | NOT RUN |
| Full build | Exact source commit/tree and submodule state, pinned toolchain/build command, build variant, exit status and produced APK SHA-256. Build success alone does not satisfy smoke or behavior criteria. | NOT RUN |
| Smoke | Against the exact candidate APK from the build receipt: device/API/ABI, install and launch, music library open/search/category/group/playlist smoke, relevant navigation and logs/output. Record synthetic fixture identity and failures. | NOT RUN |

## Required consolidated J05 receipt

Fill this from retained evidence. Do not substitute a source audit, plan, host-only test or successful compile for missing runtime evidence.

```text
status: NOT RUN
candidate_id:
source_commit:
source_tree:
submodule_shas:
baseline_apk_sha256:
candidate_apk_sha256:
candidate_variant_package_version_signer_abi:
toolchain_and_build_command_exit_status:
device_model_build_fingerprint_android_api_abi_refresh_rate:
synthetic_fixture_seed_hash_counts:
D05_change_receipt:
D05_host_commands_outputs_exit_codes:
D05_android_instrumentation_commands_outputs_exit_codes:
D05_scenarios_pass_fail_not_run_and_artifacts:
C06_C04_baseline_trace_path:
C06_baseline_candidate_raw_trace_paths:
C06_exact_commands_and_exit_codes:
C06_valid_invalid_iteration_counts_and_reasons:
C06_correctness_oracle_receipt:
C06_per_scenario_sample_counts_and_paired_metrics:
C06_predeclared_objective_gain_threshold_and_source:
C06_regression_review:
J04_suite_receipts_and_known_failures:
full_build_receipt:
smoke_receipt:
open_failures_and_exclusions:
reviewer_verdict: NOT RUN
```

`candidate_id` must be the same value in the D05, C06, J04, build, and smoke receipt envelopes; it is a review label, while `candidate_apk_sha256` remains the byte identity. The two fields must not substitute for each other.

## Stop conditions

- Keep J05 `NOT RUN` while any required dependency receipt is absent. A dependency plan is not an executed receipt.
- Do not claim objective gain unless the baseline and candidate satisfy the C06 paired-run controls and correctness oracle.
- Do not claim unchanged UI/data based only on unit tests or aggregate timing. J05 requires the exact output and UI smoke evidence above.
- Do not combine receipts from different APKs, fixture hashes or devices into one passing result.
- If a gate criterion fails, record it as `FAIL`, preserve raw evidence and keep the overall verdict from passing until the failure is resolved and rerun.

## Next evidence required

1. Complete D04 and the D05 host plus Android lifecycle/thread receipts described in `music-offload-qa-plan.md`.
2. Obtain C04 baseline trace and execute the C06 paired baseline/candidate recipe with synthetic data on the same eligible device.
3. Execute and receipt the J04 baseline sweep against the exact source/toolchain.
4. Build one candidate APK, run smoke against that same APK and populate the consolidated receipt. Reassess every criterion from these artifacts before issuing a verdict.
