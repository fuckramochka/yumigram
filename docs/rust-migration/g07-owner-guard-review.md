# G07 — current media owner crosswalk and no-op/fallback guards

**Status: ownership review only.** No source code, tests, JNI, CMake, playback selector, or runtime behavior is changed or approved by this review. It complements `media-adapter-boundary.md` with the current call-path owners and the conditions any future G07 proposal must preserve.

## Source crosswalk

| Existing path / symbols | Current responsibility | G07 guard |
|---|---|---|
| `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java`: `getWaveform`, `generateWaveform` (around 5428) | Public Java entry and message waveform generation. `generateWaveform` de-duplicates by message/dialog key, schedules work on `globalQueue`, then posts completion to UI and checks that the pending entry still exists before applying waveform/UI updates. | Keep routing, request ownership, UI delivery, deduplication, and stale request suppression here. Do not let a kernel call change the caller, timing, or message update policy. |
| `TMessagesProj/jni/audio.c`: `Java_org_telegram_messenger_MediaController_getWaveform` (around 549), `getWaveform` alias (around 1795) | Current legacy implementation opens the Opus path, obtains `op_pcm_total`, decodes via `op_read` into a reusable native `sampleBuffer`, accumulates sampled peaks across decoder output, normalizes, packs the 5-bit values, and returns a Java byte array. On open/read/allocation failures it does not produce the normal waveform result. | This function owns file open/decode today. Do not add a parallel decoder or second read on the normal candidate route. Preserve the exact 63-byte wire representation and failure behavior. Existing implementation is the legacy backend, not an executed parity oracle until invoked over shared fixtures. |
| `TMessagesProj/src/main/java/org/telegram/utils/recorder/audio/AudioRecorderNative.java` and `AudioRecordingSession.java`: `preparePreview`, `finishFinalGeneration`, `complete` | Recording session calls `AudioRecorderNative.getWaveform(path)` on `fileExecutor`; posts the result to main handler. Preview and finalization each have their own asynchronous generation/state checks. `complete` checks `FINISHING` and output generation validity/completion before publishing. | Keep recording file lifetime, preview/finalization decision, executor dispatch, session state, output generation, and callback delivery in the recording session. A result must be associated with the exact file generation and discarded if that generation is invalid or state has moved on. |
| `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java`: `AudioPcmListener`, `setAudioPcmListener`, PCM sink and visualizer epoch/release fields | Media3 decoded PCM callback route and live visualizer lifecycle. PCM callbacks occur on the playback thread; visualizer updates use owner/epoch/release checks. | This is not the `getWaveform(path)` route and must not be used as a substitute oracle or silently redirected. Preserve callback thread and buffer lifetime. G07 does not modify visualizer math, frame cadence, or PCM callback ownership. |
| `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java`: `playerNum`, `playMessage`, `cleanupPlayer`, media callbacks | Voice/round/music playback owner, generation invalidation, cleanup, and transition policy. | Preserve player generation, playback routing, audio focus, notifications, service ownership, and cleanup. A waveform kernel must not become a playback owner or gate playback availability. |
| `TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java` and `VideoPlayer.preparePlayer` | Stream range I/O and Media3 data-source/player setup. | G04 range math remains out of G07 until a separate differential and owner-reviewed seam proves that only pure range arithmetic is substituted. No read, wait, replacement, close, EOF, or retry behavior moves into Rust. |

## Exact no-op requirements

“No-op” means the candidate is not observably involved and the existing call path runs with its original inputs and ownership:

1. With the feature flag off, native library absent, capability/version unsupported, or request outside a reviewed bound, dispatch directly to the existing legacy path before candidate-only work. Do not change state, file position, callbacks, counters, stored waveform, or playback/session owner.
2. Handshake and eligibility checks must be pure queries: no file open/read, decoder construction, allocation proportional to media length, player mutation, executor migration, account mutation, or log of private media payload.
3. The no-op path must preserve the currently selected API and request count. In particular, it must not decode a file speculatively and then call `MediaController.getWaveform(path)` as “fallback”; that would perform a second file open/decode and alter cost, resource pressure, and possibly error timing.
4. Do not reroute `VideoPlayer.AudioPcmListener`, `AudioVisualizerDelegate`, or any playback callbacks merely because their buffers contain PCM. They have distinct timing and lifetime contracts from the complete-file recording/message waveform operation.
5. Keep legacy selected by default. A no-op capability handshake alone cannot enable a feature backend; this is consistent with B05/A07 gates.

## Exact fallback requirements

Fallback has to be defined by phase so it does not accidentally replay effects:

| Failure point | Safe required behavior |
|---|---|
| Before decoding or taking a snapshot | Select the existing C/Java legacy route once. Do not start candidate I/O first. |
| Unsupported ABI/capability, absent symbol/library, invalid length, or oversized input | Reject before applying any candidate output. If the candidate path has not consumed or mutated the file/request, run legacy once. |
| Pure-kernel ordinary status error after a bounded PCM snapshot exists | Discard the entire candidate result. Fallback may use only a parity-verified legacy compute operation over that same owned snapshot, if such a non-I/O fallback is implemented and reviewed. Do not call the current path-based `getWaveform(path)` after already decoding, because it reopens and decodes the file. |
| Candidate output malformed or wrong size | Do not apply any bytes. Treat as candidate failure; only same-snapshot pure fallback is eligible. |
| Cancellation or stale owner/generation | Drop the result. Do not retry as legacy after cancellation or publish to a replaced recording/message generation. |
| Fatal native abort/crash | No in-process fallback claim. Disable candidate only on a clean future startup according to an independently reviewed policy. |

No partial waveform may become visible. Do not retry a consumed stateful operation, duplicate reads, emit duplicate listener events, or publish a result after owner retirement. Since the current legacy API combines decode and compute, the present repository has no evidenced same-snapshot fallback seam. Therefore, until a pure fallback over owned PCM and the oracle are both implemented and reviewed, the safe policy for all candidate errors is to remain on the legacy route selected before decode; do not call the candidate.

## Review gates before changing this status

- The media owner must approve which exact production call site can provide a bounded PCM snapshot and how a long recording avoids unbounded buffering. Source visibility of `VideoPlayer` PCM callbacks is not that approval.
- Build shared fixtures from the real `audio.c::getWaveform` decoder path, including decoder chunk splits, sample count/stride, channel handling, decode failure, normalization and all packed bytes; compare candidate and fallback over identical PCM and retain receipt hashes.
- Specify request token / file-generation ownership for both message generation and recording preview/finalization. Prove stale/canceled results cannot update UI, `Result`, or emitted media.
- Show that all no-op and failure branches do no extra file reads, decoder work, state changes, callbacks, or partial writes; retain counters/traces that distinguish candidate and legacy requests.
- Only after the approved adapter exists, run applicable G05/G08 device/lifecycle and bridge-inclusive latency/memory receipts. The currently documented host source checks and absent-device inventory do not meet these gates.

## Evidence status

The current source establishes the ownership boundaries above. It does **not** establish owner approval, shared decoder-derived oracle outputs, a bounded snapshot design, a no-duplicate-read fallback implementation, Rust-bundle linkage for this feature, or physical-device evidence. G07 therefore remains **NOT READY / NOT WIRED**.
