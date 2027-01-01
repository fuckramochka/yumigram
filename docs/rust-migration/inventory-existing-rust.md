# B03 — наявний Rust engine: інвентар

Стан дерева: гілка `optimization`, HEAD `c350160e9` на момент аудиту. Read-only огляд source/configuration; жоден runtime не запускався.

## Bundle `libtgrust.a`

- `TMessagesProj/jni/rust-bundle/Cargo.toml`: crate `tgrust`, edition 2024, `staticlib`, `[workspace]` ізольований. Release: `opt-level=3`, один codegen unit, fat LTO, `panic=abort`; wallet crates мають size profile `z`.
- Залежності: `tlottie`, `tinyasr` (із tinylid), `gram-wallet`, `mtproto-ffi`, `twidget_client`, `libprisma`. `src/lib.rs` навмисно не містить логіки: включає crates, щоб їхні C/UniFFI API потрапили до одного архіву та поділяли Rust runtime.
- `prebuild/build_rust_bundle.sh` збирає архів для Android ABI і експортує обмежений набір C symbols; `CMakeLists.txt` імпортує `prebuild/lib/${ANDROID_ABI}/libtgrust.a`. `RUST_BUNDLE_COMMITS` записує rustc 1.99.1 і ревізії залежностей для чотирьох ABI. Це provenance запису, не доказ локальної повторної збірки кожної архітектури.

## MTProto: існуюча інтеграція, не новий кандидат

- `jni/tgnet/EngineHost.{h,cpp}` — process-wide host і C ABI event trampoline. `ConnectionsManagerEngine.cpp` створює/знищує сесії та передає запити в Rust engine.
- За `tgnet/ENGINE.md` Rust engine несе MTProto-сесії/транспортні механізми. C++ `ConnectionsManager` лишається власником request admission/queue, DC table, постійних ключів і помилкової політики. Не створювати паралельний transport/session stack.
- `EngineHost.cpp` звіряє runtime ABI із `ENGINE_ABI_VERSION`; unavailable/mismatch не має запасного session backend: документований шлях завершується abort при `ConnectionsManager::initEngine`.
- Формат `tgnet.dat` зберігає permanent keys; тимчасовий session state старого формату ігнорується/пишеться порожнім (за ENGINE.md). Це критичний downgrade/upgrade контракт.
- Докази: `tgnet/EngineHost.h`, `EngineHost.cpp`, `ConnectionsManagerEngine.cpp`, `tgnet/ENGINE.md`, generated header `prebuild/include/mtproto_engine/mtproto_engine.h`.

## Wallet

`gram-wallet` у `tgrust`; C++20 UniFFI scaffolding/wrappers збираються як `wallet_engine_cpp`, JNI adapter окремо як object library і потрапляє в `libtmessages`. Джерело: `jni/CMakeLists.txt` (wallet targets), `prebuild/build_wallet_engine.sh`. Не зливати цю JNI межу з MTProto або twidget.

## Twidget: дві різні межі

- Widget engine/render path: `twidget/twidget.cmake` створює окрему `libtwidget.so`; engine працює в ізольованому `WidgetEngineService`. Її Rust static archive — окремий `libtwidget_rust.a`, зі своїм header/export map та 16KB page-size link option.
- Client share: `twidget/client` входить у `tgrust`; його C++ JNI bridge додається object library у `libtmessages`. За коментарем CMake, клієнтський процес не мапить `libtwidget.so`.
- Це свідоме розділення процесу, ABI та artifact. Не об’єднувати crate/archive або процесні ролі без окремого ADR.
- Докази: `jni/twidget/twidget.cmake`, `jni/CMakeLists.txt`, `rust-bundle/Cargo.toml`, `prebuild/build_twidget_rust.sh`.

## Інші Rust частини bundle

CMake коментарі/targets і Cargo manifest підтверджують присутність tlottie, tinyasr/tinylid, libprisma, Wallet Engine, MTProto engine та widget client. Їхні функції названі в `jni/CMakeLists.txt` і build scripts; цей аудит не робив повний API/feature inventory кожного upstream crate.

## Межі доказу / подальші дії

- Підтверджені структура, посилання, build wiring і описані власники. Не підтверджено фізичним запуском: ABI поведінку на пристроях, точну тотожність кожного prebuilt archive до source для всіх ABI, perf, повне покриття тестами.
- Наступні корисні задачі: B02 для gitlink/lock provenance; B01 для pinned build reproduction; D01/C04 для вимірюваного music hotspot. MTProto rewrite не є обґрунтованим кандидатом за наявними даними.
