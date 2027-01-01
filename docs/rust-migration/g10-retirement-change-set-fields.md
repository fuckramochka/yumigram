# G10 — retirement change-set receipt fields

**Status: TEMPLATE ONLY / NO REMOVAL APPROVED.** Use this receipt only for a future, explicitly bounded slice after it has reached `RUST_DEFAULT` with applicable evidence accepted. `RUST_DEFAULT` retains legacy fallback. `RETIRED` is a separate state and requires all evidence below plus independent review and owner approval. This template authorizes no code change.

## Required evidence package

Keep one immutable evidence package per candidate digest. Do not combine reports from different source trees, APKs, flavors, ABIs, devices, fixtures, or release histories.

### Caller inventory and proposed removal boundary

- Name exactly one bounded feature slice and its user-visible routes/actions.
- List every direct and indirect caller, callback, registration, reflection/JNI/native symbol, build-variant reference, and test fixture that reaches the legacy implementation.
- For each caller, record exact source path + symbol, owning module/submodule and pinned commit, input/output contract, feature flag/backend mode, and candidate replacement symbol.
- Record the search method/commands, full output path/hash, reviewers, and why generated/reflective/native references are complete. `rg` hits alone are not a proof that dynamic callers are absent.
- List any public Java/Kotlin/native/plugin ABI, persistence, serialization, or user-data contract. Mark “none” only with source and packaged-artifact evidence.

### Exact change set and artifact binding

- Record candidate and proposed retired source commit/tree, recursive submodule SHAs, lockfile/toolchain identity, clean/dirty state, and diff base.
- Retain the exact deletion diff as an immutable patch or commit, plus `git diff --binary`, changed-path list, and SHA-256 for each. List exact file/symbol deletions and additions; no broad directory or inferred caller removal.
- Bind pre-removal `RUST_DEFAULT` and post-removal candidate APKs to package/version/flavor, signer certificate digest, supported ABI list, native symbol/build-ID inventory, and independently recomputed APK SHA-256.
- Attach build and supported ABI/16 KB checks for every declared variant. A source diff hash does not identify an APK.

### Two stable release receipts

Provide one receipt for each of two distinct stable production releases, both after the slice entered `RUST_DEFAULT` and before the legacy implementation was removed. Each release receipt must include:

- immutable release ID/version/date, source commit/tree and recursively pinned submodules;
- exact APK SHA-256, package/version/flavor/signer and supported ABI/native inventory;
- rollout duration and population/exposure denominator appropriate to the bounded feature flag;
- privacy-safe opt-in aggregate diagnostic definition and raw-evidence location/hash, proving whether the old backend route was called; no payload capture;
- relevant error, crash, fallback, support/regression, parity and performance summaries, including missing instrumentation and known failures;
- independent reviewer and disposition that the old-backend call count is zero for the entire intended slice in both releases.

Both releases must be stable releases, not debug builds, internal builds, canaries, or overlapping observations of the same release. Any old-backend call, missing telemetry, incomplete exposure, or unrelated APK identity leaves this requirement unresolved.

### Tested rollback and compatibility

- Identify the exact retained rollback artifact and its SHA-256, package/version/signer/ABI, source provenance, and approved install path.
- Attach a supported-device install/rollback rehearsal with exact commands, device/API/build fingerprint, before/after synthetic data canaries, schema and readability results, launch/route checks, logs, and reviewer.
- Demonstrate the legacy path is restored or the candidate can be disabled safely; record behavior when the candidate library/feature flag is absent or unsupported.
- Prove no destructive downgrade, data clear, concurrent writer, incompatible migration, signer mismatch, or public ABI break is required. If the rollback path is flag-only, show that exact flag persistence/restart behavior on the retained APK.
- Keep rollback and post-retirement release identities separate. A tested flag fallback is not proof that an install-over rollback works where install-over is required.

## Receipt template

```yaml
gate: G10
status: NOT_RUN # NOT_RUN | BLOCKED | FAIL | REVIEW | PASS
slice_id_and_user_routes: NOT_RECORDED
current_backend_state: RUST_DEFAULT | NOT_RECORDED
candidate_source_commit_tree: NOT_RECORDED
recursive_submodule_shas_toolchain_lockfiles: NOT_RECORDED
candidate_apk_sha256_package_version_flavor_signer_abis: NOT_RECORDED
supported_native_symbol_build_id_16kb_report: NOT_RECORDED
caller_inventory:
  command_and_scope: NOT_RUN
  direct_indirect_dynamic_jni_native_callers: NOT_RECORDED
  source_paths_symbols_owners: NOT_RECORDED
  inventory_artifact_uri_sha256: NOT_RECORDED
  reviewer_and_completeness_disposition: NOT_RECORDED
legacy_retirement_change_set:
  diff_base_commit_tree: NOT_RECORDED
  exact_paths_symbols_and_replacement: NOT_RECORDED
  binary_patch_uri_sha256: NOT_RECORDED
  changed_paths_manifest_uri_sha256: NOT_RECORDED
  pre_removal_candidate_apk_sha256: NOT_RECORDED
  post_removal_candidate_apk_sha256: NOT_RECORDED
stable_release_1:
  release_id_version_date: NOT_RECORDED
  source_tree_and_apk_sha256: NOT_RECORDED
  package_signer_abis: NOT_RECORDED
  duration_population_exposure: NOT_RECORDED
  old_backend_call_count_and_evidence_uri_sha256: NOT_RUN
  regressions_parity_fallback_and_findings: NOT_RECORDED
  independent_review: NOT_RECORDED
stable_release_2:
  release_id_version_date: NOT_RECORDED
  source_tree_and_apk_sha256: NOT_RECORDED
  package_signer_abis: NOT_RECORDED
  duration_population_exposure: NOT_RECORDED
  old_backend_call_count_and_evidence_uri_sha256: NOT_RUN
  regressions_parity_fallback_and_findings: NOT_RECORDED
  independent_review: NOT_RECORDED
rollback:
  retained_artifact_uri_sha256_and_identity: NOT_RECORDED
  supported_device_api_build: NOT_RECORDED
  exact_install_or_flag_commands_and_exits: NOT_RUN
  synthetic_state_before_after_and_readability: NOT_RUN
  launch_route_schema_and_abi_results: NOT_RUN
  sanitized_logs_and_reviewer: NOT_RECORDED
owner_approval:
  identity_date_and_exact_post_removal_apk_sha256: NOT_RECORDED
independent_review:
  identity_date_and_exact_change_set_sha256: NOT_RECORDED
  disposition: NOT_REVIEWED
limitations_failures_and_unrun_items: NOT_RECORDED
```

## Decision rule

Do not mark `PASS` until feature parity and applicable lifecycle/device/performance/security/package gates pass for the exact slice; both stable releases show zero legacy calls with adequate evidence; rollback and data compatibility are demonstrated; caller inventory and exact deletion diff are complete; and an independent reviewer plus the owning authority approve the exact post-removal digest. The plugin ABI facade and shared Telegram/native engines remain outside any retirement proposal. Missing or unobservable call evidence is `NOT RUN`, not zero calls.

Sources: [A10 retirement ADR](adr/retirement.md), [A10 evidence crosswalk](a10-retirement-evidence-crosswalk.md), [G10 criteria cross-check](g10-criteria-crosscheck.md). No code was removed or changed for this template.
