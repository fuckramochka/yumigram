# B07 — source map for native symbol packaging

**Disposition: SOURCE CONFIGURATION ONLY / SYMBOL ARTIFACT NOT ESTABLISHED.** This crosswalk reads the checked in build configuration and workflow. It does not run a build or inspect an APK.

## What the source requests

- `TMessagesProj/build.gradle` sets `ndk.debugSymbolLevel = 'FULL'` in the listed debug, HA, standalone, and release build types. This asks Android Gradle Plugin to generate full native debug symbols for those configured build types. It does not show the contents, ABI coverage, or build IDs of any generated output.
- `Dockerfile` creates `/home/source/TMessagesProj/build/outputs/native-debug-symbols` before staging the checkout under `/home/gradle` and invoking Gradle there. In the inspected Docker command, build results are copied from `/home/gradle/TMessagesProj_AppStandalone/build/outputs/apk/` into `/home/source/TMessagesProj/build/outputs/apk/` and mapping files are copied separately. There is no corresponding copy of `native-debug-symbols` back to `/home/source`.
- The source/CI layout therefore does not establish that the pre-created directory receives Gradle output: it is under the mounted source tree, while the Gradle invocation runs against the staged tree in `/home/gradle`. Even if AGP produces symbols under the staged build, the Docker command has no explicit export of them to the mounted workspace.

## What CI retains

- `.github/workflows/build.yml` uploads `yumigram-build-log` and an APK artifact named either `Yumigram-arm64-v8a` or `Yumigram-plugin-test-arm64-v8a`. The APK artifact path pattern includes packaged `*.apk` and adjacent `*.apk.sha256` files.
- The release job downloads only `Yumigram-arm64-v8a` and the release notes. The inspected workflow has no native-symbol archive upload or download step, no symbol manifest, and no build-ID matching step.
- `Tools/QA-NATIVE-CRASH.md` requires matching the exact binary, build ID, and ABI before symbolization and limits diagnostics. That policy specifies how later evidence must be handled; it is not proof that this workflow retained matching symbols.
- The host inventory in `native-symbol-memory-tools.md` and `b07-tooling-readiness.md` reports no local APK/symbol pair and no populated `TMessagesProj/build/outputs/native-debug-symbols` directory. Those reports also note that the pinned NDK symbolization tools and attached device were not found locally.

## Evidence gap and next concrete receipt

Current source supports only a configured request for `FULL` symbols. It does not support claims that symbols were generated for every APK ABI, exported from Docker, uploaded by Actions, retained unexpired, or matched to the APK's ELF build IDs.

To close the source-to-artifact gap on a later exact CI build, retain (1) the APK SHA-256 and variant, (2) the native-symbol archive bytes and SHA-256 from that same build, (3) an explicit workflow upload/download receipt for that archive, and (4) a manifest pairing each packaged `lib/<abi>/*.so` with its unstripped symbol ELF and matching GNU build ID. Only then run the pinned NDK ELF and symbolization checks described in `native-symbol-memory-tools.md`. No workflow or Docker changes are proposed by this audit.
