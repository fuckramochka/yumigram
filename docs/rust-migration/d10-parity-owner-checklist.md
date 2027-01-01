# D10 — parity owner checklist

Status: **OPEN**. This maps the existing D10 gates to code owners and receipts; it does not authorize wiring.

| Gate | Source owner / reference | Receipt needed to close gate |
|---|---|---|
| LRC parse parity | `org.telegram.ui.music.LrcParser` and `LrcParserTest`; candidate `yumi-core/src/lrc.rs` | Same frozen input corpus through Java and Rust; expected line/word cues, UTF-16 offsets, ordering, malformed/empty and overflow cases; tool versions, command/exit code, fixture and output hashes, mismatch report. |
| Waveform algorithm parity | `jni/audio.c::Java_org_telegram_messenger_MediaController_getWaveform`; candidate `yumi-core/src/waveform.rs` | Byte-for-byte 63-byte output comparison for decoder-produced fixtures, including bucket/stride/partial tail and packing edges; exact fixture/output digests and mismatch report. |
| Decoder-to-kernel contract | `audio.c` Opus open/read/total-sample path and its Java caller | Owner-confirmed PCM signedness, channels, rate, `total_samples`, chunk continuity, error semantics, and a bounded snapshot strategy. Receipt includes decoded fixtures and chunk boundaries; no unbounded whole-file buffering. |
| Playback/request ownership | Existing LRC/player call sites and `YumiMusicPlayer`; `MusicLibraryDialog` is not the player lifecycle owner | Source trace identifying track/request generation, cancellation/close and UI/player-thread application owners; then adapter QA proving seek/reload, track switch, close, cancellation and stale completion do not alter timing, controls, notifications or rendering. |
| Backend bridge and fallback | Existing native build/JNI owners (`TMessagesProj/jni` build + load path); A06 FFI ADR and B05 handshake | Reviewed fixed-width/versioned batch ABI, capability result, bounds, ownership, statuses and safe fallback. Build/link/load receipt for supported and unavailable capability; fallback must not duplicate decoder reads or side effects. |
| Adapter lifecycle | Android owner of each call site plus native adapter owner | Automated receipts for empty/malformed input, cancellation, close, rapid retry, stale generation, oversized input, native unavailable and legacy fallback; include APK SHA, ABI/device, commands and outputs. |
| Real-device and performance gate | D10 requires B07 device evidence; C07 owns bridge-inclusive cost | Release-like APK/device/API receipt plus decoder-to-result end-to-end latency and peak memory, measuring snapshot/copy, bridge, kernel and application separately; playback regression and rollback evidence. |

## Current ownership limits

- `audio.c` currently opens and decodes Opus in `getWaveform`; `waveform.rs` only accepts in-memory PCM. No decoder batch seam or approved handoff is evidenced.
- `LrcParser` remains the Java parser authority. Rust tests are isolated expected-value tests, not an executed Java differential.
- `YumiMusicPlayer` retains player lifecycle and visible behavior. The bridge must not take playback clock, active-line policy, decoder, controls, notifications, or rendering ownership.
- Existing JNI/build/load infrastructure needs an owner-approved entry point; the current candidates are not linked through CMake/JNI or a backend selector.

Do not mark D10 complete until all rows have receipts. Candidate unit tests or source inspection alone do not satisfy parity, adapter, device, or performance gates.
