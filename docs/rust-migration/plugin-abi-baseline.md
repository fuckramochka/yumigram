# H02 — plugin ABI baseline

## Evidence observed

- The repository contains the Python SDK source in `plugins-pysdk/src/`, but no built Yumigram APK/AAB, plugin DEX, or generated SDK archive was found in the checkout. This report is a source/API baseline, not a byte-level DEX ABI snapshot.
- `plugins-pysdk/README.md` identifies SDK version **1.4.6.5**, Python 3.11 bytecode, sourceless `.pyc` archives, and the packaged paths `plugins_pysdk/v.txt` and `plugins_pysdk/sdk-<abi>.zip`. The README describes arm64-v8a as the currently integrated ABI and says other SDK archive names may be produced by the build tooling.
- `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt` declares `PluginsController.PluginsEngine`, the Java/Kotlin host contract implemented by the Python Elyx engine. `plugins-pysdk/src/elyxcore/_plugin_engine.py` supplies `@joverride` methods for that interface.
- The repository checker `plugins-pysdk/tools/check_engine_contract.py` was run against those two source files and passed: **“Python plugin engine implements all Kotlin PluginsEngine methods.”** This checks method names, not JVM descriptors, overloads, nullability, generic signatures, or runtime dispatch.
- `PluginsController.kt` has overloaded plugin settings/open methods. `_plugin_engine.py` disambiguates `openPluginSettings` and `openPluginSetting` overrides with explicit Java-facing names and argument types. These overloads are compatibility-sensitive.
- Plugin-facing source entry points include `Plugin.kt`, nested `InstallPluginBottomSheet.PluginInstallParams`, hook interfaces under `plugins/hooks`, Xposed adapters under `plugins/xposed`, settings models under `plugins/models`, and SDK imports exposed by `plugins-pysdk/src/` (`base_plugin`, `hook_utils`, `client_utils`, `ui`, `plugin_settings`, `elyxcore`). Do not assume every public-looking app class is a supported plugin API; the pinned SDK and published stubs need comparison.
- `PluginsController.PluginsEngine` includes lifecycle (`init`, `shutdown`), enable/delete/path/share/settings, app-event and request/update/send-message hooks, and plugin install/open operations. Changing method names, parameter order/types, callback shapes or overloads can break the Python engine even when Kotlin source compiles.
- The SDK version is duplicated as `__version__` and `version` in `plugins-pysdk/src/_sdk_version.py`; the README states the build checks agreement. App packaging uses the `buildPluginSdk` task, with `PythonPluginsEngine.kt` loading the per-ABI archive assets.
- Plugin SDK OTA signing pins a public key in `plugins/utils/SdkSignature.kt`; no key material was read. The README states SDK OTA messages bind version, ABI, and archive SHA-256.

## Baseline still missing

1. Exact signed baseline APK and its DEX inventory, package/version/flavor, certificate digest, and DEX SHA-256.
2. `javap`/DEX descriptor listing for `PluginsEngine`, `Plugin`, `PluginInstallParams`, hook interfaces, settings models, and the plugin SDK Java-visible classes. Source checker success does not replace this.
3. Exact archive names and hashes embedded in each supported flavor/ABI; the README's ABI note and generated archive possibilities need confirmation against the actual release APK.
4. Golden compatibility fixture from a previously published third-party plugin or a generated synthetic plugin, with its imports/callbacks and observed runtime behavior. Do not use user plugin payloads.
5. Compiler-generated overload descriptors for Kotlin default arguments and `@JvmOverloads` / `@JvmStatic` declarations, especially `PluginInstallParams` constructors/factories and plugin settings methods.

## Follow-up capture recipe

Obtain the exact CI/release APK authorized as the baseline. Record its SHA-256 and signing certificate fingerprint, then use `apkanalyzer dex packages` / `apkanalyzer dex code` or `dexdump` to export descriptors. Compare those descriptors against the current build artifact, generated Python stubs, and a synthetic plugin fixture. Record ABI/flavor separately. Never infer compatibility from source method names alone. Keep test payloads synthetic and do not inspect real user plugin directories.

## Status

**Partial.** Source-level contract and checker evidence are available. DEX-level descriptor baseline and runtime plugin compatibility are unverified because the exact APK/DEX artifact is absent from this checkout. No production code or plugin payloads were changed.
