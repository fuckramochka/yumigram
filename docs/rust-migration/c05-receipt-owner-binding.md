# C05 receipt owner binding

**Disposition:** schema gap review only. No trace was collected. The existing run template remains an environment/run receipt, not a per-event owner-binding receipt.

## Fields not currently bound per event

The C05 run form records `fixture_id`, scenario, environment, trace path, and aggregate metrics. The B12 step template adds `timestamp`, `action_id`, outcome, foreground/background, and rotation/restart markers. Neither form currently binds those events to:

- a stable **synthetic account slot label** and the account-scoped controller involved (for example profile UI versus `ConnectionsManager`/`MessagesController`/storage);
- the **process-wide playback owner** and media fixture when a profile action crosses into `MediaController`;
- an exposed **download/player operation ID**, or an explicit `UNAVAILABLE` value when the source does not expose one;
- a **parent/correlation ID** linking user action, request, storage work, file load, decoder/player callback, and rendered frame;
- the **callback owner/thread or queue** for each transition;
- a **lifecycle boundary ID** tying background, account switch, logout/login, rotation, restart, surface replacement, and callback arrival to the same event chain;
- an explicit marker saying that a memory/GC/frame sample is **process-wide**, account-attributed, or owner-attributed. Do not infer per-account attribution from a process-wide PSS/GC sample.

## Scenario-specific unbound markers

| Scenario | Existing step marks | Owner binding absent |
|---|---|---|
| B07–B08 playback/media | seek/queue/LRC/EQ or first frame/stall | playback coordinator vs decoder/file stream, operation ID, callback queue, and media fixture-to-player correlation |
| B09 background/low memory | foreground/background and duration | account slot, notification/request owner, wakeup/callback chain, and process-wide vs account memory scope |
| B10 account switch/logout/login | generic transition and stale callback/error metric | from/to synthetic account labels, controller/request owner, callback generation/token where exposed, and cross-account stale callback correlation |
| B12 mixed-flow soak | action/timestamp, fixture, lifecycle markers | per-event owner chain and correlation IDs across profile, account network/storage, playback/file loading, and frame/memory samples |
| B14 plugin callbacks | plugin smoke and exception/latency | test-session/plugin identity label, native/JVM callback owner, and callback-to-result correlation |

## Receipt interpretation

Until these bindings are present in a future trace schema, report only scenario-level and process-level measurements that the captured data can actually attribute. Mark owner-specific latency, account-specific memory, callback invalidation, and cross-layer causal claims `MISSING` or `UNATTRIBUTED`; do not reconstruct them from aggregate durations. The missing bindings do not create new C05 measurement results, and all C05 scenarios remain **NOT RUN** in this checkout.
