# G07 — adapter evidence review

**Disposition: NOT READY / NOT WIRED.** This review cross-checks the proposed boundary against G06 ownership and the current G08/G09 evidence. No adapter implementation, owner approval, or device result is present.

## Safe boundary supported by current evidence

- Keep `MediaController`, `VideoPlayer`, `FileStreamLoadOperation`, recording owners, and VoIP/native call owners authoritative for file/network I/O, decode, playback, lifecycle, surfaces, callbacks, and fallback.
- If a bounded, owner-approved pure compute seam is later proven, the only currently proposed slice is waveform arithmetic over an explicitly bounded decoded PCM snapshot. The Rust kernel must receive plain owned numeric data and return bounded plain data; it must not retain pointers or touch Android/media resources.
- Do not route range reads through Rust: G04 has no demonstrated batch seam and lacks Java differential evidence for the surrounding stream behavior. Do not feed the current whole-buffer waveform API by buffering an unbounded recording.

## Evidence check

| Input | What it establishes | What it does not establish |
|---|---|---|
| G06 `surface-memory-ownership.md` | Static Android Surface/bitmap ownership and ordering risks | Leak/race absence, adapter safety, or runtime lifecycle behavior |
| G08 `media-soak-gate.md` | A 45-minute physical-device receipt procedure; current `adb devices -l` had no device rows | Any soak, APK identity, memory sample, playback, or reconnect result |
| G09 `record-call-compatibility.md` | Eleven source-backed recording/playback/call compatibility scenarios and receipt rules | Live account/device/call/audio-route compatibility; all rows are NOT RUN |
| G07 `media-adapter-boundary.md` | A conditional pure waveform-compute proposal and oracle/owner/device gates | Approval, decoder-derived differential vectors, bounded-input agreement, or integrated candidate |

## Blocking evidence before wiring

1. Produce decoder-derived golden inputs and byte-for-byte expected waveform output from the current `audio.c` path, including chunk boundaries, channel/sample semantics, errors, and edge cases.
2. Obtain media-owner agreement on the actual bounded snapshot seam, max size, ownership, request generation/cancellation, result application, and retry/fallback semantics.
3. Demonstrate bridge-inclusive latency and peak memory on a release-like build; verify the seam does not add duplicate reads or whole-recording buffering.
4. After integration, run lifecycle/error/stale-result checks and the applicable G08/G09 physical-device matrix against an APK identified by exact SHA, with logs and memory receipts.

Until these receipts exist, retain the Java/native implementation and fallback as authoritative. Mark G07 **NOT READY / NOT WIRED**; do not claim parity, performance, or retirement readiness.
