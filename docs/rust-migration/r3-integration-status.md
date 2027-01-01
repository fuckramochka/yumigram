# R3 — optional production-connected compute wave

R3 is a compatibility-preserving qualification build. Ordinary builds still
omit the exact `yumiCoreExperiment=true` property and use legacy owners; the
new Rust paths are available in explicitly qualified QA builds only.

| Owner | R3 native path | Selection and rollback |
|---|---|---|
| Emoji.parseEmojis | Immutable String batch of exact UTF-16 ranges and emoji-only counter | Conservative Java plain-text fast path in QA, Rust only bounded long low-density candidates; exact wire validation and fallback to the original parser. Android still owns spans and rendering. |
| AudioBufferConverter | Fused direct PCM resampling and remix | Bounded direct-buffer shapes, validated ownership/size/rate/channel, no intermediate remixed direct buffer. On mismatch/unsupported/failure legacy Java. |
| ArtworkPalette | Single integer 64×64 radius-six three-pass blur | Bitmap/palette/UI owner unchanged; copy-and-publish only on validated successful call, original Java blur otherwise. |
| Utilities.needInvert | Bounded integer bitmap scan, conservative uncertainty bounds | Existing C++ bitmap lock/final ratio; fallback near compiler-dependent saturation/85% boundaries, older/missing ABI and invalid payloads. |

The ABI remains v1; original six exact names are immutable. Four optional
groups add one versioned Rust symbol each. The native build uses explicit
group/export manifests and exact SHA-256 source inputs to prevent stale
Cargo cache reuse. The CMake/JNI owner and R8 keep rules are paired with
source checks. Ordinary/default fallback is an explicit tested mode, not
a promise that an old archive contains R3 kernels.

## Qualification

- Integrated pure Rust core: 27 tests passed at the first four-module
  integration snapshot (plus doctest runner).
- Source gate: 10 Rust ABI definitions and 6 exact JNI methods, one
  non-JNI candidate reference, default-off C and Java experiment flags.
- Original R2 host regression rerun after R3 module wiring: 2,014 actual C
  ABI assertions; 1,003,872 Java/Rust LRC assertions in each present,
  absent and mismatch mode; 76,281 actual music JNI parity assertions;
  18 default/unavailable old archive fallback checks per mode.
- Host candidate-specific metrics and real isolated NDK ABI proofs are
  recorded in the receipts. They do not imply an app-wide speedup, FPS,
  battery life, or installed-device acceptance.
- CI QA gate: 77 synthetic routing/ELF/signature fixture assertions;
  actual APK verification requires the full successful workflow. The
  QA artifact is separate and never triggers release publishing.

The explicit Build Yumigram QA workflow rebuilds the pinned Rust aggregate
for ARM64, verifies old C APIs and exact manifest, then enables the QA
Gradle property. Its APK-matched ELF must contain the actual compiled
kernel definitions, and signer/package/version must match the existing
update path. All optional capabilities remain local/transparent, no
account, storage, plugin or network-ownership changes.

Detailed receipts: [emoji](r3-emoji-production-receipt.md),
[artwork](r3-artwork-blur.md), [image scan](image-invert-r3-receipt.md),
[execution plan](r3-night-execution-plan.md). Full native and APK
qualification recorded separately from host evidence.
