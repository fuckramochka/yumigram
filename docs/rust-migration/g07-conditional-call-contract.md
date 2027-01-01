# G07 — conditional bounded PCM call contract

**Status: proposal for owner review only. Not owner-approved, implemented, linked, or wired.** This contract describes a possible pure waveform compute call if the media owners first approve a safe bounded PCM snapshot seam. It does not authorize a source change or backend selection.

## Proposed call

One synchronous batch call consumes one immutable, caller-owned PCM snapshot and returns one fixed-size waveform result. The call performs no file access, decode, playback, UI work, logging of media contents, or retained-pointer operation.

```text
waveform_compute_v1(request, pcm_snapshot) -> result

request:
  abi_major: fixed-width integer
  struct_size: fixed-width integer
  request_id: fixed-width integer
  owner_generation: fixed-width integer
  total_samples: fixed-width integer
  pcm_sample_count: fixed-width integer
  pcm_format: explicit enum (only approved format accepted)
  channel_layout: explicit enum (only approved layout accepted)

pcm_snapshot:
  caller-owned signed PCM samples, valid for this call only
  length exactly pcm_sample_count samples

result:
  status: stable fixed-width status
  abi_major: fixed-width integer
  request_id: copied request identity
  owner_generation: copied owner identity
  waveform_length: fixed-width integer (63 on success)
  waveform: 63 caller-owned output bytes, initialized deterministically
```

This sketch intentionally leaves constants and ABI declarations unspecified. Exact sample representation, endianness, channel semantics, sample-count meaning, maximum snapshot size, and whether a single snapshot can preserve sampling state across decoder chunks must be settled from the actual decoder path and shared oracle before freezing the ABI. If a bounded whole-input snapshot cannot preserve behavior without excessive memory, this contract is not suitable; do not buffer a whole recording to satisfy it. A streaming-state design would require a separate contract and oracle.

## Preconditions and bounds

- Caller has already selected this candidate before any candidate-specific file or decoder work. The proposed compute function itself never opens or rereads the source.
- `struct_size`, ABI version, pointer validity, sample count, multiplication/byte length, output capacity, and configured maximum are validated before reading input or writing output.
- `pcm_sample_count` must match the provided snapshot length. `total_samples` must use the exact unit verified against `op_pcm_total` and existing stride behavior.
- Only the PCM encoding and channel layout demonstrated by the production Opus path and differential fixtures are accepted. Unknown values return a stable error without partial output.
- No pointer is retained. Input and output memory remain owned by the caller and valid only until return. No Rust allocation-owned object crosses the ABI.
- One request is one batch. No JNI call per sample, frame, channel, or decoder chunk.

## Status and output ownership

Proposed stable statuses: `OK`, `INVALID_ARGUMENT`, `INPUT_TOO_LARGE`, `BUFFER_TOO_SMALL`, `UNSUPPORTED_ABI`, `UNSUPPORTED_CAPABILITY`, and `INTERNAL_ERROR`. Final values require an A06-reviewed ABI declaration. No panic or unwind may cross the C ABI.

Before returning any non-`OK` status, the function must deterministically initialize the result header and leave waveform bytes in a documented zeroed/invalid state. The caller must reject all output bytes unless status is `OK`, version and lengths match, and both echoed identity fields match the active request. Partial output is never applied.

## Owner and error policy

- The current Java/native owner retains path, decoder, file, recording generation, message generation, executor, cancellation, UI delivery, and result publication ownership.
- The facade captures `request_id` and owner generation when it takes the snapshot. On return, it discards results for canceled, closed, replaced, or stale owners before any visible or persistent update.
- With feature disabled, missing/unsupported bridge, rejected bounds, or ordinary failure before decoding/snapshot work, choose the existing path-based legacy implementation once. No-op means no candidate-only decode, extra read, player mutation, callback, or result publication.
- Once PCM has been decoded into a snapshot, the current legacy `getWaveform(path)` cannot be called as a fallback without opening and decoding the file again. Candidate errors after snapshot may fall back only to a separately parity-verified pure legacy compute path using the same snapshot. Until that exists and is reviewed, do not invoke this proposed function in production.
- Cancellation/stale generation drops the result with no legacy retry. Fatal abort/crash has no in-process fallback. Any future clean-start disable policy is separate and requires review.
- Legacy remains the default; this call contract does not approve a selector or rollout.

## Required proof before approval

1. Media owner approves the exact snapshot source, bound, chunk/channel semantics, memory ceiling, and request-generation handoff.
2. The actual `audio.c::getWaveform` path and candidate run over identical decoder-derived fixtures; compare all 63 bytes, including empty/short/long data, stride/bucket boundaries, chunk splits, channel layout, `-32768`, normalization, packing tail, and decode/allocation failures.
3. A same-snapshot pure fallback is specified and shown not to reread or repeat effects, or the bridge is left unused.
4. ABI header and Rust declaration, status mapping, capacity/overflow checks, deterministic error output, bundle linkage, and capability handshake receive review and tests.
5. Adapter tests prove close/cancel/reopen, rapid recording/message replacement, stale-result rejection, no partial publication, unsupported bridge behavior, and no duplicate reads.
6. Applicable G05/G08 physical-device evidence and bridge-inclusive latency/peak-memory receipts show no relevant playback or recording regression.

Until all applicable evidence exists, G07 remains **NOT READY / NOT WIRED**. This proposal is not itself evidence of parity, owner approval, device safety, or performance benefit.
