# Yumigram / Yumior — повна поетапна міграція на Rust

**Технічний план для головного архітектора, інтегратора та 100 агентів. Редакція 01.01.2027.**

## 0. Рішення, яке має залишатися незмінним

Мета: **зробити існуючий Yumigram швидшим, стабільнішим та економнішим, не змінюючи його зовнішність, доступні функції, дані, сумісність із Telegram, налаштування та профілі.** Кожна хвиля повинна завершуватися придатним до використання застосунком, а не набором заглушок, скриншотів або новим клієнтом під старою назвою.

Стратегія: strangler migration. Заміщувати внутрішні реалізації частинами, за контрактами і під прапорцями, з чинним Java/Kotlin/C/C++ еталоном. Спочатку прибрати найболючіші затримки, а потім переносити все більше доменної логіки. Android View, системні дозволи, Activity/Service, MediaCodec, диспетчер життєвого циклу, клавіатура, доступність і системні API залишаються в Android-оболонці. Це не компроміс щодо якості: саме він дозволяє не переписувати інтерфейс і не втратити поведінку.

**100% коду на Rust не є критерієм успіху.** Критерій — повне покриття чинних контрактів застосунку, зменшення виміряних витрат і максимум доцільної Rust-логіки. Якщо Java реалізація працює швидше або перенос вимагає замінити стабільний системний API, її залишають. Кожен такий виняток документується. Лінії коду й відсоток Rust — лише інвентаризація, не показник користі.

### Що має відчути власник уже після першої хвилі

- Програма швидше відкриває складні списки, музичну бібліотеку й пошук; не блокує екран під час їх обчислення.
- Перемикання між чатами, профілем, плеєром, Yumior не створює зайвих фризів.
- Видимі компоненти, жести, тексти, теми, коди кольорів, розміри, іконки та пружинна анімація залишаються тими самими.
- Немає скидання входу, зміни package ID, втрати налаштувань, повторного завантаження всієї медіатеки або необхідності видалити старий APK.
- Можна окремо вимкнути новий backend, не вимикаючи саму функцію. Оновлення ядра не має бути експериментом над даними основного акаунта.

Не обіцяти конкретний FPS, x2/x10 або час релізу до вимірювань. Головний показник успіху — підтверджений результат на реальному телефоні.

---

# Частина I. Фактична база та контракт сумісності

## 1. Початковий стан, який потрібно зафіксувати

Репозиторій: https://github.com/fuckramochka/yumigram ; робоча гілка, що використовувалася для T32: `optimization`.

**Перевірений еталон T32:** commit `c350160e9194215f36eabc895b7c34a916b4791c`, tree `fe844f9a3d520a5a073f98ded5bfcce105487af9`. Офіційна Telegram-база в APK — 13.5.0 (74949), `me.yumigram.app.web`, ARM64, розмір підписаного APK 89 739 313 байтів. SHA-256 цього APK:
`2c251317f8fe14153a31538e051c8f10cad31e23fea857ebaa7aa70f80c8ee5f`.
CI #315: https://github.com/fuckramochka/yumigram/actions/runs/53116465856 .

Не вважати T32 безбаговим: APK і підпис перевірені, повна фізична перевірка всіх сценаріїв Android не проведена. T33 — локальна зміна власного індикатора набору та прямого входу в штатні налаштування приватності; **не частина підписаного T32, не опублікована**. Інтегратор на старті перевіряє актуальний HEAD, окремо погоджує baseline і не перезаписує зміни власника.

### 1.1. Інвентаризація точного дерева T32

За `git ls-tree -r --name-only`: 10 424 записи, у тому числі 3 015 файлів Java, 148 Kotlin, 13 Rust, 54 CPP, 330 H, 813 XML. Це кількість **записів верхнього репозиторію** за суфіксом, не LOC і не повна кількість коду: у дереві є 29 gitlink-залежностей, включно з Rust і великими C/C++/Java проєктами. Не можна судити про частку Rust лише за 13 файлами.

Точні артефакти архітектури:
- `TMessagesProj/jni/rust-bundle/Cargo.toml`: існуючий агрегатор `tgrust`, `staticlib`, edition 2024; fat LTO, профіль release із panic=abort.
- `rust-bundle/rust-toolchain.toml`: pinned 1.99.1. `gram-wallet/rust-toolchain.toml`: 1.96.1. Це значення в репозиторії, не рекомендація автоматично оновити компілятор.
- `jni/CMakeLists.txt`: імпортує `prebuild/lib/${ANDROID_ABI}/libtgrust.a` у native client. `twidget` — окрема ізольована бібліотека; її процес і клієнтська частина не повинні зливатися.
- Rust bundle уже залежить від tlottie, tinyasr (tinylid), gram-wallet / wallet-engine, mtproto-ffi, twidget_client та libprisma.
- `jni/tgnet/EngineHost.h` підтверджує: Rust MTProto engine уже обслуговує сесії. C++ ConnectionsManager зберігає чергу запитів, DC, постійні ключі та обробку помилок. Не створювати другий MTProto стек.
- `jni/prebuild/build_rust_bundle.sh` містить чотири відповідності ABI: arm64-v8a/aarch64-linux-android, armeabi-v7a/armv7-linux-androideabi, x86/i686-linux-android, x86_64/x86_64-linux-android. Пакет T32 фактично ARM64; інші ABI в скрипті не означають, що кожний flavor реально їх публікує. Команда release перевіряє матрицю.
- `TMessagesProj/build.gradle`: compileSdk 36, targetSdk 36, minSdk 24, NDK 27.2.12479018. `gradle-wrapper.properties`: 9.9.2. Gradle включає app flavors, app tests та локальний fork Media3.
- FFmpeg, SQLite, BoringSSL, WebRTC, tgcalls, dav1d, libyuv, Opus, інші native компоненти вже оптимізовані. Не переписувати їх заради формальної «чистоти Rust».
- `YUMIOR_DESIGN.md` і `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` — джерела вимог зовнішнього вигляду та native acceptance. `Tools/profile-tests`, `standard-tests`, `player-tests`, `android-smoke`, `updater-tests` та `media-stability-tests` зберігаються як регресійні бар'єри.

### 1.2. Що заморозити до першої зміни

Зібрати `baseline-manifest.json`: exact HEAD/tree, recursive submodule SHAs, build variant, SDK/NDK/AGP/JDK/Rust/CMake/Gradle, Cargo.lock і список артефактів, APK digest, certificate fingerprint, package/version/ABI, ELF build IDs та alignment, словник локалізації, feature registry, native symbol inventory, permission/exported component list, публічний Java/Kotlin ABI для плагінів.

Важливо: не читати, не копіювати у звіти та не надсилати ключі підпису, токени, паролі й дані реальних акаунтів. У попередньому аудиті signing-конфігурації було зафіксовано ризик доступності release signing material у репозиторії. Розібрати це окремим security-треком, перевірити поточний стан і розробити схему захисту. Не змінювати сертифікат, не видаляти історію та не ламати upgrade path в межах Rust-міграції. Якщо безпечна ротація потрібна, її окремо погоджує власник.

## 2. Контракт «не втратити нічого»

Скласти машиночитану матрицю `FEATURE_PARITY.csv` (для кожного пункту: id, назва, користувацька дія, початковий файл/клас/метод, UI/SDK контракт, залежності, test fixture, checkpoint, backend, статус, доказ, відповідальний). Невідомий пункт не позначати DONE. Після першої хвилі матриця має покривати всі живі маршрути, а не тільки модулі Yumigram.

