# J07 isolated DB recovery run preparation

**Status: NOT RUN / NOT READY.** This crosswalk combines the I06 synthetic model, the production owner boundaries, J02 install artifact binding, and the H08/J09 rule that runtime evidence must name the exact packaged candidate. It records preparation requirements only; no database, build, test, install, or device work was performed.

## Run boundary

- Use a dedicated test application data namespace and bounded synthetic accounts/canaries. Do not open or copy a real profile database, preferences, backups, or signing data.
- `MessagesStorage` remains the SQLite writer and migration owner. It uses per-slot storage instances/queues and WAL. Source does not establish cross-store atomicity between `MessagesStorage` and `YumiConfig`/SharedPreferences restore.
- `Tools/rust-migration/storage_model.py` is an in-memory candidate model, not a SQLite emulator. Its outcomes are not the Java/SQLite oracle.
- Install/rollback case J07-7 requires the exact J02 baseline/candidate APK pair. It is a separate gate from process-death cases J07-1–6.

## Prerequisites before a run

1. Preserve one synthetic fixture revision with seed, source/hash, isolated app-data namespace, DB/WAL/SHM seed digests, preferences seed digest, account-slot aliases, and expected canary revisions.
2. Identify the exact `MessagesStorage` write/read/restore method for each case and add deterministic **test-only** barriers at the true durable boundaries. The seven named kill markers do not currently exist. External process death must be distinguishable from an exception or orderly close.
   - Source-specific caution: `MessagesStorage.putNewsFeedCache()` uses a transaction around deleting/replacing feed rows and state, but its catch/finally path calls `database.commitTransaction()` when `inTransaction` is still true. An injected Java exception there is therefore not a rollback oracle and may commit a partial sequence; use external process death for J07 crash cases and record this method’s caught-exception path separately. Do not generalize this behavior to other write methods without auditing them.
   - Second owner-specific caution: `MessagesStorage.fixNotificationSettings()` catches an exception after `beginTransaction()` and has no explicit rollback or transaction-state cleanup on that path. `SQLiteDatabase.beginTransaction()` commits an already-open transaction before beginning another one outside `DEBUG_PRIVATE_VERSION`, and `close()` also calls `commitTransaction()`. Thus an injected exception can leave the transaction open and later be committed; the source provides no Java-level guaranteed rollback path for this method either.
   - Contrast with the separately owned deferred-index builder in `MessagesStorage.buildDeferredIndex()`: it issues raw `BEGIN IMMEDIATE`/`COMMIT` on a second connection and, when `built` is false, retries raw `ROLLBACK` up to 20 times, stopping if SQLite reports no active transaction. This is the only explicit owner-local rollback path found in this pass, but it is best-effort (the loop can exhaust after repeated failures), is for disposable index creation, and must not be used as rollback evidence for ordinary `MessagesStorage` writes.
3. Source-check expected behavior against the actual Java/SQLite path. In particular, J07-6 must report observed partial state if there is no established restore recovery policy; do not invent cross-store atomicity.
4. Before any install case, obtain retained baseline and candidate APK bytes and fill J02's shared `pair_id` plus distinct `run_id`s. Recompute both SHA-256 and byte sizes, inspect package/version/ABI and signer certificates, confirm device ABI compatibility, and record the installed role/hash at every step.
5. Bind all runtime results to one candidate APK SHA, device/API/build fingerprint/ABI, test source/fixture hashes, exact command and exit result. H08 source-level check results alone do not prove packaged DEX or runtime behavior.

## Case-to-owner preparation map

| J07 case | Owner boundary to hook | Minimum isolated recovery observation | Current missing item |
|---|---|---|---|
| 1 before commit | One named `MessagesStorage` write method, after row mutation and before actual commit | Cold reopen, previous canary/revision, database integrity result | Deterministic source-local barrier and temporary DB receipt |
| 2 commit before acknowledgement | Same write path, after commit and before callback/ack | New canary visible once; retry same synthetic operation is idempotent | Post-commit barrier and operation identity tied to a real owner method |
| 3 death after commit | External harness kills dedicated process after commit; relaunch same namespace | Committed canaries and schema version survive; no reset | Exact APK/device and before/after schema/canary receipt |
| 4 slot switch during read | Storage callback-to-caller apply boundary for synthetic A then B | Late A result discarded; B remains unchanged | Test hook and validated owner token at apply point; generic account generation is not established |
| 5 repeated cleanup | Synthetic slot cleanup followed by reopen of another slot | Repeat is idempotent; no cross-slot residue | Isolated slots and redacted slot/canary receipt |
| 6 preferences/DB restore split | Actual `YumiSettingsActivity`/registry multi-store apply stages plus `MessagesStorage` boundary | Record each store's observed revision after forced death; compare only with a source-verified policy | No established atomicity/recovery policy or stage hooks |
| 7 install-over rollback | J02 baseline/candidate install and only supported same-signer/version-compatible rollback | Installed identity and synthetic DB/settings canaries preserved | APK bytes/pair, device, compatibility decision, and install/rollback receipts |

## Receipt skeleton

```yaml
schema: yumigram.j07.recovery.v1
status: NOT_RUN # PASS | FAIL | BLOCKED | NOT_RUN
case_id: NOT_SET
pair_id: NOT_SET # required only for install/rollback case
run_id: NOT_SET
source_commit_tree_dirty_hashes: NOT_RECORDED
fixture_revision_seed_sha256: NOT_RECORDED
apk_role_sha256_package_version_signer_abi: NOT_VERIFIED
device_model_api_fingerprint_abi: NOT_RECORDED
isolated_namespace_and_slot_alias: NOT_RECORDED
seed_db_wal_shm_and_preferences_digests: NOT_RECORDED
owner_method_and_test_barrier: NOT_SET
kill_method_and_exact_command_exit: NOT_RUN
schema_version_before_after: NOT_RUN
canary_revision_and_digest_before_after: NOT_RUN
integrity_check_output: NOT_RUN
reopen_and_retry_observation: NOT_RUN
sanitized_log_or_test_report_ref: NOT_RECORDED
reviewer: NOT_RECORDED
```

Do not fill planned fields with prose estimates. Keep raw DB rows and user identifiers out of receipts. A failed or absent run remains `NOT_RUN`/`BLOCKED`, never a pass inferred from the Python model or source inspection.

## Current disposition

J07 cannot start from the current checkout: no exact APK pair or attached Android device is available, no deterministic kill hooks are identified in source, and I06 has no real SQLite oracle result. J02 install-over and H08/J09 candidate binding remain separate prerequisites. Do not change storage schema/writer ownership or touch real account data to prepare this gate.
