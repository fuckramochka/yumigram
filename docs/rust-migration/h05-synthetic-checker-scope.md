# H05 — synthetic checker scope

The current `check_h05_synthetic_compat.py` is a source-structure preflight. It checks required fixture metadata and load/unload method names, presence of four `BasePlugin` hook names, two expected counts of `@joverride` name mappings, and two Kotlin overload counts in `PluginsEngine`. The synthetic fixture is parsed as Python source; the checker does not load it in the app.

## Unmodeled H05 boundaries

- **Runtime loading and lifecycle:** no SDK import/runtime, plugin discovery/install, load/unload invocation, exception behavior, repeated lifecycle, or crash observation. Method presence is not successful execution.
- **Native settings/actions:** the fixture does not invoke native settings UI or actions, persist a setting, record callback identity/count, or verify the Android callback result. H05’s native settings/actions acceptance is therefore uncovered.
- **Stale callbacks and owner lifecycle:** no asynchronous callback, account/plugin removal, unload race, cancellation, generation token, or late-result rejection is exercised.
- **Hook semantics:** the checker verifies base hook names only. It does not call request/update/send-message hooks, assert argument values/order/Java-visible types, check return values, or prove pre/post hook ordering and exactly-once dispatch.
- **Overload dispatch and descriptors:** counting source overloads and explicit mapping names does not resolve JVM descriptors, generated Kotlin overloads, nullability/generics, Chaquopy dispatch, or ambiguity at runtime.
- **Failures and compatibility behavior:** no malformed plugin, thrown callback, timeout, concurrent event, missing optional hook, or older SDK compatibility case is executed; no no-crash assertion is made.
- **Artifact and supported matrix:** no compiled DEX/JVM artifact, packaged SDK archive, signed baseline, flavor/ABI matrix, or exact candidate identity is checked.

## Gate boundary

Treat a passing source checker as limited structural evidence only. H05 needs the planned recording `PluginsEngine`/Android adapter and synthetic plugin to exercise actions, settings, callbacks and stale-result behavior; descriptor comparison requires compiled DEX artifacts. Candidate-bound Android acceptance and no-crash receipts are still required. This report records uncovered scope only and makes no test or runtime claim.