### Незмінні контракти

1. **Ідентичність:** package ID, дозволи оновлення поверх старого застосунку, flavor/version policy, ресурси/ID, deep links, FileProvider, intent filters, PendingIntent і взаємодія з системою.
2. **Дані:** акаунти, сесії, чати, папки, мітки, архів, Saved Messages, кеші, історія, настройки тем і плеєра, плейлисти, закладки, підписки. Відсутність примусового logout чи reset. Усі SQLite/SharedPreferences namespace, типи, ключі й semver міграцій описати. Не відкривати приватні дані в тестах; генерувати fixture.
3. **Протокол:** exact TL constructor IDs/schema generation, bit flags, unsigned/signed 32/64-bit поведінка, порядок оновлень, pts/qts/seq/date, DC migrations, resend/ack/cancel/retry, reconnect/backoff, pagination, proxy, multidevice.
4. **Медіа та дзвінки:** завантаження/відвантаження, seek, resume, voice, круглі відео, відеоплеєр, черга музики, еквалайзер, LRC, artwork, сповіщення, підтримка audio focus, Bluetooth/навушники, Picture-in-Picture, кодеки, зміна orientation, pause/background.
5. **Profile V2:** музика, реальний баланс/плашка, рейтинг, подарунки й існуюча NFT-фізика, статуси, іконки, навігація, zoom, вкладки, зовнішній вигляд, можливості власного/чужого профілю, закриті/недоступні дані.
6. **Yumior:** усі стилі, Depth Orbit, жести натискання/вертикального перетягування/обертання, геометрія, collision/damping, теми, перелік і пошук налаштувань, favorites, shortcuts, reduced motion, RTL, TalkBack, scaling, одноекранна навігація.
7. **Локалізація:** English, українська, русский, Deutsch, системна зміна мови, доступні cloud packs, plural rules, RTL і fallback semantics. Не робити blanket заміну ресурсів.
8. **Плагіни:** API/ABI доступних підтримуваних контрактів, імена Java класів, descriptors, visibility, callback types, life cycle, classloaders, дозволи, SDK version. Не вилучати reflection entrypoints через Rust; зберегти forwarding adapters. Помилки непідтримуваних API показати чесно, не імітувати результат. Не відновлювати застарілі механізми обходу захисту медіа або збору чужих даних; parity стосується діючих дозволених функцій.
9. **Приватність і безпека:** ніяких нових каналів доступу, телеметрії чи передачі chat content; стандартні серверні обмеження і контроль відправника недоторканні. Ключі й токени зберігаються існуючим захищеним способом; об'єкти із секретами не логуються. Сценарії між акаунтами ізольовані.
10. **Оновлення:** підпис APK, перевірка ABI/version/base hash, .yumpatch import і Android Installer. Жодних автоматичних інсталяцій без підтвердження, і жодного unsigned partial APK.
11. **Системні інтеграції:** push, FCM/альтернативні сервіси, Doze, background, батарея, alarms, foreground service, після reboot, external share, Android document picker, file URI permissions, launcher shortcuts, accessibility.
12. **Усі решта звичайних Telegram-функцій:** повідомлення, редагування, видалення, виділення, реакції, голосування, теми форумів, канали, групи, пошук, альбоми, історії, боти/mini apps, premium, wallet UI, інші підтримувані функції. Не пропускати невидимі функції через відсутність відповідної кнопки в демо.

Заборонено вважати «вимкнути проблемний модуль» міграцією. Якщо backend не готовий, стара реалізація повинна працювати. Якщо baseline вже має дефект, зафіксувати його окремим bug ID, воспроизвести до/після; не приховувати дефект під новим UI. Окремий bug fix не змішувати з переносом відразу декількох підсистем.

---

# Частина II. Цільова архітектура

## 3. Розподіл відповідальності

```
Android UI / system integrations (existing Java/Kotlin)
  Activities, Views, RecyclerView, Theme, Accessibility, Services, Permissions
                       |
Domain facades (stable interfaces, Java/Kotlin)
  Existing controllers, per-account owner + lifecycle, fallback
                       |
Versioned bridge (existing JNI/C ABI/UniFFI where appropriate)
  small typed batches, bounded buffers, stable status, no UI thread blocking
                       |
Rust computation and state kernels (tgrust, same runtime)
  pure transforms | parsers | indices | geometry | bounded async jobs
                       |
Existing native engines
  Rust MTProto sessions | tlottie | tinyasr | wallet | widget isolation
  BoringSSL | SQLite | FFmpeg | Media3 | WebRTC | platform APIs
```

### Дозволена кінцева Rust-логіка

Завдання від виду A (чиста функція, небагато сторін даних) до виду D (stateful/domain). Пріоритет A → B, потім перевірені C → D.
- **A — Pure:** normalize/filter/search index, sorting/grouping, deterministic parser, geometry solver, layout math, waveform analysis, hash/mapping, aggregation, bounded transforms.
- **B — Batch:** large immutable snapshots, search projection, album lists, row diffs/projections, cached precomputation, queues без мережевих side effect.
- **C — isolated state:** deterministic animation integrator, LRU with explicit capacity, incremental index, per-session parser/stream state. Не переносити controller Android lifecycle.
- **D — business core:** після доказу збереження всіх станів — bounded local domain reducers, модель подій, retry calculations, transaction planning. Native effects (SQL write, network, UI callback, permissions) лишаються в існуючому handler до окремої review.

### Що залишати в Android-оболонці

- Views/Canvas/RenderNode/Surface/RecyclerView measurement/binding, InputConnection, touch delivery, native text shaping, TalkBack, RTL; в Rust лише pure geometry та math, якщо є вигода.
- Червоне/зелене state saving, launch/deep link/permissions, Settings, FCM, Activity/Service lifecycle, user interaction, MediaSession, Android audio/video APIs, Android package manager.
- Підтримувані plugin APIs + native classloaders. Не створювати Rust «копії» класів, які Java плагін очікує знайти.
- існуючі native engines та codecs. Переписування cryptographic primitives, protocol serialization generator, database engine, codec або wallet signing у рамках оптимізації заборонено. Якщо колись це необхідно, потрібен незалежний security/protocol audit, golden vectors, upstream conformance і окрема програма переходу.

## 4. Запропонована структура коду

Імена нижче — пропозиція, а не твердження про вже існуючі файли. Спочатку затвердити ADR та звірити з upstream naming.

```
TMessagesProj/jni/
  rust-bundle/                  # наявний агрегатор, lockfile та toolchain
  yumi-core/
    Cargo.toml                  # rlib, без другого staticlib runtime
    src/
      text.rs                   # лише детерміновані transform
      music_index.rs
      lyrics.rs
      waveform.rs
      geometry.rs
      list_projection.rs
      bounded_cache.rs
      domain/
      lib.rs
    tests/                      # differential/property/oracle
  yumi-ffi/
    Cargo.toml                  # rlib із вузьким C ABI; окремий unsafe review
    include/yumi_core.h
    src/lib.rs
  yumi_core_jni.cpp             # thin native JNI adapter (або чинний bridge)
TMessagesProj/src/main/java/org/telegram/messenger/yumigram/
  core/
    Backend.java
    BackendSelector.java
    LegacyBackend.java
    RustBackend.java
    NativeCoreBridge.java
    CoreJobOwner.java
    CoreCapabilities.java
Tools/rust-migration/
  inventory.py
  compare_baseline.py
  oracle/
  fixtures/
  benchmarks/
  gates/
  rust-wave-report.schema.json
docs/rust-migration/
  FEATURE_PARITY.csv
  OWNERSHIP.md
  DATA_CONTRACT.md
  ABI_CONTRACT.md
  PERFORMANCE.md
  RELEASE_GATES.md
  adr/
```

