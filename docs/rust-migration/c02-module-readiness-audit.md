# C02 — macrobenchmark module readiness audit

**Status: design crosswalk only.** No benchmark module was added, root Gradle settings were not changed, and no Gradle build was run.

## Crosswalk against the current checkout

| Setup assumption | Current source evidence | Readiness result |
| --- | --- | --- |
| Root build can expose a new Android test plugin | Root `build.gradle` adds AGP `com.android.tools.build:gradle:9.5.2` to the root buildscript classpath; wrapper is Gradle 9.9.2. `settings.gradle` explicitly lists all included app/test projects. | The plugin artifact is on the buildscript classpath, but the `com.android.test` plugin application and target-project DSL have not been resolved or configured in this checkout. Adding a module still requires a settings include and must be checked against AGP 9.5.2. |
| `TMessagesProj_AppStandalone` has an `afatDebug` target | `TMessagesProj_AppStandalone/build.gradle` declares the `afat` flavor and `debug` build type. `TelegramBuildAppPlugin` enables non-release variants only when their flavor is `afat`. | `afatDebug` is a configured variant by source inspection. Its application ID is `me.yumigram.app.web` when the optional `pluginTest` Gradle property is absent; with that property it becomes `me.yumigram.app.plugintest`. Do not derive it from `APP_PACKAGE` alone. |
| A release-like target is available in the same module | The module also declares build type `standalone`, and its `afatStandalone` combination is enabled by the same variant filter. The standalone build type is non-debuggable, minified, resource-shrunk, and signed with the configured release signing config. | `afatStandalone` is the source-level release-like candidate for C01 comparisons. Both `afatDebug` and `afatStandalone` use the `.web` suffix by default, so they share `me.yumigram.app.web`; they cannot be installed side by side under those defaults. The chosen benchmark target and signing/install workflow need to be fixed before configuring the module. |
| Manifest and launch target are available | The standalone module points both `debug` and `standalone` source sets at `TMessagesProj/config/release/AndroidManifest_standalone.xml`. That manifest declares launcher aliases targeting `org.telegram.ui.LaunchActivity`; the base app manifest contains the activity declaration. | The explicit target can be launched through the normal launcher activity. The source manifests inspected here do not declare `android:profileable`; the merged target manifest must be checked before expecting non-debuggable Macrobenchmark profiling to work. |
| Existing app tests can host Macrobenchmark | `TMessagesProj_AppTests/build.gradle` applies `com.android.application`, depends on `:TMessagesProj`, and configures an AndroidJUnitRunner for its own instrumentation tests. | It is a separate test APK/application setup and should not be repurposed as the macrobenchmark module. Keep benchmark dependencies and test source sets isolated. |
| C02 fixture scenario is ready | `docs/rust-migration/macrobenchmark-setup.md` calls for a seeded C03 fixture. The documented setup expects fixture readiness before adding list-scroll measurements. | This audit does not establish that the fixture can be loaded through a safe, deterministic app route. The scenario is blocked on a fixture integration/readiness contract, beyond just creating benchmark source files. |

## DSL and dependency uncertainties

The setup note proposes `com.android.test`, `targetProjectPath = ":TMessagesProj_AppStandalone"`, an explicit `afatDebug` target variant, an instrumentation runner, and `androidx.benchmark:benchmark-macro-junit4` scoped to the benchmark module. The source tree does not contain another `com.android.test` module to copy or validate.

Before implementation, resolve and build the module under the pinned AGP 9.5.2 toolchain to confirm:

1. Where AGP 9.5.2 expects `targetProjectPath` and `targetVariant` in the Groovy DSL, and whether the test module needs an explicit `testApplicationId` or any target-app-ID override.
2. That the selected variant string is accepted exactly as `afatDebug` or `afatStandalone`, and that the module resolves the intended target application ID despite `pluginTest` altering the debug suffix.
3. That the chosen AndroidX Macrobenchmark artifact version resolves from the configured repositories and supports this AGP/SDK combination. No benchmark library version is pinned by the current repository.
4. That the merged non-debuggable target manifest is profileable by shell if `afatStandalone` is selected, and that its signing/install constraints permit the benchmark runner to operate.
5. That instrumentation setup can reach a deterministic synthetic fixture without live account/network traffic. No macrobenchmark scenario or benchmark output currently verifies this path.

Do not copy `targetProjectPath`/variant examples from a different AGP release and treat them as verified. Keep the benchmark dependency out of app modules and keep the module out of `settings.gradle` until the target DSL and dependency resolution can be built safely.

## Environment blockers observed

- `java` is not on `PATH`; `JAVA_HOME` is unset. `./gradlew --version` stops with “JAVA_HOME is not set and no 'java' command could be found”.
- No root `local.properties`, `ANDROID_HOME`, or `ANDROID_SDK_ROOT` was found; `sdkmanager` is unavailable.
- `adb devices -l` reports no attached devices, so no physical ARM64 smoke run is available.
- AGP 9.5.2 and Gradle 9.9.2 cache directories are present, but those caches do not replace the missing JDK, Android SDK, or device.
- The current source tree contains no `androidx.benchmark` dependency declaration or established benchmark module.

## Next implementation gate

After JDK and SDK setup, select the C01 target (prefer evaluating `afatStandalone` for release-like measurements), verify the merged manifest and install/signing behavior, then add a separate `com.android.test` module and validate its DSL/dependency with a module-only build. Add launch smoke coverage first; add cold/warm startup and frame/list scenarios only after the synthetic fixture route is deterministic. A physical ARM64 run is required before calling C02 operational or publishing measurements.
