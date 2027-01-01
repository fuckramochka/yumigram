# H03 restore atomicity review

Status: **source-only / NOT RUN**. This note narrows the H03 restore boundary against H10.7–H10.8 and J07; it does not claim atomicity or define a repair policy.

## Observed write boundary

`YumiSettingsRegistry.parseBackupData()` is a pure parse/validation step. `YumiSettingsActivity` reads and parses on a worker, previews on UI, then calls `applyBackup()` only after confirmation and a fresh request/account/owner check. `applyBackup()` writes several preference/config owners and applies account-scoped spaces separately. `MessagesStorage` is a separate SQLite/WAL owner. No shared transaction spans these stores. Android `BackupAgent` does not make this operation atomic; its explicit preference registration is narrow.

Consequently, a successful parser result or returned `applyBackup()` call cannot by itself establish process-death safety, rollback, or cross-store atomicity.

## Recovery observations required

Use a dedicated synthetic app-data namespace, an exact candidate APK identity and deterministic test-only barriers. Record each store independently; do not infer one store's outcome from another.

| Injection boundary | Record after cold reopen | What it can establish |
|---|---|---|
| Before first preference/config write | Settings store canary/revision; SQLite canary/revision; schema version | Whether no-write behavior holds before apply begins |
| Between each settings/config write stage | Per-store synthetic revisions and observed restore stage | Which preference/config writes persisted; never assume all-or-none |
| Before and after the SQLite transaction commit | DB canary/count, `user_version`, integrity-check result; WAL/SHM seed and post-run hashes | SQLite transaction behavior only, not preference rollback |
| Between settings apply and account-space apply | Account slot alias, owner fingerprint result, per-store revisions | Whether account-scoped data remains isolated and how partial restore appears |
| After apply returns, before UI acknowledgement | Reopened settings and DB canaries; repeated same synthetic import outcome | Persistence and retry behavior; requires an observed Java baseline |
| During account switch / stale result | Captured slot, user, request/activity token, owner at apply; A/B canaries | Stale delivery rejection only if a source-owned apply barrier exists |
| Repeated cleanup or install-over rollback | Per-store canaries plus exact baseline/candidate package, version, ABI and signer evidence | J07 cleanup or J02 package rollback separately; neither implies cross-store atomicity |

For each case include source/tree and fixture hashes, APK SHA/package/version/signer, device fingerprint/API/ABI, named barrier, external kill method, command and exit status, before/after store-local canary digests, observed migration/recovery path, and reviewer. Keep raw preferences, DB rows, user IDs, and secrets out of receipts.

## Gate implications

- H10.7 requires real `MessagesStorage` SQLite/WAL and preferences operations in an isolated namespace; I06's in-memory model is not evidence for this.
- H10.8/J07 require deterministic kill barriers at source-owned boundaries and cold reopen through the real storage/migration owners. Orderly close or an exception is not process death.
- A partial multi-store state is an observation, not permission to invent rollback/repair semantics. Expected outcomes must first be established against current Java/SQLite behavior and an explicitly owned recovery policy.
- H03, H10, and J07 remain **NOT RUN / NOT SATISFIED**. No application writes, database tests, process-kill runs, APK installs, or device checks were performed for this review.