За можливості використати чинні `rust-bundle`, CMake, prebuild, UniFFI/C API та Android test infra замість другого toolchain/runtime. `twidget` ізольований процес є навмисним винятком. Не лінкувати Rust-бібліотеки «по одній на функцію», не дублювати стандартну бібліотеку, allocator або panic runtime. Кожний новий dependency — окрема обґрунтована зміна, Cargo.lock committed, pinned provenance, ліцензія та безпека.

### 4.1. FFI contract (псевдоінтерфейс для обговорення)

Не використовувати ці назви без ABI review. Зробити capability handshake; типи лише fixed-width, versioned structures, size bounds, explicit byte-order, UTF-8 policy, explicit errors. У межах C ABI — `repr(C)`, без Rust Vec/String/trait object raw layout. Android Java фасад має віддавати той самий Java result, що й legacy.

```text
yumi_core_get_version() -> u32
yumi_core_capabilities() -> immutable bitset
yumi_compute_batch(request_v1, request_bytes, caller_owned_output, capacity)
    -> { status, written, required, request_generation }
yumi_cancel(job_owner, generation)
yumi_close(job_owner)
```

- Формат input: documented schema, account-owner scalar, generation, limits, arrays of descriptors/UTF-8 data. Передавати тільки дані необхідні для задачі. Не кожний object/рядок і не pointer на Java object.
- Output або caller-owned buffer, або Rust allocation з єдиною Rust free-функцією. Не звільняти Rust memory Java/C++ allocator-ом. Довільний розмір з input не має керувати allocation без лімітів. Overflow/NaN/invalid UTF-8 повертають typed error.
- Розділити чисту функцію, unsafe boundary і платформний код. `#![forbid(unsafe_code)]` для core, обмежений `unsafe` review для FFI, обґрунтування кожного блоку.
- Якщо bundle використовує panic=abort, catch_unwind не робить його recoverable. Жодних панік на некоректному input; validate before slices/index; повертати помилки. Не дозволяти unwinding через C ABI. Native fatal crash — не звичайна помилка для «спробуємо fallback після SIGSEGV»; наступний безпечний старт може вимкнути кандидат. Потрібні matching symbols.
- Одна батчева JNI операція на підготовку snapshot/парсинг. Не JNI на кожну букву, рядок, frame або піксель. Для 6–7 бульбашок Java math може бути швидшим. Виміряти bridge+allocation+conversion+GC, а не Rust kernel у вакуумі.
- Java UI thread не чекає future/latch/native I/O. Worker обчислює; callback повертається за owner/generation; застарілі результати ігноруються. Backpressure, черга bounded, coalescing, cancellation; не нескінченний spawn.
- Reference lifetime: JNI local refs в межах виклику, global refs тільки з документованим owner, detach native thread, no use-after-free. DirectByteBuffer обирати лише якщо ownership і non-retention доведено.
- Ніяких прихованих side effect у pure kernels. Shadow backend виконується тільки на pure, побічно-ефектних-free даних і не повторює мережеві/DB writes.

## 5. Маршрутизація та відкат

На початку всі нові модулі OFF. Один переключатель на bounded backend, а не один «включити Rust весь». Режими `LEGACY`, `SHADOW_COMPARE`, `RUST_CANDIDATE`, `RUST_DEFAULT`, `RETIRED`. Спершу в debug/QA, не на production automatic rollout.

| Режим | Поведінка |
|---|---|
| LEGACY | Чинний код, новий native path не впливає на результат. |
| SHADOW_COMPARE | Legacy віддає результат користувачу, Rust перевіряє еквівалентність на дозволених immutable fixture/локальних даних без повторного запису. |
| RUST_CANDIDATE | Rust result використовується після валідації; на передбаченій recoverable помилці повертається legacy. |
| RUST_DEFAULT | Лише після parity+device+performance approval; fallback залишається доступний. |
| RETIRED | Лише коли два стабільні випуски підтвердили відсутність викликів старого backend, є rollback release/сумісність, owner погодив видалення. |

- Crash loop guard: при старті фіксувати лише marker фази, а не payload. Якщо кандидат не може завантажитись, безпечний наступний запуск вимикає цей backend; один збій не робить видалення кешу/даних.
- Flags device-local, не змішувати акаунти, schema version. Жодної fake UI галочки «прискорення», яка нічого не змінює.
- Відкат існуючого Android APK може бути обмежений versionCode; головний rollback — вимкнути backend на тому самому підписаному APK. Для релізу з відкатом зібрати новий APK з допустимим versionCode і старою реалізацією; перевірити installer path.
- Якщо нова структура даних не може бути read by old implementation, в цій хвилі НЕ змінювати schema. Для окремого майбутнього schema update — backward contract, transactional migration, copy-on-write/verification, disk-space preflight, crash injection, міграція на synthetic data, journal, recoverability. Ніколи не робити destructive downgrade. Єдина authoritative база, а не concurrent dual writes без узгодженого протоколу.

---

# Частина III. Спочатку вимірювання, потім Rust

## 6. Вимірювальний стенд

До переносу створити однаковий release-like профіль без debugger, окремий benchmark APK на synthetic test accounts; не використовувати приватні повідомлення власника. Збирати baseline і candidate на однаковому пристрої, Android version, screen Hz, температурі, CPU/governor conditions, battery state, network profile, data set, compile mode. Не змішувати результати емулятора і фізичного телефона.

Мінімум:
- фізичний low/mid-end ARM64 телефон (власник може тестувати власний Samsung A71 добровільно); додатковий сучасний ARM64 із 90/120Hz;
- API 24–старша підтримувана версія через emulator smoke; target 36; реальний/віртуальний 16KB page-size smoke; усі офіційно підтримувані ABI/flavors;
- dark/light, 4 мови, RTL, великий шрифт, reduced motion, orientation;
- stress dataset: 100/1k/10k елементів чат-листу, 1k/10k/50k synthetic треків, різні розміри медіа, emoji/composed/decomposed text, довгі чати, 1/кілька акаунтів. Не створювати 50k реальних повідомлень чи мережевих запитів.
- network fixtures: offline, slow network, packet delay on authorized local fixture, reconnect; native background delivery на власних тестових акаунтах за згодою.

### 6.1. Вимірювані сценарії

