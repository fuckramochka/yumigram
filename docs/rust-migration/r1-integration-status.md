# R1 — first production-connected Rust qualification slice

Base: optimization `95edd4fe34b30ccc1e70583fba4dc9f607b48f76`
(tree `8f667b61b644baed56f3db9f63cd84883d585549`). This is **a source and
host-test milestone, NOT final app migration or release acceptance**.
The 402-path base contained 341 documentation paths, isolated candidate
crates, and no new production Java/JNI/CMake integration. R1 preserves
old owners and adds explicit qualification pathways.

| Work | Result | Evidence |
|---|---|---|
| Source/retained APK baseline | Exact source tree and 29 direct gitlinks identified; exact T32 retained APK SHA/signature/24 native library identities inspected | baseline-manifest.json |
| Rust toolchain/candidates | Rust 1.99.1; 34 host tests; 16 target rlib builds; 4 isolated staticlib bridges; 24 exports | native-target-host-receipt.md |
| ABI / old archive compatibility | Versioned bounded ABI, C JNI, R8 keeps, prebuild symbol retention; optional weak linking | yumi-core-production-bridge.md |
| LRC | Actual opt-in Java owner entry → Rust batch, strict decode/legacy fallback. 1,003,919 host assertions each in present, missing and incompatible library modes | d08-lrc-wire-receipt.md |
| Music | Owner-scoped Java worker, coalescing, stale-action protection and rollback; 43,627 worker and 85 dialog assertions, optional native 75,599 parity checks | d04-music-worker-implementation.md; music-rust-projection-v1.md |
| Waveform | Streaming Rust compute with legacy C normalization, compile-time experimental gate; 23,923 exact fixture calls across modes | d09-waveform-bridge-receipt.md |
| Search index | Fixed prior edition-2024 compile error and stale account-generation activation; remains isolated candidate | music-rust-projection-v1.md |
| Text, geometry, stream range | 102,028 guard outputs, 4,096 geometry cases and 700 read-decision cases tested; no per-item/per-frame JNI. 175 range over-transfer cases differ internally but preserve read/EOF result | f07-java-guard-differential.md; d09-waveform-bridge-receipt.md |

## Performance and selection

On synthetic Linux/JVM host fixtures, the LRC end-to-end median including
JNI marshalling and decode changed from 1.310 to 0.525 ms (100 rows) and
5.741 to 2.227 ms (1,000 rows). The cached native music projection reduced
its own 50k-track median from 4.55–5.20 to 1.32–1.37 ms, but Java median
remains faster in this host workload. Neither result proves Android
latency, energy, frame rate, or battery gain. Keep both native selections
disabled in ordinary builds. The candidate build is deliberately
`-PyumiCoreExperiment=true`; it also requires fresh Rust aggregate archives
to demonstrate execution of the LRC/music/waveform ABI. Stale QA preferences
cannot reactivate the workers on an ordinary rollback build.

## Gate/remaining work

The backlog's REVIEW means source/host candidate exists, not ACCEPTED;
IN_PROGRESS means partial candidate/evidence; BLOCKED marks gates needing
real build/device or predecessor evidence. All feature parity rows remain
NOT VERIFIED for the integrated Android app. One older T32 ELF library,
libextera_analyzer_loader.so, has 4 KiB LOAD alignment; this is a baseline
observation, not proof of failure on a particular device or a new R1 defect.
No complete recursive native dependency closure, actual full tgrust link,
APK build, install-over test, real Android performance or functional smoke
has run. Do not claim the full app was rewritten or that all features work.

Next: full pinned submodule/SDK/NDK build of the exact candidate and
baseline; isolated QA and normal-legacy variants, compare identical
synthetic scenarios with exact artifact SHA and the device acceptance
receipts. Only enable kernels with measured benefit and passing parity.
Do not replace Java/Kotlin's Android UI, media codec, security, network,
storage or plugin ownership without the corresponding evidence gates.
