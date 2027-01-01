# ADR A06 — versioned batch bridge для Rust kernels

- Статус: запропоновано для Wave 0; конкретний ABI затверджувати окремо для першого slice.
- База: Masterplan §4.1, §5 і §10; наявний `tgrust` у B03; архітектурні межі A03.

## Рішення

Виклик Rust kernel іде через одну фасадну точку Java/Kotlin → вузький JNI/C ABI adapter → чистий Rust API в наявному `tgrust`. JNI є платформним адаптером, C ABI — внутрішнім native контрактом. Для Wallet Engine лишається його згенерований UniFFI контракт; для MTProto та twidget — їхні чинні API. Цей ADR не замінює їх спільним універсальним ABI.

Bridge передає завершений immutable batch, не callback на кожний елемент. Один виклик може обробити весь snapshot; результат має стабільні ID/порядок, якщо цього вимагає parity contract. Rust не утримує borrowed-вказівники після повернення. Новий opaque handle дозволений лише для конкретного stateful slice, із явними create/use/cancel/destroy, owner та generation; за замовчуванням handles не додаються.

## ABI та типи

- Кожна функція або capability group має `abi_version` та явний `struct_size`; caller перевіряє сумісність до роботи. Несумісна major версія чи менша за мінімальну структура повертає `UNSUPPORTED_ABI`/`INVALID_ARGUMENT`, не читає невідомі поля.
- **Layout note (proposal, not a frozen header):** the list below names permitted C scalar families, not the field types or offsets of a concrete struct. Use the platform C ABI's natural alignment; do not use `packed` layout. Each concrete header must declare exact field widths/order and calling convention and pair the Rust `#[repr(C)]` type with `sizeof`/`alignof`/`offsetof` assertions for every supported ABI. Version encoding, `struct_size` width/prefix policy, status numeric values, and capability-bit width remain undecided here.
- На межі лише fixed-width C типи (`uint8_t`, `uint32_t`, `uint64_t`, `int32_t`, `int64_t`, `float`/`double` за контрактом), `repr(C)` структури й пари pointer+length. Без Rust `String`, `Vec`, slice, enum із незафіксованим layout, trait object або allocator-owned object у публічному ABI.
- Байтова політика задається на функцію: UTF-8 із чітким invalid-input результатом або непрозорі bytes. UTF-16 Java конвертується фасадом/адаптером відповідно до oracle; індекси не переводити між кодуваннями без задокументованої семантики.
- Всі довжини перевірити до створення slice: null дозволений лише для length=0; перевірити `len <= MAX_INPUT`, сумарні bytes, кількість елементів, checked multiply/add для offset/stride і `isize::MAX`. Конкретний `MAX_INPUT` належить feature contract і fixture, не глобальній магічній константі.
- Output пишеться лише у caller-provided buffer, або повертається як Rust-owned opaque result із відповідною `*_free` функцією тієї самої бібліотеки. Описати capacity, written count, чи дозволений query-size pass, і поведінку замалого буфера. Не звільняти Rust allocation через Java/C allocator чи навпаки.
- Вихідна структура не alias-иться з input, якщо це прямо не доведено contract. Заборонені паралельні mutable aliases і повторний вхід у той самий mutable handle.

## Ownership, threads і cancellation

- Java/Kotlin facade володіє lifecycle і account/session ownership. Batch живе протягом синхронного bridge виклику; Rust не зберігає його адресу й не викликає Java callback.
- Кожен асинхронний результат, якщо його вимагає майбутній slice, несе `owner_id`/generation і request token. Facade відкидає stale/canceled/іншого account результат до UI або effects. Native worker не торкається View і не утримує `JNIEnv*`.
- `JNIEnv*` thread-local; local refs не переживають JNI call. Global refs заборонені без явного owner/destroy і доказу відсутності use-after-free. Native thread attach/detach документується. DirectByteBuffer допускається лише після доказу lifetime/ownership, включно з cancel/close/process death.
- Rust ядро не керує Activity, Android lifecycle, permission, database transaction, network, MediaSession чи UI effect. Один authoritative writer зберігається в чинному Java/native handler.