| ID | Сценарій | Метрики | Метод |
|---|---|---|---|
| B01 | cold/warm/hot startup → usable chat list | first frame, fully drawn, p50/p95, PSS | Macrobenchmark + trace |
| B02 | Прокрутка 10k synthetic діалогів | frame-time p50/p95/p99, missed deadlines/jank | Macrobenchmark FrameTiming |
| B03 | Відкрити чат з довгою історією, пошук, back | latency, jank, GC, allocations | UI automation + Perfetto |
| B04 | Profile V2/NFT, 30s gesture trace | touch-to-frame, jank, CPU/GPU, hidden work | instrumented trace + screen comparison |
| B05 | Yumior Depth Orbit, drag/fling/cancel, rotate | frame time, render output, motion settling | scripted gesture replay |
| B06 | Музична бібліотека 1k/10k/50k search/sort | worker + end-to-end latency, UI stall; memory | macro/micro; local fixtures |
| B07 | Плеєр 30 хв, seek, черга, LRC, EQ | drop/underruns, stalls, CPU, PSS | local audio fixture, event summary |
| B08 | Voice + круглі відео 30–60 хв | time-to-first-frame, stall count, fatal/ANR | device matrix + synthetic local media |
| B09 | Background 10/20/30/60 хв, locked screen, low memory | notification delivery, delays, battery | opt-in test device, no private message text |
| B10 | Перемикання акаунтів, logout/login on fixture | stale callbacks/errors, leaked owner memory | instrumentation |
| B11 | Import settings + patch, upgrade same-signer | data integrity, duration, signature/ABI | sandbox test builds |
| B12 | 60 хв mixed-flow soak, restart, rotation | peak/steady PSS, RSS, Java/native GC, crashes | dumpsys meminfo/profilers |
| B13 | 24h idle / notification test | battery drain, wakeups, background reliability | device controlled trial |
| B14 | Plugin smoke and callbacks | ABI/behavior, exception classes, latency | permitted fixtures/synthetic plugin |

Додатково: audio playback зі spinner не означає успіх, start→first actual decoded frame. Замір background без вимкнення Android permission models. Перевіряти apparent smoothness у 60/90/120Hz: frame budget 16.67/11.11/8.33ms відповідно, але фактичний refresh / frame pacing береться із trace. Не «лікувати» p99 примусовим lowering resolution, отключенням анімацій чи приховуванням функцій.

### 6.2. Правила статистики

- Прогрів окремо; мінімум 10 cold startup iterations на кожен варіант і 20+ repeatable UI iterations для первинної оцінки. Для шумних сценаріїв збільшити до 30–50, надати confidence interval/розкид; не видавати максимум з одного запуску за середнє.
- AB/BA порядки запуску; однаковий профіль компіляції та cache state. Якщо температура/частота CPU/батарея дрейфують, повторити. Device benchmark не можна замінити host test.
- Kernel microbenchmark — окремий CSV; bridge_total — окремий; whole app — окремий. Усі одиниці ms/bytes/J, sample count, protocol, APK SHA, labels.
- Цільові (НЕ виміряні) критерії для першої хвилі: мінімум 15% менший p95 end-to-end latency або відчутно нижчий jank на обраному hotpath; інші сценарії не погіршуються поза статистичним шумом. Початкові регресійні бюджети: p95 startup/frame/interaction ≤ +3%, peak PSS ≤ +5%, APK ≤ +3%, battery ≤ +5% у погоджених сценаріях — перевірити на baseline, узгодити допуски до реалізації. Якщо статистика непевна, не вмикати Rust default. Функціональна parity не має «допустимого 3%» втрат.
- Jank: кількість missed-frame deadlines і тривалість найбільших UI stalls важливіші за середній FPS. Для battery/notification спочатку визначити реальний baseline і прийнятні межі.
- Заборонено підганяти benchmark, зменшувати тестовий dataset, пропускати loader/animation, міняти branch або порівнювати debug і release.

### 6.3. Раніше виміряні орієнтири, які НЕ є T32 mobile benchmark

На старішій базі JDK host benchmark для `MusicLibraryFilter` показав median snapshot ARTISTS 1k ~2.92ms, 10k ~22.29ms, 50k ~48.75ms; p95 ~9.08/39.86/153.55ms. LRC parser 100/1k lines ~1.12/7.50ms median на synthetic word-cue dataset. Це історичні лабораторні значення, лише підстава повторно профілювати. Не додавати їх до T32 device scoreboard.

Актуальний T32 source review підтверджує: `MusicLibraryDialog.java` містить `MusicLibraryFilter.snapshot` та `DiffUtil.calculateDiff`; `LrcParser.java` окремий parser; `YumiorOrbitPhysics.java` має `step(float elapsedSeconds)`. Перший ticket має перевірити реальні dispatch/thread callers у поточній гілці. Не стверджувати, що все це досі виконується в UI thread, доки call path не перевірено.

---

# Частина IV. Порядок міграції

## 7. Wave 0 — контроль, інвентаризація, reproducible baseline

**Вхід:** погоджений точний baseline. **Вихід:** відновлюваний build і parity matrix, валідовані benchmark fixtures. Ця хвиля не змінює поведінку застосунку.

1. Clone exact commit, recursive verified submodules, create independent worktrees, confirm no local edits overwritten.
2. Знайти actual CI Dockerfile, workflows, Gradle tasks, plugin SDK, checksums native prebuilts. Зібрати baseline з existing pinned toolchain. Не міняти NDK/Gradle/Rust «щоб пройшло» без ADR.
3. Визначити actual Android paths і component matrix з XML resources, intents, registry, controllers, native C ABI. Знайти upstream fork changes vs Telegram: всі Yumi additions/patch areas.
4. Зібрати APK, перевірити package/cert/ABI/ELF, відновити exact old install/upgrades на тестовому девайсі. Підтвердити baseline before changes.
5. Snapshot API/ABI: `javap -s`/DEX descriptor dump, exported native symbols, manifest/activity/provider/service, resource keys. Не використовувати private app data.
6. Smoke test existing release. Записати known bugs окремо, не виправляти їх незаплановано в pure migration.
7. Macro/Microbenchmark + fixture generation, capture visual golden and accessibility dumps with synthetic profiles.
8. Set up CI gate, test owners, trace storage, build manifest + release symbols. Затвердити контракт FFI і додати лише no-op capability (без функцій) для proof build.
9. Gate W0: full build succeeds; tests baseline; verified boot/install; baseline captures consistent. Якщо немає фізичного пристрою, дозволена інженерна робота із source/host тестами, але не public enable/default.

## 8. Wave 1 — найперший відчутний результат, ще до масового Rust

**Власник:** performance+music squad. Ціль — усунути блокування main thread при формуванні великих списків, якщо profile це підтвердить. Історичний користувацький симптом Yumi повинен бути перевірений заново.

Пілот 1: `org/telegram/ui/music/MusicLibraryDialog.java` та `MusicLibraryFilter.java`.
- Встановити actual call path: snapshot creation, filter/sort/group, recycler adapter diff, UI delivery. Позначити UI critical sections і копії.
- Зняти owner/account identity/result generation до worker запуску. Скопіювати тільки lightweight immutable fields та stable IDs. Жодних Activity/View/MessageObject ownership transfer у Rust.
- Винести дороге формування snapshot і diff-обчислення у bounded worker навіть якщо воно ще Java. Reuse snapshots при однакових даних. Coalesce rapid search; last-request-wins.
- Java reference implementation не змінювати одночасно з Rust oracle. Для search/locale виявити normalization і case/collation semantics (including Unicode dotted I, Є, Ґ, ß, surrogate pairs, combining marks); якщо Rust не зберігає order exactly, лишити native Java ICU колацію й передавати готові key bytes / sort IDs.
- Не копіювати MP3/PCM або artwork до Rust; передати surrogate song ID і metadata, повернути ID order/indices. Adapter ownership залишається Java.
- Ввести pure `yumi_music_index` тільки після профілю: batch index/sort/filter без side effects, bounded lengths, LRU/incremental if justified. Differential test IDs, row kinds, empty state, grouping, stable ordering, cover decisions, exact clicks.
- Edge tests: append/delete/import, category change, search after close, rotate, double-open, account switch, reload same account, giant title, empty strings, duplicates, locale switch, background pause. Old list result не може override newer.
- Benchmark B06 baseline→Java offloading→Rust candidate. Якщо крок offloading дає користь і JNI варіант повільніший, випустити offloading, залишити Rust OFF, не ховати performance metric.
- End-of-wave test APK на тестовий пристрій; чати, Profile V2, voice/round, updater untouched. T32 install-over compatibility. За потреби власник затверджує build/push.

