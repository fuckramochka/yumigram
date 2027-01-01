# J04 — baseline regression sweep inventory

**Status: inventory only; no suite was executed for this report.** This is not a green baseline receipt.

## Repository test surfaces found

| Surface | Existing entry points | What the presence proves | Current execution receipt |
|---|---|---|---|
| Standard/static regression | `Tools/standard-tests/README.md`, Python `check_*.py`, selected Java tests | Source-level checks and standalone Java helpers exist | No consolidated current-run receipt found |
| Player/music | `Tools/player-tests/*.java`, `run-library.sh` | Host Java filter/player tests exist | Not run; this environment has no `java` executable |
| Profile/Yumior | `Tools/profile-tests/`, `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` | Geometry/layout scripts and device acceptance specification exist | No device receipt found; no connected ADB target in current environment |
| Media stability | `Tools/media-stability-tests/README.md`, three `check_*.py` scripts | Static ownership/round/visualizer checks exist | No results receipt collected in `docs/rust-migration/media-baseline.md`; not run here |
| Updater | `Tools/updater-tests/run.sh`, `run-delta.sh`, `run-android-handoff.sh`, Java tests | Delta and install policy test entrypoints exist | Not run; Java/Android toolchain absent |
| Android smoke | `Tools/android-smoke/run.sh`, picker scripts | Build/install/render/device smoke entrypoints exist | Not run; `adb devices -l` currently lists no devices; Java/CMake absent per B01 audit |
| Plugin | `Tools/plugin-tests/check_*.py`, `plugins-pysdk/tools/check_engine_contract.py` | Static plugin contract checks exist; plugin ABI report cites one Python contract checker pass | That isolated pass is not a whole-app regression sweep; no current suite receipt |
| Chat | `Tools/chat-tests/check_link_preview_dismissal.py` and Java template | A targeted static check and template exist | No consolidated run receipt |
| Rust/native | Rust bundle, Cargo tests and scripts in `Tools/standard-tests` | Native source and test tooling exist | No baseline full Rust/Android run receipt located for this audit |

## Environment evidence

- `command -v java` returned no path.
- `command -v adb` returned `/usr/bin/adb`; `adb devices -l` listed no attached devices.
- `command -v cargo` returned `/home/user/.cargo/bin/cargo`. That alone does not establish the pinned project Rust toolchain or Android target setup.
- Earlier B01 inventory reports no local Java/CMake/Docker and no Android baseline build. No APK/AAB is present in the inspected checkout, so artifact-dependent checks cannot run against the exact T32 baseline.
- Existing docs include plans and source audits (`media-baseline.md`, `music-baseline-trace.md`, `mixed-flow-baseline.md`, `device-locale-matrix.md`); these explicitly state missing device traces/receipts.

## Known local delta

`Tools/player-tests/MusicLibraryFilterTest.java` is modified in the shared worktree with D02 fixture additions. It is not part of a verified test result because Java is unavailable. Do not treat the additions as passing or silently discard them.

## J04 disposition and next evidence

J04 requires baseline regression receipts. Current evidence is insufficient: tests exist, but no full run was performed and no authoritative consolidated receipt was found. Keep J04 **PARTIAL / NOT VERIFIED**. To complete it, run the repository-prescribed checks in the pinned toolchain, record exact HEAD/tree and command/exit status per suite, separate static checks from JVM/instrumentation/device checks, and list pre-existing failures without changing baseline behavior. Device-dependent rows require a connected test device and synthetic fixtures. Do not claim the suite passed based on source presence or a single static checker.
