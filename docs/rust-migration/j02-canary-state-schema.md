# J02 — isolated install-over canary state schema

**Status: NOT RUN.** This schema is for a dedicated synthetic test package/data namespace. It does not authorize a device install, database access, or use of a real account. Populate only from actual fixture and install receipts.

## Identity and isolation

Every baseline/candidate comparison uses the existing `pair_id`; every seed, install, observation, repeat and rollback gets a unique `run_id`. Bind each run to both recomputed APK hashes, the actually installed role/hash, fixture revision/hash, device fingerprint/API/ABI, command and exit status. A commit SHA alone is insufficient while the worktree or submodules are dirty.

The canary namespace must be created by the test harness under an isolated app-data root with synthetic slot labels, for example `slotA` and `slotB`. Never point the harness at normal app data or export raw preference, database, account or log contents. Keep expected state, observed state and comparison outcome in separate fields.

## Receipt shape

```yaml
schema: yumigram.j02.canary-state.v1
status: NOT_RUN # PASS | FAIL | BLOCKED | NOT_RUN
candidate_set_id: NOT_SET # Repeat the J08/J09 candidate set; groups receipts only
pair_id: NOT_SET
run_id: NOT_SET
iteration: NOT_SET
artifact_pair:
  baseline_apk_sha256_recomputed: NOT_RECORDED
  candidate_apk_sha256_recomputed: NOT_RECORDED
  candidate_apk_sha256: NOT_RECORDED # Exact candidate byte identity consumed by H08/J08
  installed_role: NOT_RUN
  installed_apk_sha256_observed: NOT_RECORDED
  package_id_version_code_signer: NOT_VERIFIED
device:
  model_api_build_fingerprint_abi: NOT_RECORDED
  device_id_redacted: NOT_RECORDED
fixture:
  fixture_id: NOT_SET
  revision: NOT_SET
  source_sha256: NOT_RECORDED
  seed: NOT_SET
namespace:
  app_data_root_isolated: NOT_RUN
  synthetic_account_aliases: [slotA, slotB]
  production_data_accessed: NOT_RUN # must remain false
  concurrent_run_collision_check: NOT_RUN
  cleanup_scope: NOT_SET
canary_state:
  before:
    package_state_digest: NOT_RECORDED
    prefs:
      fixture_key_set_digest: NOT_RECORDED
      key_presence_bitmap: NOT_RECORDED
      synthetic_values_digest: NOT_RECORDED
    sqlite:
      schema_version: NOT_RECORDED
      synthetic_marker_counts: NOT_RECORDED
      canary_rows_digest: NOT_RECORDED
      integrity_check: NOT_RUN
    files:
      synthetic_file_manifest_digest: NOT_RECORDED
  expected_after:
    prefs_comparison: NOT_RUN
    sqlite_comparison: NOT_RUN
    files_comparison: NOT_RUN
    package_launch_route: NOT_RUN
  observed_after:
    package_state_digest: NOT_RECORDED
    prefs:
      fixture_key_set_digest: NOT_RECORDED
      key_presence_bitmap: NOT_RECORDED
      synthetic_values_digest: NOT_RECORDED
    sqlite:
      schema_version: NOT_RECORDED
      synthetic_marker_counts: NOT_RECORDED
      canary_rows_digest: NOT_RECORDED
      integrity_check: NOT_RUN
    files:
      synthetic_file_manifest_digest: NOT_RECORDED
    package_launch_route: NOT_RUN
  comparison:
    prefs: NOT_RUN
    sqlite: NOT_RUN
    files: NOT_RUN
    package_launch_route: NOT_RUN
install_step:
  command: NOT_RECORDED
  exit_status: NOT_RUN
  uninstall_or_data_clear_performed: NOT_RUN # must be false for install-over case
  observed_installed_role_hash_matches: NOT_RUN
sanitized_log_refs: []
failure_or_skip_reason: NOT_SET
reviewer: NOT_RECORDED
```

## State to seed and compare

- **Preferences:** fixed synthetic keys and values, including a key-presence bitmap so missing, empty and default values remain distinguishable. Hash the allowlisted synthetic values; do not dump the preference file.
- **SQLite:** use only a fixture-created database in the isolated namespace. Record schema version, bounded marker counts and a digest over canonical synthetic canary rows. Record the database integrity result without attaching a DB dump. Keep each account-slot alias distinct.
- **Files:** use a short manifest of synthetic fixture names, byte counts and hashes. Do not include paths or contents from normal app data.
- **Package state:** bind the receipt to package ID, version code, signer fingerprint, artifact hash and launch result. Verify these from the inspected APK/device receipt, not Gradle assumptions.

Expected after-state is written from a separately verified legacy baseline observation. Candidate output must not define its own expected result. For install-over, record baseline seed state, run `install -r` without uninstall/data-clear, observe candidate installed hash, then compare candidate observations to the frozen baseline expectation. Rollback is a distinct `run_id` and artifact role; do not reuse the install receipt. Repeat `candidate_set_id` and exact candidate APK SHA on every J02 receipt so H08/J08 can join evidence by candidate set while rejecting any receipt whose byte hash differs; the set ID never substitutes for the APK SHA.

Preferences and SQLite are separate owners and may not update atomically. Record each store independently and report mixed state as observed; do not invent repair behavior or treat a partial state as pass. J07's process-death cases need their own kill markers and receipts.

## Current result

No exact baseline/candidate APK pair, attached device receipt or isolated canary run is present. J02 remains **NOT RUN / NOT VERIFIED**. The schema is a receipt shape only; it contains no observed values.
