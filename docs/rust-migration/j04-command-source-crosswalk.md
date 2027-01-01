# J04 — command and module crosswalk

**Status: source inventory only; NOT VERIFIED.** No Gradle, Java test, native build, or device command was run for this crosswalk. `./gradlew` is present, but invoking it would need Java and may download the declared Gradle 9.9.2 distribution.

## Repository Gradle modules

`settings.gradle` includes `:TMessagesProj`, `:TMessagesProj_App`, `:TMessagesProj_AppHuawei`, `:TMessagesProj_AppHockeyApp`, `:TMessagesProj_AppStandalone`, `:TMessagesProj_AppTests`, `:TMessagesProj_Modules:webrtc`, and `:TMessagesProj_Modules:jlatexmath`. Media3 is an included build from `TMessagesProj_Modules/media/build-logic-settings` and `TMessagesProj_Modules/media`, not a root project named `:media`.

Current build scripts declare the `afat` flavor for app, standalone, and app-tests; `TMessagesProj_App` also declares `bundleAfat`. The scripts contain debug/release/standalone source-set/build-type behavior. A specific task should be resolved from Gradle after Java/toolchain setup; this source inventory does not assert that every root module has the same variants or that any task has been configured successfully.

## Existing command families

| Scope | Exact entry point or task family | What it covers | Blocker / limit |
|---|---|---|---|
| CI host matrix | `HOST_JUNIT_CLASSPATH="…junit.jar:…hamcrest.jar:…json.jar" bash Tools/run_host_checks.sh` | Broad scripted Java 17 and Python host matrix; requires JUnit 4.13.2, Hamcrest Core 1.3, org.json 20240303. | Java is absent here. Runner can also include expensive source/static checks; no current local receipt. |
| Core library unit tests | Task family `:TMessagesProj:test<BuildType>UnitTest`; likely debug is `./gradlew :TMessagesProj:testDebugUnitTest`. Confirm using `./gradlew :TMessagesProj:tasks --all` after toolchain setup. | Gradle JVM tests under `TMessagesProj/src/test`. | Java/Gradle unavailable; no task listing/compile receipt. |
| App variant assembly | `./gradlew :TMessagesProj_App:assembleAfatDebug` or `:TMessagesProj_AppStandalone:assembleAfatStandalone` (examples from declared flavors/build types) | Android packaging/build, including native dependencies as configured. | Java, Android SDK/NDK/CMake pins and recursive submodule sources unavailable; examples are not verified task names. |
| App instrumentation | `./gradlew :TMessagesProj_AppTests:connectedAfatDebugAndroidTest` (task-family example only) | Instrumentation tests in the app-test module against the selected target. | Exact task/target matching is unverified; no Java/SDK/device. `adb devices -l` was empty. |
| Player host slice | `bash Tools/player-tests/run.sh`; `bash Tools/player-tests/run-library.sh` | JDK 17 source-17 unit/property/parser checks; library runner compiles `MusicLibraryFilter` with `MusicLibraryFilterTest`. | Java unavailable; D02's local fixture edits have no run receipt. |
| Profile host slice | `sh Tools/profile-tests/run.sh`, followed by named shell/Python checks in `Tools/run_host_checks.sh` | JVM geometry/layout checks and source-level profile checks. | Java unavailable; Python-only individual checks do not substitute for the aggregate suite. |
| Updater host/handoff slices | `bash Tools/updater-tests/run.sh`; `bash Tools/updater-tests/run-delta.sh`; `bash Tools/updater-tests/run-android-handoff.sh` | Java updater/parser tests and Android handoff checks. | Java and Android SDK unavailable; no receipt. |
| Python static/media suites | Individual `python3 Tools/standard-tests/check_*.py` and the three entry points in `Tools/media-stability-tests/README.md` | Scoped source/static/extracted-code assertions. | Not a full Android build, device run, or broad parity receipt. The checks were not run here. |
| Disposable Android smoke | `bash Tools/android-smoke/run.sh` (requires exact APK and documented disposable guest setup) | Installs a supplied APK on an isolated emulator and checks cold start/UI summary. | No APK/device; does not establish signed-in screens, playback, performance, or TalkBack. |
| Rust/native | Per-crate `cargo test --locked` / `cargo check --locked` after inspecting that crate's manifest; then pinned Android build path | Host crate checks versus target/native integration must be reported separately. | Cargo presence is not a receipt; Rust version differs from pins and Android toolchain/device unavailable. Root CI does not currently run Cargo. |

## J04 receipt rule

Record each invocation exactly as run, including resolved Gradle task list where applicable, tool versions, source/tree/gitlink identity, fixtures, exit code, and raw output location. Do not infer execution from module names or scripts being present. Keep source/static, JVM, Android compile, instrumentation, device, and Rust host results as separate evidence. The currently available readiness evidence establishes blockers only, so J04 stays NOT VERIFIED.
