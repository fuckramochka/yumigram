# G06 — runtime receipt plan

Scope: make the remaining G06 gate reviewable from a repeatable device run. This is a plan only; no instrumentation, build, or runtime checks were performed.

## Artifact and device identity

Record the APK SHA-256 and size, build ID, variant, git revision, device model, Android/API level, page size, app process, and run date. Run the existing Java owner path as the baseline. If a Rust candidate is later wired, capture it in a separate run with the same APK identity scheme, fixtures, device state, and scenario order. Do not treat a source crosswalk or heap snapshot from another build as this receipt.

## Hook points and event fields

Add test-only, barrier-controlled instrumentation at the owner boundaries already mapped in `g06-callsite-crosswalk.md`:

- `VideoPlayer`: preparation generation, surface attach/detach, release entry/exit, and callback admission/drop after generation change.
- `MediaController` ↔ `PhotoViewer`: SurfaceTexture transfer request, delegate result, receiving owner, detach, and final release. Use opaque per-run resource IDs; never serialize native handles.
- `TimelineView.VideoThumbsLoader`: request ID and loader generation, worker start/finish, UI admission/drop, bitmap create/scale/draw/recycle, and destroy. Include thread and monotonic timestamp.
- `MediaController` photo edit path: temporary bitmap creation, replacement, draw/use completion, recycle, and exceptional/null exit.

For each event, include scenario ID, opaque resource ID, owner ID, generation/request ID, event name, thread, monotonic timestamp, and outcome. Track live-resource counts by type and owner. Hooks must be test-only and must not retain View, Surface, SurfaceTexture, Bitmap, or player objects past the event.

## Required deterministic race receipts

Each scenario needs a machine-readable event trace plus an assertion summary showing the terminal state and live-resource balance:

1. Pause a thumbnail worker, destroy the loader, then release the worker. The stale bitmap must be rejected and recycled once; no draw may occur after recycle.
2. Pause a player callback, detach or replace its surface and advance generation, then release the callback. It must not attach to the replacement owner.
3. Transfer a SurfaceTexture to PhotoViewer, close PiP or viewer ownership at controlled points, and verify exactly one final detach/release across both owners.
4. Call player release repeatedly, including after surface replacement. Record idempotent terminal state and no duplicate player/resource disposal.
5. Pause a photo-edit draw/use path while replacement or cleanup runs. Verify no bitmap is recycled while still referenced by the active draw.
6. Repeat open/close, seek, rotation, background/foreground, cancellation, and PiP transitions from G05. Record outstanding resource counts after each settled cycle.

For every failed assertion, attach the event trace and a Java stack/native allocation sample sufficient to identify the surviving owner. Absence of a crash alone is not a pass.

## Memory and frame receipts

Use the C01/C09 capture protocol on the exact APK. Capture Java heap and native heap allocation samples, PSS, frame timing/jank, and live resource counts before the scenario, during repeated cycles, and after the final cycle settles. Keep profiler configuration, sampling interval, raw trace/heap artifacts, and calculation script with the receipt. Report sample count, p50/p95, baseline-to-end delta, and warmed-up slope; retain raw values. Do not force GC as a cleanup step or infer a leak only from a low-memory kill.

Compare against the unchanged Java path on the same device and fixture. Apply the already-defined C01/C09 limits; if a threshold is not fixed there, record the result as unscored and leave G06 open rather than inventing a pass threshold.

## Receipt checklist

- [ ] Exact artifact/device identity and baseline/candidate labels.
- [ ] All six deterministic lifecycle/race scenarios and their assertions.
- [ ] Raw traces, heap/allocation samples, PSS/frame samples, and scripts.
- [ ] Live resource count deltas with no unexplained survivors or double disposal.
- [ ] Cross-check against G05 stress, G08 soak, C09 memory, and J06 visual/lifecycle receipts.
- [ ] Owner review of event interpretation and threshold application.

Until these receipts exist, G06 remains source-only: the static findings identify owners and risks but do not establish absence of premature recycle, hidden work, leaks, races, or double release.