## 9. Wave 2 — Rust pure parsing/compute

Кандидати: `LrcParser.java`, search tokenization helpers, чисті conversion/aggregation kernels, immutable settings serialization validation, текстова projection.

- LRC parser: використовувати exact source+tests `Tools/player-tests/LrcParserPropertyTest.java` та JUnit `LrcParserTest.java`. Golden inputs: timestamps, integer overflow, offset, multiple time tags, word cues, invalid unicode, missing tag, repeats, blanks, right-to-left, long files. Зберегти line order, fallback, truncation and behavior on malformed input. Bounded parser returns explicit result/error. Parser запускається off UI; якщо CPU не bottleneck, низький пріоритет.
- Progress/projection functions: keep exact rounding, units, clamp, unknown sentinel, integer64 and signed overflow semantics.
- Serialize/parse settings backup as pure validation only; no schema change/no user secret export. Old schema fixtures including retired keys remain.
- Waveform/RMS: synthetic PCM chunks 0..8192+, odd/partial frames, signed16 endian, sample rate/channels, no stale data. Переносити тільки math, не audio sink/lifecycle. Java owns AudioTrack/Visualizer callbacks.
- Для кожного pure kernel: thousands of randomized differential cases, regression fixtures, property tests, fuzz malformed input, host perf, bridge test, negative data lengths, real device A/B. Robust error return without abort.

**Gate W2:** exact entity/float tolerance documented; no stale state; JNI overhead justified. Не вмикати кожну функцію одночасно.

## 10. Wave 3 — Yumior, Profile V2 і smoothness

Мета — native вигляд лишається untouched. `YumiorOrbitPhysics`, `YumiorOrbitGesture`, `YumiorDepthOrbitView`, `YumiDepthOrbitPanel/Session`, `ProfileGiftsView`, `TelegramProfileGiftsView`, `ProfileActivity2`, `YumiorTokens`, `YumiorRowLayout` та чинні tests — reference.

- Freeze actual physics constants / formulas / input sample order / dt clamp from exact checked-out Java code. Старий прототип Depth мав відповідність NFT physics і не є новим дизайном. Не брати «схожі» значення з пам'яті.
- Create deterministic replay: frame times 16/11/8ms + dropped frames, touch down/move/up, pointer ID switch, cancel, long press, horizontal fling, pulled up/down, collisions, bubble resize, frame interruptions, visibility, reduced motion, RTL. Compare phase, pose, depth, scale, contour, displacement, settle duration, click target and setting state.
- Відокремити pure solver від View draw, text measure/accessibility. Java передає batch state/inputs only where measurements show benefit; Rust returns immutable poses for all bubbles once per tick або робить довший simulation step on worker if exact frame semantics permit. Ніякої зміни interaction model.
- Не переносити на Rust весь Android Canvas/GPU стек, не додавати копію рендерера та GPU context. Не зменшувати quality, particle count, font fidelity, rounded corners or motion for speed.
- Profile V2: music tap, wallet badge, rating, gift geometry, account/device state, update и scroll. Treat network values authoritative; placeholders only native. Не read/cache private content без дозволу.
- Optimize allocation, precomputed geometry, cached paths on size/theme changes, share components, pause while hidden; only measured hot computations go Rust. Native touch system, accessibility, haptics/popup handling remain. 
- Visual acceptance: screenshot/hash controlled states for all supported themes/languages, tolerate approved GPU antialiasing only; motion video overlay with timestamped poses; no layout shift, no banner clipping, all transitions interruptible. Exact owner-approved design principles in YUMIOR_DESIGN.md, not fresh redesign.

**Gate W3:** zero lost controls, same visual settings, same semantics. Real Android gesture and screen test required for default.

## 11. Wave 4 — scalable lists, chat preparation, search and memory

- `MessagesController`, `MessagesStorage`, `ChatMessageCell`, `DialogCell`, adapters: profile CPU/render/GC on real routes before picking a fragment. Only pure precomputation and immutable projections go Rust initially.
- Dialog sorting/grouping: full stable order rules (pinned, unread mentions, draft, last date, filters, folders, muted, archived, topic etc.) on fixture. No use of server ID as array index; preserve signed/unsigned.
- Chat preparation: parse formatting spans only with golden codepoint/UTF-16 index mapping; Android text layout remains. Rust may calculate pure ranges but not own Android Spannable, bidi/shaping. Emoji and mentions require exact mapping.
- Search: cancellation, query normalization, matching offsets, text language handling, highlights, search across permitted data. Data scoping per account + file lifecycle; no background extra account indexing. Store in-memory index initially, bounded, no migrations.
- JSON/TL semantic maps: if generated serializers already native or efficient, leave. Pure helpers via existing interfaces; never replace TL schema generation or request path with ad hoc serializer. 
- Cache memory: profile allocations/leaks first; bound immutable cache, owner, version, TTL, eviction; trim only when system allows; no manual recycle of bitmap still referenced, no global forced gc. Prefer existing image pipeline/bitmap ownership.
- Backpressure: generation/timeouts, avoid long critical locks, cancel retired account task, search last writer wins, debug diagnostic counts not message content.
- Cross-account leak test (synthetic accounts distinct canary IDs); logout clears runtime owner/index (without deleting unrelated account data); same-ID relogin generation changes.

**Gate W4:** no changed message/entity identity, no stale or cross-account rows, no database schema modifications; measurable p95/jank improvements validated. Large data must not degrade RAM or cold-start.

## 12. Wave 5 — media stability before media speed

Врахувати попередні виправлення T26: `VideoPlayer.VisualizerBufferSink` bounded PCM window; renderer→UI delivery ownership; `FileStreamLoadOperation` latch/wake/EOF ownership; `MediaController` bounded retries/stale callback handling. Preserve all.
- Реальний regression matrix voice/round: short/long file, stream/cache/seek, replay, network lost, file close, cancellation, concurrent playback, app minimize, telephony call, Bluetooth switching, rotate/recreate, decoder error, low memory. No fixture «успех» коли відео фактично не стартувало.
- Native codecs (Media3/ExoPlayer, MediaCodec, AudioTrack, FFmpeg) keep. Rust candidate: waveform analysis, chunk/range plan and lightweight playlist metadata, pure buffering decisions after proof. Do not call JNI per audio sample/frame.
- `FileStreamLoadOperation` actual lifecycle managed by existing Java DataSource; state machine simulation + contract first. If move a pure range computation, maintain existing read/close/EOF semantics. No duplicate network reads or file writes, no sync waits on renderer/UI.
- Rust DSP: only proven pure kernels with exact PCM output tolerance, channel/sample-rate semantics, saturation, endianness; avoid audio thread allocs/logging/blocking locks. Already-native equalizer/codec not rewritten.
- Assets: image scaling/blur/caching only after profiling; use libyuv/tlottie already native. Never keep raw pixels or secret media beyond legitimate existing lifecycle, never recycle borrowed refs.
- Media session, audio focus, foreground service, playback notification, Android renderer/decoder owner, metadata, media permissions remain Android.
- Soak and fault injection: real AAC/Opus/etc legal/open/synthetic samples, media fixture checksums, hundreds of seek/close/restart loops, memory rise bounds. Resource leak checks on both Java/native.
- Gate W5: no new native crash/significant stalls; media tests pass, real user-like playback; recovered decoder failures and open/close timeouts; no regression in recording/calls.

