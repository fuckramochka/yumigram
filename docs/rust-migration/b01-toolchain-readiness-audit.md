# B01 toolchain readiness audit

**Disposition: PARTIAL / BASELINE NOT BUILT.** Read-only refresh for checkout `optimization` at `c350160e9`. Configuration pins were inspected; no SDK install, build, or test was run.

## Declared build inputs

| Input | Repository declaration |
|---|---|
| Container/JDK | `Dockerfile`: `gradle:9.9.2-jdk17-noble` (tag, no digest) |
| Gradle | wrapper `gradle-9.9.2-bin.zip`; Docker invokes Gradle 9.9.2 |
| Android platform/build tools | API 36, build-tools 36.0.0 |
| Android NDK | App NDK 27.2.12479018; included Media3 effect NDK 28.2.13676358 |
| CMake | 3.22.1 via Android `sdkmanager` |
| Android command-line tools | archive id 15859902 |
| Android Gradle Plugin | 9.5.2 |
| Rust bundle | 1.99.1; four Android targets declared in its toolchain file |
| gram-wallet Rust | 1.96.1 with rustfmt/clippy components |
| twidget Rust | 1.99.1 in both isolated toolchain files |
| Python | Docker requests Python 3.11 |

The declared Docker build tasks are `:TMessagesProj_AppStandalone:assembleAfatStandalone` and, with `YUMIGRAM_PLUGIN_TEST=true`, `:TMessagesProj_AppStandalone:assembleAfatDebug -PpluginTest`.

## Current host observations

| Executable | Observation |
|---|---|
| `java`, `javac`, `gradle`, `cmake`, `docker` | Not found in `PATH` |
| `sdkmanager`, `ndk-build` | Not found in `PATH` |
| `cargo`, `rustc` | 1.100.0 each, newer than the declared Rust pins; not evidence that pinned toolchains or Android targets are installed |
| `rustup` | 1.29.3 |
| `adb` | 37.0.0; `adb devices -l` returned an empty device list |

`JAVA_HOME`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`, and `ANDROID_NDK_HOME` were not set in the inspected environment. No local JDK/SDK/NDK/Gradle baseline can be claimed from this host inventory.

## Closure evidence still needed

Use the pinned container or another controlled environment, record the image digest and resolved package/tool versions, confirm required Rust toolchains and targets, then build the specified baseline variant from the exact checkout and capture the command, exit result, dependency/gitlink state, and artifact identity. A successful compile alone does not establish APK reproducibility or device acceptance; those remain separate gates.
