# G06 test-only hook contract

This contract is for future Android instrumentation. Hooks are test-build-only and observe existing Java ownership boundaries. They must not alter production scheduling, hold Android objects, or become an alternate lifecycle owner. No hooks, builds, or runtime checks were added for this review.

## Common event envelope

Each hook emits one immutable record to a test-owned sink:

`run_id, scenario_id, resource_id, owner_id, generation, request_id, event, outcome, thread_name, monotonic_ns`

- IDs are opaque integers created by the test harness. Do not serialize Surface, SurfaceTexture, Bitmap, Player, View, pointer values, account identifiers, or file contents.
- A missing generation/request ID is explicit (`null`), never reused from another lifecycle domain. VideoPlayer preparation generation, thumbnail request/loader generation, and Surface-transfer ownership are distinct tokens.
- The sink stores scalar data only. Hooks must not retain the observed object or post work to its owner thread.
- Hook enablement is limited to the dedicated instrumentation variant. A disabled hook is a no-op and must not add branches to the shipping artifact.

## Hook points and assertions

| Owner boundary | Test-only events | Required assertion |
|---|---|---|
| `VideoPlayer.releasePlayer()` / surface setters | `release_enter`, `generation_advance`, `surface_attach`, `surface_detach`, `callback_admit`, `callback_drop`, `release_exit` | A callback captured under generation G cannot attach after the owner advances to G+1. Repeated release reaches one terminal state; each owned player/audio resource has one release. Null surface is recorded as detach. |
| `MediaController` surface delegate ↔ `PhotoViewer` receiver | `transfer_request`, `transfer_accept/reject`, `receiver_attach`, `owner_close`, `final_detach/release` | A transfer accepted by PhotoViewer has one current owner. Closing either side cannot cause a second final detach/release or leave an ownerless live resource. Rejecting transfer leaves the original owner responsible. |
| `TimelineView.VideoThumbsLoader` worker → UI admission | `request`, `worker_start`, `bitmap_create`, `worker_finish`, `ui_admit/ui_drop`, `bitmap_draw`, `bitmap_recycle`, `destroy` | After destroy or generation change, a late result is dropped and recycled exactly once; it is never drawn after recycle. An admitted frame remains live until removed/destroyed and then is recycled exactly once. |
| `MediaController` photo-edit composition | `temp_create`, `temp_replace`, `draw_begin`, `draw_end`, `temp_recycle`, `exit_null/error` | No temporary bitmap is recycled while a draw/use lease is active. Every temporary bitmap has one terminal recycle or an explicitly recorded transfer to a named Java owner, including exceptional and null exits. |

Resource accounting is per `(run_id, resource_id, type, owner_id)`. The harness rejects duplicate terminal events, draw-after-recycle, release-after-transfer without ownership, and any nonzero live count after the scenario reaches its settled barrier. A trace failing an invariant remains a failure even if the process did not crash.

## Barrier protocol

Use latches/barriers around existing worker completion or callback admission, with all test actions routed through the normal owner thread. A test may pause before the owner’s admission decision, mutate lifecycle state on the owner thread, then release the callback. It must not hold a player/bitmap/surface lock while waiting for the owner thread.

Minimum deterministic sequences:

1. Start thumbnail request → pause worker result → destroy loader → release result → assert `ui_drop`, one recycle, zero draw, zero live loader frames.
2. Start player callback at generation G → pause before attach → replace/detach surface and advance generation → resume callback → assert `callback_drop`, no attach to new owner.
3. Request transfer → accept at PhotoViewer → close/release sender and receiver in both orders → assert one owner transition and one final release.
4. Call `releasePlayer()` twice, including after a surface replacement → assert one terminal player release and balanced surface detach events.
5. Pause photo-edit draw after `draw_begin` → request replacement/cleanup → assert recycle waits for `draw_end`, then occurs once.
6. Repeat create/use/close cycles from G05 (seek, rotate, background/foreground, PiP, cancellation) → at each settled barrier assert all resource counts return to the baseline.

The test sink should also record timeout and cancellation outcomes. A timeout is not a pass: it must include the blocked owner/resource tuple and the last event. A dropped stale callback is expected only when the corresponding generation/request is no longer current.

## Location and evidence boundary

Current static call sites are indexed in `g06-callsite-crosswalk.md`: `VideoPlayer.java` release/setter paths, `MediaController.java` SurfaceTexture delegate and photo edit paths, `PhotoViewer.java` player close, and `TimelineView.java` loader worker/UI/destroy paths. This document defines proposed instrumentation semantics only. It does not establish that current code has every guard, that the hooks can be added without changing scheduling, or that any assertion passes. G06 still needs an exact-APK instrumentation run, raw event traces, heap/PSS/frame receipts, and owner review.
