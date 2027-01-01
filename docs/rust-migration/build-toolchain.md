# B01 — відтворення build toolchain: інвентар і прогалини

Стан: статичний аудит checkout `optimization` (HEAD `c350160e9`). Це не результат baseline compile: повну Android збірку не запускали.

## Декларовані версії

| Частина | Джерело | Зафіксовано |
|---|---|---|
| Java/JDK | `Dockerfile` base image | `gradle:9.9.2-jdk17-noble` (tag, не digest) |
| Gradle | `gradle/wrapper/gradle-wrapper.properties` | 9.9.2; `build.yml` запускає Docker workflow |
| Android compile/target | `TMessagesProj/build.gradle` | compileSdk 36; Android API 36 у Docker |
| Build tools | `Dockerfile` | 36.0.0 |
| Android NDK app | `TMessagesProj/build.gradle`, `Dockerfile` | 27.2.12479018 |
| Android NDK Media3 effect | `Dockerfile` comment/env | 28.2.13676358; пов’язаний із pinned included Media3 build / AGP 9.5.2 |
| CMake | `Dockerfile` | 3.22.1 через sdkmanager |
| Android command-line tools | `Dockerfile` | archive id 15859902; URL формується в `ANDROID_SDK_URL` |
| AGP | root `build.gradle` | 9.5.2 |
| Kotlin Gradle plugin | root `build.gradle` | 2.2.21 |
| Rust bundle | `TMessagesProj/jni/rust-bundle/rust-toolchain.toml` | 1.99.1, чотири Android targets |
| gram-wallet | `TMessagesProj/jni/gram-wallet/rust-toolchain.toml` | 1.96.1 + rustfmt/clippy |
| TW widget Rust | окремі toolchain-файли в `jni/twidget/{rust,client}/rust-toolchain.toml` | треба узгодити фактичні channel окремо; вони не тотожні bundle pin за припущенням |
| Python SDK | Dockerfile + workflow | Python 3.11; Docker ставить через deadsnakes, SDK-only workflow використовує setup-python 3.11 |

## CI шлях

`.github/workflows/build.yml` використовує checkout і передає source в контейнерний build. Dockerfile збирає `assembleAfatStandalone`, а для plugin-test — `assembleAfatDebug -PpluginTest`. Docker base image закріплений тегом, не image digest; Ubuntu пакети та deadsnakes PPA не pin-нуті за snapshot/package checksum. Тому декларація версій не гарантує бітову відтворюваність середовища.

## Локальне середовище на момент аудиту

- Є `rustc 1.100.0` та `cargo 1.100.0`; це не pinned Rust 1.99.1/1.96.1. Невідомо, чи rustup може автоматично завантажити потрібні toolchain/targets у поточній мережі.
- `java`, `javac`, `cmake` не знайдені у PATH. Через це локальний Gradle/Android baseline compile не відтворено.
- Docker executable не знайдений у PATH під час перевірки.
- Android SDK/NDK installation не підтверджено командами, тому наявність їхніх бінарників не заявляється.

## Що доведено / що лишається

Доведено лише читання конфігурації з перелічених файлів і версій доступних локальних Rust executables. Для завершеного B01 потрібні CI/container або контрольоване середовище з JDK 17, Gradle wrapper 9.9.2, SDK 36/build-tools 36.0.0, обома NDK, CMake 3.22.1 і потрібними Rust toolchains; далі треба зібрати baseline variant, записати точні команди, результати й версії, включно з submodule станом. Не використовувати секрети signing і не робити release build як доказ без окремої перевірки артефакта.
