# J04 — suite execution readiness

**Disposition: NOT VERIFIED.** This is an execution map, not a pass receipt. Source checkpoint observed: `c350160e9`; the shared tree also has a local edit to `Tools/player-tests/MusicLibraryFilterTest.java`. No tests were run for this audit.

## Required receipt shape

J04 depends on B01 and A02. Freeze the exact source/tree and toolchain first. For each applicable suite, record the command, tool versions, exit code, artifact/fixture revision, and known failures. Separate host/static checks from JVM, Android build, instrumentation, and device checks. The existing inventory [`baseline-regression-sweep.md`](baseline-regression-sweep.md) has the broad suite map; this file makes the execution batches explicit.

| Batch | Repository entry point | Evidence type | Present prerequisite/blocker |
|---|---|---|---|
| Standard host checks | `python3 Tools/standard-tests/check_standard_consumers.py`; other `Tools/standard-tests/check_*.py` as scoped | Python/static plus selected fake-boundary production gates | Python 3 exists; the README declares Java 21 for its host check. Java is absent, so do not classify the suite as executable here. |
| Player controllers | `bash Tools/player-tests/run.sh` | Java 17 host unit/property tests, Python checks, parser pass, queue accessibility host checks | Java/JDK compiler is absent. Existing D02 edit in `MusicLibraryFilterTest.java` has no current receipt. |
| Player library projection | `bash Tools/player-tests/run-library.sh` | Java host synthetic projection/lifecycle test | Requires JDK 17; unavailable. Device follow-up is separate. |
| Media stability | Three commands in `Tools/media-stability-tests/README.md` | Python source/extracted-code checks | Python exists, but these were not run for this audit; they are scoped checks, not a full app/device pass. Optional API 36 `ANDROID_JAR` supports one compile boundary. |
| Profile/Yumior host | `Tools/profile-tests/` Java checks and Python `check_*.py` | Static/source and JVM geometry checks | Python exists; Java absent. Inventory scripts individually and preserve test ownership; no consolidated receipt located. |
| Updater | `Tools/updater-tests/run.sh`, `run-delta.sh`, `run-android-handoff.sh` | Java plus Android handoff/build checks | Java and Android SDK/build prerequisites unavailable per B01; no current receipt. |
| Plugin | `Tools/plugin-tests/check_*.py`, plus `plugins-pysdk/tools/check_engine_contract.py` | Python synthetic/static contract checks | Some isolated checker passes are documented, but no aggregate command or whole-app regression receipt. DEX/JVM behavior remains unverified. |
| Android smoke/instrumentation | `Tools/android-smoke/run.sh`, picker/app test entry points | Exact APK, supported ABI guest/device, native install and UI smoke | `adb` exists but `adb devices -l` is empty; Java/CMake and exact baseline APK are unavailable. No launch/instrumentation receipt. |
| Rust/native | Relevant pinned Cargo tests/checks and Android native build | Host Rust and target/native build | `cargo` exists, but that does not establish pinned toolchain/Android targets or baseline build. No full Rust/Android receipt in J04 inventory. |

## Current environment snapshot

- `java`, `cmake`, and `gradle` not found on PATH; `python3`, `adb`, and `cargo` found.
- `adb devices -l`: no attached devices.
- Current HEAD still resolves to `c350160e9`; local shared-tree edits mean the full tree is not clean. Preserve and explicitly include the D02 Java test edit when later freezing the candidate tree.
- The repository's general Android smoke requires a matching, checksum-verified APK and a disposable supported guest/device; the J04 baseline inventory found no APK/AAB in this checkout.

## Completion sequence

1. Resolve B01's pinned JDK/SDK/NDK/CMake/Gradle/Rust environment and A02's route inventory status; freeze source, tree, gitlinks and fixture hashes.
2. Execute each host batch independently and retain raw command/exit output. Record known pre-existing failures against the frozen baseline; do not weaken or edit tests to obtain green status.
3. Build the exact supported Android variants and run instrumentation/device-dependent suites only with their documented disposable test setup and matching artifacts.
4. Summarize all suites, including unrun and blocked rows, with explicit receipts. A successful compile, one checker, or test-source presence cannot close J04.

**Not established:** full regression pass, Android UI behavior, playback/network/decoder behavior, locale/device coverage, Rust-to-Java parity, or release readiness. J04 remains open until exact-current-tree receipts exist.
