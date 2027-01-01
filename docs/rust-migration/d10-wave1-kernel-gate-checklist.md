# D10 — Wave 1 player-kernel gate checklist

**State: NOT READY / NOT WIRED.** This checklist turns the D10 dependencies into closure gates. It records work needed before an owned player adapter can be considered; it does not approve JNI or playback wiring.

## 1. Freeze target and owners

- [ ] Name the exact bounded kernel slice and production caller.
- [ ] Keep `LrcParser`/lyrics timing, Opus opening and decoding, playback clock, UI, upload/storage, cancellation, and result application with their current owners.
- [ ] Resolve whether D10 includes D06 music indexing or only D08 LRC and D09 waveform. Do not treat the separate D06 list projection as part of the player kernel without an explicit owner and gate.
- [ ] Identify one request token and owner generation per async operation; stale or canceled results are discarded before UI or persistent mutation.

## 2. D06 music index — only if it is explicitly in D10 scope

- [ ] Freeze shared Java input and expected output fixtures; the current modified Java test is not a preserved pre-change oracle and has not run.
- [ ] Correct the mislabeled equal-artist-tie fixture: it currently requests `ALL`, so it does not sort Artists. Compare the same input with Rust; Rust's current equal-key case covers Albums only.
- [ ] Compare ordered identities, row kinds, group names/counts, empty states, category/group/playlist behavior, download flags, and row content.
- [ ] Cover null metadata normalization, duplicate IDs/references, query boundaries, Unicode collation, stable ties, and account/dialog identity.
- [ ] Freeze input/query/output bounds and typed error behavior; include at/below/above-boundary cases and property checks before any adapter.
- [ ] Keep Android row identity, artwork, click/queue behavior, and callbacks owned by the Java adapter.

## 3. D08 LRC parity

- [ ] Freeze corpus cases from Java `LrcParserTest`, including actual Java-produced expected outputs.
- [ ] Differentially compare line order/time/text, optional word cues, word times, and UTF-16 offsets.
- [ ] Include negative and late offsets, repeated cues and their shared mutable `words` behavior, malformed/embedded/adjacent tags, empty input, whitespace boundaries, supplementary Unicode, and the 5000-cue reset case.
- [ ] Pin the exact Java and Rust commands, tool versions, source/fixture hashes, exit codes, and mismatch artifacts. Java is currently unavailable in the host inventory, so this gate is **NOT RUN**.
- [ ] Keep active-line lookup, playback clock, track/file lifecycle, and UI display outside this parser slice.

## 4. D09 waveform parity

- [ ] Define actual decoded PCM format, channel layout/interleaving, units for `total_samples`, and chunk semantics from the production Opus path.
- [ ] Generate decoder-derived shared fixtures and expected full 63-byte outputs from `audio.c::getWaveform`; existing WAV assets are not decoder-output oracles.
- [ ] Compare all output bytes for mono/stereo, alternate chunk splits, short/empty/long input, stride and partial-bucket boundaries, `-32768`, normalization floor, and packing boundaries.
- [ ] Match failure behavior for open/read/allocation/invalid-input errors; never publish partial output.
- [ ] Resolve the `op_read` / legacy loop discrepancy: `op_read` returns per-channel frames with interleaved PCM, while the C loop uses `readSamples` as a scalar-buffer limit. Do not choose either behavior without owner-backed oracle evidence.
- [ ] Keep file open/decode, recording and message generations, waveform publication, and callbacks with existing owners.

## 5. G07 adapter and A06/B05 ABI

- [ ] Obtain media-owner approval for a bounded snapshot seam, maximum input, memory ceiling, chunk/channel contract, and same-snapshot fallback behavior.
- [ ] Freeze ABI version, `struct_size`, fixed-width lengths, status values, capability bits, pointer lifetime, output initialization, and overflow checks.
- [ ] Prove archive retention, CMake reference, and final `.so` symbol visibility. The JNI-wrapper route and a direct C export route have different requirements; select one and verify it.
- [ ] Implement no production selector unless unsupported ABI/library load provably leaves the legacy route unchanged.
- [ ] Do not retry path-based legacy waveform after a decoded snapshot if that causes a second file open/decode. Fatal abort has no in-process fallback.

## 6. B07 artifact and C07 bridge evidence

- [ ] Bind candidate source/tree, build inputs, variant, ABI, APK SHA-256, and native ELF inventory to one artifact.
- [ ] Retain symbol archive from the same exact build and pair each packaged ELF with its unstripped symbol ELF by GNU build ID. Current Docker/Actions source does not show symbol archive export/upload.
- [ ] Capture batch size, bytes copied, snapshot/dispatch/kernel/apply latency, allocations/GC, fallback reason/status, and owner generation. Measure the whole bridge path, not only the pure function.
- [ ] Keep legacy behavior as the default until exact APK and bridge receipts exist.

## 7. Lifecycle and device gate

- [ ] Differential adapter cases: rapid seek/reload, track/message replacement, account change, close/cancel/reopen, stale completion, empty/malformed input, failure and unsupported capability.
- [ ] Verify no duplicate decode/read, duplicate callbacks, partial output publication, or changed audio focus, notifications, seeking, lyrics timing, waveform display, and rollback path.
- [ ] Run applicable G05/G08 playback/media cases on a named device with exact APK identity; include memory and soak receipts. Current ADB inventory has no attached device and these scenarios are not run.
- [ ] Bind all results to candidate SHA, fixture hash, source/tree hash, commands, toolchain versions, and independent reviewer result.

## Gate result

**D10 remains NOT READY / NOT WIRED.** Current D08/D09 candidates are isolated; D06 is not differentially verified; G07 has no approved adapter; A06/B05 ABI decisions and B07 matching-symbol evidence are incomplete; C07 bridge measurements and device lifecycle receipts are absent. Do not wire or retire the legacy path until every applicable checkbox has a candidate-bound receipt.
