# A05 — інвентар локальних даних

Статичний огляд вихідного коду на `optimization` (HEAD `c350160e9`). Реальні бази, акаунти й секрети не читались. Це карта контрактів, а не повний schema dump; невідоме позначене явно.

## Власники й namespaces

| Дані | Власник / namespace | Типи та доказ |
|---|---|---|
| Обліковий стан акаунта | `UserConfig`; акаунт 0 — legacy SharedPreferences `userconfing`, інші — `userconfig{account}` | Android primitive prefs і серіалізований auth/config стан; `UserConfig.java:getPreferences`, `saveConfig`, `loadConfig`. Ім'я з помилкою `userconfing` — контракт сумісності. |
| Глобальні параметри | `MessagesController.getGlobalMainSettings()` та global notification/emoji | SharedPreferences: Boolean/Int/Long/String/Set/BLOB-encoded values; `MessagesController.java:1576–1600`, статичні settings accessors. Точний повний key registry відсутній. |
| Налаштування на акаунт | `MessagesController.getMainSettings(account)`, notifications і emoji settings | окремі account-scoped `SharedPreferences` через `MessagesController` instances; `AccountInstance` повертає account-local notifications settings. Перелік усіх імен файлів треба витягнути з constructor/init. |
| Галерея та виключення | `mainconfig`, `SaveToGallerySettingsHelper` і префікси `USERS_PREF_NAME_account` / group equivalent | SharedPreferences primitives + encoded dialog exceptions; `SaveToGallerySettingsHelper.java:117+`. |
| Основна локальна історія/кеш | `MessagesStorage` singleton на слот акаунта, файл `cache4.db` | SQLite: таблиці для messages/dialogs/users/chats/topics/media та ін., багато полів `INTEGER`, `TEXT`, `BLOB`; `MessagesStorage.java:123,317,330+`, `createTables` (прибл. 360–810). Storage API отримується через `AccountInstance.getMessagesStorage()`. |
| Поточна схема БД | `MessagesStorage.LAST_DB_VERSION = 188`; версія в `PRAGMA user_version` | `MessagesStorage.java:123`, відкриття читає версію і відхиляє 0, міграції — `start/ migrateDatabase` близько 1314+. Створення таблиць виставляє user_version до 188. |
| Системні/допоміжні дані | напр. `systemConfig`, `shortcut_widget`, `simbind_diag{account}`, `saved_tokens` | Не всі account-scoped; приклади `FilesMigrationService`, widgets, `SimBindDiagnostics`, `BackupAgent`. Це доказ, що data contract має охопити Android components, не лише core controllers. |

## Інваріанти для міграції

- Не міняти назви SharedPreferences, ключі, типи значень, defaults, кодування чи account-slot mapping без сумісного dual-read/migration і rollback доказу.
- Не створювати другу авторитетну копію SQLite. `MessagesStorage` лишається єдиним writer; новий код отримує snapshot/результат через власника та не змінює схему у хвилі оптимізації.
- Account ID є частиною власності даних. Відповіді, кеші, індекси й async результати мають відкидатися при зміні account/generation; не переносити дані між слотами.
- Не видаляти/очищати prefs або таблиці під час fallback. Перевіряти downgrade після часткового оновлення та crash між кроками. Для нового backend за замовчуванням read-only або off, поки parity не доведена.
- WAL використовується; транзакції/послідовність існуючих storage writes лишити власнику. Перевіряти checkpoint/reopen/process death на синтетичних fixtures, не на акаунті власника.

## Межі доказу / що лишилось

- Не побудований повний список prefs keys/types і всіх account/global namespaces; потрібна AST/вихідна інвентаризація всіх `getSharedPreferences`, назв `mainconfig` тощо та `get*Settings` callsites.
- Не зроблена повна таблиця кожної з 188 версій міграції, сумісність downgrade/rollback чи crash atomicity. Інвентар schema з `createTables` не доводить всі старі upgrade paths.
- `cache4.db` — назва в коді; точне розташування на кожному flavor/device й усі account-specific file derivations потрібно підтвердити у constructor/open logic. Перевірити `UserConfig.MAX_ACCOUNT_COUNT` та індексацію всіх storage singleton.
- Точний набір SQLite таблиць/колонок має генеруватися з джерела й зіставлятись із version migrations. Наявні type affinities не гарантують повний runtime контракт.
- Backup/restore, encrypted/auth payload handling, logout cleanup, FileProvider і Android auto-backup правила в цій задачі не перевірені end-to-end.

## Основні джерела

- `TMessagesProj/src/main/java/org/telegram/messenger/UserConfig.java` — `getPreferences`, load/save/cleanup config.
- `TMessagesProj/src/main/java/org/telegram/messenger/AccountInstance.java` — account-owned storage/config/notifications.
- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesController.java` — global і account settings accessors.
- `TMessagesProj/src/main/java/org/telegram/messenger/MessagesStorage.java` — database open/version/schema/migrations.
- `TMessagesProj/src/main/java/org/telegram/messenger/SaveToGallerySettingsHelper.java`, `BackupAgent.java`, `FilesMigrationService.java` — додаткові namespaces та backup/migration edges.
