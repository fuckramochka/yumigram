# R3: QA-gated player artwork RGB blur

## Exact production scope

`ArtworkManager` hands an owned 64×64 bitmap to its worker before calling
`ArtworkPalette.fromBitmap`; the palette source scales to exactly 64×64 again,
applies the original saturation filter, and uses radius 6 with three horizontal
and vertical integer box-blur passes. Only these six pure integer passes migrate.
Bitmap scaling, Android Canvas saturation, Palette color extraction, output
allocation, recycling, cache ownership, UI callbacks and rendering are unchanged.
The existing palette cache means this path is not run for every frame.

`ArtworkBlur.apply(..., BuildConfig.YUMI_CORE_QA_EXPERIMENT)` is the actual
caller. Ordinary builds take the unchanged Java loop. Candidate execution
requires exactly 64×64/R6, 4096 ARGB ints, ABI v1 and the new optional symbol.
Unsupported dimensions or an old/incompatible native library use the original
Java implementation. Missing JNI registration is caught specifically as
UnsatisfiedLinkError; allocation/VM faults are not hidden. The JNI wrapper
copies exactly 16 KiB to an owner-local scratch and publishes pixels only after
the kernel succeeds. No callback, Bitmap, cache handle, user data storage, or
retained JNI pin crosses the boundary.

The Rust kernel computes three independent channel sums in separate 16-bit
lanes of a 64-bit register. Each maximum sum is 13×255 = 3315; even add-before-
subtract never carries into another lane, and the removed pixel belongs to the
window, so there is no inter-lane borrow. Each row pass transposes its output;
the next row pass implements the vertical pass and restores orientation. Each
pass quantizes by integer division exactly like Java, replicates edge pixels
and forces alpha 255. The Rust temporary is 16 KiB on the native call stack.

## Actual host evidence

`Tools/rust-migration/r3-artwork-blur/run.sh` extracts the exact pre-change
Java methods from immutable `f04ace45b68add2621f5ff475fdb7a090ba56f4c`,
asserts both legacy method bodies are unchanged in the production helper,
and links the actual production Rust kernel/FFI/C JNI. Run with the pinned
Rust 1.99.1 and real JDK JNI headers. Results:

- Two pure/FFI Rust unit tests, including null, short/oversized/misaligned
  pointer guards, and successful uniform alpha conversion.
- 11,534,336 exact pixel comparisons from 2,816 synthetic 64×64 inputs,
  including gradients, borders, checkerboards, sparse impulses, alpha,
  random pixels and four simultaneous actual JVM JNI callers.
- 24,590 fallback pixels in **each** no-JNI, ABI-v1/missing-symbol, incompatible
  ABI mode; 12,288 default-off and unsupported-shape pixels with an
  abort-on-native trap exported by a compatible ABI.
- `check-android-link.sh` uses actual NDK r27c/API21 cross-linking of the
  production files in an isolated shared object for arm64-v8a, armeabi-v7a,
  x86, x86_64. All four ELFs linked without undefined symbols; 16 total LOAD
  segments have 16 KiB alignment and the expected JNI export.

Two sets of three fresh OpenJDK 21 JVM runs (128 mixed synthetic artwork
patterns, 1,800 warmups, 601 paired measurements, fixed-seed randomized
backend order). Timing includes the actual Java helper, JNI ingress/egress,
native allocation/free and kernel. Shared input-array construction is outside
the timed interval, as is actual Android Bitmap ingress/egress and palette work.

| Measurement | Exact Java | Rust + actual JNI |
|---|---:|---:|
| Per-run median range | 154.9–234.7 µs | 84.1–121.0 µs |
| Per-run p95 range | 264.4–413.6 µs | 148.7–164.3 µs |

This qualifies an approximately 1.8–2.1× improvement for this **small off-UI
kernel** on the host, absolute saving roughly 0.07–0.12 ms per uncached artwork.
It is not an Android player throughput, page-opening, FPS, RAM or battery
measurement. Physical Android render and real artwork loading remains a
device acceptance gate; do not enable by default based on this proof.

## Shared integration ownership

In addition to the caller/helper, production source consists of:
- `yumi-core/src/artwork_blur.rs`
- `rust-bundle/src/yumi_artwork_bridge.rs`
- `yumi-core/bridge/artwork_blur_jni.c`

Integrator must expose the pure module in `yumi-core/src/lib.rs`, declare
`mod yumi_artwork_bridge;` in `rust-bundle/src/lib.rs`, and include the new C
file beside existing `yumi_core_jni.c` in CMake. The prelink wildcard already
retains `yumi_core_*`; append `artwork_blur_64x64_v1` to the complete-new-bundle
required symbol list. The `Java_*` version script already exports the JNI
entry while hiding the implementation. The C file declares its capability
weakly, uses the shared ABI version check, and does not make older prebuilts
depend on this optional export.
