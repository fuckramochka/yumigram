# H01 — current settings/schema source audit

Status: source comparison only; no tests run and no settings data inspected. Compared the existing `settings-schema-inventory.md` with `YumiConfig.java` and `settings/YumiSettingsRegistry.java` in this checkout.

## Findings

| Inventory statement | Current source observation | Assessment |
|---|---|---|
| `YumiConfig` uses `yumigram_config` and `yumi_*` keys | `PREFS_NAME` is `yumigram_config`. The constants include ordinary UI/player/update toggles, strings and numbers, UI profile keys, and AI configuration including `yumi_ai_api_key`. | Correct but intentionally incomplete. Do not describe the full store as boolean settings or assume every persisted value is safe/appropriate for backup. A complete key/type/default/owner inventory remains outstanding. |
| Registry is boolean settings discoverability/search and not the complete schema | `YumiSettingsRegistry.Entry` holds a string key, section, keywords, boolean getter/setter and default. Backup `toggles` are built from the registry entries. Other `YumiConfig` keys and specialized stores are outside that registry. | Confirmed. Preserve the distinction between registered toggle backup and the broader preferences store. |
| Dashboard is owner-scoped and has three shortcuts plus favorites | `currentDashboardPreferences()` chooses `yumi_home_<clientUserId>` or `yumi_home_slot<account>`. It reads `shortcut0..2` and `favoriteSettings`; normalization enforces unique nonzero action IDs 1–5. | Confirmed. The inventory should mention legacy schema behavior: schema <11 may contain shortcut ID 0, which is accepted and normalized; schema 11 requires IDs 1–5. Favorites are registry keys, with retired keys filtered on old schemas. |
| Dock is owner-scoped and defaults to seven named modules | `currentDockPreferences()` follows the same owner/slot naming scheme. Active modules are de-duplicated and unknown values dropped; an empty active set falls back to the seven defaults. Applying the defaults removes the stored `order` value. | Confirmed. Legacy schema <11 may contain `PRIVACY`, which parser accepts but does not retain in active modules. This is a schema migration detail worth adding. |
| Spaces/equalizer have specialized owners | Backup parse/apply delegates space serialization/ownership and equalizer curve state to their specialized APIs. Equalizer enabled toggle is also a registry entry; curve is a separate section. | Confirmed. Distinguish the boolean enable toggle from the separately serialized curve. |
| Backup schema current 11, accepts 1–11; section history summarized | Export writes schema 11. Parser bounds input to 65,536 characters and accepts schemas 1–11. Current code has explicit gates for profiles (2), dashboard (3), spaces (4), dock (6), badge motion (9), and equalizer curve (10). | Confirmed for the listed gates. Do not infer a complete historical chronology for schemas 5, 7, or 8 from this list; source gates show their effective payload handling, but the existing inventory correctly leaves full historical tracing open. |
| Retired privacy fields are inert in old backups | `REMOVED_PRIVACY_KEYS` is consulted for old (<11) toggle/favorite validation; known retired toggle entries are not added to current active values, and retired favorites are not retained. Old dock `PRIVACY` is accepted only as legacy input and omitted from output state. | Confirmed with a useful detail: compatibility acceptance is conditional on schema <11. These names are not reactivated. |
| Applying a backup spans multiple preference owners and is not one atomic transaction | `applyBackup(BackupData)` applies toggles, badge/equalizer, profiles, dashboard, dock and spaces through distinct APIs/stores. | Confirmed. Source inspection does not prove crash consistency or establish exact ordering guarantees across process death. |

## Inventory corrections and additions

No material contradiction was found in the existing H01 report. The following additions would make its compatibility notes more precise:

1. Record schema <11 acceptance and normalization of dashboard action 0; schema 11 requires action IDs 1–5.
2. Record that old-schema retired privacy keys can appear in toggles/favorites and old dock `PRIVACY` can appear, but all are filtered from resulting active state.
3. Make clear that `YumiConfig` contains non-toggle values, including AI provider/model configuration and an API-key field. The registry/backup scope is not equivalent to copying the whole preferences file; the inspected current backup exporter lists its own sections and does not export those AI string fields.
4. Keep complete key/type/default and ownership enumeration open. The source inventory here is not an exhaustive callsite scan of every `SharedPreferences` namespace or all migrations.

## Remaining source-level gaps

- No generated catalog reconciles every `YumiConfig` constant/accessor and direct preference callsite with exact primitive type, default, owner and migration history.
- No complete historical schema 1–11 fixture corpus or exhaustive source-derived change log is present in this audit.
- This review does not establish backup/import UI behavior, owner-switch behavior at runtime, crash consistency, process-restart behavior, or device acceptance.
