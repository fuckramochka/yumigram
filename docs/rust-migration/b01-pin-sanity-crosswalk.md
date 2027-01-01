# B01 pin sanity crosswalk

Status: source/configuration cross-check only. No toolchain install or Android build was run.

| Component | Repository declaration | Local observation | Result |
|---|---|---|---|
| JDK | `Dockerfile` uses `gradle:9.9.2-jdk17-noble`; Java sources target 17 | `java` and `javac` are absent from PATH | Declared pin is clear; local compile is blocked |
| Gradle | `gradle-wrapper.properties` pins Gradle 9.9.2 | `./gradlew` exists, but wrapper execution requires the missing JDK | Pin cross-check passes; execution unverified |
| AGP / Kotlin | Root `build.gradle`: AGP 9.5.2, Kotlin Gradle plugin 2.2.21 | No Gradle executable or JDK | Config values confirmed; resolution/build unverified |
| Android SDK | `TMessagesProj/build.gradle`: `compileSdk 36`; Docker installs command-line tools archive 15859902 and build-tools 36.0.0 | `ANDROID_HOME` unset; `sdkmanager` absent | Pin recorded; local SDK presence unconfirmed |
| NDK | App module pins 27.2.12479018; Docker also provisions 28.2.13676358 for included Media3 | `ANDROID_NDK_HOME` unset; no NDK toolchain found in PATH | Both declared versions identified; app/native compile unverified |
| CMake | Docker provisions CMake 3.22.1 | `cmake` absent from PATH | Pin recorded; native build blocked |
| Rust | Bundle and both twidget manifests pin 1.99.1; wallet pins 1.96.1 | Installed Rust/Cargo are 1.100.0 | Local compiler differs from project pins; pinned toolchain execution unverified |
| Device | — | `adb` exists; `adb devices -l` returns no attached device | Device gates cannot run |

The checked-in declarations are internally specific enough to name the missing prerequisites, but do not prove a successful baseline build. Rust toolchain files are crate-specific: do not infer that wallet 1.96.1 and bundle/twidget 1.99.1 are interchangeable. The wrapper version alone does not establish AGP or plugin dependency resolution.

To close B01, run the declared wrapper/build path in an environment with JDK 17, SDK/build-tools 36, both declared NDKs, CMake 3.22.1, and each crate's pinned Rust toolchain/targets; record exact command, resolved versions, source/submodule state, variant, result and artifact identity. Current host has no Android SDK variables, Java, CMake, or attached device, so no baseline compile claim is made.
