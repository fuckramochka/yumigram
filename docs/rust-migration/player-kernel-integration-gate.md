# D10 — player pure-kernel integration gate

**Status: NOT READY / NOT WIRED.** This report maps the isolated D08 LRC and D09 waveform candidates to a future owned adapter. It does not authorize JNI, playback-path, renderer, or app wiring.

## Candidate boundaries

| Slice | Existing owner stays responsible for | Candidate pure input/output | Current evidence and unresolved parity |
|---|---|---|---|
| LRC (D08) | `LrcParser` call sites, track/file lifecycle, active-line lookup, UI display and playback clock | owned UTF-8 input string → ordered lines and optional word cues; word offsets are UTF-16 code units | `lrc.rs` has source-derived tests (4 crate tests passed at report time). Java oracle was read but not executed. Compare Java `trim`, malformed tag placement, substring/surrogate boundaries, overflow and stable order with a shared corpus. |
| Waveform (D09) | Opus/file opening and decoding, native/JNI ownership, upload/storage, waveform rendering and player controls | decoded signed PCM samples plus duration/sample count → fixed 63-byte packed waveform | `waveform.rs` has unit coverage for empty input, `-32768`, stride/aggregation and packing; full crate suite was reported 10/10 passing after the candidate was added. Differential golden vectors against the existing `audio.c::getWaveform` on decoder-produced PCM are still required. |

The adapter must take one owned, bounded snapshot and return one owned result batch. Do not pass a Java/Kotlin buffer or native decoder-owned pointer into a long-lived Rust object. The adapter must keep current account/track generation and cancellation ownership in the Android layer, reject stale results, and deliver accepted results on the UI/player owner thread. No per-sample JNI calls; waveform math receives already decoded PCM as a batch. LRC parsing must not take ownership of the playback clock or active-line policy.

## Gates before any wiring

1. Freeze shared synthetic inputs and expected outputs from the actual Java/native references. Run both reference and Rust implementations over the same cases; retain mismatch artifacts. Include malformed/empty LRC, repeated timestamps, offsets, enhanced word cues, Unicode and overflow; include PCM channel/stride/partial-bucket/packing boundaries and exact decoded-PCM fixtures.
2. Verify the LRC and waveform contracts independently. Source-reading plus Rust-only expected-value tests are not differential evidence. Record exact commands, tool versions, commit/tree and exit codes.
3. Define a versioned batch ABI and capability handshake under A06/B05. Specify bounds, lengths, allocation ownership, error codes, cancellation, thread delivery and fallback. Unsupported ABI or unavailable native library must leave legacy behavior usable.
4. Add adapter tests for track switch, rapid seek/reload, cancellation, player close, stale completion, empty/malformed input and fallback. Confirm player controls, audio focus, notifications, seeking, lyrics timing and waveform display remain owned by existing code.
5. Complete G07 adapter review and the applicable player/media QA. Capture end-to-end cost including snapshot, conversion, dispatch, kernel and result application; an isolated kernel win is insufficient. Confirm no playback regression and preserve legacy rollback.

## Known gates at this snapshot

- D08: isolated source-derived candidate; no executable Java differential run because Java is unavailable in the recorded environment.
- D09: isolated pure-PCM candidate; decoder-to-kernel golden vectors and end-to-end JNI/decoder evidence are absent.
- G07: not implemented; no approved adapter exists.
- C07 and device playback QA: no bridge exists to measure, and the recorded ADB inventory had no attached device.
- The current candidates are not linked through `rust-bundle`, CMake, JNI, or a backend selector. Keep the legacy path authoritative until every applicable gate has evidence.
