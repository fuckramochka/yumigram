# G08 soak receipt source map

**Disposition: source map only; G08 remains NOT RUN / NOT SATISFIED.** No device, APK, playback, memory, network, or endurance session was performed. This map names the app events needed to make the existing 45-minute operator receipt reviewable.

## Owner/event mapping

| Soak phase / receipt field | Production owner and source touchpoints | Event data to instrument or record | Boundary |
|---|---|---|---|
| Voice start/steady/seek/pause/stop; handoff | MediaController.playMessage and voice/audio route (TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java, ~3809–4165); cleanupPlayer (~2436–2540); playerNum (~1171, incremented around cleanup and player creation) | UTC/monotonic event time, message fixture digest, route (voice/audio), player identity, playerNum token when available, requested and observed state, seek target, error/stall | The controller owns route and cleanup. Do not treat UI taps alone as proof that the player reached the requested state. |
| Round-video first frame, continuity, seek, surface lifecycle | VideoPlayer state/error/first-frame callbacks (~1819–1916), setSurfaceView (~1541), setSurface (~1552), releasePlayer (~1465); MediaController round-video callback closures (~3913–3955) | Player identity and captured generation, first-frame time, Surface identity and attach/detach/recreate event, playback state, error, stall/drop counters | VideoPlayer wraps the decoder/player and Surface binding; selected MediaController callbacks check playerNum, but source does not prove universal generation coverage. |
| Music playback and controls | MediaController music/audio path (~4028–4165) and queue methods (~4670–4698) | Current item digest, audio player identity, generation token, started/paused/resumed/stopped state, seek target, callback/control event time, errors/stalls | Music and voice use related controller state, so keep route label and item kind in each event to distinguish them. |
| Voice/round/music handoffs | MediaController.playMessage, player selection/creation, queue methods, and cleanup (~2436–2540, ~3809–4165, ~4670–4698) | Old and new player identities/tokens, outgoing and incoming fixture IDs, handoff start/end, pause/stop/release and start events, overlapping playback, callback after retirement | A source-level playerNum token is not itself a measured handoff result. Record what each player emitted before and after switch. |
| Network interrupt/recovery | FileStreamLoadOperation open/read/close and range-listener flow (TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java); FileLoadOperation notification call sites; VideoPlayer prepare/error paths (~469–498, ~1845–1890) | Fixture cached/uncached status, network profile/action timestamps, stream wait/error/reopen outcome, player error/retry/current item token, recovered frame/audio time | Stream I/O and player retry are separate owners. Keep both event streams and correlate them by current fixture/player token. |
| Lock/unlock, activity and PiP | LaunchActivity lifecycle/PiP dispatch (~7116–7165, ~7262, ~7361–7379); PipCoordinator lifecycle methods (onActivityStart, onActivityResume, onActivityStop, onActivityDestroy, onUserLeaveHint, PiP mode) | Activity/PiP transition time, active session/render owner, current player token, listener attach/detach, expected and actual playback/control state on return | PiP coordination is a distinct lifecycle owner. Activity callbacks do not prove Media3 Surface transfer or playback continuity. |
| Repeated teardown and final stop | MediaController.cleanupPlayer (~2436–2540) and other release paths (~3106–3128, ~4253); VideoPlayer.releasePlayer (~1465) | Release requested/completed time, player identity/token, terminal callback count, callbacks after release, remaining listener/Surface owner | Static presence of release calls cannot prove idempotence or absence of leaks. Keep per-iteration counts plus native/Java logs. |
| 30-second memory snapshots | Host adb shell dumpsys meminfo <package> loop in media-soak-gate.md; app owners above for phase correlation | Snapshot timestamp aligned with operator event log, PSS, Java heap, native heap, RSS when reported; capture errors | dumpsys meminfo is an external process snapshot, not an app playback event. Mark missing fields rather than estimating. |

## Receipt additions

The existing YAML receipt has the correct identity and outcome fields. Populate playback_owner_generations_and_events with a CSV/JSON log containing at least:

- monotonic and UTC timestamps;
- source owner (MediaController, VideoPlayer, stream owner, or PipCoordinator), event kind, player/session identity, and generation token when the owner exposes one;
- fixture digest, cached/uncached state, voice/round/music route, and outgoing/incoming item on switches;
- requested versus observed playback state, first frame, seek, stall/rebuffer, error/retry/recovery, Surface attach/detach/recreate, lifecycle/PiP transition, release, and any callback after release;
- correlation key connecting media/player and stream events without including real account/message data.

Keep meminfo-samples.txt, raw logcat, operator timeline, and app-side event log as separate artifacts, then record each path and SHA-256. If current production code does not expose a stable owner ID or event, mark it unavailable; do not infer it from timestamps alone. Any instrumentation hook needs an owner-reviewed privacy-safe format and must remain bounded to the disposable synthetic run.

## Current gate boundary

Source call sites above make the operator timeline more concrete but do not fill the receipt. The attached-device requirement, exact APK identity, app-ingestible fixture digests, thermal/network conditions, 45-minute execution, memory samples, and observed event traces all remain missing. Keep status NOT_RUN or BLOCKED until an actual supported physical-device session supplies those artifacts.
