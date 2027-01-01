# R8: sticker segmentation-mask boundary extraction

The original StickerMakerView.createSegmentImagePath reduces a segmentation
image to max-side 384/512, reads ARGB pixels, then performs two full scans:
horizontal row and vertical column (with per-pixel division and strided column
access). Each pass creates intermediate Point objects for every transition,
even though only the last right/bottom and first left/top points survive.
These points feed the original two Path outlines after scaling, reversing,
ordered deduplication and simplification. All of that latter behavior remains
unchanged, including segmentation/ML, mask input, scale, Path intersection,
and final border offset.

A single row-major pass keeps independent column endpoint state and emits
two integer endpoint pairs per row/column (-1 absent). It materializes only
the exact final Point lists in the same order and with the same integer
scaling. In particular it preserves the previous horizontal neighbor checks
across row boundaries, nonzero-ARGB criterion even for transparent nonzero
RGB, and exact first/last handling. Unusual one-pixel dimensions or anything
outside the qualified 2..512 dimensions use the original owner loops.

This exact Java algorithm is default, saving redundant scans and transient
Point allocations without introducing JNI overhead. QA builds additionally
attempt the same Rust one-pass kernel only for eligible masks with at least
384×384 pixels. Optional missing/ABI-incompatible/rejected capability or
invalid returned coordinate ranges fall back to Java. The actual JNI
allocates one bounded native copy of at most 1 MiB and 8 KiB compact output
on stack; no Java array pin, Bitmap, model handle, account, photo storage,
network, or persistent native state. JNI is not enabled in ordinary builds.

## Actual evidence

`Tools/rust-migration/r8-sticker-boundary/run.sh` extracts exact old and
current StickerMakerView endpoint owner blocks from f04ace45 and current
source. Original Point scaling semantics are preserved by synthetic Point
coordinate records; this is not Android bitmap/ML/Path rendering proof.

- 1,255,889 exact final Point/ordering and direct/native integer
  endpoint comparisons: exhaustive small masks, 2,048 randomized shapes,
  varied fractional scales, 384/512 masks with solid, sparse, border,
  multi-component and noisy pixel layouts. Unusual one-pixel and oversized
  dimensions checked against exact old owner loops.
- 12 actual owner gate/fallback cases **each** missing JNI, existing ABI
  without symbol, incompatible ABI with aborting trap, compatible ABI
  returning deliberately out-of-range endpoints. Ten default-off/small-mask
  cases with compatible aborting native trap. Two Rust pure/FFI tests.
- Real NDK r27c/API21 isolated four Android ELF cross-links with expected
  JNI symbol, no undefined linkage and 16 LOAD segments at 16 KiB alignment.

Final actual extracted owner timing with three fresh OpenJDK 21 JVMs, 100
warmups and 201 paired samples per mask size; same mixed synthetic masks,
fixed-seed random order. Includes Java Point production and actual native
mask copy/validation. Bitmap reading/drawing, ML segmentation, downstream
Path work and physical Android rendering are excluded.

| Mask | Original Java median | Direct Java median | QA Rust+JNI median |
|---|---:|---:|---:|
| 384×384 | 1.682–2.427 ms | 0.487–0.663 ms | 0.428–0.632 ms |
| 512×512 | 2.860–4.414 ms | 0.795–1.124 ms | 0.668–1.075 ms |

| Mask | Original allocated Java bytes | Direct/QA native Java bytes |
|---|---:|---:|
| 384×384 | 82,296 | 50,984 |
| 512×512 | 100,728 | 70,728 |

Ordinary direct Java saves roughly 65–75% of this host scanning/Point phase.
The Rust path provides a smaller additional improvement for tested large
masks, and remains QA-only pending real device acceptance. Its extra one-time
native ingress allocation is not counted in Java allocation metrics; it is
freed before publishing endpoint output. No claim about segmentation model
throughput, whole editor latency, total RAM or phone battery/FPS.

## Shared integration

- `pub mod sticker_boundary;` in yumi-core/src/lib.rs
- `mod yumi_sticker_boundary_bridge;` in rust-bundle/src/lib.rs
- `yumi-core/bridge/sticker_boundary_jni.c` in CMake alongside existing Yumi
  bridge files.
- `sticker_boundary_v1` to complete-new-bundle export checks.

Export `yumi_core_sticker_boundary_v1` and JNI entry
`Java_org_telegram_ui_Components_Paint_Views_StickerMaskBoundary_nativeScan`
match existing prelink and linker wildcard. Existing ABI v1 check and weak
symbol preserve compatibility with older prebuilts.
