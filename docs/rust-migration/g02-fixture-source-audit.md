# G02 — media fixture source audit

**Disposition: PARTIAL — deterministic host inputs exist; owner-specific streaming, decoder, error, and app-ingestible playback fixtures are missing.** This is a read-only inventory of the current files and documented G01/G03/D09 needs. No fixture was regenerated, and no test or device run was performed for this audit.

## Current corpus and byte identity

The checked-in corpus is `Tools/rust-migration/media-fixtures/`. Its README describes locally generated synthetic inputs, with no downloaded, recorded, or user media. The manifest has schema 1 and three scenarios. I recomputed SHA-256 for the files only to compare the present bytes against the values already recorded in `manifest.json`; all seven listed fixture digests match. This is a current byte inventory, not an output-oracle or runtime result.

| File | Count | Declared format / properties | Bytes | SHA-256 |
|---|---:|---|---:|---|
| `voice_mono_440hz.wav` | 1 | PCM S16LE WAV, mono, 8 kHz, 100 ms | 1,644 | `ed756608fa5636d9a8a95ce48219ff023bf203b21ffe73f0b09be3e4b7d40d9d` |
| `voice_stereo_697hz.wav` | 1 | PCM S16LE WAV, stereo, 8 kHz, 100 ms | 3,244 | `4898979df1e9f61ddd8301e87b8c9faf30a785c0bfea8fb33d9f519425f10177` |
| `round_audio_220hz.wav` | 1 | PCM S16LE WAV, mono, 8 kHz, 100 ms | 1,644 | `61b238c6d26609fee9c1d59bd11130324f522232c6d88eb0c807c6004f30acdc` |
| `round_frame_00.ppm` | 1 | P6 PPM, 16×12 individual frame | 589 | `d97a4d6de3263436956593c422d7078d892cb31edef56361df813f58db0196ab` |
| `round_frame_01.ppm` | 1 | P6 PPM, 16×12 individual frame | 589 | `edb91e67cf4a5bdaab2fde651ed129ba5bd060825da0e07dabbcc78112ac1e5a` |
| `round_frame_02.ppm` | 1 | P6 PPM, 16×12 individual frame | 589 | `7ea771f50374985c76ea2a66d0d31c7af842149a6b7c609cadc5cc27c53cec4f` |
| `round_frame_03.ppm` | 1 | P6 PPM, 16×12 individual frame | 589 | `b311982aa5ee3d2b4371c7cd5ac57b2784be80f7fbb8fad0473082865863e6a0` |

The raw fixture bytes total 8,888 bytes. The manifest is 3,554 bytes with SHA-256 `b10966fbe0656a838400fb88e037079fb4c56f618692eba41cddefd742387ebe`. The generator is 3,375 bytes with SHA-256 `8f43fe59a169632dcf49837e5cca5f471f3371587cb0c17e28c5848c260675a9`. These digests identify the files inspected in this checkout; they do not prove two independent regenerations produce the same output.

## Manifest scenarios versus gate requirements

Manifest scenarios currently name:

1. `voice-mono-seek`: duration, seek boundaries, repeatable decode.
2. `voice-stereo-downmix`: channel count, channel order, downmix.
3. `round-audio-frame-order`: ordered frames, audio pairing, end-of-stream.

These are useful tiny, synthetic input shapes for pure host checks. The listed checks are intended coverage, not recorded expected outputs, executed tests, decoder receipts, or G01 device observations. The manifest has no per-scenario expected PCM/output bytes, seek result vectors, stream transitions, error result, or runtime result.

The backlog's G02 definition asks for **audio/video seek, error, end, and partial cases with deterministic digests**. The current files establish deterministic sample bytes and frame bytes, but do not establish all those behavioral cases. A fixed 100 ms PCM WAV and four still image files cannot stand in for a long stream, a truncated/invalid media input, a ranged download with gaps, or a playable round-video container.

## Missing fixtures by production owner

