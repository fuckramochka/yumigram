# G04 Rust math static review

Status: source review only; no tests, builds, decoder runs, or device checks.

## Concrete waveform input-contract risk

`waveform_from_pcm` accepts a flat `&[i16]` plus `total_samples`, with no channel count or chunk-frame semantics. The legacy `audio.c::getWaveform` obtains `totalSamples` from `op_pcm_total`, then feeds each `op_read` return value directly into `for (i = 0; i < readSamples; i++)` and indexes the interleaved `int16_t` buffer as scalar samples.

The libopusfile API defines the `op_read` return as samples **per channel**, while the PCM output buffer contains interleaved values. Therefore, for a multichannel stream, `readSamples` is not the number of scalar `int16_t` values written. The current C loop processes only the first `readSamples` scalars from that read, not `readSamples * channel_count`. A Rust caller that passes the full decoded interleaved buffer will compute a different waveform from this legacy C behavior. A caller that passes only the prefix to reproduce C behavior needs to preserve each decoder chunk boundary, because C applies the prefix rule independently for every `op_read` call.

Before claiming parity, define whether the candidate is intended to preserve this legacy multichannel behavior or correct it. Then specify channel count, frame count, interleaving, and chunk-prefix semantics in the Rust input contract and compare full 63-byte results against the exact legacy path. G02's stereo WAV fixture is not a production Opus `op_read` receipt and has no recorded expected waveform output.

References: `TMessagesProj/jni/audio.c` (`getWaveform`, `op_read` loop); libopusfile 0.12 API, section 4.8, which documents per-channel return counts and interleaved PCM output: [opusfile API](https://opus-codec.org/docs/opusfile_api-0.12.html).

## Range helper boundary

The `range_math.rs` formulas have no additional concrete mismatch established by this static pass. The already-recorded risks remain: `finalized_remaining` uses saturating subtraction where Java retains a negative intermediate, and the helper does not model `FileLoadOperation` availability, replacement, retries, or errors. Its use remains limited to an isolated arithmetic candidate pending the Java tables and owner-bound stream receipt listed in `g04-range-io-gap-audit.md`.
