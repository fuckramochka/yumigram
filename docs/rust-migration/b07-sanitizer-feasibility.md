# B07 — sanitizer feasibility checklist

**Disposition: NOT RUN / NOT FEASIBLE IN THIS CHECKOUT.** This is a source and host-tool checklist only. No sanitizer build, install, or device run was attempted.

## Current blockers

- Local `java`, `gradle`, and `cmake` are missing; Android SDK/NDK availability is not established. No attached device is listed by `adb`.
- `simpleperf`, `llvm-readelf`, `llvm-addr2line`, `ndk-stack`, `heaptrack`, and `valgrind` are absent. Generic `readelf`, `addr2line`, `adb`, and `perf` exist, but do not supply an Android sanitizer toolchain or device runtime.
- The workspace has no exact APK or native-symbol archive. Docker requests `FULL` symbols but the inspected command copies APK and mapping outputs, not a native-symbol archive; Actions uploads the APK/checksum and build log, not symbols.
- `Tools/QA-NATIVE-CRASH.md` requires exact binary/build-ID/ABI matching and constrains diagnostic capture. FULL symbols alone do not prove sanitizer coverage or memory correctness.

## Required receipt before a sanitizer run

- Select the exact app variant/ABI and a sanitizer supported by the pinned NDK and target device; record compiler/runtime versions and all sanitizer flags.
- Build a dedicated instrumented candidate with matching unstripped libraries. Retain its APK SHA-256, symbols SHA-256, per-library ABI/build IDs, and reproducible build log.
- Confirm the matching sanitizer runtime is packaged and loads on the selected device/API; record device fingerprint and page size.
- Run an isolated synthetic scenario set for allocation/free, repeated lifecycle, cancellation, media replacement, and teardown. Capture sanitized summaries and exit status without production account data or raw unrestricted tombstones.
- Keep sanitizer findings separate from PSS/RSS profiling and performance claims; a sanitizer run is not a leak-rate or rollout pass.

Until those prerequisites exist, B07 remains a tooling plan. No sanitizer support or clean run is established.
