# H03 — production backup parser source crosswalk

Status: source crosswalk only. No parser or import/export runtime checks were run here.

## Source of truth and ownership

`YumiSettingsRegistry` owns the portable format and pure parse/validation boundary: `exportBackup`, `parseBackupData`, `BackupData`, and `applyBackup`. The export path snapshots known registry toggles, interface profiles, dashboard settings, custom space labels/icons/visibility/order with an account fingerprint, action dock, badge motion, and equalizer curve. It excludes account-local chat IDs and saved media.

`YumiSettingsActivity` owns document-picker and user-confirmation flow. Export uses `ACTION_CREATE_DOCUMENT`, writes UTF-8 JSON on `Utilities.globalQueue`, and reports success only after stream close succeeds. Import uses `ACTION_OPEN_DOCUMENT`, bounds the read at 65,536 bytes, parses on the worker, then previews on UI. Apply occurs only after an explicit preview confirmation and a fresh request/account/owner/view check. Parsing itself does not write preferences or storage. Apply spans multiple owners and preference stores; it is not one atomic transaction.

## Schema gates observed in `parseBackupData`

| Gate | Required shape / compatibility behavior |
|---|---|
| All schemas 1–11 | JSON length ≤65,536 chars; exact format `yumigram-settings`; integer schema 1–11; 1–64 toggles object; known keys must be Boolean; unknown toggle keys are ignored, but at least one compatible key must remain. |
| ≥2 | Nonempty interface profile object, bounded by available styles; each key/style and profile JSON must be compatible. |
| ≥3 | Dashboard has exactly 3 integer shortcuts, unique and in range; favorites array is bounded, unique, and known. Older schemas may contain removed privacy keys, which are accepted then dropped. Pre-11 slot 0 value 0 is accepted and normalized. |
| ≥4 | `spaces` object ≤100 plus equally sized `space_order`; IDs must be canonical positive decimal strings, names sanitized, icons from the supported set, visibility Boolean; order must be an exact permutation. |
| ≥6 | Nonempty action dock list, bounded by defaults plus one legacy entry; only supported unique modules. Legacy `PRIVACY` is accepted before schema 11, then dropped; an all-dropped list normalizes to defaults. |
| ≥8 | Space owner fingerprint is optional only when no spaces exist; if present it must be 24 hex chars. Nonempty spaces require it. Older space IDs cannot prove account ownership. |
| ≥9 | Badge motion is an integer in 0–2. |
| ≥10 | Equalizer curve is an object of at most 64 bands; frequency and integer gain must pass `EqualizerCurvePlan` validators. |
| 11 | Tightened legacy compatibility: dashboard shortcut minimum is 1, removed privacy favorites/dock entries are rejected. |

Schema 5 and 7 do not introduce a separate field parser gate in the inspected method; they retain the preceding shapes. The parser returns a `BackupData` object with `has*` flags so absent pre-gate fields are not applied as present values.

## Error and side-effect boundaries

The parser throws `JSONException` for invalid size/format/schema, empty or incompatible toggles, malformed profiles/dashboard/spaces/order/dock/badge/equalizer fields. The UI import worker catches parse/read exceptions and delivers a generic invalid-backup dialog; it does not expose detailed parser errors. `applyBackup` writes toggles, config, equalizer state, profiles, dashboard, dock, and account-scoped spaces in separate operations. Space values are applied only when the stored owner fingerprint matches the current account and IDs still exist. This confirms a partial-write/crash window across stores; H03 parsing evidence cannot claim atomic import or rollback safety.

## What this crosswalk does not establish

It does not prove Java parser execution, schema-1–11 differential fixtures, export provider behavior, malformed file handling on Android, process death, or post-apply persistence. The existing source-extraction checker has a separate `org.json` host classpath prerequisite; no result is claimed here. Keep Java as parser/apply owner until an exact differential corpus and separately scoped integration evidence exist.
