# R8 exact verified fixed-point RGBA darkening (experimental)

## Real source path

`WallpaperMemos.Darkened.get` calls `Utilities.applyMultiply(gradient,
result,k)` to multiply a local dark-wallpaper gradient by its pattern
strength. It is memoized by source bitmap and quantized k, so this work
is relevant when source/factor changes. The native C++ owner builds the
legacy 256-byte float lookup table, then maps each RGB byte through it
and forces alpha255. No drawable, bitmap lifetime, coordinate, colors,
GL renderer, file operation or Java/JNI signature is changed.

The Rust candidate uses exact integer fixed-point multiplication and
rounding (16-bit denominator): `(byte * multiplier + 32768) >> 16`.
A float factor does not automatically imply an equivalent fixed-point LUT
at rounding ties. The **actual C++ LUT is always generated unchanged**.
The owner derives the nearest integer multiplier and tests the value and
its two nearest neighbors against **all 256 real legacy LUT bytes**. It
dispatches native only when every byte matches; if none match, C++
executes the exact historical LUT scan. No tolerance or JIT/compiler
rounding assumption. Nonfinite inputs skip the SIMD path via float-bit
test (not isfinite under fast-math), and exact old logic remains fallback.

The candidate operates only on bounded 256..16,777,216-pixel compatible
RGBA rectangles with checked exact byte spans, disjoint ranges and ABI1.
Allocation-free, one borrowed C ABI call, no Java/Bitmap references or
copying. SIMD:
- AArch64 Neon: u16 widened product, rounded u32→u16 shift, narrow to u8,
  explicitly force alpha mask.
- x86/x86_64 runtime AVX2: high product word + rounding bit from low
  word, pack/reorder lane groups, force alpha mask.
- Zero/one multipliers special-case black/identity RGB; scalar tails
  preserve exact channels. Unsupported CPU returns -1 untouched and C++
  handles the operation. No AVX2 or optional ARMv7 Neon requirement.
- Both src/dst padded rows preserved; default C++ owner validates null,
  size/stride arithmetic, nonoverlap, and balances successful null locks.

## Verification

- Isolated Rust unit tests 2/2 (vector tail ordering, extreme multipliers,
  invalid arguments no writes).
- Initial candidate exact host LUT check 20,433 complete input/output
  cases, 83,054,120 output bytes with guarded padding, after nearest
  plus adjacent multiplier search 20,207 accepted, 226 exact C fallback.
  Actual owner helper accepts 64,975 of 65,536 sampled UI-quantized factors
  (**99.14%**, not a claim of universal quantization equivalence).
- Both GCC and NDK Clang18 host compile exact original/current C++ owner
  with production fast-math/loop flags. Mode default/missing/ABI2:
  26,576 each exact cases, 165,492,104 output bytes including guards.
  Mode explicit reject/ABI1 native: 26,578 each (two additional targeted
  known-multiplier and nonrepresentable tests), 165,524,904 output bytes
  including guards; 25,948 actual native call attempts in each expected
  mode. Inputs byte-for-byte unchanged, all output including padding
  exact. The test wrapper renames only the Rust exported function in its
  temporary archive, records calls and forwards into identical Rust
  body to independently verify dispatch; production NDK links use
  the original symbol. The explicit reject is a test-only stub.
- All 256 byte values covered across 20,001 factors 0..1, additional
  adjacent representable float values around rounding ties, random
  dimensions/padding/factors, clamps and finite float extremes, valid
  huge above-Rust-limit fallback without probe, tiny bypass, malformed
  metadata/null/lock/range/overlap; nonrepresentable LUT explicitly
  shown to issue no Rust call. Successful locks balanced.
- Actual NDK r27c/API21 exact JNI owner and isolated unmodified Rust
  static archive: 4 Android ABIs × weak missing/ABI1/ABI2=12 ELF links
  passed, 42 LOAD segments ≥16KiB, expected optional concrete/weak
  exports. AArch64 compiler emits vector u32 widened multiply/narrow
  operations. ARMv7/no eligible SIMD retains C++ runtime fallback.
  No ARM runtime speed or signed APK result implied by these links.

## Measured full owner+LUT verification+Rust bridge host timing

Clang18 NDK host compiler, CPU affinity3 with runtime AVX2. Same actual
original/current extracted C++ owner, synthetic locks. Candidate includes
unchanged legacy LUT preparation, all-entry validation, one C ABI call
(and the test recording wrapper), and output. Seven warmed alternating
rounds, median µs per invocation. Input synthetic bytes only.

| Size | Factor | R1 C++ | R8 | R1/R8 |
|---|---:|---:|---:|---:|
| 64×64 | 0.00 | 5.252 | 0.343 | 15.32x |
| 64×64 | 0.25 | 5.650 | 2.917 | 1.94x |
| 64×64 | 0.50 | 5.302 | 2.812 | 1.89x |
| 64×64 | 0.75 | 5.291 | 2.753 | 1.92x |
| 64×64 | 1.00 | 5.302 | 0.519 | 10.21x |
| 256×256 | 0.00 | 86.496 | 3.936 | 21.98x |
| 256×256 | 0.25 | 136.378 | 41.721 | 3.27x |
| 256×256 | 0.50 | 87.918 | 39.615 | 2.22x |
| 256×256 | 0.75 | 88.016 | 38.973 | 2.26x |
| 256×256 | 1.00 | 84.560 | 7.825 | 10.81x |
| 1024×1024 | 0.00 | 1383.690 | 123.644 | 11.19x |
| 1024×1024 | 0.25 | 1448.977 | 640.887 | 2.26x |
| 1024×1024 | 0.50 | 1440.852 | 626.956 | 2.30x |
| 1024×1024 | 0.75 | 1448.306 | 626.461 | 2.31x |
| 1024×1024 | 1.00 | 1377.598 | 187.011 | 7.37x |

A single host benchmark under concurrent load; absolute timings vary.
Actual wallpaper cache is memoized, typical gradient bitmaps may be 60×80,
and large ratios at black/identity are special cases. Doesn't imply
app-wide FPS, Android device/battery savings or actual display parity
without physical-device A/B checks.

## Reproduce

```sh
# Candidate loop fixture needs AVX2 x86 or AArch64. Owner fixture also
# verifies fallback modes. Set CXX to host-target NDK clang wrapper as needed.
python Tools/rust-migration/check_rgba_multiply_candidate.py
python Tools/rust-migration/check_rgba_multiply_owner_r8.py
taskset -c <allowed-cpu> python Tools/rust-migration/check_rgba_multiply_owner_r8.py --bench
python Tools/rust-migration/check_rgba_multiply_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Root integration: Rust module `image_multiply`, optional symbol
`yumi_core_rgba_multiply_v1`, manifest/probes and CMake QA
`YUMI_CORE_IMAGE_MULTIPLY_EXPERIMENT=1`. Default remains exact C++.
