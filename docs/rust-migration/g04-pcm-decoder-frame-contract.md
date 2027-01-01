# G04/G09 decoder frame identity contract

**Disposition: proposal only; no decoder receipt or parity evidence.** This note connects the byte-stream boundary in G04 to the waveform PCM boundary in D09/G09. It does not define a production adapter.

## Identity carried across the boundary

A future decoder-to-waveform receipt needs to bind each output to one immutable read/decode sequence:

- source commit/tree and exact APK identity when exercising Android;
- fixture/container hash, stream/file identity, and Opus link/chain identity;
- `FileLoadOperation` generation plus each requested offset, available byte count, and file-replacement event;
- decoder call ordinal, per-call `op_read` return value, channel count, channel mapping, and the number/order of interleaved scalar `int16_t` values actually written;
- cumulative decoded frame position, `op_pcm_total` value, and cumulative bytes/sample values used by the legacy caller;
- the exact scalar PCM prefix presented to the legacy waveform loop for each read, its concatenation order, and any skipped tail;
- full 63-byte packed waveform output, or explicit no-output/error result, with a hash and decoder status.

An operation or file generation change must start a new sequence identity. A reopened/finalized file is not interchangeable with the previous operation merely because its path or message ID is unchanged.

## Read and decode stages

| Stage | Observable | Contract question before parity |
|---|---|---|
| Stream request | requested position/length, cumulative bytes transferred, current file length | Does the Rust math receive exactly the values Java uses before and after each file replacement? |
| Availability check | finished state, unloaded-range map, requested offset, contiguous available prefix | Does decoder input contain only bytes Java considers available at that instant? Record the re-query after an operation replacement separately. |
| File read | returned count, EOF/error, retry/wait/cancel result | Keep retry, wait, file handles, and errors in the Java owner unless a separate contract proves otherwise. Arithmetic parity does not prove these transitions. |
| Opus decode | `op_read` ordinal/result, channels, interleaved PCM, cumulative frame/sample position | The return count is samples per channel; the output buffer is interleaved. Record both frame count and scalar-value count. |
| Legacy waveform loop | loop scalar count for that `op_read`, stride/index, peak accumulator | Current C loops to `readSamples` while indexing the interleaved buffer as scalar `int16_t` values. Preserve per-call prefix behavior for exact legacy parity, or separately approve a corrected algorithm. |
| Candidate kernel | explicit PCM slice and `total_samples` | State whether input is a contiguous flattened PCM vector or per-read chunks. Do not silently infer channel/downmix or flattening semantics. |
| Result publication | full packed bytes or typed failure, tied to request/file generation | Publish only complete output for the still-current owner/request; stale or failed decode must not publish partial waveform state. |

## Comparison cases

The shared receipt should cover at least:

1. mono and multichannel streams with identical per-channel frame counts;
2. one read versus the same PCM split at several `op_read` chunk boundaries;
3. stream-to-final-file replacement between reads, including the availability re-query;
4. incomplete range, five-second missing-final-path retry, premature EOF, failed/canceled operation, and decoder read failure as separate outcomes;
5. empty/short data, `total_samples` shorter or longer than supplied scalar values, each stride boundary, and partial last bucket;
6. silence, `-32768`, normalization floor/clamp edges, and packed five-bit output boundaries;
7. stale owner/request generation before result publication and cancellation/close during decoding.

For every successful case, compare all 63 packed bytes. For errors, compare typed outcome and publication state, not just that a call returned.

## Current evidence boundary

- `range_math.rs` covers pure arithmetic only; `FileLoadOperation` availability, retries, file replacement, decoder behavior and close ownership are not part of that helper.
- `waveform.rs` takes one flat PCM slice and sample total. It has no channel, frame, per-read chunk or decoder-error contract.
- Legacy `audio.c` processes a prefix of each interleaved decode buffer using the per-channel `op_read` return. Flattening all interleaved scalar values for Rust can therefore change multichannel results; reproducing the current C loop requires preserving per-read prefix boundaries.
- G02 assets are WAV/PPM fixtures, not production Opus decoder receipts; expected full waveform bytes are not recorded.
- G09 source mapping names the Android owners and explicitly leaves call/record/device behavior unrun. A source crosswalk is not a decoder receipt.

## Gate to reopen

Freeze the legacy-versus-corrected multichannel decision, input units, chunk rule, and owner boundary first. Then capture one source-pinned C oracle with decoded-input and full-output hashes, compare identical inputs in Rust, and keep I/O/error/lifecycle receipts separate from math parity. Do not claim stream or call compatibility until the exact APK/device receipt also verifies replacement, cancellation, stale-result rejection, and close behavior.
