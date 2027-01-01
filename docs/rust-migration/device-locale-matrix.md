# J03 — матриця пристроїв і локалей

Статус: підготовка матриці за репозиторієм. Фізичні пристрої, встановлення APK і виконання Android instrumentation тут не підтверджені.

## Підтверджено в checkout

- Android modules мають flavors/build types, які треба включити в acceptance: `TMessagesProj_App` має `bundleAfat` і `afat`, build types `debug`, `standalone`, `release`; `TMessagesProj_AppStandalone` має `afat`, `debug`, `standalone`; окремо існують Huawei/HockeyApp/Test modules. Див. `TMessagesProj_App/build.gradle`, `TMessagesProj_AppStandalone/build.gradle`, відповідні `TMessagesProj_AppHuawei/build.gradle`, `TMessagesProj_AppHockeyApp/build.gradle`, `TMessagesProj_AppTests/build.gradle`.
- У перевірених app flavors заданий `abiFilters "arm64-v8a"`; це підтверджує лише ці flavor declarations, а не всі опубліковані артефакти чи підтримувані ABI. `TMessagesProj/build.gradle` має ще власні налаштування; звірити фактичний merged APK до висновків.
- `TMessagesProj_App`/Standalone обмежують packaged resources через `localeFilters += ["zz"]`. Перелік наявних базових `values-*` у `TMessagesProj/src/main/res`: ar, az, be, ca, cs, de, es, fa, fi, fr, hr, hu, in, it, iw, ja, kk, ko, ms, nb, nl, pl, pt-rBR, ro, ru, sk, sr, sv, tr, uk, uz, zh-rCN, zh-rTW. Є також `values-night`, `values-sw600dp`, `values-sw720dp` та версійні ресурсні каталоги. Каталог на диску не доводить повноту перекладу або те, що він увійшов у зібраний APK.
- Existing UI acceptance в `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` вимагає light/dark/custom accent, app language, orientation; landscape/tablet перевіряються окремо. Picker/interface smoke інструкції є в `STYLE_PICKER_SMOKE.md`; це інструкції, не receipt виконання.
- У `TMessagesProj_AppTests/src/androidTest` є Profile V2, accessibility, wallet, database, wallpaper та інші instrumentation тести. Наявність тестових класів не засвідчує їх запуск у цьому середовищі.

## Матриця запуску

| Вісь | Мінімальні значення | Статус / доказ |
|---|---|---|
| Android середовище | фізичний ARM64 телефон; ARM64 emulator; API 24/minSdk; поточний API 36/target; великий екран tablet | Жоден конкретний пристрій/API run не зафіксований. Обрати конкретні model/API/build fingerprint у receipt. |
| APK variant | кожен реально підтриманий release flavor; debug для інструментованого діагнозу; Huawei/Hockey тільки якщо входить у релізну підтримку | Flavor declarations є в Gradle; повну матрицю релізу з workflow/artifact ще звірити. Не встановлювати debug як доказ release parity. |
| Мова | uk, ru, en; додатково ja, ar або fa, zh-CN, zh-TW, pt-BR | Ресурси uk/ru та перелічені каталоги знайдені. English fallback і RTL для ar/fa треба перевірити на екранах. Переклад/збірка не доведені лише за каталогом. |
| Напрямок і розмір | LTR; RTL; font/display scale default і large; portrait/landscape | Є вимога acceptance для orientation, але конкретного результату немає. Перевірити обрізання, порядок, touch bounds і доступність. |
| Тема | light, dark, custom accent; reduced motion | Критерії light/dark/accent є у Yumior acceptance. Reduced-motion для Rust/animation parity лишається перевірити за реальною системною настройкою. |
| Дані/акаунт | чистий synthetic fixture; оновлення поверх попереднього build; перемикання акаунтів | Тільки synthetic тестові дані. Не використовувати реальні акаунти. Потрібні install-over та account isolation receipts. |

## Рекомендований запис результату

Для кожної комірки зберігати: device model, Android/API/build fingerprint, ABI, variant/version/package/certificate digest, locale, system/app font scale, display size, orientation, theme/accent/motion, test command, exact test names, pass/fail/log artifact і відомі пропуски. Не узагальнювати один телефон на всю матрицю. Позначати `NOT RUN`, якщо команда чи фізичний запуск відсутні.

## Невідоме для закриття J03

1. Які flavor/build type реально підтримуються і публікуються зараз (звірити CI workflows та точні APK/AAB artifacts).
2. Які саме фізичні телефони/emulators доступні й які API/ABI вони покривають.
3. Чи входять усі перелічені locale resources в кожний артефакт і чи пройдені RTL/large-font checks.
4. Запуски instrumentation/smoke та install-over потребують відповідних SDK/device і receipts; жодного результату тут не заявлено.