## 13. Wave 6 — settings, plugin-facing facade, updater, diagnostics

- `YumiConfig`, `YumiSettingsRegistry`, existing backup schema parser, UI pages: separate pure validation+projection from Android storage. Keep exact setting keys, defaults, type coercion and backward behavior; no reset/migration in this wave.
- Restore/backup tests legacy/current malformed values, limits, account-owned keys, user-approved import previews; no secret export. T33 local preferences only if merged by owner, not part of baseline unless approved.
- Plugins: build descriptor baseline from actual signed APK/SDK; compare public classes and descriptors, verify facade delegations. Java types including UItem/UniversalFragment unchanged. Validate reflection paths, optional missing class/method, owner lifecycle, error feedback; no fake feature implementation or broad bypass.
- Updater: `YumiDeltaPatch`, `YumiPatchImportActivity`, `Tools/yumpatch.py` oracle. Rust pure bounded delta processing optional if measurements justify; same bytes/hash/format, base/target limits, signer verification, path/URI validation, standard installer prompt. Tests wrong base, malformed file, large/truncated/overflow, cancellation, duplicate open, opaque content URI, no disk space, Android file/provider permissions.
- Native crash reporting/symbols: preserve user opt-in, filtered metadata, no raw chat/token/paths. Matching build IDs and unstripped native symbols for each test APK, source mapping. Bounded log size, actual failure category, no fake statuses.
- Security: maintain protected media export/secret-chat restrictions, explicit user-approved operations, no unsolicited retention/interception, no new data collection. Rust is not permission for bypass.
- Gate W6: same backup import/export, valid signed APK patch reconstructs exact bytes, plugin descriptors and standard control flows pass, user-visible settings/prefs unchanged, no exposure of additional data.

## 14. Wave 7 — domain core and storage planning

Це набагато ризикованіше за pure compute. Start тільки після W1–W6 robust bridges і device acceptance.
- Ізолювати deterministic reducer (не actual DB) для невеликого domain state: inputs events snapshot, outputs state candidate/effect intents. Java reference and Rust differential across event traces. Effects executed exactly once by legacy owner.
- `MessagesStorage` і SQLite залишаються authoritative, serialized owning queue. Rust може готувати pure query parameters/results or transaction plan; do not introduce parallel second DB writer. Preserve transactions, order, foreign keys, versions, unread invariants.
- Schema migrations separate, crash/power-loss fixtures, idempotent replay, disk space limits, backup/rollback test. No forced reset. Test anonymized/generated data at max expected sizes.
- Account lifecycle: new login/logout/same slot/new session, status, decode errors, process death. Define session token/generation independent of stable account ID; no raw identifiers in diagnostic.
- Event order and consistency across restored state: verify duplicate/out-of-order events, cancellation, deterministic ordering. Network effects stay native. Domain code declares intent, owner applies.
- Use Rust bounded concurrent data structures only after measured overhead. No global singleton mixing accounts. Shared state immutable or guarded by explicit owner; lock order doc, no Java callback while holding Rust lock.
- Gate W7: simulation traces identical, actual app storage tests, restart/recovery/upgrade; verified no schema regressions; no race/leak. If architecture boundaries not clean, leave Java controller.

## 15. Wave 8 — networking integration only after upstream audit

**The engine is already Rust.** EngineHost/C++ ConnectionsManager glue and Java policy are not a reason to implement new MTProto algorithm.
- Inventory all native session methods and Rust crate version under exact gitlink; verify latest upstream changes and tests. Keep existing transport, crypto, protocol behavior.
- Candidate if measured: pure transformations, queue projections, retry schedule calculation, event normalization. Do not change wire formats, encryption/key management, server constraints, auth flow or network timing rules for arbitrary optimization.
- Preserve per-account network owner, DC/session mapping, callback threads, cancel, idempotence, retry/backoff, connection flags, proxy. Duplicate event prevention and generation.
- Push background regression: keep notification token ownership, Android FCM/Services, Doze/locked-screen semantics; do not bypass platform battery/security policy. Test controlled devices, no mass messages.
- Offline/online/quick switch/WiFi/cellular/process death/resume, login/logout, media DC, network drop. Use synthetic/local mock protocol tests and permitted test accounts. No replay real sensitive captures.
- C++ replacement only if measured/correctness justified, with upstream ABI and tests. Do not create second transport or cryptographic implementation. 
- Gate W8: official conformance and native engine tests unchanged, authorized device network flows succeed, no login/data problems, no duplicate/unintended RPC. Independent security review.

## 16. Wave 9 — системна оптимізація та cleanup

- CPU/system traces: revisit B01–B14 after waves. Find bottlenecks that remain, do not optimize path already negligible. Prefer baseline profiles/startup lazy init, bounded loaded caches, deferring noncritical work, avoid blocking. Do not skip initialization needed for reliability.
- APK size: map .so sections, exported symbols, assets, ABI, LTO. Do not strip necessary release debug symbols without retaining matching external package; symbols remain private, signed release unchanged. One archive per client runtime; verify no runtime duplication.
- Android GL/graphics compatibility, 16KB page-size device and all flavors. NDK upgrade separate, verified with native deps and binary alignment. If r27 retained, adopt verified alignment path from official guidance where needed.
- Release candidates: staged rollout on own/tester devices by consent; opt-in metrics only, no intrusive telemetry. Old backend flag stays, debug flags disabled by default. 
- Remove dead migrated code only after full feature matrix and repeated successful releases; do not remove plugin ABI facade. Track deleted source paths with caller inventory, regression proofs, ADR and approval.
- Final target: maintainable Rust core with bounded bridges, native Android shell and stable upstream merge strategy. Documentation, ownership, tests and build system reproducible. No fork drift by rewriting Telegram wholesale.

---

# Частина V. 100 агентів без хаосу

## 17. Оргструктура та правила

Виділити 10 ізольованих команд по 10 ролей (100 slots як **план розподілу**, не твердження про доступну concurrency). 10 лідів (по одному в кожній), 10 незалежних QA/review roles входять у ці команди. Один головний інтегратор (може бути lead A), один release approver (власник). Більшість агентів першої хвилі готують інвентарі, тести, benches, fixtures та незалежні audits, а не паралельні зміни до тих самих 3 файлів. Кількість активних агентів обмежується наявними ресурсами, не обходити квоти.

| Squad | Зона | Lead / результат |
|---|---|---|
| A | Architecture/integration | ADR, owner map, immutable baseline, gates |
| B | Build/ABI/CI | reproducible builds, Rust bundle, ABI matrix |
| C | Performance | trace, profiling, benchmark scoreboard |
| D | Music/player pure compute | W1 release slice, W2 parsers |
| E | Yumior/Profile UI | visual/physics/interaction parity |
| F | Chat/list/search | immutable projections, locale parity |
| G | Media/storage ownership | playback, stream, file lifecycle |
| H | Settings/plugins/updater | ABI, backup, patch, diagnostics |
| I | Domain/network/security | owner state, upstream transport, security |
| J | Independent QA/release | fixtures, device, upgrade, release gate |

### 17.1. Worktree policy

