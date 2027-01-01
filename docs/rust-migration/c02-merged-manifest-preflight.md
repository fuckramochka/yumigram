# C02 — merged manifest and profileability preflight

**Status: commands and assertions prepared; unrun.** No Gradle build, APK inspection, or device check was performed. The local environment has no `java` command/JDK, no root `local.properties` or Android SDK environment setting, and `adb devices -l` lists no device.

## Source-derived target expectation

The release-like candidate is `:TMessagesProj_AppStandalone` variant `afatStandalone`: the module declares the `afat` flavor and `standalone` build type; `TelegramBuildAppPlugin` enables the non-release `afat` variants and disables non-`afat` variants. Its source build config sets `debuggable false`, minification/resource shrinking on, and release signing. With `APP_PACKAGE=me.yumigram.app`, its declared application ID suffix is `.web`, so expected ID is `me.yumigram.app.web` unless another build property or AGP behavior changes resolution.

`afatDebug` also uses the standalone manifest and has a launcher route, but it is debuggable and therefore not a C01 release-like measurement target. Its ID is `me.yumigram.app.web` by default and changes to `me.yumigram.app.plugintest` when `-PpluginTest` is set. Do not use it as a paired baseline/candidate identity without documenting this condition.

The source target manifest is `TMessagesProj/config/release/AndroidManifest_standalone.xml`; it declares several launcher aliases whose target activity is `org.telegram.ui.LaunchActivity`. Source search did not find `android:profileable` or an explicit `android:debuggable` declaration in that manifest. AGP/build-type merging and dependencies can change the final manifest, so source inspection is not proof of profileability.

## Build and inspect after toolchain setup

Use the repository wrapper and keep the Gradle property set explicit. These commands are a future preflight, not run evidence:

```bash
# First verify the chosen variant is present and capture its resolved identity.
./gradlew :TMessagesProj_AppStandalone:tasks --all
./gradlew :TMessagesProj_AppStandalone:processAfatStandaloneMainManifest

# Build the selected release-like APK. Use the actual APK output path printed by Gradle.
./gradlew :TMessagesProj_AppStandalone:assembleAfatStandalone

# Locate the variant's merged manifest/report and the APK.
find TMessagesProj_AppStandalone/build -type f \\
  \( -path '*afatStandalone*AndroidManifest.xml' -o -path '*manifest*afatStandalone*' -o -name 'Yumigram-arm64-v8a.apk' \) -print

# Inspect the final binary manifest and exact artifact identity using SDK tools.
apkanalyzer manifest application-id /path/to/Yumigram-arm64-v8a.apk
apkanalyzer manifest debuggable /path/to/Yumigram-arm64-v8a.apk
apkanalyzer manifest print /path/to/Yumigram-arm64-v8a.apk
sha256sum /path/to/Yumigram-arm64-v8a.apk
apksigner verify --print-certs /path/to/Yumigram-arm64-v8a.apk
```

If AGP 9.5.2 uses a different task name or manifest report location, use the task output and AGP-generated manifest metadata as the authority; do not infer a passing result from a source manifest. Run the same inspection under the exact Gradle property set selected for the benchmark. Do not pass `-PpluginTest` unless the intended target ID is explicitly the `.plugintest` package.

## Merged APK assertions

Record these assertions as pass/fail with APK SHA, build command, Gradle property set, and manifest path:

1. **Identity:** target application ID is exactly the selected ID (expected `me.yumigram.app.web` for default `afatStandalone`); namespace is not used as a substitute for application ID.
2. **Variant:** produced artifact is from `afatStandalone`, arm64-v8a, non-debuggable, minified release-like configuration. Confirm build type/flavor from AGP variant output and APK metadata.
3. **Launcher:** at least one enabled `MAIN` + `LAUNCHER` component resolves to `org.telegram.ui.LaunchActivity` through the declared launcher alias. Record the exact final component name.
4. **Profileability:** merged/binary manifest has `android:profileable android:shell="true"` or another exact configuration supported by the selected Macrobenchmark/AGP pairing. If absent, non-debuggable shell profiling is not proven; stop here and resolve the supported configuration before device timing.
5. **Permissions and application state:** merged application class remains `org.telegram.messenger.ApplicationLoaderImpl`; no unexpected manifest placeholder or instrumentation override changed the product target.
6. **Signing/install:** record signer certificate SHA-256 and target/benchmark package IDs. Verify the benchmark can install alongside/target the selected app identity without silently replacing a different baseline APK.

Do not retrofit `profileable` blindly in a product manifest. First confirm the exact AndroidX Macrobenchmark and AGP behavior and whether the needed declaration belongs in a benchmark-only target overlay or the release-like artifact itself.

## Physical smoke gate

After APK assertions pass, install the exact target and benchmark APKs on a physical ARM64 device and record model, Android build/API, ABI, device build fingerprint, screen refresh, power/thermal state, package IDs, APK SHA-256 values, and signer. Run a minimal Macrobenchmark launch smoke and preserve its raw output/trace. Confirm the process launched is the recorded target package and that `LaunchActivity` reached a stable ready state. No frame/startup number should enter C04/C06 before this gate and fixture readiness are established.

## Not established in this checkout

- `afatStandalone` has not been built; final application ID, binary debuggable flag, merged manifest contents, and signer have not been observed.
- No final APK exists as evidence for this preflight and no `apkanalyzer`/`apksigner` result was collected.
- `android:profileable` support has not been validated against the selected AGP 9.5.2 and AndroidX Benchmark versions.
- No device is connected, and the C02 module/target DSL is still unimplemented and unverified.
