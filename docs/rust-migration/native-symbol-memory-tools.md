# B07 — native symbols та memory tooling (статичний аудит)

## Поточні джерела

- `TMessagesProj/build.gradle`: `ndk.debugSymbolLevel = 'FULL'` задано для debug, HA_private, HA_public, HA_hardcore, standalone та release. Це конфігурація пакування symbols, але не перевірка фактичної повноти ELF/DWARF у зібраному APK.
- `Dockerfile`: копіює native outputs у `TMessagesProj/build/outputs/native-debug-symbols`; сама наявність каталогу в команді не доводить, що Gradle згенерував symbols для кожного ABI.
- `Tools/QA-NATIVE-CRASH.md`: вимагає exact binary/build ID/ABI match до symbolization і забороняє робити attribution зі старого або невідповідного build. Описує обмежене отримання native diagnostics, без збору raw tombstone.
- У локальному checkout доступні `/usr/bin/readelf`, `/usr/bin/addr2line`, `adb`; `llvm-readelf`, `llvm-addr2line`, `simpleperf` не знайдені. Немає локально створеного debug symbols artifact для цього baseline, тому команду symbolization на реальному ELF тут не перевірено.

## Пропонований reproducible capture (після build)

1. Зберегти exact commit/tree, variant, ABI, APK SHA-256, native-symbol archive SHA-256 та tool versions разом.
2. Переконатися, що archive містить відповідні `.so` і symbols для кожного фактично зібраного ABI; не припускати матрицю із build script.
3. Для кожного APK `.so` і відповідного unstripped symbol ELF зняти `readelf -h -n -S` і записати ABI/class, GNU build ID, секції DWARF. Build ID має збігатися; ABI та модуль мають відповідати crash report.
4. Лише після match робити symbolization через NDK `llvm-addr2line`/`ndk-stack` із validated module-relative offset. Не використовувати адреси чи offsets без sanitizer/validator із дозволеного діагностичного маршруту.
5. Зберігати symbols локально з обмеженим доступом; у звіт класти лише digest, build ID, ABI, команду й sanitized результат.

## Memory/native інструменти та межі

`QA-NATIVE-CRASH.md` передбачає повторювані idle/active PSS/RSS вимірювання на пристрої та явне відокремлення OS memory-pressure exit від leak diagnosis. У знайдених джерелах немає завершеного sanitizer run або зіставленого native heap profile для поточного baseline. Для C/C++ memory correctness потрібно окремо визначити сумісний NDK sanitizer build/device recipe; не заявляти ASan/HWASan/sanitizer coverage лише з FULL symbols.

## Статус

B07 частково підготовлено як інструментальний опис. Не створено native symbol manifest з реального APK, не перевірено ELF IDs між APK і symbols, не виконано sanitizer або фізичний device memory profiling: збірка/артефакти для цього baseline відсутні в робочому дереві. Це не performance або security pass.
