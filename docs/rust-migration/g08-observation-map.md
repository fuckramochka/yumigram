# G08 playback soak observation map

**State: source-only procedure; NOT RUN / NOT SATISFIED.** This map joins the fixed soak phases to the production owner that can report each event, and to the exact point where future captures should be taken. It does not claim that any metric or playback outcome was observed.

## Capture lanes

| Lane | Owner / signal | Capture event and timing | Record |
|---|---|---|---|
| Operator | UI route / test driver | At T0, every route action, network change, lock/unlock, handoff, and early stop; use monotonic elapsed time plus UTC. | Scenario ID, voice/round/music route, fixture SHA, cache/network state, intended action and result. |
| Voice/audio | `MediaController` | On request, player creation, first audible output if exposed, seek, pause/resume, stop, cleanup request and completion. Capture every transition; snapshot counters at each 5-minute phase boundary. | Player identity/token when exposed, route/item digest, requested vs observed state, seek target, stall/error/retry, stop/release times. |
| Round video | `VideoPlayer` + `MediaController` | On prepare, first-frame callback, seek, state/error callback, Surface attach/detach/recreate, release request/completion. Capture on every callback and transition. | Player token, Surface identity/event, first-frame time, playback state, error/drop/stall counters if exposed. Do not infer a callback that is absent. |
| Stream/read | `FileStreamLoadOperation` / `FileLoadOperation` | On open, read wait/available range, each retry or operation replacement, data notification, close/EOF/failure. Capture per read/retry and correlate to player request. | Fixture/cache state, stream/operation identity if exposed, read result, available bytes/range, retry, EOF/error, correlation key. |
| Handoff | `MediaController` plus new/retiring `VideoPlayer` when applicable | At each outgoing stop/release request, incoming create/start/first frame/audio, and any late callback after handoff. | Old/new player IDs or `playerNum` when available, outgoing/incoming fixture, gap/overlap duration, stale callback and visible/audible result. |
| Lifecycle/PiP | `LaunchActivity` / `PipCoordinator` plus media owner | At lifecycle/PiP entry and exit, Surface transfer, listener reattach, resume, and final destroy. | Lifecycle/PiP event time, current playback owner, Surface/listener state, post-return playback/control state. |
| Memory | External `adb shell dumpsys meminfo <package>` sampler | Baseline just before T0; every 30 seconds through T0+45m; immediately at T0+45m; after final stop/release and again after the fixed cleanup wait. | Raw output file, UTC + monotonic sample time, PSS, Java heap, native heap, RSS only where directly reported, exit code/error. Keep missing fields as unavailable. |
| GC | Android runtime/log capture or explicit instrumentation counter, if available | Capture timestamped GC events continuously with the soak log; summarize per fixed 5-minute phase and whole run. | Event count/duration or source-native counter and capture source. Do not derive GC from meminfo. |
| Frame/render | Perfetto FrameTimeline or supported app-side frame counter | Continuous capture across the timed run, with phase markers; summarize each 5-minute phase and T0–T0+45m. | Raw trace SHA, jank/missed-frame/drop counts and denominator, capture tool/version, marker-to-clock alignment. If unavailable, record unavailable; do not substitute `adb` absence or UI impression for a metric. |
| Thermal/power/network | Device state sampler + operator log | Baseline at T0, every 5 minutes, and on any state change; extra samples immediately before/after the planned network interruption. | Thermal status, battery/charging/power mode, screen/refresh, network profile/action and timestamps. Mark intervals invalid for performance comparison if uncontrolled drift occurs. |

## Fixed phase joins

Use the phase order in `g08-sampling-order.md`; for each phase, emit one start and one end marker and preserve raw event rows within it.

| Elapsed window | Primary lane | Must join to memory/frame/thermal samples |
|---|---|---|
| 00–05 | Voice start/seek/pause/resume/stop | Match each 30-second memory sample and frame interval by phase ID and monotonic time. |
| 05–10 | Voice switch stress V1→V2→V3 | Preserve every request/start/retire callback; label outgoing/incoming item and correlate late callbacks. |
| 10–15 | Round prepare/first frame/seek/pause/resume/stop | Record Surface and frame identity; join first-frame and drop signals to continuous frame trace. |
| 15–20 | Round switch and Surface recreation | Capture each Surface transition and callbacks on both sides; note exact recreation timestamp. |
| 20–25 | Music start/seek/pause/resume/stop | Keep music item/route separate from voice even if shared controller state is used. |
| 25–35 | Voice/round/music handoff loop | Record a paired outgoing-release/incoming-start event per switch; preserve overlap and gap, not only phase totals. |
| 35–40 | Network interruption/recovery | Mark disconnect, restore and retry action exactly; correlate stream reads/retries with player stalls/recovery. |
| 40–45 | Lock/unlock, final stop/reopen/stop | Correlate lifecycle/PiP, Surface/listener, final release, and post-release callbacks. |

## Evidence bundle and limits

Required raw artifacts: operator timeline, app/owner event log, raw `meminfo` samples, raw logcat, raw FrameTimeline/Perfetto trace where available, environment/thermal/network samples, and an artifact manifest. Hash each file and bind it to the exact APK SHA, device fingerprint/API/ABI, fixture hashes, run ID, and source/worktree identity. Keep warm-up separate from the timed 45-minute window; preserve invalid or excluded intervals with reasons.

The current host has no attached device and lacks `perfetto`, `simpleperf`, and `atrace`; exact APK bytes are not available. Therefore no PSS, GC, frame, soak, recovery, or lifecycle metric is reported here. Mark unsupported capture sources unavailable rather than estimating their values.