- Еталонна гілка read-only для агентів. Кожен ticket отримує окремий worktree і branch `rust/<wave>/<ticket-id>` від exact accepted parent SHA.
- Owner map на рівні файлів/підсистем; великий shared файл має одного write owner. Наприклад, MessagesController/MediaController/YumiSettingsRegistry/CMake/Cargo.lock не редагуються п'ятьма агентами. Інші готують fixtures, pseudodiff, recommended review, separate new source.
- Дві зміни можуть йти паралельно, лише якщо не мають конфлікту власності, schema/ABI/feature effects і dependent interfaces погоджені.
- Кандидат не пушить, не виконує production account actions, не запускає непогоджені сторонні плагіни та не підмінює тестову базу. No master push, no force push, no public release. Інтегратор перевіряє exact base/diff, cherry-pick або merge тільки підтвердженого кроку.
- Lead review + independent QA. Автор не є єдиним reviewer. Немає review «на око» — reproducible commands і результат.
- Критичний bug fix — окрема гілка, незалежна від migration candidate, інтегрується з explicit baseline update. Якщо agent заблокований, зберігає checkpoint, не вигадує результат; unblocked test/analysis продовжується.

### 17.2. Формат кожного ticket

```text
ID: D03
title: Music library immutable snapshot baseline
base_commit: <exact reviewed SHA>
owner: <agent>
depends_on: [A01, C04]
allowed_paths: [...]
forbidden_paths: [signing config, protocol, ...]
feature_ids: [MUSIC-LIBRARY-...]
baseline_failure_or_cost: <trace/fixture>
change: <single bounded change>
acceptance: <commands + measurable conditions>
evidence: <baseline vs candidate, logs, trace, test names, APK SHA>
rollback: <flag / revert>
status: READY | IN_PROGRESS | BLOCKED | REVIEW | ACCEPTED | REJECTED
```

У звіті агента: exact diff paths/LOC, base and patch SHA, test command and exit code, test cases, what NOT verified, screenshots/trace if available, risks, dependencies, next step. Не міряти продуктивність кількістю токенів або multi-agent «відсотком готовності». Прогрес — accepted tickets / audited functionality matrix, із dependence and device gates.

### 17.3. Порядок спрямування 100 ролей

Повний backlog з 100 окремих ticket у супровідному TSV. Це не обіцянка, що 100 задач відразу готові до реалізації. Першими запускаються A01–A04, B01–B04, C01–C05, D01/D02, E01/E02/E03, F01, G01/G02, H01/H02, I01/I02/I03, J01–J04 (як дозволяють ресурси). Після first gate інтегратор відкриває тільки green dependency chain; late W7/W8 ticket роблять design/test now, implementation after gate.

Один координаційний цикл:
1. Lead збирає immutable inventory і обирає runnable tasks.
2. Owner пише failing test або baseline trace before change.
3. Implement small patch, run unit/host/native scoped tests.
4. Independent QA повторює exact commands і перевіряє невидимі behavioral changes.
5. Integrator applies on current approved base; conflict means new review.
6. Full-build + smoke + benchmark regression gate.
7. Freeze evidence artifact. Якщо стало гірше — flag off/reject/revert.
8. Тільки після схвалення власником push/build/publish. Не змішувати unapproved tickets у реліз.

## 18. Release gates (непропускні)

| Gate | Що має бути доведено |
|---|---|
| G0 | Exact source/dependencies/key identity/toolchain, reproducible build і baseline feature inventory. |
| G1 | Rust fmt, clippy, Cargo.lock pin, cargo test, JNI ABI, bounds/lifetime/ownership review; static audit of new unsafe. |
| G2 | Differential golden tests, randomized/property/fuzz, negative input. Existing Java/native tests не видалені і не ослаблені. |
| G3 | Full Android Gradle build + native link + actual compiled descriptors + all supported ABI/flavor checks. |
| G4 | Actual Android instrumentation: startup, login on test account, chat, media/voice/round, search, Yumior, Profile V2, settings, supported plugins. |
| G5 | Visual/touch/accessibility golden, RTL, locale, actual disabled/reduced motion, no layout shift. |
| G6 | Real device A/B with agreed dataset; all baseline regressions under policy, selected target improves beyond noise. |
| G7 | Upgrade/install/repair/rollback scenarios without data loss, matching signature, APK digest, actual .yumpatch verification. |
| G8 | Security/privacy/license review, bounded logging, no new exported component/permissions unless separately approved. |
| G9 | Release artifact + exact SHA + changelog + known limitations + reproducible checkpoints; owner acceptance before publishing. |

У CI бажано quick lane per commit (unit, format, lint, source checks), integrated lane per merge (full build), nightly device matrix and soak, release lane pinned exact SHA. «BUILD SUCCESSFUL» — доказ компіляції, не автоматично G4–G9. Native emulation — smoke, фізичний телефон — performance and reliability. Якщо немає пристрою, result marked NOT VERIFIED; не claim «без втрат».

### Команди, які уточнює build owner

```sh
git rev-parse HEAD
git rev-parse HEAD^{tree}
git submodule status --recursive
git diff --check
# Rust crate: точний cwd та pinned toolchain з репозиторію
cargo fmt --check
cargo test --locked
cargo clippy --locked --all-targets -- -D warnings
# для існуючого aggregate bundle спершу перевірити параметри скрипта:
# TMessagesProj/jni/prebuild/build_rust_bundle.sh
# actual Gradle tasks з ./gradlew tasks і чинної workflow build.yml;
# не використовувати вигаданий flavor або debug APK як release:
./gradlew :TMessagesProj:compileDebugJavaWithJavac
# release owner визначає actual target assemble task / Docker entrypoint.
# Android build-tools:
apksigner verify --verbose --print-certs <apk>
aapt2 dump badging <apk>
sha256sum <apk>
```

Це шаблон; не виконувати commands на signing secrets. Не змінювати `Cargo.lock` або submodule ref невідповідно затвердженій гілці. Для all-target clippy перевірити сумісність Android-specific crates, задокументувати exceptions; ніяких blanket allow без review. ELF alignment/readelf/zipalign verify усіх supported packaged native libs та actual page-size smoke.

---

# Частина VI. Як не зламати майбутні оновлення

## 19. Upstream merge architecture

- Registry JNI hooks, domain facades, pure modules — ізольовані. Чим менше patch hunks у generated Telegram/TL/core classes, тим легше оновлювати Telegram.
- На кожне upstream оновлення спочатку baseline clean build, diff inventory, API removed/renamed matrix, ABI compare, feature parity. Розділити upstream merge + Rust changes.
- Щотижневий/за запитом upstream scan (тільки якщо owner встановить cadence), не автоматичний merge без review. Security-critical fixes окремий release path.
- Підтримувати `FORK_PATCHES.md`: upstream file, reason, owning Yumi feature, test, strategy for conflict. No copy of entire class if 2 small adapters sufficient.
- Semver для Rust ABI independent of Telegram version. Adapter supports old capability or falls back; plugin ABI test uses signed APK and SDK export.
- Якщо upstream already migrated part to Rust, приймати його перевірений engine instead of duplicate implementation. Перед оновленням toolchain/NDK перевірити compatible targets, dependency licenses, 16KB, package size.

## 20. Security, resilience, supply chain

