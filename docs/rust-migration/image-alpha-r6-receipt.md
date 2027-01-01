# R6 exact animation-cache alpha conversion (experimental)

## Real use and ownership

`BitmapsCache.getFrame` decodes alpha-only animations into a temporary
RGBA_8888 bitmap and calls `Utilities.extractAlpha(tmpRgbaBitmap, bitmap)`
to copy the alpha plane into its ALPHA_8 owner. This can occur per cached
frame. R6 changes only that bounded, local, byte-for-byte raster operation;
no file decoding, animation timing, cache policy, output dimensions,
colors, renderer, Java/JNI API or Bitmap ownership is ported here.

The original C++ already has reasonably optimized contiguous and strided
loops reading packed 32-bit RGBA words and shifting the alpha byte.
A naive Rust iterator generated poor lane moves on ARM64, so R6 uses
fixed-width, exact integer SIMD on CPUs where a suitable backend exists:
- AArch64 (Neon part of target baseline): one 4-lane deinterleaving
  `vld4q_u8`, store the alpha vector with `vst1q_u8`. Verified target
  assembly contains `ld4 ...; str q3` per 16 pixels. Original NDK C++
  assembly uses vector loads and `tbl` shuffles. This is compile evidence,
  not a physical ARM timing claim.
- x86/x86_64 with runtime AVX2 support: loads 32 pixels, shifts each RGBA
  word, packs u32→u16→u8 and reorders lane-local 32-bit groups. AVX2 is
  guarded by standard runtime feature detection; all four Android ABI
  targets compile. Old x86 without AVX2 and ARMv7 retain C++.
- Scalar tails preserve exact bytes for every nonmultiple of vector width.
  On unsupported CPU, the FFI returns -1 before mutation. On absent optional
  bridge, ABI2, malformed input, overlap, bounded rejection, tiny (<256
  pixels) or above-Rust-limit (>16M pixels) input, owner uses old C++ when
  the validated legacy buffers are compatible.

One bounded call borrows two disjoint exact spans; no copies, callbacks,
new allocations, per-pixel FFI, retained pointers or Java references.
Source/dest row padding remains unchanged. The C++ owner also checks
null or same Bitmap, widened row sizes/region spans, aligned source
legacy words, and actual address-range nonoverlap. Successful null locks
are balanced, and unsuccessful second lock unlocks first. The default
continues to use exact C++ loops for valid bitmaps.

## Exactness and ABI

- Three standalone Rust tests (padded alpha bytes, every 1..259 pixel
  vector/tail ordering, nonmutation on invalid length/overlap). All passed.
- Exact original loop vs actual Rust C ABI preliminary check: 1,702
  row/stride cases, 49,314,613 output bytes including padding guards.
- Exact original/current complete C++ JNI function bodies, compiled with
  production C++ flags, synthetic host Bitmap locks. GCC and NDK clang
  18.0.3 host target both pass every mode: legacy, weak missing, ABI2
  mismatch, explicitly rejected bridge, ABI1 native. Each mode 1,719
  full owner/byte comparisons, 66,095,973 output bytes including guards.
  Source byte buffers compare unchanged, complete alpha destination
  including padding/sentinel bytes compares equal. All widths 1..257,
  three small heights and multiple padding layouts, random width/height,
  major 128..4096 images, a valid above-Rust-bound 4097×4096 image, tiny
  and above-bound ABI probe bypass. Malformed dimensions, wrong formats,
  invalid/padded stride, metadata/lock failure, distinct Java Bitmaps
  with overlapping buffers, successful null locks and misaligned
  legacy source all fail without output modification and balance locks.
- Actual NDK r27c API21 cross-link 4 Android ABIs × missing/ABI1/ABI2:
  12 isolated ELF link successes. 42 LOAD segments ≥16 KiB aligned.
  Exact JNI symbol and distinct concrete/weak ABI symbols verified.
  ARMv7 builds the fallback-only Rust entry and retains C++ operation.

## Host paired benchmark including actual owner validation and ABI call

NDK clang 18.0.3 `--target=x86_64-linux-gnu`, runtime AVX2 host, seven
alternating warm rounds, CPU affinity 3. Same exact local RGBA bytes and
destination shape, simulated locks, actual C++ owner + single Rust C ABI
dispatch, median µs per frame conversion. No actual bitmap codec, disk
cache, Android JNI thread scheduling or display timing in measurement.

| Size | Layout | R1 C++ | R6 | R1/R6 |
|---|---|---:|---:|---:|
| 64×64 | contiguous | 0.538 | 0.190 | 2.83x |
| 64×64 | padded | 0.525 | 0.322 | 1.63x |
| 128×128 | contiguous | 2.025 | 0.884 | 2.29x |
| 128×128 | padded | 1.978 | 1.111 | 1.78x |
| 256×256 | contiguous | 7.964 | 3.623 | 2.20x |
| 256×256 | padded | 7.899 | 4.578 | 1.73x |
| 512×512 | contiguous | 31.508 | 23.999 | 1.31x |
| 512×512 | padded | 31.588 | 24.388 | 1.30x |
| 1024×1024 | contiguous | 128.548 | 95.461 | 1.35x |
| 1024×1024 | padded | 222.961 | 117.738 | 1.89x |
| 2048×2048 | contiguous | 754.062 | 543.820 | 1.39x |
| 2048×2048 | padded | 710.070 | 574.825 | 1.24x |
| 4096×4096 | contiguous | 4921.740 | 4256.661 | 1.16x |
| 4096×4096 | padded | 4825.898 | 3923.657 | 1.23x |

The low-res cached asset cases are the intended workload. Absolute CPU
time depends on machine and concurrent work, and larger inputs became
memory-bandwidth-limited. This proves no app-wide or device FPS/battery
gain. Full APK and physical Android animation-cache A/B profiling and
screenshot/alpha parity remain required before any default enablement.

## Reproduce

```sh
# Candidate loop-only fixture needs AVX2 x86 or AArch64 host. Complete owner
# fixture also tests fallback modes.
python Tools/rust-migration/check_image_alpha_candidate.py
python Tools/rust-migration/check_image_alpha_owner_r6.py
taskset -c <allowed-cpu> python Tools/rust-migration/check_image_alpha_owner_r6.py --bench
python Tools/rust-migration/check_image_alpha_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Root integration: module `image_alpha`, optional ABI1 symbol
`yumi_core_extract_alpha_v1`, aggregate/manifest/capability probes, QA
define `YUMI_CORE_IMAGE_ALPHA_EXPERIMENT=1`. Default remains C++.