| G01 owner / boundary | What the current corpus can inform | Missing source fixture or oracle evidence |
|---|---|---|
| `FileStreamLoadOperation` (Media3 range I/O and `FileLoadOperation` stream) | Only simple deterministic bytes that could be used in a separate synthetic range model. | Frozen range-read byte cases for offset/finite and unset length, zero/exact-EOF/out-of-range requests, partial availability, premature/incomplete EOF, operation replacement/finalized-file switch, close/cancel while waiting, and read/network errors. Each transition needs input/output/error expectations and hashes. The existing corpus has no stream container/range trace or expected transition bytes. |
| `VideoPlayer` / ExoPlayer (decode, preparation, callbacks, Surface) | Four ordered PPM frames and paired 100 ms PCM can illustrate ordering for a pure model. | PPM files have no presentation timestamps, encoded codec/container, duration, seek table, or decoder error path. Need a test-owned app-ingestible round-video asset or deterministic test frame source with exact timeline/audio pairing, seek/end/partial/truncated/error cases and expected observations. Actual Surface, callback, codec, and lifecycle evidence remains device/runtime work even after fixture completion. |
| `MediaController` voice / music routes | Very short mono/stereo PCM WAVs offer simple numeric inputs. | App-ingestible message/music fixtures, including a useful playback duration and local/cached/uncached cases. The present WAVs are not documented as formats accepted by the production voice/message route; no manifest proves app loading, controls, or streaming behavior. |
| Native `audio.c::getWaveform` / recording owners (D09) | WAV samples can serve as source PCM if an explicit test adapter uses them. | Shared decoder-derived Opus/PCM oracle fixtures and expected full packed output bytes. Missing empty/short/long boundaries, decoder chunk splits, stride/bucket boundaries, interleaved/channel semantics, partial final bucket, normalization/clamp cases, `-32768`, decode/allocation failure, and output digest records. Manifest scenario labels do not supply those values. |

Some gaps are behavioral and belong in event/input fixtures or controlled runtime setup rather than more media files. In particular, G03's documented simulation covers availability, wait/wake, replacement, missing-final-file timeout, close, and stale player error as model transitions; that model evidence is separate from the G02 binary corpus and does not prove Android scheduling, real FileLoader/Media3 behavior, codecs, surfaces, or network/device outcomes. The five model tests reported in `stream-state-model.md` are not rerun or revalidated by this audit.

## G01/G03 disposition

- **G01:** the corpus is a useful supplemental input set for synthetic work, but G01's documented local/uncached voice and round playback, sequential playback, seek, lock/unlock, rapid switching, PiP/chat, music handoff, and network retry matrix still needs app-accepted test fixtures and an exact APK/device receipt. Fixture presence does not provide those observations.
- **G03:** the state model is explicitly isolated and tested over its own simulated state. This audit found no mapping from each G03 transition case to G02 fixture digests or golden stream bytes. No G03 runtime conclusion should be derived from the WAV/PPM files.
- **D09/G07:** pure PCM kernel checks and a proposed bounded batch do not close decoder-to-kernel parity. The owner guard review requires decoder-derived shared vectors and complete byte-for-byte expected results from the existing path before wiring.
- **G08:** for the physical soak, prepare and hash synthetic media that the actual application can ingest for voice, round video, and music. The current corpus alone is too short and lacks a round-video/container asset. Keep this preparation distinct from host fixture coverage.

## Closure evidence for G02

To move beyond partial fixture support, prepare a versioned fixture manifest tied to owner-specific test inputs and expected outputs. It should include deterministic audio, encoded/container media or a declared deterministic frame source, range/partial/error/EOF cases, D09 decoder-derived vectors and hashes, and explicit acceptance mappings to the exact owner tests. Record which files are host-only and which are app-ingestible. Keep device observations and APK identity in their own G05/G08 receipts; do not fold them into fixture generation claims.

**Current G02 conclusion: PARTIAL.** Existing file bytes are synthetic, small, and digest-stable in this inspection. Behavioral completeness, app-ingestibility, Java/native oracle outputs, decoder parity, and physical-device acceptance are not established.

## Sources

`YUMIGRAM_RUST_BACKLOG.tsv` (G01–G05, D09); `Tools/rust-migration/media-fixtures/README.md`; `Tools/rust-migration/media-fixtures/manifest.json`; `Tools/rust-migration/media-fixtures/generate.py`; `docs/rust-migration/media-baseline.md` (G01); `stream-state-model.md` (G03); `range-math-candidate.md` and `g04-range-io-gap-audit.md`; `media-adapter-boundary.md`; `g07-owner-guard-review.md`; `media-soak-gate.md` (G08).
