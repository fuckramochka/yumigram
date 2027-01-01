# B05 supported-package ABI and flavor proof obligations

**Disposition: source/configuration only; B05 remains NOT STARTED.** This note separates application packaging configuration from native archive capability and from feature-flavor behavior.

## Evidence in the checked-in build configuration

| Layer | Declared scope | What it does not prove |
|---|---|---|
| `TMessagesProj` library module | `ndk.abiFilters` contains only `arm64-v8a`; CMake's imported Rust archive path is parameterized by `ANDROID_ABI`. | A successful app APK, a linked B05 entry, or no-op behavior. |
| `TMessagesProj_App` application module | Flavors `bundleAfat` and `afat`; both declare `arm64-v8a`. Build types are `debug`, `standalone`, and `release`. | That every flavor/build type is built or released by CI, or that a B05 selector exists in any one of them. |
| `TMessagesProj_AppStandalone` | Flavor `afat` declares `arm64-v8a`; build types are `debug` and `standalone`. The normal Docker build command is `:TMessagesProj_AppStandalone:assembleAfatStandalone`. | That a candidate APK currently exists locally or has verified manifest, signer, JNI/DEX, symbols, or device receipts. |
| Native Rust bundle scripts and archives | Include `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86` paths/configuration. | Application ABI support for the latter three: the checked app Gradle filters package only arm64. |

The normal workflow artifact is named `Yumigram-arm64-v8a`; `plugin-test` uses a separate `assembleAfatDebug -PpluginTest` path and `Yumigram-plugin-test-arm64-v8a` artifact. In `TMessagesProj_AppStandalone`, debug normally adds `.web`, and with `-PpluginTest` adds `.plugintest`; standalone adds `.web`. These are distinct build/package identities, not a supported-ABI or B05 feature matrix.

## B05 status by package target

| Target | Source status | Required proof before claiming supported handshake/no-op |
|---|---|---|
| `afatStandalone` normal app (`arm64-v8a`) | Release-like source target named by Docker/workflow; not built here. No B05 header/function/JNI wrapper/selector exists. | Exact candidate APK SHA and run inputs; DEX/JNI descriptor; linked native-library/ELF identity; symbol retention through objcopy→CMake→final `.so`; valid handshake and unsupported/no-library path preserving legacy before feature work. |
| `afatDebug -PpluginTest` (`arm64-v8a`) | Separate plugin-test artifact/variant. No B05 route is evidenced. | Treat as a distinct test package. Prove variant-specific manifest/application ID, DEX/native linkage, and explicit handshake calls; it cannot substitute for the release-like app receipt. |
| `bundleAfat` or other `TMessagesProj_App` flavor/build types | ABI filters are source-declared, but no B05 build or exact output is in this checkout. | Select the actual shipped variant first; then repeat package ABI, identity, link/export, and facade fallback receipts for that exact target. |
| `armeabi-v7a`, `x86_64`, `x86` | Native bundle/archive capacity only; absent from the app filters above. | Unless application filters are deliberately expanded, prove these remain unsupported and the facade avoids candidate dispatch. Do not infer package support from a Rust archive. |

## Matrix that still needs values and receipts

1. Freeze the supported application variant set independently from the archive ABI set. Bind each row to a resolved variant, application ID, signer, APK SHA and `lib/<abi>` inventory.
2. For every supported app row, record the handshake header/layout/version/status/capability contract, final JNI entry or direct export model, and a successful native link/DEX inspection.
3. For each unsupported ABI, absent library/symbol, rejected version/size, or zero-capability result, record that the facade chooses the existing Java/native legacy implementation before any candidate operation. Missing-library handling occurs in the facade; it is not a function status.
4. Keep `panic=abort` separate: fatal process abort is not recoverable as a handshake no-op. Error-status fallback needs an explicitly bounded, pure/idempotent slice and unchanged replayable input.

No exact APK, final DEX/symbol inspection, or B05 runtime receipt is present in this checkout. The numeric ABI, status table, structure sizes and capability bits remain undecided in `b05-status-code-freeze-gaps.md`.
