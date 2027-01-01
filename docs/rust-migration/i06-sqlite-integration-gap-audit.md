# I06 — SQLite integration gap audit

**Disposition: PARTIAL / NOT VERIFIED.** I06 has a synthetic transaction oracle and proposed invariants. It does not exercise SQLite, `MessagesStorage`, Android process death, or schema migrations.

## Evidence in the tree

- Backlog I06 requires synthetic transaction/restart fixtures, one authoritative SQLite writer, no schema reset, and crash/rollback invariants; it depends on I05 and A05.
- `Tools/rust-migration/fixtures/storage-transactions.json` defines five candidate cases: crash before commit, crash after commit before acknowledgement, a split preferences/database restore, stale account result, and reopen after process death. The fixture explicitly labels these as proposed expectations, not observed app behavior.
- `Tools/rust-migration/storage_model.py` is a small in-memory Python model. It copies a dictionary to simulate commit/rollback and compares account plus generation for stale results. It has no SQLite handle, durable file, Android lifecycle, or schema logic. Existing four checks (reported by its candidate notes) therefore validate only model expectations.
- `MessagesStorage.java` is the production owner: it stores an `SQLiteDatabase`, opens account-specific storage instances, enables WAL at source lines 328–331 and 443–446, and invokes `DatabaseMigrationHelper.migrate` at lines 1314–1318. Source confirms the existing owner and migration path; it is not evidence that crash invariants pass.
- `db-process-death-rollback-qa.md` defines seven desired kill/reopen cases and a receipt template. It marks the suite NOT RUN; there is no exact APK/device receipt, isolated SQLite fixture run, or migration result.

## Remaining proof

1. Map each candidate scenario to an existing `MessagesStorage` operation and a source-backed expected result. Keep the preferences/SQLite split case open if there is no established recovery policy; do not invent atomicity across stores.
2. Build an isolated synthetic harness using the real storage owner and temporary database/preferences. Inject external process death at explicit durable boundaries, then cold-reopen and inspect bounded canaries, schema version, and `PRAGMA integrity_check`.
3. Prove retry idempotence after commit-before-ack, account-slot isolation after a switch, no schema reset, and supported migration/downgrade behavior. Preserve fixture and APK hashes plus kill/reopen logs in each receipt.
4. Keep all fixtures synthetic and isolated. Do not access real account storage or change schema/writer ownership as part of this audit.

I06 cannot close from the current model alone. J07 is the dependent execution gate and also remains NOT RUN; its report requires exact APK identity and device receipts. No SQLite run, test, or Android runtime check was performed for this audit.
