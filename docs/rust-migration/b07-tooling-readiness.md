# B07 — tooling readiness and blocked evidence

**Status: inventory only; no build, symbol extraction, symbolization, sanitizer run, or device memory capture was performed.** This supplements [`native-symbol-memory-tools.md`](native-symbol-memory-tools.md) with concrete repository and host checks.

## Repository inventory

| Item | Observed configuration | What it establishes |
|---|---|---|
| App native ABI | `TMessagesProj/build.gradle` sets `abiFilters "arm64-v8a"` in the inspected app configuration. | Current source declares ARM64 for this configuration. Verify the actual variant output before treating it as the complete supported matrix. |
| Debug symbols | `ndk.debugSymbolLevel = 'FULL'` is set on the listed debug, HA, standalone, and release build types. | A request to emit full debug symbols; not proof that each produced ELF has matching DWARF or that an APK/symbol archive contains it. |
| Container build | `Dockerfile` invokes `assembleAfatStandalone` by default (or debug plugin-test), with Gradle build cache enabled. It creates `/home/source/TMessagesProj/build/outputs/native-debug-symbols`, then copies APK and mapping outputs back. | The inspected command does not copy a native-debug-symbol archive back to the workspace. The created directory alone is not a symbol artifact. A later workflow change or different task could alter this; inspect the actual run outputs. |
| Crash diagnostics | `Tools/QA-NATIVE-CRASH.md` requires exact binary/build-ID/ABI matching before attribution and explicitly avoids raw tombstone collection. | A constrained diagnostic policy and capture expectations, not a symbol manifest or a completed attribution. |
| 16 KB audit | `docs/rust-migration/abi-16kb-audit.md` gives an NDK `llvm-readelf` inspection recipe and notes no repo gate/output for all APK ELF and ZIP alignment. | Static recipe only; does not establish alignment in an APK. |

## Host tool availability observed in this checkout

The following availability check was run from the workspace shell:

```sh
command -v readelf addr2line llvm-readelf llvm-addr2line ndk-stack simpleperf adb perf heaptrack valgrind
```

Observed paths: `/usr/bin/readelf`, `/usr/bin/addr2line`, `/usr/bin/adb`, and `/usr/bin/perf`. No path was returned for `llvm-readelf`, `llvm-addr2line`, `ndk-stack`, `simpleperf`, `heaptrack`, or `valgrind`. No `ANDROID_HOME`/`ANDROID_SDK_ROOT` path was reported by the shell check. `adb devices -l` returned an empty device list. The workspace has no `TMessagesProj/build/outputs/native-debug-symbols` directory. These are observations of this environment at audit time; they do not establish that CI or another machine lacks those tools.

## Commands to run once an exact build is available

Run these against one retained APK and its symbols from the same build. Substitute real paths and retain output, tool versions, exit status, source identity, variant, and ABI in the receipt. These are recipes, not commands executed for this audit.

```sh
sha256sum candidate.apk candidate-native-symbols.zip
unzip -l candidate.apk
unzip -l candidate-native-symbols.zip

# For each packaged lib/<abi>/*.so and its matching unstripped symbol ELF:
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf" \
  -h -n -S -d -lW extracted/libexample.so
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf" \
  -h -n -S -d -lW symbols/libexample.so

# Only after build ID and ABI match, symbolize a validated module-relative offset:
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-addr2line" \
  -C -f -i -e symbols/libexample.so 0xVALIDATED_RELATIVE_OFFSET

# Device memory samples for a controlled repeated run (capture the package PID too):
adb shell dumpsys meminfo me.yumigram.app.web
```

For crash attribution, preserve the raw diagnostic only under the separately authorized diagnostic flow in `QA-NATIVE-CRASH.md`; this inventory does not authorize or perform raw trace capture. `addr2line` must receive a validated module-relative offset, not an unsanitized runtime address. For device memory work, record device/API/build fingerprint, exact APK SHA-256, scenario, timestamps, repeated idle/active samples, and whether process exit was an OS memory-pressure event. A single `dumpsys meminfo` sample does not prove a leak or improvement.

## Blocked evidence

- No exact APK bytes or corresponding unstripped symbol artifact are present in this workspace, so no APK-to-symbol build-ID comparison or real symbolization is possible.
- The native-symbol output directory is not present, and the inspected Docker command only creates it; symbol artifact retention/copying needs confirmation or an explicit workflow output before CI can supply this evidence.
- No Android SDK NDK tools were found through the inspected environment variables/PATH; only generic GNU `readelf` and `addr2line` are available. Their presence does not replace the pinned NDK tools for a reproducible receipt.
- No attached Android device is visible to `adb`; no PSS/RSS series, sanitizer execution, native heap profile, or physical-device diagnosis can be claimed.
- `FULL` debug-symbol configuration is not an artifact inspection. B07 stays incomplete until the exact APK, matching symbol files, manifest, tool versions, per-library build IDs and ABI, and any requested memory/device results are retained and reviewed.
