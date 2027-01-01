# G10 retirement gate crosswalk

**Disposition: DEFERRED / NOT SATISFIED.** G04–G09 evidence supports isolated arithmetic/model work and source ownership maps. It does not establish a wired Rust media slice, end-to-end gain, or safe caller removal. Keep existing Java/native owners and fallback paths in service.

| Gate | Current production owner | Candidate boundary / fallback | Evidence still required before retirement review |
|---|---|---|---|
| G04 range/read | `FileStreamLoadOperation` owns download availability, file replacement, waits, reads, EOF/errors, close. | `range_math.rs` is arithmetic only. Keep Java for all stateful I/O and stream lifecycle. | Java differential over open/read, range availability, operation replacement, multiple reads, final-file retry, EOF/error and close; exact-APK Android stream/seek receipts. |
| G05 playback lifecycle | `MediaController` selects/retires players; `VideoPlayer` owns ExoPlayer callbacks and surfaces; `PhotoViewer`/PiP own transfer paths. | G03 simulator is model-only. Existing Android playback remains authoritative. | Deterministic callback/surface races, start-stop and A→B→C replacement, PiP, lock/unlock, network recovery and repeated teardown on a supported device; prove no stale callback reaches a new owner and no resources leak. |
| G06 resources | Android `VideoPlayer`, `PhotoViewer`, `TimelineView.VideoThumbsLoader` and bitmap paths own View/Surface/Bitmap lifetime. | Future Rust boundary must carry bounded plain data only. No Android handle crosses it. | Test-only lifecycle hooks and barrier-controlled receipts for attach/detach, stale thumbnail worker, release, bitmap draw/recycle; Java/native heap, PSS and frame receipts tied to exact APK. |
| G07 adapter | Existing Android media owners remain sole runtime owners. | Proposed seam is bounded PCM computation. No adapter is approved or wired. Fallback is only possible before staging and with the same valid request and identical snapshot; current path-based legacy waveform cannot be invoked after PCM decode without rereading. | Owner-approved inputs/limits/status/error contract, decoder-derived byte-exact Java oracle, request/generation checks, unsupported-ABI no-op, same-input fallback, JNI/export proof and bridge-inclusive latency/memory measurement. |
| G08 soak | Java/native playback, stream, recording and PiP owners. | Candidate remains opt-in research until an integrated candidate exists; no-op preserves current path. | App-ingestible fixtures, exact candidate APK/device identity, 30–60 minute media/lifecycle/network timeline, memory/stall/energy samples and retained logs. Current soak plan alone is not a receipt. |
| G09 record/call | `AudioRecorderV2Controller`/`AudioRecordingSession`, `MediaController`, `VideoPlayer`, `TelegramMediaSession`, `VoIPService` and `VoipAudioManager` own their separate domains. | No Rust recording, codec, transport or WebRTC replacement is proposed. Existing route and call owners stay authoritative. | Run all 11 mapped scenarios with authorized disposable accounts/devices, recording/playback focus, MediaSession, Bluetooth/audio route, foreground service, call recovery and teardown receipts. Each remains NOT RUN. |

## A10 retirement conditions

Even after the G gates pass, retirement applies only to a named, bounded slice. A10 additionally requires:

- complete reachable-caller inventory and exact source/deletion diff;
- parity and lifecycle receipts for the same packaged candidate SHA, with supported ABI and native-symbol evidence;
- measured end-to-end value, including bridge, snapshot, allocation and UI costs;
- two stable releases showing zero legacy calls, tested rollback and data compatibility;
- independent review and owner approval.

`RUST_DEFAULT` with a working fallback is not the same as `RETIRED`. G10’s current call-site inventory is preliminary and does not authorize deletions. Preserve every current Java/native owner until the full evidence set exists.

## Current gate result

G04 is helper-only; G05–G06 have source crosswalks and plans but no device receipts; G07 is a proposal; G08–G09 are unrun. No gate demonstrates candidate-bound end-to-end media parity or performance. G10 remains deferred, and A10 remains not ready.
