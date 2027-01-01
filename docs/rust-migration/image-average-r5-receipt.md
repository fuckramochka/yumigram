# R5 exact bounded RGBA region sums (experimental)

## Candidate scope

`WallpaperBitmapProvider` gets status/navigation bar colors via
`Utilities.averageBitmapColor` on the top/bottom 10% of the wallpaper.
The provider memoizes metadata, so the relevant cost is only when the
source bitmap changes, not every unchanged frame. The legacy native owner
iterates a rectangular RGBA region with four u64 sums, then divides each
by pixel count and packs Java ARGB. The R5 candidate uses four bounded u32
accumulators to enable efficient vector widening/reduction, leaves the
historical division and ARGB packing in C++, and does not alter wallpaper
visuals, cache/generation, Bitmap locking, or JNI signature.

For at most 16,777,216 pixels, the maximum channel sum is
16,777,216 × 255 = 4,278,190,080, smaller than u32::MAX (4,294,967,295).
The single call borrows the first ROI pointer and exact length including
row gaps; it flattens contiguous rows or walks row-by-row without touching
padding as pixels. Valid dimensions/stride/checked length, writable output
alignment, disjoint address ranges and bounds are verified before Rust
publishes its owned scalar sums. The C++ owner validates returned sums,
falls back for absent symbols, ABI mismatch, rejected or impossible stats,
tiny regions (<64 pixels), regions above the Rust bound, or unrepresentable
Rust slice. No heap allocation, per-pixel FFI or copying. The C++ default
also gets a checked size_t offset/span and balances a successful lock
with null pixels.

We evaluated a separate packed 16-bit-lane block algorithm (<=256 pixels
per block, mathematically exact), but it was **slower** in the actual
host benchmark (0.66–0.80×) despite matching the oracle. That variant
was discarded, rather than selecting Rust code solely because it is Rust.
The retained reduction also auto-vectorizes on AArch64: ld4 deinterleave
loads, uaddw and uaddw2 into u32 lanes, then addv reduction; no manual
architecture-specific SIMD intrinsic is necessary.

## Correctness

- Isolated Rust unit tests 2/2: exact contiguous/strided extrema and
  nonmutating argument rejection.
- Actual R1/current exact C++ owner extracted and compiled with production
  native fast-math/loop-unroll/alias/errno flags; synthetic host
  AndroidBitmap locking. Random 700 bitmap size/padding/content cases,
  each interior region plus entire image; edge rectangles and invalid
  metadata/lock, padded and offset rows, 1080 and 3840-wide scans,
  maximum16M all-255 pixels (raw sums compared), and valid above-bound
  4097×4096 fallback. Compare exact packed color and ownership counts,
  plus raw four channel sums independently. Misaligned/null/overlap,
  lengths/strides and zero dimensions rejected without mutation.
- For GCC and NDK clang 18.0.3 host target: default 1,421 checks, missing
  1,421, ABI2 2,831, bridge rejection 1,421, impossible stats 1,421,
  ABI1 native 2,831. All passed. Probes prove tiny and above-bound
  regions do not dispatch native. Rejected/invalid modes explicitly
  inject faults; ABI1/mismatch link actual Rust.
- Actual NDK API21 JNI/AndroidBitmap header compile and ABI1/ABI2/missing
  crosslink across all four Android ABIs: 12 isolated ELF links passed,
  44 LOAD segments aligned >=16KiB, concrete and weak symbols verified.
  No full-app native aggregate, installed APK or physical Android
  runtime execution implied.

## Measured host performance

Actual R1/current C++ owner function calls, synthetic bitmap locking,
identical RGBA bytes, seven alternating warm rounds, CPU affinity 3,
NDK clang 18.0.3 host target, median µs per invocation. Includes
one optional C ABI validation/call and original final ARGB computation.
"Contiguous" has no row gap; "strided ROI" has padding and interior
horizontal offsets.

| Region | Layout | R1 C++ | R5 | R1/R5 |
|---|---|---:|---:|---:|
| 16×16 | contiguous | 0.189 | 0.106 | 1.78x |
| 16×16 | strided ROI | 0.168 | 0.102 | 1.64x |
| 100×100 | contiguous | 5.698 | 3.493 | 1.63x |
| 100×100 | strided ROI | 5.442 | 3.356 | 1.62x |
| 1080×240 | contiguous | 142.331 | 87.661 | 1.62x |
| 1080×240 | strided ROI | 155.455 | 88.529 | 1.76x |
| 1080×2400 | contiguous | 1406.342 | 875.950 | 1.61x |
| 1080×2400 | strided ROI | 2193.746 | 1097.168 | 2.00x |
| 3840×216 | contiguous | 780.714 | 673.841 | 1.16x |
| 3840×216 | strided ROI | 679.129 | 354.366 | 1.92x |
| 4096×4096 | contiguous | 13837.006 | 13223.448 | 1.05x |
| 4096×4096 | strided ROI | 15589.258 | 8214.567 | 1.90x |

Absolute CPU timings varied under concurrent workload (e.g. contiguous
large image bandwidth). These are host measurements of a specific
memoized color operation, not app-wide FPS, startup, battery or native
ARM speedup. Actual animated wallpaper changes, visual bar colors, and
device A/B timing remain mandatory before enabling this candidate
by default.

## Reproduce

```sh
python Tools/rust-migration/check_image_average_r5.py
# CXX may point to NDK clang++ --target=x86_64-linux-gnu wrapper.
taskset -c <allowed-cpu> python Tools/rust-migration/check_image_average_r5.py --bench
python Tools/rust-migration/check_image_average_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Root integration: module `image_average`, optional symbol
`yumi_core_rgba_region_sums_v1` with ABI1, CMake QA define
`YUMI_CORE_IMAGE_AVERAGE_EXPERIMENT=1`, manifest and probes. Ordinary
release uses the C++ algorithm.
