# D09 — waveform candidate source-scope audit

**Status: isolated PCM math candidate; decoder parity not established.** This is a source comparison only. No tests, decoder run, or device check was performed for this audit.

## Algorithm represented in `waveform.rs`

`waveform_from_pcm(&[i16], total_samples)` accepts already-decoded signed 16-bit samples and returns a fixed 63-byte packed waveform. It computes `stride = max(floor(total_samples / 100), 1)`, accumulates absolute sample peaks, and emits a peak whenever the global PCM index is divisible by the stride, up to 100 buckets. Unfilled buckets remain zero. It normalizes by `max(truncate(sum(peaks) * 1.8f / 100), 2500)`, clamps each bucket, scales it to 0–31, and packs 100 five-bit values. The Rust function has no file/Opus input and no JNI or owner interaction.

`jni/audio.c::Java_org_telegram_messenger_MediaController_getWaveform` follows the same broad arithmetic after opening an Opus file: it reads through repeated `op_read` calls, uses `op_pcm_total` for the stride, carries `peakSample` and `sampleIndex` across decoder chunks, emits up to 100 peaks, normalizes/clamps, and packs the same 100 five-bit values into a 63-byte Java array. C returns no normal waveform on open/read/allocation failure. Rust has no equivalent file, decoder, allocation, JNI, or failure behavior.

## Exact parity questions still open

- **Decoder-derived shared input:** G02 has three deterministic 100 ms PCM WAV files (including mono/stereo samples) and four PPM frames. These are raw fixture inputs only; no expected decoded PCM vectors or packed waveform bytes are recorded. They are not evidence that the production Opus `op_read` path emits the same PCM.
- **PCM contract:** establish whether production `op_read` output is mono signed 16-bit PCM, its sample units/rate, and what `op_pcm_total` means for the exact buffers passed to the kernel. Specify channel/downmix and interleaving semantics instead of inferring them from the Rust slice type.
- **Chunk boundaries:** the C implementation keeps the sampling index and current peak over multiple `op_read` chunks. Rust sees one contiguous slice and starts indexing at zero. Prove concatenated decoded PCM semantics match across arbitrary chunk splits and errors; no current candidate API models incremental chunks.
- **Length and tail behavior:** compare reported `total_samples` with actual decoded sample count, including short input, partial final bucket, fewer than 100 emissions, more than 100 emissions, and boundary values around every stride transition.
- **Arithmetic and encoding:** compare all 63 output bytes for `-32768`, silence, normalization floor, clamping, float conversion boundaries, and every five-bit packing boundary. Rust comments describe C behavior, but comments and local candidate cases are not differential oracle receipts.
- **Failure behavior:** C open/read/allocation/JNI allocation failures return no successful normal waveform; Rust is infallible for a supplied slice and always returns 63 bytes. An adapter must preserve legacy failure/cancellation/ownership behavior and must not publish partial output.
- **Production owners:** `MediaController` request routing/deduplication/UI application and `AudioRecordingSession` file generation/executor/callback ownership remain in Java. `VideoPlayer.AudioPcmListener` is a distinct live-visualizer stream and is not a substitute decoder oracle or approved callsite.

## Evidence needed to close D09

1. Produce a synthetic Opus/decoded-PCM oracle from the current C path, with hashed inputs and full expected 63-byte outputs. Include mono/stereo contract, decoder chunk split cases, short/empty/long, stride boundaries, normalization/clamp, `-32768`, partial final bucket, and controlled decode/allocation errors.
2. Feed identical explicit PCM snapshots and `total_samples` values to C and Rust and compare all 63 bytes, not only unpacked selected buckets. Include chunked C reads split at different positions while proving they concatenate to the exact supplied PCM.
3. Record exact fixture identity, command, source identity, exit status and outputs. Keep decoder/IO failure receipts separate from pure arithmetic parity.
4. Before any integration, identify a bounded owner-approved PCM snapshot seam and prove lifecycle/cancellation/stale-generation behavior. Keep file opening, Opus decoding, request ownership and fallback in existing owners; do not decode twice on fallback.

The current G02 fixture audit explicitly says decoder-derived D09 vectors and expected full packed outputs are missing. Therefore the Rust implementation can be described as a source-level math candidate only; it does not establish decoder parity or justify changing the production waveform route.
