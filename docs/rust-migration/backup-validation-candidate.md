# H03 — backup validation candidate

Status: isolated candidate audit; no Rust or Android production change proposed yet. The authoritative format is already implemented by `YumiSettingsRegistry.parseBackupData` and `BackupData`; adding a second validator before an FFI boundary is selected would create two parsers whose acceptance could drift.

## Exact source oracle found

- `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/settings/YumiSettingsRegistry.java`: `exportBackup`, `parseBackupData`, `BackupData`, and `applyBackup(BackupData)`.
- Export writes format `yumigram-settings`, schema 11, toggles, interface profiles, dashboard, spaces plus owner fingerprint/order, action dock, badge motion and equalizer curve. Account-local chat IDs and saved media are excluded.
- Parser accepts schemas 1–11 and applies schema-gated compatibility rules. It caps input at 65,536 characters and toggle count at 64; validates known boolean keys, profile JSON, dashboard/favorites, space ownership/order/labels/icons, dock module membership/uniqueness, badge motion 0–2, and equalizer frequency/gain bounds.
- `Tools/check_removed_privacy_settings.py` extracts and executes the current production parser against synthetic JSON plus the exact validation helpers. It requires `HOST_JUNIT_CLASSPATH` containing an `org.json` JAR. That script is an exact-source oracle for the parser subset it extracts, not proof of export/import UI behavior or storage atomicity.
- `Tools/check_yumior_backup_lifecycle.py` checks request ownership/lifecycle with generated harness code; its parser is a stub, so it is not a schema oracle.

## Safe candidate boundary

If a later Rust caller needs preflight validation, define an owned DTO and a read-only validator that returns structured errors. It must not read preferences, mutate SQLite, call `applyBackup`, export account secrets, or accept a payload rejected by the Java oracle. Keep actual apply in the existing Java owner. Compare old schemas 1–11, current schema 11, malformed input, stale/retired keys and all nested bounds before considering any selector.

Do not copy limits from this note into a second implementation as the contract: extract fixtures and differential expected outcomes from the current parser first. Include invalid type, missing field, duplicate/order mismatch, oversized input/counts, unknown or removed toggle, old-schema migration, and full valid export-shaped payload. Preserve `userconfing` namespace and keep backup parsing separate from wallet/key backup.

## Remaining evidence

- No standalone cross-language validator or differential corpus exists yet.
- The exact-source script cannot run here unless the `org.json` host JAR is supplied; no results are claimed.
- Need generated Java-oracle fixtures for each schema gate and malformed boundary, plus property/fuzz cases with resource caps.
- Existing apply path spans preferences and account-scoped stores; H03 validation must end before any write. H08/device/rollback acceptance remains outside H03.
