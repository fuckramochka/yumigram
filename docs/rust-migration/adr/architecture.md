# ADR A03 — межі Rust-міграції Yumigram

- Статус: запропоновано для Wave 0; потребує архітектурної перевірки разом із A02/A05/A06.
- База перевірки: `optimization` HEAD `c350160e9`; план `YUMIGRAM_RUST_MASTERPLAN.md` (редакція 2027-01-01).

## Контекст

Мета — прискорити й стабілізувати наявний застосунок без зміни зовнішнього вигляду, функцій, даних, Telegram-сумісності, налаштувань чи профілів. У дереві вже є Rust bundle та декілька native Rust engines. Переписування всього клієнта створило б паралельні власники lifecycle, протоколу і даних та зробило б parity важчою для доказу.

## Рішення

Застосовувати strangler-підхід: для кожної задачі спершу зафіксувати Java/Kotlin/native oracle і контракт, потім переносити ізольовану внутрішню обчислювальну частину за стабільною фасадною межею. Legacy реалізація лишається доступною як backend і fallback, доки повна parity та вигода не доведені. Новий backend вимикається окремо від самої функції. Невідомі сценарії мають статус unverified, а не DONE.

Розподіл власності:

- **Android Java/Kotlin оболонка** володіє Activity/Service/View, взаємодією, дозволами, темами, accessibility, lifecycle, MediaSession, системними audio/video API, package/update/deep-link інтеграціями, plugin API/classloader та side effects.
- **Java/Kotlin domain facade** зберігає сумісний стабільний API, per-account owner/generation, lifecycle та вибір backend/fallback. Це єдина точка виклику нового kernel для відповідної функції.
- **JNI/C ABI/UniFFI bridge** вузький, версійований і типізований: batch даних, чіткі bounds/status/errors, ownership/lifetime описані; мінімум копіювань; жодного JNI на кожен елемент і жодної блокуючої роботи на UI thread. Для ABI/load/unsupported capability — стара реалізація.
- **Rust у наявному `tgrust` runtime** може містити pure transforms, parser, індекси, projection, geometry/math та явно обмежений isolated state. Stateful/domain reducer дозволяється лише після event/owner/transaction parity. SQL, network, UI й permission effects залишаються у чинному handler.
- **Чинні engine/native компоненти** зберігають свої ролі: MTProto session engine, tlottie, tinyasr/tinylid, wallet engine, twidget process boundary, SQLite, BoringSSL, FFmpeg/codec, WebRTC/Media3 та інші системні/native API. Не створювати другого MTProto стеку й не дублювати allocator/runtime без потреби.

## Заборонені межові зміни в межах цієї міграції

- Замінювати Android UI/system lifecycle або підтримуваний публічний Java/plugin ABI Rust-копіями.
- Переписувати crypto primitives, TL schema/serialization generator, SQLite engine, codec чи wallet signing заради Rust-відсотка.
- Паралельно писати в одну базу з legacy та Rust; створювати другий авторитетний store; примусово скидати акаунти/налаштування.
- Змінювати package ID, сертифікат, дозволи, intent/component/URI контракт або update path.
- Вмикати Rust default до differential parity, вимірювання bridge-inclusive end-to-end вигоди та перевірок сумісності/rollback.

Якщо окреме майбутнє завдання вимагає винятку, воно потребує власного ADR та security/protocol/data audit; цей ADR такого винятку не схвалює.

## Обов’язкові ворота для кожного slice

1. Вказати feature parity ID, живий call path, legacy oracle, synthetic fixtures і owner/lifecycle.
2. Довести точну поведінкову parity на empty/malformed/boundary/cancel/account-switch/locale випадках, що належать slice.
3. Перевірити безпеку buffer bounds, integer/encoding semantics, error mapping, ownership, thread-affinity, stale callback generation і panic policy.
4. Виміряти окремо kernel, conversion/bridge та цілісний сценарій на однаковому release-like baseline. Без виграшу або з регресією лишити legacy.
5. Зберегти прапорець, fallback і rollback; не змінювати UX/data schema у задачі обчислювального переносу.

## Наслідки

Архітектура додає тимчасову facade/bridge складність і вимагає підтримувати дві реалізації на період порівняння. Натомість дозволяє вимикати новий kernel без вимкнення функції та не переносить недоведені Android/protocol/data контракти. Відсоток коду Rust не є критерієм успіху.

## Підтвердження у поточному дереві

- `TMessagesProj/jni/rust-bundle/Cargo.toml` та `src/lib.rs`: один `tgrust` staticlib/runtime агрегує вже наявні crates.
- `TMessagesProj/jni/CMakeLists.txt`: `tgrust` імпортується в `tgnet`; wallet JNI окремий; twidget engine лишається окремою `libtwidget.so`, а client share входить у клієнтський native library.
- `TMessagesProj/jni/tgnet/EngineHost.h`, `ConnectionsManagerEngine.cpp`, `tgnet/ENGINE.md`: MTProto sessions уже у Rust engine; C++ зберігає queue/DC/permanent-key/error policy. Другий стек заборонений рішенням цього ADR.
- `YUMIGRAM_RUST_MASTERPLAN.md` §0, §2–4: визначає незмінні цілі, parity, ownership/bridge, allowed kernels і Android/native межі.

Цей файл фіксує архітектурну межу, а не реалізацію фасаду, доказ повної parity або дозвіл на default rollout.
