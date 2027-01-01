# H02 overload descriptor matrix

Scope: source-derived inventory of `PluginsController.PluginsEngine` and the Python bridge annotations in `plugins-pysdk/src/elyxcore/_plugin_engine.py`. No APK/DEX was opened and no DEX tool was run. Entries below are exact Kotlin source signatures; they are not claims about descriptors present in a shipped artifact.

## Interface signatures and bridge annotations

Kotlin nullable markers do not change JVM parameter descriptors. Kotlin `Int`/`Boolean` map to primitive `I`/`Z`; reference types map to `Linternal/name;`. Generic type arguments erase in the descriptor and belong in the generic `Signature` attribute. Return `Unit` is JVM `V`. The table gives the exact source types and Python annotation argument types; every emitted descriptor still needs artifact inspection.

| # | Kotlin method and exact source signature | Python bridge annotation | Descriptor extraction requirement |
|---:|---|---|---|
| 1 | `isPlugin(File?, MessageObject?): Boolean` | `@joverride(arg_types=[File, MessageObject])` | Capture parameter and return descriptors; nullable references remain reference descriptors. |
| 2 | `parsePluginMetadata(String?): Map<String, String>?` | `@joverride(arg_types=[String])` | Capture erased map return descriptor and generic signature separately. |
| 3 | `isEngineAvailable(): Boolean` | `@joverride()` | Verify `()Z`. |
| 4 | `init(Runnable): Unit` | `@joverride(arg_types=[JavaRunnable])` | Verify callback reference parameter and `V` return. Python `force=False` is not a Java overload. |
| 5 | `checkDevServer(): Unit` | `@joverride()` | Verify `()V`. |
| 6 | `shutdown(Runnable): Unit` | `@joverride(arg_types=[JavaRunnable])` | Verify callback reference parameter and `V` return. |
| 7 | `setPluginEnabled(String, Boolean, Utilities.Callback<String>?): Unit` | `@joverride(arg_types=[String, "boolean", Utilities.Callback])` | Verify `Z`, callback erasure, and `V`; inspect generic signature if present. |
| 8 | `deletePlugin(String, Utilities.Callback<String>?): Unit` | `@joverride(arg_types=[String, Utilities.Callback])` | Verify erased callback type and `V`; inspect generic signature if present. |
| 9 | `getPluginPath(String): String?` | `@joverride(arg_types=[String])` | Verify reference return descriptor. |
| 10 | `canOpenInExternalApp(): Boolean` | `@joverride()` | Verify `()Z`. |
| 11 | `openInExternalApp(String): Unit` | `@joverride(arg_types=[String])` | Verify `(String)V`. |
| 12 | `sharePlugin(String): Unit` | `@joverride(arg_types=[String])` | Verify `(String)V`. |
| 13 | `loadPluginSettings(String): List<SettingItem>?` | `@joverride(arg_types=[String])` | Verify erased list return and generic signature. |
| 14 | `getPluginSetting(String, String, Any?): Any?` | `@joverride(arg_types=[String, String, Object])` | Verify three reference parameters and reference return. |
| 15 | `setPluginSetting(String, String, Any?): Unit` | `@joverride(arg_types=[String, String, Object])` | Verify three reference parameters and `V`. |
| 16 | `clearPluginSettings(String): Unit` | `@joverride(arg_types=[String])` | Verify `(String)V`. |
| 17 | `getAllPluginSettings(String): Map<String, *>?` | `@joverride(arg_types=[String])` | Verify erased map return and generic signature. |
| 18 | `executeOnAppEvent(String): Unit` | `@joverride(arg_types=[String])` | Verify `(String)V`. |
| 19 | `executePreRequestHook(String, Int, TLObject?, String): HookResult<TLObject>` | `@joverride(arg_types=[String, "int", TLObject, String])` | Verify `I` in parameter 2, erased hook-result return, and generic signature. |
| 20 | `executePostRequestHook(String, Int, TLObject?, TLRPC.TL_error?, String): HookResult<PluginsHooks.PostRequestResult>` | `@joverride(arg_types=[String, "int", TLObject, TLRPC.TL_error, String])` | Verify `I`, both nullable references, erased hook-result return, and generic signature. |
| 21 | `executeUpdateHook(String, Int, TLGen_Update?, String): HookResult<TLGen_Update>` | `@joverride(arg_types=[String, "int", TLGen_Update, String])` | Verify `I`, erased hook-result return, and generic signature. |
| 22 | `executeUpdatesHook(String, Int, TLGen_Updates?, String): HookResult<TLGen_Updates>` | `@joverride(arg_types=[String, "int", TLGen_Updates, String])` | Verify `I`, erased hook-result return, and generic signature. |
| 23 | `executeSendMessageHook(Int, SendMessagesHelper.SendMessageParams?, String): HookResult<SendMessagesHelper.SendMessageParams>` | `@joverride(arg_types=["int", SendMessagesHelper.SendMessageParams, String])` | Verify `I`, nested-class internal name, erased hook-result return, and generic signature. |
| 24 | `showInstallDialog(BaseFragment, InstallPluginBottomSheet.PluginInstallParams): Unit` | `@joverride(arg_types=[BaseFragment, InstallPluginBottomSheet.PluginInstallParams])` | Verify both reference descriptors, including nested install-param class, and `V`. |
| 25 | `loadPluginFromFile(String, Plugin?, Utilities.Callback<String>?, PipController.InstallerDelegate?): Unit` | `@joverride(arg_types=[String, Plugin, Utilities.Callback, PipController.InstallerDelegate])` | Verify ordered reference parameters, nested delegate class, `V`, and callback generic signature. |
| 26 | `openPluginSettings(String, BaseFragment): Unit` | `@joverride("openPluginSettings", [String, BaseFragment])`; Python `open_plugin_settings_by_id` | Must remain distinct from row 27 by first parameter descriptor. |
| 27 | `openPluginSettings(Plugin, BaseFragment): Unit` | `@joverride("openPluginSettings", [Plugin, BaseFragment])`; Python `open_plugin_settings_by_plugin` | Must remain distinct from row 26 by first parameter descriptor. |
| 28 | `openPluginSetting(Plugin, String, BaseFragment): Unit` | `@joverride("openPluginSetting", [Plugin, String, BaseFragment])`; Python `open_plugin_setting_by_plugin` | Must remain distinct from row 29 by first parameter descriptor. |
| 29 | `openPluginSetting(String, String, BaseFragment): Unit` | `@joverride("openPluginSetting", [String, String, BaseFragment])`; Python `open_plugin_setting_by_id` | Must remain distinct from row 28 by first parameter descriptor. |

## Required artifact capture to close H02

For the exact target APK, record its path, SHA-256, version/build identity, DEX inventory, and the tool/version used. Locate the actual `PluginsController$PluginsEngine` class in each relevant DEX and extract all method names, ordered parameter descriptors, return descriptors, access flags, and generic signatures. Preserve a raw tool transcript as evidence. Compare the four overload rows independently by full JVM descriptor, then compare all other rows against this source inventory. Also record compiler-generated or bridge/synthetic methods separately instead of treating them as source overloads. H02 stays unverified until the artifact evidence is attached and mismatches are resolved.

Source anchors: `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt` (`PluginsEngine`, around lines 1207–1275) and `plugins-pysdk/src/elyxcore/_plugin_engine.py` (annotations and implementations, around lines 116–1105).
