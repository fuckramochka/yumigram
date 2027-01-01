# J07 source-owner crosswalk

J07 stays **NOT RUN**. This crosswalk identifies source-owned boundaries and harness gaps; it does not assert crash recovery or authorize touching real account data.

## Owners and observable boundaries

| Boundary | Source owner | Relevant behavior | J07 implication |
|---|---|---|---|
| Account database | `MessagesStorage` | `getInstance(slot)` holds one instance per `UserConfig.MAX_ACCOUNT_COUNT`; constructor starts `openDatabase()` on its storage queue. DB path is `filesDir/cache4.db` for slot 0 and `filesDir/accountN/cache4.db` for other slots. WAL and SHM sidecars are separate files. | A scenario must use a dedicated application data namespace and synthetic slot fixtures. Do not call the production singleton against an owner profile. Hash the DB, `-wal`, and `-shm` seed set together. |
| Transactions | `MessagesStorage` / `SQLiteDatabase` | Many write sites call `beginTransaction()` and `commitTransaction()`. A storage queue exists, but transaction boundaries are spread across methods; the current source does not expose J07's seven named kill markers. | A kill between update/commit or commit/ack needs a test-only, source-local barrier at the particular write path. Killing after a guessed sleep is not a deterministic transaction receipt. |
| Open, migration, recovery | `MessagesStorage.openDatabase()`; `DatabaseMigrationHelper` | Open sets WAL pragmas, checks `PRAGMA user_version`, upgrades older versions, and may run malformed-database cleanup/recovery. `recoverDatabase()` closes and reopens the DB after helper recovery. | Reopen tests must preserve the original schema version and recovery outcome. A test that deletes/recreates a malformed fixture cannot count as successful recovery. Cover at least one supported old-version fixture separately from current schema. |
| Account state | `UserConfig`, `MessagesController`, `MessagesStorage` | Account slots and user/config lifecycle are distinct from individual storage queues. Existing source audits have not established a general cross-process account-generation token at every apply boundary. | J07-4 needs an explicit account-switch event and a test hook immediately before the late result is applied. Assert the captured slot and active owner together; do not infer safety from a request-local counter alone. |
| Settings import | `YumiSettingsActivity` → `YumiSettingsRegistry` and `YumiConfig` | Import is read/parsed on a worker, then previewed and applied after a UI confirmation. Backup requests capture account and settings owner, and `backupAccountIsCurrent()` checks request identity, activity lifetime, account, and owner before delivery. `applyBackup()` writes multiple SharedPreferences/config stores; it is not one atomic transaction with `MessagesStorage`. | J07-6 must inject termination at observable stages inside the apply path and reopen both stores. The expected policy is not specified by these sources; record the observed partial state instead of assuming atomic restore or inventing repair semantics. |
| Android backup | `BackupAgent` | Framework helper registers only `saved_tokens` and `saved_tokens_login` SharedPreferences. It does not provide an app-wide atomic backup/rollback of `MessagesStorage` plus Yumi settings. | Do not use Android Auto Backup as the J07 recovery oracle. |
| APK install | Android Package Installer / J02 flow | J02 requires exact package and signer-compatible baseline/candidate APKs, synthetic canaries, and a supported version-compatible rollback path. No APK/device receipt exists. | J07-7 is an artifact/install gate separate from DB crash tests. `install -r` or a source-level rollback note is not proof that schema/data survived an upgrade. |

## Hook and evidence matrix

| J07 case | Source point that must be instrumented | Evidence missing now |
|---|---|---|
| 1: before SQLite commit | Named test-only barrier after synthetic row mutation and before the actual commit in one selected `MessagesStorage` write method | No barrier API; no isolated DB seed; no process-kill/reopen receipt; no integrity-check output. |
| 2: commit before acknowledgement | Barrier immediately after commit and before callback/ack delivery | No deterministic post-commit hook or retry operation ID tied to a production write path. |
| 3: cold restart after commit | External harness terminates the dedicated process after commit, then launches the same test namespace | No exact APK/device; no before/after schema version and canary digest. |
| 4: slot switch during in-flight read | Gate the read result between storage callback and caller apply; switch to synthetic slot B before releasing slot A result | No identified end-to-end generation token or test barrier at the apply boundary. |
| 5: repeated logout/cleanup | Isolated slot cleanup entry point followed by reopen of a different synthetic slot | Cleanup surfaces span prefs, user config, controller state and DB; no all-owner idempotence receipt exists. |
| 6: prefs/SQLite split | Test-only barriers after each source-owned preferences/config write stage and before/after any DB stage | Restore currently crosses multiple stores without a shared transaction. There is no documented crash-recovery policy to assert. |
| 7: install-over rollback | External harness records baseline/candidate identity, install result, canaries, and only a Package Installer-supported rollback | No APK bytes, signer evidence, compatible rollback artifact, or attached device. |

## Safe harness shape

- Use a dedicated test package/process or equivalent isolated app data root; use only synthetic slots and freshly generated fixtures. Current static APIs include `MessagesStorage.getInstance(slot)`, a storage queue accessor, and `getDatabase()`, but that does not by itself isolate a test from the app's normal files directory.
- Introduce deterministic crash barriers only in test-scoped code or a dedicated instrumentation seam. The external controller must kill the target process at a named barrier; throwing an exception or closing SQLite is not process death.
- Record fixture seed/hash, DB plus WAL/SHM hashes, `user_version`, slot label, and bounded canary digest. Never print or copy raw database rows or user preferences.
- Reopen through the real owner and migration path. Capture errors and recovery path, including any cleanup/recreate branch. A newly created DB after destructive recovery is a failure unless that is the source-verified expected policy for that fixture.
- Keep store-local results separate. A successful SQLite commit says nothing about preferences, and a completed `applyBackup()` call does not establish cross-store atomicity.
- Bind install receipts to the exact baseline and candidate APK SHA-256, package/version/ABI and signer fingerprint. Leave all fields **NOT RUN** until a physical-device run exists.

## Disposition

J07 remains **NOT RUN / NOT SATISFIED**. The next concrete prerequisite is a dedicated synthetic application-data harness with deterministic kill barriers at source-owned transaction and restore boundaries. Current source does not define a cross-store recovery policy or provide those barriers; these are open design/test-harness items, not assumptions to encode into expected results.
