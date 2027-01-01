# H02 — source signature crosswalk

## Exact source boundary

`PluginsController.PluginsEngine` is the host interface in `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt` (around line 1207). `PythonPluginsEngine` is its Kotlin implementation. The plugin SDK peer in `plugins-pysdk/src/elyxcore/_plugin_engine.py` uses `@joverride` decorators; `check_engine_contract.py` compares only method names extracted from Kotlin and Python sources.

The Kotlin interface currently has these source signatures (overloads shown separately):

- `isPlugin(File?, MessageObject?): Boolean`; `parsePluginMetadata(String?): Map<String, String>?`; `isEngineAvailable(): Boolean`; `init(Runnable)`; `checkDevServer()`; `shutdown(Runnable)`.
- `setPluginEnabled(String, Boolean, Utilities.Callback<String>?)`; `deletePlugin(String, Utilities.Callback<String>?)`; `getPluginPath(String): String?`; `canOpenInExternalApp(): Boolean`; `openInExternalApp(String)`; `sharePlugin(String)`.
- `loadPluginSettings(String): List<SettingItem>?`; `getPluginSetting(String, String, Any?): Any?`; `setPluginSetting(String, String, Any?)`; `clearPluginSettings(String)`; `getAllPluginSettings(String): Map<String, *>?`.
- `executeOnAppEvent(String)`; `executePreRequestHook(String, Int, TLObject?, String): HookResult<TLObject>`; `executePostRequestHook(String, Int, TLObject?, TLRPC.TL_error?, String): HookResult<PluginsHooks.PostRequestResult>`; `executeUpdateHook(String, Int, TLGen_Update?, String): HookResult<TLGen_Update>`; `executeUpdatesHook(String, Int, TLGen_Updates?, String): HookResult<TLGen_Updates>`; `executeSendMessageHook(Int, SendMessagesHelper.SendMessageParams?, String): HookResult<SendMessagesHelper.SendMessageParams>`.
- `showInstallDialog(BaseFragment, PluginInstallParams)`; `loadPluginFromFile(String, Plugin?, Utilities.Callback<String>?, PipController.InstallerDelegate?)`.
- `openPluginSettings(String, BaseFragment)` and `openPluginSettings(Plugin, BaseFragment)`; `openPluginSetting(Plugin, String, BaseFragment)` and `openPluginSetting(String, String, BaseFragment)`.

The Python implementation explicitly names Java overloads with `@joverride("openPluginSettings", [...])` and `@joverride("openPluginSetting", [...])`. It also supplies Java-facing argument types for callbacks, nullable Java references, and hook DTOs. `init` has a Python-only optional `force` parameter, while its `@joverride` describes the single Java `Runnable` argument. This source annotation is not evidence that Chaquopy accepts or dispatches every descriptor at runtime.

## Proxy and packaging boundary

`plugins/utils/ClassProxy.java` uses DexMaker to generate classes from a requested base class/interfaces and reflected methods; its public overloads accept explicit method/constructor lists and optional `ProxyMethodSpec`/`FieldSpec` collections. This is a separate generated-plugin-class mechanism. The source crosswalk does not prove generated DEX descriptors, verifier acceptance, or behavior on a packaged app.

The Gradle `buildPluginSdk` task in root `build.gradle` points the contract checker at `PluginsController.kt` and `_plugin_engine.py`, configures Python 3.11, and configures the SDK archive ABI list as `arm64-v8a`. `TMessagesProj/build.gradle` wires this generated SDK asset directory to every variant through `androidComponents.onVariants`; the same source declares `abiFilters "arm64-v8a"` for that module. These are build declarations only.

## What the source checker does not establish

The checker extracts function names from the Kotlin interface and decorated override names from Python AST. It does not compare overload parameter types/order, return descriptors, Kotlin nullability, generic signatures/bridges, default-argument synthetic methods, or DEX method references. The Kotlin-to-JVM mapping for nested classes, nullable references, generic callbacks, wildcard maps, and overloaded plugin APIs still needs a built artifact.

No exact APK/DEX was available during this review. Therefore there is no `javap`/DEX descriptor dump, no generated proxy DEX inspection, and no device/runtime dispatch receipt. H02 remains **PARTIAL / SOURCE ONLY / NOT DEX VERIFIED**. The method list above is a source signature inventory, not a descriptor baseline.