## Помилки та panic

Кожна ABI функція повертає стабільний integer status; payload не використовується як прихований error. Мінімальні класи: `OK`, `INVALID_ARGUMENT`, `INPUT_TOO_LARGE`, `BUFFER_TOO_SMALL`, `UNSUPPORTED_ABI`, `UNSUPPORTED_CAPABILITY`, `CANCELED`, `INTERNAL_ERROR`. Slice може звузити список, але коди і mapping до legacy result фіксуються у своєму ADR/contract. На помилці вихідні лічильники/буфери мають визначений стан і не містять часткового результату, якщо contract явно не дозволяє atomic partial output.

`rust-bundle` має release `panic = "abort"`. Тому `catch_unwind` не є механізмом відновлення в release. Не панікувати на некоректному вводу: перевірити всі bounds до індексації/алокацій; уникати `unwrap` на зовнішніх даних; не дозволяти unwind через C ABI. OOM, SIGSEGV, abort або пошкодження пам’яті — process-fatal, і після них не можна «спробувати legacy у тому самому процесі». Безпечний fallback доступний для звичайного status error, unsupported ABI/capability або недоступного library до виклику.

## Backend і fallback

Capability handshake перевіряє ABI/version і потрібні можливості перед використанням. Facade обирає Rust лише коли feature flag увімкнений, native library завантажена й контракт сумісний. Для вимкненого прапорця, відсутньої бібліотеки, незнайомої capability або контрольованої помилки Rust виконується legacy backend із тим самим входом; сама функція лишається доступною. Не приховувати в telemetry/логах приватний payload.

Прапорець має бути незалежним від функції та мати безпечний legacy default до окремого rollout рішення. Якщо Rust повернув некоректний результат, не застосовувати його side effects: facade відкидає результат і використовує legacy лише якщо це безпечно/ідемпотентно для конкретного pure slice. Stateful effects не повторювати автоматично. Після fatal native crash fallback у поточному процесі неможливий; окремий майбутній startup health policy має вимикати candidate тільки на чистому запуску.

## Вимірювання й перевірка

Для кожного bridge окремо виміряти Rust kernel, конвертацію/копіювання, JNI/FFI виклик, allocations/GC і end-to-end UI scenario. JNI на кожен рядок/символ/frame/sample заборонений. Приймати bridge лише за differential oracle, negative lengths/null/overflow/invalid encoding/oversize/short output tests, ownership/thread/cancel checks і bridge-inclusive вимірюванням. Fuzz/property tests і unsafe review потрібні для складного парсингу/меж; host test не замінює Android device evidence.

## Наслідки

Версіонування й явний ownership збільшують трохи boilerplate, зате роблять ABI reviewable і дозволяють залишити legacy шлях для звичайних помилок та непідтриманого середовища. Цей ADR не затверджує конкретні символи, структури, максимальні розміри, async model або default rollout; їх фіксує ticket першого bridge після oracle та capability handshake.

## Джерела у дереві

- `YUMIGRAM_RUST_MASTERPLAN.md` §§3–5, особливо §4.1: fixed-width, versioned structures, bounds, UTF-8, explicit errors, `repr(C)`, panic=abort і lifetime правила.
- `docs/rust-migration/adr/architecture.md` (A03): facade/domain, Android ownership, fallback та no-duplicate-engine межі.
- `TMessagesProj/jni/rust-bundle/Cargo.toml`: `panic = "abort"`, `staticlib`, один агрегований Rust runtime.
- `TMessagesProj/jni/CMakeLists.txt`: існуючі `tgrust`, Wallet UniFFI/JNI та окрема twidget процесна межа.
- `TMessagesProj/jni/tgnet/EngineHost.{h,cpp}` і `tgnet/ENGINE.md`: окремий чинний MTProto ABI та session ownership.
