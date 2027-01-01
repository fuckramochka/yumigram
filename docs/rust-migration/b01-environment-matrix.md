# B01 executable environment matrix

**Status: PARTIAL — baseline build not run.** This is a read-only map of the pins and current host observations from the B01 readiness audit. No tools were installed and no build/test was run.

| Gate | Required project pin / target | Host state | Evidence needed to close |
|---|---|---|---|
| Java compile and Gradle | JDK 17; Gradle wrapper 9.9.2; AGP 9.5.2; Kotlin plugin 2.2.21 | `java`, `javac`, and `gradle` absent; `JAVA_HOME` unset | Controlled JDK/container identity, wrapper distribution checksum, exact command and exit receipt |
| Android platform/package | compile/target API 36; build-tools 36.0.0; baseline `:TMessagesProj_AppStandalone:assembleAfatStandalone` | `sdkmanager` absent; SDK variables unset | SDK package inventory, resolved variant, merged manifest, APK package/version/cert/ABI and SHA-256 |
| Native build | app NDK 27.2.12479018; CMake 3.22.1; Media3 effect separately declares NDK 28.2.13676358 | CMake absent; `ANDROID_NDK_HOME` unset | Exact NDK/CMake provenance, native dependency/gitlink state, compile/link logs, ELF inventory |
| Rust | rust-bundle 1.99.1; gram-wallet 1.96.1; twidget pins separately declared | host Cargo/rustc 1.100.0; not matching repo pins; Android targets not evidenced | Each pinned toolchain and target list, lockfile identity, `cargo fmt/test/clippy` receipts per root, Android archive/link proof |
| Container / Python | Docker image `gradle:9.9.2-jdk17-noble`; Python 3.11 | Docker absent | Image digest (tag alone is mutable), resolved package snapshot, Python/package versions |
| Device acceptance | Exact candidate APK and supported API/ABI device | `adb` 37.0.0 exists; `adb devices -l` is empty | Device fingerprint/API/ABI, installed APK SHA, command/output receipts for smoke and relevant page-size checks |

## Gate order

1. Recreate the declared environment in a controlled image and record its digest and resolved package versions.
2. Confirm gitlinks and lockfiles before invoking the baseline `afatStandalone` build; keep plugin-test variant separate.
3. Bind compile output to APK, certificate, package/version, ABI and ELF receipts. A successful compile alone does not close APK reproducibility (B09), device acceptance, or release gates.

The local host snapshot cannot establish the pinned Android toolchains or any Android runtime result. `adb` availability is not evidence of a connected device.
