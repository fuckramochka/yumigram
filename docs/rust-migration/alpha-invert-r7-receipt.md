# R7 exact alpha-inverted wallpaper mask conversion (experimental)

## Actual user-facing path

`WallpaperMemos.InvertedMask.get` creates an ALPHA_8 destination when
the mask changes and invokes `Utilities.applyAlphaInvert(mask,result,255)`.
It is the black inverted-alpha mask drawn over a darkened wallpaper
gradient. This operation is memoized, so the improvement applies to
mask changes, not every unchanged frame. It performs local pixel math;
no texture layout, mask appearance, source-generation identity,
drawable state, Java/JNI signature or AndroidBitmap ownership changes.

The legacy C++ builds a 256-entry lookup table and then performs scalar
lookup/write in each of four ALPHA_8/RGBA_8888 input/output combinations.
For intensities 0..255, each output alpha is exactly
`255 - floor(inputAlpha * intensity / 255)`; RGBA output writes black
RGB. The candidate uses one bounded FFI call, exact u16 integer division
by 255, and specialized vector paths:
- AArch64 Neon load/deinterleave, widen multiply and shift, narrow and
  interleaved store when RGBA output.
- x86/x86_64 runtime AVX2 (not baseline/mandatory hardware requirement),
  lane-correct RGBA extraction, widen multiply, exact shift, pack and
  RGBA expansion.
- At intensity255 (actual current caller), exact byte complement; intensity0
  constant 255. Scalar tails handle nonmultiples of SIMD vector width.
- Unsupported CPU targets (including legacy ARMv7 and x86 with no AVX2)
  return -1 without writing any destination bytes, so the exact C++
  implementation remains the fallback.

No heap allocation, LUT copy, retained pointer, Java reference or per-pixel
FFI. Both row strides, active width, and destination padding preserved.
Candidate is bounded to 256..16,777,216 pixels at the owner, valid
intensity0..255, and matching ABI1. Outside these limits, including
negative intensity and int32 extremes, original C++ LUT semantics remain.
The owner guards malformed bitmap metadata/null pointer/alias and widened
row/span arithmetic, checks original RGBA u32 output alignment, and
balances all successful lock paths even null-return locks. Existing valid
formats and output alpha values are unchanged.

## Correctness and ABI evidence

- Three isolated Rust unit tests, including all 65,536 alpha/intensity
  products, vector widths/tails in all four layouts, invalid intensity
  no mutation. Passed.
- Exact R1 LUT functions vs actual Rust FFI: 2,808 cases with all 256
  alpha values × all 256 intensities × all four layouts (also padded
  rows), nonmultiple sizes, random geometry, and invalid ranges.
- Actual complete R1/current C++ JNI owner functions, production C++
  fast-math/loop-unroll/alias/errno flags; synthetic host AndroidBitmap
  metadata/lock boundary. Both GCC and actual NDK r27c Clang18 host
  qualify all 5 modes (default, weak missing, ABI2, explicit rejected
  bridge, ABI1 real Rust), each **2,842 exact owner/mask cases**,
  **94,841,924 output bytes including row/sentinel guards**. Source buffers
  unchanged. All valid intensities and layouts, out-of-range signed
  intensity fallback, tiny/above-limit ABI bypass, full maximum16M
  supported mask and valid larger-than-Rust-bound legacy fallback,
  malformed format/stride/dimension/null/lock/alias cases and balanced
  ownership. No claim of app decoder or Android device execution.
- Actual NDK API21 target ABI compile/link of exact owner and candidate
  isolated Rust archives: 4 ABIs × weak missing/ABI1/ABI2 =12 successful
  Android ELF links, 42 LOAD segments ≥16 KiB alignment. Exact concrete
  and weak symbols verified. ARMv7 includes fallback-only entry; ABI
  present does not require unsupported SIMD hardware. AArch64 target
  compilation produces vector bitwise complement, u16 multiply/shift,
  deinterleaving/interleaved stores.

## Measured host complete owner + optional FFI

NDK Clang18.0.3 host compiler, virtualized AVX2-capable CPU, affinity3,
seven alternating warmed batches, median µs per invocation.
Synthetic mask buffers with real original/current C++ owner function
calls; synthetic locks and metadata, no Android renderer or actual
wallpaper compositing. All byte equality checked.

Actual caller's intensity255:

| Size | Format conversion | R1 C++ | R7 | R1/R7 |
|---|---|---:|---:|---:|
| 64×64 | A8→A8 | 2.110 | 0.059 | 35.95x |
| 64×64 | A8→RGBA | 2.326 | 0.337 | 6.91x |
| 64×64 | RGBA→A8 | 1.960 | 0.207 | 9.45x |
| 64×64 | RGBA→RGBA | 1.875 | 0.564 | 3.33x |
| 256×256 | A8→A8 | 27.194 | 1.523 | 17.86x |
| 256×256 | A8→RGBA | 24.866 | 4.647 | 5.35x |
| 256×256 | RGBA→A8 | 26.229 | 3.456 | 7.59x |
| 256×256 | RGBA→RGBA | 27.649 | 9.175 | 3.01x |
| 1024×1024 | A8→A8 | 621.525 | 53.855 | 11.54x |
| 1024×1024 | A8→RGBA | 371.642 | 112.002 | 3.32x |
| 1024×1024 | RGBA→A8 | 412.787 | 111.712 | 3.70x |
| 1024×1024 | RGBA→RGBA | 676.577 | 194.000 | 3.49x |

General intensity128 host speedup across layouts/sizes 1.43–8.56×;
the fixed-intensity complement avoids the LUT and division. The very
large ratios at small masks represent saving a few microseconds, not
app-wide speedup or a claim that animation FPS multiplies. 1024² A8→A8
saves roughly 0.57 ms in this one host run; mask generation, compositing,
lock overhead, device memory bandwidth, and change frequency must
still be measured on Android. No physical phone A/B or battery
measurements and no default Rust enablement.

## Reproduce

```sh
# Loop-only candidate needs eligible host SIMD. Owner test also verifies
# all explicit fallback modes; CXX can be NDK host-target wrapper.
python Tools/rust-migration/check_alpha_invert_candidate.py
python Tools/rust-migration/check_alpha_invert_owner_r7.py
taskset -c <allowed-cpu> python Tools/rust-migration/check_alpha_invert_owner_r7.py --bench
python Tools/rust-migration/check_alpha_invert_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Root integration: module `image_alpha_invert`, optional symbol
`yumi_core_alpha_invert_v1`, aggregate/ABI manifest/probes and QA
CMake define `YUMI_CORE_IMAGE_ALPHA_INVERT_EXPERIMENT=1`. Ordinary
build and unsupported CPU preserve exact legacy C++.
