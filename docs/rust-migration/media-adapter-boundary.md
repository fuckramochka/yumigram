# G07 — media compute adapter boundary review

**Status: boundary proposal only; not owner-approved, implemented, or wired.** This review records the narrow adapter shape that could be submitted to the media owners. It does not approve JNI/C ABI changes, playback routing, or a Rust backend.

## What the existing evidence supports

- G01 identifies `FileStreamLoadOperation` as the Media3 range-I/O adapter, `VideoPlayer` as the ExoPlayer/PCM visualizer owner, and `MediaController` as the higher-level playback and cleanup owner. Their I/O, decoding, lifecycle, surfaces, callbacks, and user-visible controls remain authoritative.
- G04 is isolated arithmetic for range budgets. Its 14/14 crate tests are candidate-only evidence. It has no Java differential run and omits downloaded-range availability, replacement, locking, wakeups, timeout, and I/O errors. It cannot own reads, file replacement, EOF, or close.
- D09 is isolated PCM-to-packed-waveform math. The kernel accepts an in-memory `&[i16]` and `total_samples`, returns 63 bytes, and has Rust unit tests. Existing `MediaController_getWaveform` in `jni/audio.c` opens and decodes Opus itself, samples across decoder chunks, and returns null on decode/allocation failure. D09 has no differential golden vectors from this decoder path.
- G05 is a source/test design and lifecycle matrix, not a device receipt. The latest recorded ADB inventory was empty. G08 requires physical-device soak evidence after an adapter exists.

These facts do not establish either Java/native oracle parity or a safe place to pass decoded PCM to the Rust function. The D09 whole-buffer input also must not be connected by collecting an unbounded complete recording merely to fit the present API.

## Proposed owner-reviewed slice

The only candidate worth taking to the media owners is a **pure, bounded waveform-compute batch**. Keep Opus opening/decoding, path and file ownership, chunk reads, sample-rate/channel semantics, waveform request timing, result application, cancellation and fallback in the current native/Java owners. The adapter may receive PCM only after those owners have produced an explicit bounded snapshot. It returns one fixed-size result and does no file access, writes, playback control, callbacks, or retained-pointer work.

This proposal is conditional: first establish decoder-derived golden vectors and a bounded input plan. If preserving the current streaming decoder requires retaining an entire long recording or moving decoder ownership, reject this adapter shape and keep the existing C implementation. A future streaming/bucket-state kernel would be a separate D09 contract and needs its own oracle before review.

G04 range arithmetic is **not** part of this first compute adapter. The current C/Java stream path has no demonstrated batch seam where the math can be substituted without changing I/O behavior. Do not route reads through Rust or mix waveform and range work in one bridge.

## Boundary requirements if owners approve a later implementation

1. Java/native owners retain the current authoritative decoder and stream. No second file read, Opus decoder, downloader, writer, or waveform computation on the fallback path.
2. Pass one bounded batch per waveform request, never per sample. Specify PCM signedness, interleaving/channel downmix policy, sample units, `total_samples`, max length, and whether sampling state spans decoder chunks. The contract must match the actual caller, not infer these from the candidate's Rust type.
3. Use a versioned, fixed-width ABI in the existing approved `tgrust` runtime, with explicit lengths, bounds, deterministic output/status, and caller-owned input/output memory. No retained JNI/native pointers or Rust-owned buffers crossing the boundary.
4. Preserve generation/request ownership in the existing facade. Drop stale or canceled results before applying them. Keep UI/player thread delivery and recording-session lifecycle in their present owners.
5. For unavailable library, unsupported capability, invalid/oversized input, or ordinary kernel status failure, use the current legacy path only where retry is safe and does not duplicate reads or side effects. A fatal native abort cannot fall back in-process. Keep legacy as default until separate rollout approval.
6. Measure snapshot creation/copy, bridge, kernel, result conversion/application, memory peak, and end-to-end waveform request on the same release-like baseline. A kernel-only speedup is not acceptance evidence.

## Missing gates before implementation

### Oracle and contract

- Run the actual `audio.c::getWaveform` implementation and candidate over the same decoder-produced fixtures, retaining expected bytes and mismatch artifacts. Cover empty/short/long PCM, exact 100-bucket and stride boundaries, chunk splits at each relevant boundary, interleaved channels, partial final buckets, `-32768`, normalization floor/clamp, packing tail bits, and decode errors.
- Confirm whether Opus `op_read` mono output is the exact candidate input contract; establish the semantics of `op_pcm_total`, sample rate/stride, and channel handling from the source and executable fixtures.
- Resolve observed source/candidate differences before calling parity: C's 63-byte output length is `(100 * 5) / 8 + 1`; candidate packing is fixed 63 bytes. Verify every output byte, not only unpacked bucket values.
- Agree a bounded snapshot/streaming strategy with the media owner. No contract may imply whole-file buffering without a measured and enforced maximum.
- Record exact toolchain, revision, commands, fixture digests, oracle output digests, and exit status. Source reading and Rust-only tests do not close this gate.

### Owner and device evidence

- Obtain explicit review from owners of `audio.c`/`AudioRecorderNative` and the relevant Java recording/player call paths for the snapshot seam, result ownership, failure behavior, and safe fallback. Current artifacts show no such approval.
- Run adapter-level generation, cancellation, close, rapid retry/reopen, malformed/empty input, native unavailable, and stale-completion tests once a seam is approved.
- Complete applicable G05 playback-owner lifecycle cases and G08 30–60 minute physical-device voice/round/music soak with exact APK SHA/build, ABI, device/API, fixture, owner-generation traces, memory/native logs, reconnect/error behavior, and before/after baseline. Host harnesses do not substitute for device evidence.
- Demonstrate bridge-inclusive latency and peak-memory results without playback stalls or regressions. Confirm rollback to the legacy implementation remains available.

## Decision

G07 remains **NOT READY / NOT WIRED**. D09's isolated kernel and G04's isolated range math are useful candidates, but there is no accepted compute seam, no decoder-to-kernel differential oracle, no owner approval, no adapter lifecycle evidence, and no physical-device receipt. Do not change the backlog status to PASS or claim media parity/performance until these gates have receipts.

## Sources

`YUMIGRAM_RUST_BACKLOG.tsv` (G04/G05/G07/G08), `docs/rust-migration/media-baseline.md` (G01), `docs/rust-migration/range-math-candidate.md` (G04), `docs/rust-migration/player-kernel-integration-gate.md` (D08/D09/D10), `docs/rust-migration/playback-owner-stress.md` (G05), `docs/rust-migration/adr/ffi.md` (A06), `docs/rust-migration/noop-capability-handshake.md` (B05), and `TMessagesProj/jni/audio.c::Java_org_telegram_messenger_MediaController_getWaveform`.
