# H09 — аудит приватної діагностики

Стан: статичний аудит source на гілці `optimization`; runtime і фактичні log exports не перевірялись. Секрети, signing material і дані акаунтів не читались.

## Підтверджені межі

- `YumiDiagnostics` зберігає тільки timestamp і enum події; API не приймає довільний payload. Запис вимкнений за замовчуванням через `enabled=false`; сховище `yumi_diagnostics`, TTL 7 днів, межа 250 подій. Джерело: `TMessagesProj/src/main/java/org/telegram/messenger/yumigram/YumiDiagnostics.java`.
- Fatal details зберігають class/method/line і до трьох причин/десяти frames на причину; exception message і locals не записуються. Handler обгортає попередній handler і передає йому crash далі.
- `YumiNativeCrashReport.readLatest` документовано як explicit local-consent, worker-thread operation. Обмежує читання main-process native crash поточним package/UID, одним найновішим однозначним записом і тижнем; parser повертає summary. Помилки читання повертають `UNAVAILABLE`, без logging throwable у цьому класі.
- Update manager записує enum-події через `YumiDiagnostics`, а також викликає `FileLog.e(TAG, exception)` у fetch/check/download та частині installer paths. Значення callback при download може бути `getLocalizedMessage()` exception, якщо воно непорожнє. Джерело: `.../yumigram/update/YumiUpdateManager.java`.
- `NativeLoader` записує exception через `FileLog.e`, для частини помилок робить `printStackTrace()` та додає текст exception до локального рядка завантаження. Це окремий шлях від opt-in `YumiDiagnostics`.
- Поточний source має `PLUGIN_ERROR` callsites у `TMessagesProj/src/main/java/org/telegram/ui/YumiSettingsActivity.java`, `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PythonPluginsEngine.kt`, `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginTestSession.kt`, `TMessagesProj/src/main/java/org/telegram/ui/Components/UniversalFragment.java` і `TMessagesProj/src/main/java/org/telegram/ui/Components/UniversalAdapter.java`. Наявність callsites не підтверджує runtime запис: події `YumiDiagnostics` залежать від її opt-in, а `PluginTestSession` має окремий стан запису; див. `h09-diagnostics-evidence-audit.md`.

## Ризики й точкові дії

1. `FileLog.e(TAG, exception)` може містити exception message/stack залежно від реалізації `FileLog` і типу винятку. Перевірити `FileLog` serialization/export/retention та конкретні URL/HTTP exception тексти; не включати raw exception у user-exported diagnostics без scrubber. До завершення перевірки використовувати сталі коди помилок у consent-gated звіті.
2. Update callback показує localized exception message. Зіставити повідомлення з URL/config inputs у тестах; якщо може витекти повний URL або непередбачений текст, віддавати лише відомий локалізований код/стан. Не змінював поведінку без тестового підтвердження.
3. `NativeLoader` `printStackTrace()` може дублювати деталі поза app FileLog. Визначити, чи потрапляє stderr у production diagnostics на підтримуваних Android версіях; прибирати/редагувати лише після перевірки cold-start fallback і crash breadcrumbs.
4. Plugin enum event поки не дає доказу, що plugin diagnostics реально записуються. Побудувати synthetic plugin failure test і довести opt-in, відсутність plugin payload/exception message та bounded retention перед додаванням callsite.
5. Для native tombstone summary окремо звірити parser output fields і екран/експорт з consent state; цей аудит не перевіряв повну UI передачу або фактичну redaction.

## Відсутні докази

- Точний `FileLog` файл/відправлення/retention policy для цих компонентів і перевірка export path.
- Runtime перевірки для diagnostics disabled/enabled/clear, updater exception, native loader failure і plugin failure.
- Перевірка native tombstone summary на синтетичних traces; реальні crash traces не відкривались.
- Інструментовані receipts із точним APK та device/OS версією.

Жодних production змін не зроблено; це інвентаризація та конкретні наступні перевірки, а не висновок про фактичний витік.
