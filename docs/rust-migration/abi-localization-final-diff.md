# H10 — ABI та локалізація: фінальна diff-матриця

Статус: inventory/design лише. Це не релізний gate verdict; APK, package matrix та instrumentation на пристроях не перевірені.

## ABI evidence

- `TMessagesProj/build.gradle` має `abiFilters "arm64-v8a"` для вказаного release path (рядок 234 на момент аудиту). Інші flavor/buildType комбінації слід перевіряти окремо, а не виводити з цього одного filter.
- `TMessagesProj/jni/prebuild/build_rust_bundle.sh` описує чотири Rust target mappings: arm64-v8a, armeabi-v7a, x86, x86_64. Наявність target у скрипті не доводить, що flavor пакує ABI.
- `docs/rust-migration/plugin-abi-baseline.md` підтверджує наявність source contract checker, але APK/DEX/JVM descriptors для baseline відсутні.
- `docs/rust-migration/artifact-baseline.md` фіксує успішний CI build, але точний APK недоступний; certificate, manifest, native ELF/build IDs не перевірені.
- `docs/rust-migration/device-locale-matrix.md` дає майбутні axes/receipt fields, але фізичний device та instrumentation evidence немає.

## Localization evidence

- Основні Android resources присутні в `TMessagesProj/src/main/res/values/strings.xml`, `values-uk`, `values-ru`, `values-pt-rBR`, `values-nl`, `values-ko`, `values-it`, `values-es`, `values-de`, `values-ar`.
- У checkout є `Tools/check_yumi_localization.py`, `Tools/check_apk_badge_localization.py`, `Tools/profile-tests/check_profile_action_localization.py`, `Tools/standard-tests/check_native_crash_report_locales.py`. Їх наявність не є доказом запуску або повного покриття всіх нових/змінених ключів.
- Native crash report localization має окремий checker у `Tools/standard-tests/check_native_crash_report_locales.py`; потрібно включити його в точний релізний receipt разом з fallback language checks.

## Final diff receipt required

Для кожного release flavor/build type заповнити одну receipt row з: точним HEAD/tree, APK SHA-256, package/version/certificate, manifest permissions/components, фактичним ABI набором, ELF build ID/alignment (у т.ч. 16 KiB gate), comparison з baseline, changed resource keys, translated/missing keys, checker command + exit code, device/OS/language/RTL/font-scale evidence. Unknown = `NOT VERIFIED`.

Порівняти baseline/candidate без секретних signing material: витягти тільки public certificate fingerprint із готових APK; не логувати key values. Не робити висновків за source-level ABI targets, зібраними `.a` файлами або назвою flavor без inspection самого APK.

## Remaining gaps

- Exact T32 APK і кандидат APK для certificate/package/manifest/native ELF diff.
- Реальна матриця всіх опублікованих variant × ABI, page-size/alignment checks і symbols/build IDs.
- Run receipts для кожного зазначеного localization checker та перевірка ключів конкретного candidate APK.
- Review усіх changed resource strings, plural/format placeholders, RTL rendering, fallback behavior і spoken accessibility strings на цільових конфігураціях.
- Фізичні ARM64 та потрібні locale/device проходи з доказами; emulator/static inventory цього не замінює.

Ніяких source або resource edits не зроблено. Надійний фінальний diff можливий після появи exact APK artifacts, збіркового toolchain і доступних device receipts.