- Threat model for each FFI/request: malformed input, huge buffer, invalid UTF-8, overflow, aliasing/reentrancy, canceled native job, use-after-close, cross-account, stale result, disk full, process death, network retry.
- No private chat/media/credentials in benchmarks, fixtures, exported reports, crash diagnostics. Use generated test fixtures and user-owned authorized local media. Protect existing sender privacy, secret-chat restrictions, media expiration, authentication and storage policy.
- Every crate dependency: reason, version+hash, license, source provenance, vulnerability scan, transitive tree, maintenance risk, no unexpected build-script network. Reproducible native prebuild outputs.
- FFI review isolated, minimize C++/Rust unsafe; ASan/HWASan/UBSan where appropriate, targeted Miri for host-safe parts, panic paths, fuzz. Fuzz pure parsers/ABI contract with bounded size; never use actual users' data.
- Native symbolization: keep matching debug symbols/build IDs, identify Android process exits/low memory vs native crash vs ANR. Do not infer a leak solely from low-memory kill. Crash report opt-in and local, no automatic upload.
- Keystore signing access least-privilege, never expose secret values. Release signing is not agent task; verify public cert fingerprint and key provenance separately. If current material is compromised, owner needs separately reviewed migration plan.
- Security rollback: safe default legacy, error surface, feature owner; keep data read/writable by known implementation. No clearing app storage/caches globally to cover a regression.

## 21. Estimated timeline and checkpoints

**Do not promise deadlines before W0.** 100 agents speed up independent inventories/tests and implementations but not a single physical build bottleneck, serial core dependencies or actual device testing. Suggested planning ranges for available, reproducible infrastructure, not guarantees:
- W0: first 1–3 workdays if repository/build and test devices are ready. If toolchain or submodules unavailable, resolve before firm estimates.
- W1: first small test candidate in several days, aim for early perceptible win from UI thread offloading; Rust only if evidence.
- W2–W3: days to several weeks depending on parity and device review.
- W4–W6: weeks; can parallelize non-overlapping work after W0/W1 contracts.
- W7–W9: months for high-confidence stateful changes, continued upstream updates and safe rollout. Full Rust OS/UI rewrite would be a separate multi-month/year product, incompatible with immediate "no visual change" requirement.

Cadence: every accepted slice produces exact checkpoint and a short release note. If owner says stop, finish safe in-flight checks, freeze patch, don't restart automatically. If a candidate fails a gate, roll it back rather than stack ten unverified candidates. The first good app release is more important than the number of files translated.

## 22. Ready-to-paste master prompt for orchestrator

> You are the lead architect and release integrator for the existing Yumigram Android repository. Implement this master plan incrementally, not a new app. Use the current approved repository checkout and confirm the exact source baseline. Do not change package identity, signing certificate, existing public API, user data, settings, normal Telegram functionality, visual layouts, accessibility, Profile V2, Yumior Depth Orbit motion, music/player, plugins, notification delivery, or updater behavior. Preserve privacy restrictions, authorization boundaries and data isolation. Do not copy credentials into logs or test data.
>
> Inspect the existing Rust integration first. T32 already links tgrust from jni/rust-bundle, including Rust MTProto sessions, tlottie, speech, wallet, widget-client and highlighting. Reuse pinned Rust/NDK/CMake/prebuild architecture. Keep Android UI/system effects on Java/Kotlin and stable native bridges. Migrate only proven bounded computation first; no wholesale rewrite, fake modules, unsupported stubs or disabling features.
>
> Divide approved work into independent tickets using the accompanying backlog. Allocate available agents to distinct files and test areas; one write owner per shared file, one integrator, independent reviewer and QA. Do not evade resource limits. Agent worktrees must use exact base SHA; no agent may silently push, publish, force-push or modify signing configuration. Keep master untouched. Preserve local user changes.
>
> Start with Wave 0: reproduce baseline APK/CI, inventory features/APIs/settings/data/native symbols, create synthetic fixtures, establish real-device performance baseline and acceptance matrix. Complete Wave 1: prove current music library UI critical path, move expensive snapshot/diff work to a bounded worker with account/generation cancellation, then measure before deciding whether Rust batch indexing helps. Always keep legacy reference implementation and fallback. Every Rust module requires differential tests, fuzz/property tests where appropriate, bounded FFI, explicit lifetime and ownership, no per-item/frame JNI overhead, typed failure returns, stable ABI and flags. Never expose raw private content or create hidden collection.
>
> Each ticket must output exact base SHA, changed file paths, patch, tests/commands/exit status, actual results (baseline vs candidate), unmet verification, risks, rollback and dependency IDs. Validate each integrated change through its actual user entrypoint. No feature marked migrated for merely compiling or having a menu item. Do not invent FPS, speedups, percentages or dates; real-device A/B and parity gates are mandatory before default enable and publishing. New features/bug fixes belong to independent, reviewed tickets. Source/host tests are not actual Android tests.
>
> At the end of every accepted wave, freeze the exact source checkpoint, performance/feature matrix, signed build metadata if approved, and list known blockers. Keep ordinary users' behavior unchanged; if a candidate does not produce a measured improvement or causes a regression, leave it off or revert. Only push/build/publish after explicit owner approval. Repeat next bounded wave until the safe Rust core is complete, keeping upstream integration sustainable.

## 23. Контрольна матриця кінцевого релізу

Перед тим як сказати «переписано без втрат», підтвердити:
- [ ] Повний feature inventory з усіма actual entrypoints і legacy ABI.
- [ ] Кожна функція має positive/negative tests, owner, actual device result або explicit NOT VERIFIED. Немає фальшивої parity.
- [ ] Upgrade from officially supported older versions, same signed identity, data/account retention; correct fallback without uninstall.
- [ ] Repo source clean, pinned submodule and Cargo/Gradle lock, all selected build variants reproducible, signing separated.
- [ ] All public user flows unchanged; visual and gesture acceptance, Profile V2/Yumior conditions.
- [ ] All verified regression suites pass including T20/T21/T26 notifications/memory/voice/round/updater, without weakened tests.
- [ ] No cross-account access, no new leaks, no privacy restrictions weakened, no hidden telemetry.
- [ ] Actual physical-device baseline/candidate benchmarks + raw summary, no unacceptable regression, selected primary scenarios improved.
- [ ] Matching native symbols and error diagnostic, bounded memory/crash recovery.
- [ ] Upstream merge guide, ABI docs, code owners, rollback plan and next maintenance owner.
- [ ] Approved test APK then production artifact; no release before approval.

## 24. Перевірені джерела та правила

Для реального стану коду: точне дерево T32 у [репозиторії](https://github.com/fuckramochka/yumigram/tree/c350160e9194215f36eabc895b7c34a916b4791c), зазначені вище Cargo/CMake/Gradle/EngineHost paths, `YUMIOR_DESIGN.md`, `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`, `Tools` tests. Submodule contents require exact recursive checkout before code migration. 
Для технічних методів — офіційні документи:
- Android Developers: [JNI tips](https://developer.android.com/ndk/guides/jni-tips), передача даних/потоки/refs.
- [Macrobenchmark overview](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview), startup and frame measurement, separate test module.
- [Android benchmarking overview](https://developer.android.com/topic/performance/benchmarking/benchmarking-overview), macro versus micro.
- [Android 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes), ELF/package alignment and device tests.
- [Rust target platform support for Android](https://doc.rust-lang.org/rustc/platform-support/android.html), NDK/target toolchain considerations. Use actual project pins, do not blindly apply newest version.

**Цей документ — план, не результат переносу.** Жодного APK, Rust speedup або source modification цим планом не заявлено. Якщо він використовується як master prompt, почати з інвентаризації та Wave 0, потім перший bounded performance win.
