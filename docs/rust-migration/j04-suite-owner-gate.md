# J04 — suite owners and execution gates

**State: NOT VERIFIED.** This crosswalk maps existing suite entry points to their source/build owners and prerequisites. It does not claim any suite ran or passed. Current checkout is `optimization` at `c350160e9`; the working tree is dirty, so future receipts must bind both commit and tree/fixture hashes.

| Suite batch | Source / operational owner | Entry point | Minimum prerequisites | What the receipt may claim |
|---|---|---|---|---|
| Host Java + Python | Each suite's owning source area; common harness is `Tools/run_host_checks.sh` | `HOST_JUNIT_CLASSPATH=... bash Tools/run_host_checks.sh` | Pinned JDK 17, JUnit 4.13.2, Hamcrest 1.3, org.json 20240303, Python 3; exact host dependency hashes | Host tests and named Python checks only; no Android packaging, device, or Rust parity |
| Player library / D02 | `Tools/player-tests/`; behavior owner is `MusicLibraryFilter` and its Java test | `bash Tools/player-tests/run-library.sh`; broader `bash Tools/player-tests/run.sh` | JDK 17; frozen Java source/test/fixture hashes and accepted expected output; resolve current `ALL` versus `ARTISTS` tie fixture before claiming artist-sort coverage | Java host helper coverage only; test source presence is not execution, and this is not an independent pre-change oracle |
| Profile/Yumior host | `Tools/profile-tests/` and profile/Yumior source owners | `sh Tools/profile-tests/run.sh` plus named host checks | JDK 17 for JVM portion; Python for scoped source checks; exact source and fixture identity | Only named geometry/layout/source checks; no screen, motion, TalkBack, or device parity |
| Media stability host | `Tools/media-stability-tests/` and owning media source modules | Three commands listed by `Tools/media-stability-tests/README.md` | Python 3; any optional Android API 36 compile boundary needs matching `ANDROID_JAR` | Scoped source/extracted-code assertions only; not playback or lifecycle runtime behavior |
| Updater host | `Tools/updater-tests/`; Java parser/policy sources | `bash Tools/updater-tests/run.sh`; `run-delta.sh` | JDK 17 and the suite's declared dependencies; frozen fixture and source hashes | Host parser/policy cases only; not Android importer, signed install, or installer success |
| Updater Android handoff | Android app/installer owners and updater test module | `bash Tools/updater-tests/run-android-handoff.sh` | Java, pinned SDK/NDK/Gradle, exact APK and disposable supported emulator/device | Only the exact handoff scenarios listed in its receipt; not broad app acceptance |
| Plugin source compatibility | Plugin SDK/bridge owners; scripts under `Tools/plugin-tests/` and `plugins-pysdk/tools/` | Individual `python3 Tools/plugin-tests/check_*.py`; `python3 plugins-pysdk/tools/check_engine_contract.py` | Python 3; exact checker and fixture hashes | Static/synthetic signature or source checks only; not complete JVM descriptors, DEX dispatch, or Android callbacks |
| Android instrumentation | `TMessagesProj_AppTests` and its app target/variant | Gradle connected `AndroidTest` task after resolving exact configured task | Java, Gradle wrapper, SDK/NDK/CMake, matching merged manifest and APK, supported emulator/device, test account/data isolation as applicable | Only named instrumentation methods on the bound APK/device/API/ABI; not unlisted features or other variants |
| Disposable Android smoke | `Tools/android-smoke/` with artifact/device operator | `bash Tools/android-smoke/run.sh` | Exact checksum-verified APK, isolated disposable guest, `adb`, supported emulator/device | Cold-start/UI-summary smoke only; not sign-in, playback, performance, locale matrix, or TalkBack |
| Rust host crates | Each Cargo crate's source owner; keep each crate boundary explicit | Per crate: `cargo test --locked` or `cargo check --locked` | Intended pinned Rust channel/targets, locked dependencies, exact crate tree | That crate's host behavior only; not Java differential or Android JNI/link proof |
| Native Android build | CMake/JNI and bundle owners | Repository's declared Docker/Gradle path after toolchain setup | Pinned JDK/Gradle/AGP, SDK, both relevant NDK pins, CMake, initialized and source-pinned submodules, exact variant | Build/link evidence only; not ABI runtime, device behavior, or suite test pass |

## Current blockers

- `java`, `javac`, `gradle`, and `cmake` are absent. The Android SDK/NDK are not established in this host inventory.
- `cargo`, `python3`, and `adb` are present, but no Android device is attached (`adb devices -l` was empty in the latest recorded inventory).
- The exact historical CI APK and checksum bytes are not in the checkout; no APK/AAB is present in the local baseline inventory.
- The shared tree contains a modified D02 Java test. Preserve it and bind its exact hash in any later receipt; do not treat it as an unmodified historical baseline.
- Rust candidate crates are isolated and unconnected to the shipping JNI/app path. Host Cargo output cannot close native build or app acceptance.

## Receipt rule

For each batch, store exact command, tool versions, exit code, stdout/stderr reference, commit plus dirty-tree hash, source and fixture hashes, and artifact identity where applicable. Mark unsupported batches `BLOCKED`, unattempted batches `NOT RUN`, and executed failures `FAIL`; never infer a pass from source files, one checker, or compilation alone. Keep host, Rust-host, Android-compile, instrumentation, device, and release evidence separate.

J04 remains **NOT VERIFIED** until the applicable batches have candidate-bound receipts and the known failures are compared with the frozen baseline.
