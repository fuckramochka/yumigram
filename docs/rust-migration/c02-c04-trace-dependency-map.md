# C02 → C04/C06 trace dependency map

**Status: dependency map only.** C02 remains a setup recipe; no module was added and no Gradle/device work was performed. This map links its unresolved choices to the evidence C04 and C06 require.

## Target and identity chain

| Link | Current source fact | What a receipt must bind | Unresolved point |
| --- | --- | --- | --- |
| Benchmark module → product module | `docs/rust-migration/macrobenchmark-setup.md` proposes a separate `com.android.test` module targeting `:TMessagesProj_AppStandalone`. | Exact benchmark module build, benchmark APK SHA-256, target project path, and target variant. | No C02 module exists. AGP 9.5.2 `com.android.test` Groovy DSL location/shape for `targetProjectPath` and `targetVariant` has not been validated. |
| Product module → variant | `TMessagesProj_AppStandalone/build.gradle` declares `afat`, `debug`, and `standalone`; `TelegramBuildAppPlugin` enables `afatDebug` and `afatStandalone`. | Exact chosen target variant, build type, flavor, compiler/profile settings, and target APK SHA-256. | `afatDebug` is not release-like; C01 prohibits comparing debug to release. `afatStandalone` is the source-level release-like candidate, but must be checked for Macrobenchmark profiling and install/signing behavior. The intended C01 target has not been fixed. |
| Variant → package identity | `APP_PACKAGE=me.yumigram.app`. Standalone module’s default `afatDebug` and `afatStandalone` both use `.web`; `afatDebug` instead uses `.plugintest` when `-PpluginTest` is set. | Resolved target application ID, benchmark test APK ID, version code/name, signer certificate digest, and both APK SHA-256 values. | Do not hard-code `me.yumigram.app` from `APP_PACKAGE`. Resolve the effective ID under the exact Gradle properties. Default `.web` IDs mean debug and standalone cannot be installed side by side without an intentional identity strategy. C02’s phrase “explicit application ID” must distinguish test APK identity from target app identity and follow AGP 9.5.2’s actual DSL. |
| Variant → launch/measurement eligibility | Both target build types use `TMessagesProj/config/release/AndroidManifest_standalone.xml`; its launcher aliases target `org.telegram.ui.LaunchActivity`. No `android:profileable` declaration was found in inspected source manifests. | Merged manifest for exact target APK; confirm launcher resolution, non-debuggable profiling eligibility, and measured start boundary. | The merged manifest may include generated/variant contributions not visible in source files. Do not assume `afatStandalone` is profileable by shell until the built merged manifest and physical smoke run prove it. |
| Instrumentation → synthetic app state | C02 calls for a C03 seeded fixture before list scenarios. | Fixture version/digest, seed, entity count/payload size, deterministic account/profile setup, and an assertion that the UI reached the intended fixture state. | The current C02 recipe does not specify an app-ingestible or resettable fixture route. C03 generation alone does not prove the app consumed that fixture. No live account data or network-dependent route may substitute. |

## C04 trace dependencies

C04 is the music baseline trace (`YUMIGRAM_RUST_BACKLOG.tsv`), and its entry requires the exact UI worker route, snapshot/diff timing, and Java baseline. C02 can provide the Android measurement harness and artifact identity, but does not establish the music scenario by itself.

For a usable C04 receipt, bind the same target variant and identity chain above to:

- Exact `MusicLibraryDialog` user action and worker/snapshot/diff route, plus the Java implementation revision and a matching parity fixture digest.
- Deterministic synthetic library data from C03: seed, sizes, payload, account scope, cache/setup state, and digest. Record the visible result and verify the expected data was loaded before timing.
- Whole-app elapsed time from user action to correct rendered result, actual frame deadlines/jank, and separately measured snapshot/diff stages. Keep these as distinct evidence classes; kernel or host-only timing is not C04 device evidence.
- Physical device model/build/API, ARM64 ABI, observed refresh rate, thermal/power/network state, app and benchmark APK SHA-256, signer, warmup/repetitions, valid/invalidated samples, and raw trace/sample paths per `PERFORMANCE.md` and scoreboard template.

`StartupBenchmark` plus generic list scroll, as proposed in C02, does not satisfy C04 until a music-specific action and worker route are instrumented. Existing benchmark configuration must not claim the fixture is ready unless the app route and parity digest are checked.

## C06 comparison dependencies

C06 depends on C04 and D05. It needs Java offload A/B measurements on the same physical device and release-like configuration. C02 supplies neither the D05 offload candidate nor evidence that the candidate APK contains the intended change.

Bind the candidate and baseline separately by commit/tree, APK SHA-256, application ID, signer, variant, and fixture digest. Compare paired AB/BA runs under identical startup/cache/data/device conditions. Preserve Java correctness/parity receipts and run the unrelated-regression coverage requested by C06. Report snapshot, worker/diff, end-to-end action-to-render, jank/frame deadlines, allocations/GC and memory where applicable as separate outcomes. C07 bridge stages are not a substitute for C06’s end-to-end Java offload result.

## Exact unresolved C02 DSL checklist

Before wiring `settings.gradle`, validate the following with the repository’s AGP 9.5.2 and the selected target variant:

1. Whether the supported Groovy DSL accepts `targetProjectPath` and `targetVariant` directly inside `android {}` or exposes them through another AGP 9.5.2 property/API; confirm the exact property names and value shape from the pinned plugin rather than older examples.
2. How the test module declares its own `testApplicationId`/namespace and runner, and whether an explicit target application ID is permitted or should be derived from the selected variant.
3. Whether target variant selection is string `afatStandalone` (recommended candidate for C01 release-like traces) or requires a different API. Also verify the `-PpluginTest` condition cannot silently change the intended target package.
4. Which `androidx.benchmark:benchmark-macro-junit4` version resolves from configured repositories and supports this AGP/SDK combination. No version is currently declared or verified.
5. Whether the merged standalone manifest is shell-profileable, and which exact signer/install arrangement allows the benchmark APK to target that application without changing product identity.

These DSL items are not resolved by this document. Local environment evidence in `c02-module-readiness-audit.md` records no Java/JDK, Android SDK configuration, or connected device, so build resolution and runtime answers remain unavailable here.

## Gate order

1. Fix C01’s release-like target and identity/signing strategy.
2. Validate AGP 9.5.2 module DSL and benchmark dependency with a separate module build; inspect the merged target manifest.
3. Establish a deterministic C03 fixture ingest/reset route and prove fixture readiness in-app.
4. Smoke launch on a physical ARM64 device and record both APK identities.
5. Add the C04 music action/worker scenario and collect its Java baseline with raw traces.
6. Only after D05 candidate parity and build receipts exist, run C06 paired AB/BA end-to-end comparisons.

Do not mark C04 or C06 complete from module compilation, generic startup samples, host timing, or fixture-generation output alone.
