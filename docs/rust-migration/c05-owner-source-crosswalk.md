# C05 mixed-flow owner crosswalk

**Status:** static source crosswalk only. C05 has no measured physical-device trace or raw samples in this checkout.

## Owner boundaries visible in source

- **Profile UI:** `ProfileActivity` is an account-scoped `BaseFragment` with a `currentAccount` field. Its profile actions call account-specific `MessagesController`, `FileLoader`, `ConnectionsManager`, and `UserConfig` instances. Its music surface calls the process-wide `MediaController` and carries `currentAccount`/dialog identity in saved-playlist state. Treat profile rendering, account data requests, and playback as separate owners in a trace.
- **Network/account:** `AccountInstance.getInstance(slot)` exposes per-slot `MessagesController`, `MessagesStorage`, `ConnectionsManager`, `UserConfig`, `FileLoader`, and other account controllers. `MessagesController` extends `BaseController`; requests and cache/storage work therefore need to be attributed to the account slot and the owning controller/queue. Account switching in B10 cannot be represented as a single global “network” duration.
- **Playback/media:** `MediaController` is the playback coordinator and accepts `MessageObject` in `playMessage`. It can delegate into audio/video players and media/file operations. The class is not itself proof that all decoding, file streaming, UI callbacks, or media-session work shares one thread or one lifecycle. Include those boundaries when labeling B07/B08/B12 events.
- **Downloads/stream:** `FileLoadOperation` owns file loading and range availability. Its asynchronous notifications and `VideoPlayer` callbacks are separate from profile UI and account request callbacks; C05 must timestamp each observed boundary rather than infer a complete flow from the screen action.

## Trace labeling for the mixed flow

For each B12 action, record the initiating surface/action, account slot (synthetic account label only), message/media fixture ID, playback or download operation identity when exposed, callback owner, foreground/background state, and lifecycle marker. Keep UI frame events, account-network requests, storage queue work, decoder/player events, and memory samples in separate event categories. Do not put message text, user identifiers, or auth/session material in the trace.

For B10 account switch/logout/login, capture the transition between account-scoped owners separately from global playback/UI state. The existence of per-account controller instances does not prove callback invalidation or a shared session-generation token; those require explicit source/runtime receipts. Likewise, profile-originated play requests do not prove that playback state is isolated per account.

## Evidence boundary

This crosswalk only identifies source-level attribution points. It does not establish event ordering under load, thread timing, callback cancellation, memory attribution, profile/network/playback latency, frame jank, GC, or stability. No Perfetto trace, physical-device run, raw sample, or exact APK-bound receipt was present in the reviewed C05 material. Keep all B01–B05 and B07–B14 measurements, including the B12 60-minute soak, **NOT RUN** until those receipts exist.
