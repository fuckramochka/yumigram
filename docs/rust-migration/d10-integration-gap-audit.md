# D10 — integration gap audit

**Disposition: NOT READY / NOT WIRED.** D10 requires owned adapters after QA, unchanged LRC/waveform/player controls, and real-device evidence (B07). Current evidence is limited to isolated kernels and gate documents. No application or playback wiring is justified yet.

## Evidence checked

- `YUMIGRAM_RUST_BACKLOG.tsv` D10 depends on D08, D09, and G07. Acceptance calls for owned adapters, unchanged user-facing player behavior, and real-device evidence.
- `player-kernel-integration-gate.md` correctly keeps parsing/math separate from lifecycle/UI ownership and lists differential, ABI, stale-result, fallback, measurement, and QA gates.
- D08 (`lrc-rust-candidate.md`) has isolated Rust tests, but no executed Java differential. Remaining parser risks include Java trim/UTF-16 behavior, malformed tags, and overflow.
- D09 (`range-math-candidate.md` and `yumi-core/src/waveform.rs`) is pure math only. Reported crate tests do not establish equality with `audio.c::getWaveform` on decoder-produced PCM; chunk/channel/endian/partial-bucket behavior still needs reference vectors.
- G07 (`media-adapter-boundary.md`) is a boundary review; no approved or implemented adapter exists. C07 has no bridge to measure, and the recorded device inventory has no attached device.

## Blocking gaps

1. **Reference parity:** execute shared-input comparisons against Java `LrcParser` and native `audio.c::getWaveform`; retain fixtures, outputs, commands, versions, and mismatch results.
2. **Adapter contract:** finish G07 ownership review and A06/B05 ABI/capability details: bounds, lengths, allocation lifetime, errors, cancellation, thread delivery, and legacy fallback.
3. **Lifecycle and behavior:** adapter tests must cover track/account changes, seek/reload, cancellation, close, stale completion, malformed/empty inputs, and fallback. Existing player controls, timing, rendering, audio focus, and notifications must stay under their current owners.
4. **Device and cost evidence:** capture B07 real-device evidence and C07 end-to-end cost including snapshot/conversion, dispatch, kernel, and result application. Isolated Rust timing is insufficient.
5. **Retirement decision:** keep Java/native paths authoritative until all relevant parity, lifecycle, device, and rollback gates pass; no retirement claim follows from the current candidate tests.

## Next concrete sequence

1. Close D08/D09 differential corpora and record source-vs-Rust results.
2. Obtain owner review of the G07 adapter boundary; finalize A06/B05 batch contract and fallback behavior.
3. Only after those gates, implement one owned batch adapter with cancellation/stale-result checks and legacy fallback.
4. Run lifecycle/player QA and B07 device checks; capture C07 total cost and regression evidence.
5. Reassess D10 and any bounded retirement only from those receipts.

This audit does not mark D10 complete, alter the backlog, or claim runtime parity, device validation, or performance improvement.
