# A05 source check — concrete ownership additions

Static source review only. No user data, preference values, database files, tests, or runtime state were read.

## Confirmed source facts to carry into the contract

- Account capacity is four slots (`MAX_ACCOUNT_COUNT = 4`), with the default configured count set to three. `UserConfig` uses the legacy `userconfing` preference file for slot 0 and `userconfig{slot}` for slots 1–3 (`UserConfig.java:27–28,421–425`). Preserve the misspelled slot-0 name.
- Slot 0 and the “global” `MessagesController` accessors alias the same unsuffixed backing stores: `Notifications`, `mainconfig`, and `emoji`. Slots 1–3 use the corresponding suffixed names (`MessagesController.java:1620–1627`). A global-versus-account table must mark slot 0 as an alias, not an independent namespace.
- `MessagesStorage` puts slot 0’s `cache4.db` in the fixed files directory and slot N>0’s database under `accountN/cache4.db`; WAL and SHM files follow that directory (`MessagesStorage.java:313–319`). This makes the account-slot mapping a path contract as well as a singleton-array index.
- The `BackupAgent` preference helper explicitly registers only `saved_tokens` and `saved_tokens_login` (`BackupAgent.java:11–14`). This is evidence about those registered preferences only; it does not establish complete backup, restore, or exclusion behavior for other namespaces.
- `SharedConfig` also reads the unsuffixed `userconfing` file directly (`SharedConfig.java:1793–1795`), so `UserConfig` is not the only source-level accessor for that preference namespace.

## Remaining A05 gaps

- `DATA_CONTRACT.md` correctly says it is not a full key registry. The source search finds many preference call sites across `messenger`; no exhaustive map of file name, key, type/default, writer, scope, migration, and cleanup owner is present yet.
- Slot 0/global aliasing is easy to misread in the current separate “global” and “account” rows. Make the alias explicit before using this as an integration contract.
- The database path and slot count are now source-confirmed, but exact table/column inventories and all upgrade/rollback behavior across schema versions remain unenumerated. `LAST_DB_VERSION` alone is not evidence of migration parity.
- BackupAgent’s helper list does not prove which app data Android backs up under every package/OS policy, nor prove restore ordering against account preferences and SQLite.

No implementation or schema changes were made.
