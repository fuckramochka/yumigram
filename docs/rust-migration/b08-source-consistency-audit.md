# B08 — source consistency audit

Status: **static consistency only**; no APK/ELF inspection, build, or page-size runtime check.

Compared `abi-16kb-audit.md` with the current Gradle, CMake, workflow, and B04 artifact report:

- `TMessagesProj/build.gradle` declares `abiFilters "arm64-v8a"`. The app wrapper modules `TMessagesProj_App`, `TMessagesProj_AppStandalone`, `TMessagesProj_AppHuawei`, and `TMessagesProj_AppHockeyApp` also declare ARM64 filters in their flavor setup. `TMessagesProj_AppTests` has one too, but is a test module, not an additional release ABI. This is source evidence for ARM64 configuration, not proof of every published variant's packaged contents.
- The main module declares build types `debug`, `HA_private`, `HA_public`, `HA_hardcore`, `standalone`, and `release`; wrapper modules add `minApi` flavors. Do not treat the four targets listed by native helper scripts as app-supported outputs. The exact published variant set still needs to be reconciled with real artifacts.
- `TMessagesProj/jni/CMakeLists.txt` applies `-z,max-page-size=16384` to `twidget` and `${NATIVE_LIB}`, and `-z,common-page-size=16384` to `${NATIVE_LIB}`. This does not establish the load alignment of every linked/prebuilt or separately packaged `.so`, nor APK ZIP alignment.
- The workflow names the ordinary uploaded APK artifact `Yumigram-arm64-v8a` (and a separate plugin-test artifact with the same ABI label). This is a label and workflow intent, not APK-content evidence.
- B04 records that CI run #315 succeeded and uploaded an APK, but the APK bytes are currently unavailable. Therefore there is no artifact on which to confirm actual ABI entries, ELF segments/build IDs, or `zipalign` results.

No correction to the existing B08 verdict is needed: it correctly remains **partial / NOT VERIFIED**. To close the source-to-artifact gap, obtain exact APK bytes and provenance, enumerate actual release variants, inspect every packaged `lib/<abi>/*.so` and ZIP alignment, then run install/load smoke on a 16 KB environment and record its page size. No commands beyond read-only source inspection were run for this note.
