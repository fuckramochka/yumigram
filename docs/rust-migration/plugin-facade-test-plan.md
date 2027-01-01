# H04 — stable plugin facade compatibility test plan

## Current boundary

The runtime facade is `PluginsController.PluginsEngine` in `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/PluginsController.kt`. The Python implementation lives in `plugins-pysdk/src/elyxcore/_plugin_engine.py`, where methods use Chaquopy `@joverride`, sometimes with explicit Java method names for overloads. H02's source checker currently passes by method name. It does not prove JVM descriptors or runtime dispatch, so H04 needs an adapter-level compatibility gate rather than relying on that check alone.

## Test adapter shape

Create a test-only `RecordingPluginsEngine` implementing every `PluginsEngine` method. It should record method identity, argument types/order, callback invocation count, and return value without starting Python or accessing account data. Pair it with a small host-side synthetic plugin fixture that imports only the documented SDK and registers representative hooks/settings. Keep this adapter in plugin tests; do not expose it in production or translate plugin callbacks into a new Rust API.

The fixture should exercise:

- Lifecycle: `init`, availability, and `shutdown`; callback is delivered exactly once and in the expected state transition.
- Enable/delete/path/share/settings: stable IDs, nullable callback behavior, default-value type preservation, clear/read/write round trips, and deterministic empty/missing-plugin results.
- Hooks: app event, pre/post request, update, send-message, and install callbacks. Verify hook name, account integer, nullable payload/error positions, plugin ID and result strategy remain unchanged.
- Overloads: both `openPluginSettings` forms and both `openPluginSetting` forms, plus `@JvmOverloads`/`@JvmStatic` install parameter constructors/factories. The test must resolve by JVM descriptor, not by source method name alone.
- Settings models and hook filter interfaces: constructor/property descriptors used by Python imports and type stubs.
- Failure behavior: missing optional newer API yields the existing clear compatibility error; callback exceptions are categorized without swallowing host errors or invoking callbacks twice.

## Gates and evidence

1. Source parity: run `plugins-pysdk/tools/check_engine_contract.py`, `python3 Tools/plugin-tests/check_h04_source_compat.py`, and Python SDK unit tests. The H04 source checker and `fixtures/h04_facade_probe.plugin` now provide a runnable, test-only preflight. They check the synthetic fixture's lifecycle and hook surface, both settings overload mappings by ordered source parameter types, and representative request/update/send-message hook argument order. This is source evidence only; it is not an executable Java `RecordingPluginsEngine` and does not prove callback counts, runtime dispatch, or JVM descriptors.
2. Descriptor parity: compile the supported test variant and export descriptors for `PluginsEngine`, `Plugin`, `PluginInstallParams`, hook interfaces and settings models from DEX. Compare with the pinned baseline artifact once available.
3. Adapter behavior: run Android instrumentation tests with the recording engine and synthetic plugin fixture, asserting all operations and overload selections above.
4. Compatibility: load the synthetic plugin against the new APK and the baseline APK, compare event traces and settings values. Mark an API stable only when both traces match; missing baseline APK means this gate remains unverified.

### Python-only preflight scope

`Tools/plugin-tests/check_h04_source_compat.py` can run with the repository Python environment and standard library only. It is intended to catch source changes that the H02 method-name check misses, especially argument order and overloaded method mapping. A passing result must be reported as **source-level**. The next executable adapter layer still needs a Kotlin test implementation of `PluginsEngine` plus Android instrumentation; a Python-only mirror cannot substitute for Chaquopy/JVM dispatch.

## Constraints / status

This is a design and fixture plan only. No app implementation, plugin, APK or DEX artifact was modified or available. The test must preserve the existing Java/Kotlin facade and Python plugin method semantics. It must not depend on Rust-specific facades. Test fixtures must use synthetic identifiers and values, never real plugin directories or account data. H05 regression QA remains gated on implementation, artifact and runtime availability.
