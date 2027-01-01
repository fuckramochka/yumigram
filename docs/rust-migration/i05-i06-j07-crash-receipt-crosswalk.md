# I05 / I06 / J07 crash receipt crosswalk

**Disposition: NOT VERIFIED.** The reducer, in-memory transaction model, and J07 kill/reopen matrix describe separate layers. None proves a durable production transaction or crash-recovery result.

## Transaction and effect boundary

| Stage | Current owner or candidate | Durable boundary | Evidence now | Missing receipt |
|---|---|---|---|---|
| Pure state reduction | Rust I05 reducer | None; state, held revisions, seen IDs, and pending intents live in process memory | Static source review; synthetic I04 traces | Java oracle output for conflict/order/cancel/overflow/owner-change cases; candidate-vs-Java differential receipt |
| SQLite mutation | Java `MessagesStorage` on its storage queue | SQLite transaction commit, WAL/SHM durability, and `user_version` migration/recovery | Source ownership and WAL/migration paths inspected | Isolated DB seed hashes; named pre-commit and post-commit barriers; process-kill receipt; cold-reopen result and `PRAGMA integrity_check` |
| Intent dispatch | No production mapping for I05's synthetic intent kinds | Not defined; reducer has no executor or durable outbox/dispatch record | Static owner crosswalk only | Named Java executor per real intent; ordering/idempotency policy; commit-to-dispatch crash receipt |
| Settings/preferences restore | `YumiSettingsActivity` / registry and `YumiConfig` across multiple stores | No common SQLite transaction across preference/config stores | Source crosswalk says apply is multi-store and non-atomic | Per-store state before/after kill, observed partial-restore policy, cold-reopen receipt; do not assume atomic restore |
| Account switch or logout | `AccountInstance`, `UserConfig`, controllers and storage slots | Account slot/owner state is distinct from callback/request-local generations | Existing owners mapped; no general monotonic session token established by reviewed APIs | Synthetic A→B slot switch while a delayed result is held; captured slot/user/session identity; stale-result rejection at apply boundary |
| Install-over and rollback | Android package installer plus J02/J07 harness | Package install/rollback, separate from DB commit | QA plan only | Baseline/candidate APK SHAs, signer/package/version/ABI, device receipt, canary state before/after, installer-supported rollback result |

## Candidate-only reducer hazards

The current reducer's `held` map keeps the first event for a revision and may drop a competing event while still reporting it as held. Draining held work does not revalidate a changed public owner state. Revision increment can overflow. A failed cancellation is both reported applied and ignored, and duplicate intent IDs have unclear semantics. These are candidate behaviors requiring a real Java contract; they are not assumptions to encode into SQLite recovery.

The in-memory I06 model copies a map to simulate commit and rollback. It has no SQLite handle, WAL, migration, Android process lifecycle, or durable dispatch record. Passing its model cases would not establish the transaction boundaries above.

## Minimum receipt bundle for a future isolated run

1. Pin source revision, exact APK SHA-256, signer/package/version/ABI, fixture manifest/hash, tool versions, exact command, and exit status.
2. Create a dedicated synthetic app-data namespace. Hash the DB seed together with `-wal` and `-shm`; record slot alias, initial `user_version`, and bounded canary digest. Never use a real account database or expose rows/preferences.
3. For each named source-owned barrier, record barrier ID and order, external process-kill confirmation, process exit, cold reopen through `MessagesStorage`, migration/recovery path, resulting schema version, `PRAGMA integrity_check`, and canary digest.
4. Keep store-local outcomes separate: SQLite commit does not prove preference/config durability, and a completed restore callback does not prove cross-store atomicity.
5. Bind J02 install/rollback evidence to the same exact baseline and candidate APK identities; a DB-only harness cannot stand in for package-install behavior.

Current state: all I05/I06/J07 runtime and differential receipts are absent. Do not claim exactly-once effects, atomic settings restore, successful process-death recovery, or rollback parity from the present static/model artifacts.
