# J02 — install-over baseline (design/status)

**Статус: НЕ ВИКОНАНО на пристрої.** Це підготовка acceptance, не доказ upgrade compatibility.

## Source facts

- `gradle.properties`: `APP_PACKAGE=me.yumigram.app`, version code `7494`, version name `13.5.0` у поточному checkout. Для production baseline з Masterplan очікується flavor `.web`, отже очікуваний application ID `me.yumigram.app.web`; звірити з APK manifest, перш ніж ставити.
- `TMessagesProj_App/build.gradle`: release signing config посилається на локальний signing material. Не читати/виводити матеріал. Upgrade вимагає однакового package ID і signing certificate; fingerprint треба взяти тільки з дозволеного APK через `apksigner verify --print-certs`, не з конфігурації.
- `YUMIGRAM_RUST_MASTERPLAN.md` задає T32 як 13.5.0 (74949), підписаний ARM64 APK та SHA-256 `2c2513…c8ee5f`; це історичні заявлені значення, не локально перевірені байти. Поточний gradle version code 7494 відрізняється від згаданого T32 `74949`; потрібна перевірка mapping/actual APK, не припускати еквівалентності.
- Локальний пошук не знайшов APK/AAB. `adb devices -l` повернув порожній список. Отже package/cert/digest/install result невідомі.

## Preconditions for the real test

1. Retrieve the exact baseline APK from the recorded CI run and a candidate APK built from the tested source. Record immutable download URLs/run IDs and SHA-256 for both.
2. Verify each APK with `aapt/apkanalyzer` (package, version, min/target SDK, ABI) and `apksigner verify --print-certs`; baseline and candidate must have the same application ID and signer certificate. Do not use debug/re-signed APKs as an upgrade substitute.
3. Use a dedicated physical ARM64 test device with a clean synthetic test profile. Record Android build, ABI, available storage, install source, and APK hashes. Never use owner account or personal data.
4. Install baseline, launch it, seed only synthetic account/config state, and record nonsecret canary values: account-slot count, synthetic folder IDs, settings values, player state and a generated database fixture digest. Do not dump database contents.
5. Install candidate with `adb install -r candidate.apk` (no uninstall/clear-data). Verify install succeeds, launch succeeds, account remains logged in only if the synthetic harness supports it, canary values survive, and no unexpected DB schema/version reset occurs. Capture logcat filtered to test tags; redact identifiers.
6. Reopen each route and compare settings, synthetic chats/folders, media fixture index and plugin/updater smoke where applicable. Record failures and exact APK hashes. Repeat baseline → candidate on fresh synthetic state at least three times.
7. Test rollback only with an APK whose versionCode is installer-compatible and signer matches. Do not downgrade with `-d` as a substitute for a supported release rollback. Prefer same-version feature-flag fallback for backend rollback.

## Evidence receipt (fill only after execution)

| Field | Required value |
|---|---|
| Baseline/candidate SHA-256 | Missing |
| Package/version/ABI | Missing; inspect both APKs |
| Signer certificate fingerprint | Missing; inspect both APKs |
| Device/build/storage | Missing; no connected device |
| Synthetic seed and canary digest | Missing |
| `install -r` result and launch | Not run |
| Preservation checks / logs | Not run |
| Rollback-compatible artifact/result | Missing |

## Current disposition

J02 is **NOT_STARTED / plan only** under backlog definition (“upgrade tests on synthetic accounts”). This document does not mark the task complete. Needed next: exact CI APK retrieval, candidate artifact, connected dedicated device and synthetic fixture harness. No APK was installed and no user data was accessed.
