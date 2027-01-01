# C02 — macrobenchmark setup decision

## Current repository facts

- Root Gradle uses Android Gradle Plugin 9.5.2 (`build.gradle`), Gradle wrapper 9.9.2, and includes `TMessagesProj_AppTests` as the existing instrumentation APK.
- `TMessagesProj_AppTests/build.gradle` is an application plugin module with test runner configuration and a dependency on `:TMessagesProj`; it is not an AndroidX Macrobenchmark target.
- `settings.gradle` explicitly includes the product and test modules. No benchmark module or `androidx.benchmark` dependency is currently declared.
- Product variants have flavor/build-type-specific application IDs and manifests. Macrobenchmark must target a concrete installed variant, not infer one from `APP_PACKAGE`.

## Safe setup shape

Use a separate `:TMessagesProj_Macrobenchmark` Android test module with the AGP `com.android.test` plugin. Keep it out of `TMessagesProj_AppTests` and production source sets. Configure `targetProjectPath = ":TMessagesProj_AppStandalone"` and select one explicit `afatDebug` target variant (or the release-like variant chosen by C01 after its signing/install constraints are resolved). Set an explicit application ID matching the selected target variant and instrumentation runner `androidx.test.runner.AndroidJUnitRunner`.

Declare AndroidX `androidx.benchmark:benchmark-macro-junit4` only in the macrobenchmark module's `androidTestImplementation`; do not add it to product dependencies. Pin the library version in one place after checking the repository's supported AGP/SDK/device matrix. The module should contain `StartupBenchmark` (cold/warm startup) and one scroll/list `MacrobenchmarkRule` scenario using only the seeded fixture dataset from C03. Do not embed real account data or invoke live network routes.

## Integration sequence

1. Add module include in `settings.gradle` and create the isolated module build file, manifest, and instrumentation source set.
2. Resolve a target variant using AGP's tested `com.android.test` target-project DSL for AGP 9.5.2; avoid assumptions copied from older AGP examples.
3. Build/install the benchmark APK and target APK on a physical ARM64 test device; record exact variant, application ID, certificate, SDK, device/build fingerprint, refresh rate, and thermal state per `PERFORMANCE.md`.
4. Run a smoke benchmark that launches the target and validates fixture readiness. Only then add the cold/warm and list scenarios; preserve outputs as benchmark artifacts.
5. Verify normal product assemble tasks and test-module tasks remain unchanged. No Gradle integration was applied in this task because the available checkout has no benchmark dependency or tested `com.android.test` module pattern, and an unverified plugin DSL could break configuration of every root project.

## Status and missing evidence

This is an integration-ready setup recipe, not a configured or executed benchmark module. No macrobenchmark output exists. C02 remains incomplete until the module compiles and a physical-device smoke run produces an artifact. There is no device/build fingerprint or installed test APK available in this source-only checkout.
