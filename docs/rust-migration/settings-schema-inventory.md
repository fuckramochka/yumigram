# H01 — settings, backup and schema inventory

Status: source inventory only, based on the current `optimization` tree. No app data was opened and no production code changed.

## Ownership and persistence

- `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiConfig.java` owns a large typed accessor layer over `SharedPreferences` named `yumigram_config` (`PREFS_NAME`). Keys are named `yumi_*`; many are booleans with explicit defaults, and other stored values include strings, integers and JSON such as UI variant profiles/presets. Preserve key spelling, value type, default semantics and namespace.
- `YumiSettingsRegistry.java` is a discoverability/search registry of boolean settings (`Entry`: resource title, stable string key, section, keywords, getter/setter/default). It is not the complete settings schema: settings outside its visible registry still persist through `YumiConfig` or specialized owners.
- Android Auto Backup is a separate path from the custom `yumigram-settings` JSON export: `BackupAgent.onCreate()` registers `SharedPreferencesBackupHelper` only for `saved_tokens` and `saved_tokens_login`; it does not register `yumigram_config`. `AuthTokensHelper` requests this transport after token updates. Keep this distinct from user-driven settings import/export and verify the credential restore policy independently; do not assume custom settings backup covers these stores.
- API credentials also have separate owners and are not fields in `YumiSettingsRegistry.exportBackup()`: `YumiSecretStore` stores the Gemini key as `yumi_secrets.gemini_api_key` encrypted with its Android Keystore alias, while `YumiDevUpdateManager` stores the GitHub token in `yumi_dev_updates` (encrypted key plus a legacy plaintext migration key). The Gemini key has a legacy plaintext location at `yumigram_config.yumi_ai_api_key`; migration clears it after durable encrypted storage. Preserve these exclusions and migration semantics; the `yumigram-settings` export serializes registry toggles and selected preferences, not these credentials.
- Manual export call path is narrow: `YumiSettingsActivity.beginBackupExport()` stores only the `String` returned by `YumiSettingsRegistry.exportBackup()` in its request object, then writes those bytes to the user-picked document URI. The serializer builds toggles only from `snapshotBooleans()` over `ENTRIES` and constructs the remaining JSON sections explicitly; neither credential getter is called and no SharedPreferences are bulk-copied. This proves exclusion from the current manual export code path, not platform/device backup behavior.
- Dashboard state is account-owner scoped in `yumi_home_<clientUserId>` or `yumi_home_slot<account>` before an account has an ID. It stores `shortcut0..2` and `favoriteSettings`.
- Dock state follows the same owner naming pattern in `yumi_dock_<clientUserId>` / `yumi_dock_slot<account>` and stores an `order` string. Default modules are AI, SAVED, SEARCH, MUSIC, COMPOSE, UPDATES, SETTINGS; unknown names are filtered and an empty valid set falls back to defaults.
- Spaces and equalizer state are delegated to `YumiSpace*` and `YumiPlayerController` owners. These are not all direct fields in `YumiConfig`; preserve their account and owner checks.

## Backup wire format

`YumiSettingsRegistry.createBackup()` emits JSON with `format: "yumigram-settings"`, current `schema: 11`, boolean `toggles`, and structured optional sections. Historical additions visible in parser gates: schema 2 interface profiles; schema 3 dashboard; schema 4 spaces; later gates include dock, badge motion (schema 9), and equalizer curve (schema 10). Do not infer that all historical versions have been exhaustively traced from these gates alone.

`parseBackupData()` bounds input to 65,536 characters and accepts schema 1–11. It validates booleans against current registry entries; unknown/retired toggle keys are ignored, but rejects a backup with no compatible settings. It validates profile compatibility, dashboard shortcut count/ranges/uniqueness, and typed fields for later sections. Legacy privacy keys in pre-11 backups are explicitly inert (`REMOVED_PRIVACY_KEYS`).

Applying `BackupData` updates registered toggles, equalizer curve, badge motion, UI profiles, dashboard shortcuts/favorites and dock, and applies spaces only when the owner fingerprint matches. Per-section `has*` fields preserve backward compatibility for absent old-schema sections. Several separate preference stores/editors are involved; no single atomic transaction spans the full restore.

## Compatibility constraints

- Keep `yumigram_config`, all legacy key strings, primitive types, JSON structure and defaults stable.
- Keep `favoriteSettings`, shortcut IDs and dock module names stable; normalization/filtering behavior is part of the persisted contract.
- Do not restore removed privacy toggles from old backups. Unknown keys must not become active merely because an importer accepts them.
- Account-owned dashboard/dock/spaces must not cross accounts. Preserve `slotN` fallback and spaces fingerprint check.
- Backups can be partial by schema. Missing sections mean “not present in this backup,” not “clear current value.”
- UI profiles and equalizer curves have specialized serialization/validation APIs; do not bypass them with generic key copying.

## Existing evidence and gaps

- Source: `YumiConfig.java`, `settings/YumiSettingsRegistry.java`, `style/UiVariantProfile.java`, `style/YumiSpaceOrder.java`, `style/YumiSpaceLabels.java`, `style/YumiSpaceIcons.java`, and `player/YumiPlayerController.java`.
- Android backup source: `BackupAgent.java` transports `saved_tokens` and `saved_tokens_login` via the platform helper; `yumigram_config` is not in that helper. This is an owner/store relationship, not evidence that backup/restore ran.
- `Tools/check_removed_privacy_settings.py` builds a synthetic harness from production parser/backup methods and checks legacy retired privacy filtering plus current backup behavior. `Tools/check_settings_backup_preview.py` checks preview owner mismatch behavior. These do not establish full restore parity, crash safety or every schema version.
- This is not a complete key/type catalog for all `SharedPreferences` or all account slots. A generated inventory of every callsite, exact default/type, read/write owner and migration history is still required.
- No full schema 1–11 fixture corpus, round-trip property coverage, interrupted multi-store restore test, process death/restart test, or on-device account-switch test was established in this task. Separate stores mean crash consistency needs explicit treatment before any backend migration.
