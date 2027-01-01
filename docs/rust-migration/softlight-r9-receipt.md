# R9 exact partial-alpha soft-light tint map (experimental)

## Real local visual source and scope

`WallpaperMemos.SoftLight.get` invokes `Utilities.applySoftLight` when
gradient bitmap generation or tint changes. The companion SoftLightSolid
uses a one-pixel bitmap; it retains C++ throughout. The legacy C++ has
separate transparent, fully opaque, and partially transparent paths.
The partial path performs three dependent table accesses for **each**
RGB channel: the original float-generated soft-light lookup row and two
integer lerp lookup rows. R9 leaves the actual float LUT generation,
`std::call_once` lifetime, and all cached values with C++, and precomposes
three exact channel rows once in Rust from the five existing, immutable
256-byte rows. Each subsequent pixel performs just one lookup per channel,
packed into RGBA with alpha255.

This is only the **partially transparent** (colorA 1..254) path for
1024..16,777,216 pixel buffers. Transparent retains exact original
copy (including input alpha); opaque retains exact existing C LUT path.
Tiny and oversized inputs, missing bridge, mismatched ABI and rejection
fall back to original C++. No theoretical reinterpretation of SoftLight's
formula, alpha rounding or float math. No shader/renderer, Bitmap lifetime,
cache policy, generation identity, Java/JNI API, or other visual behavior
changed.

Rust builds three caller-independent u32 lookup rows on stack
(~3 KiB); no heap allocation or per-pixel FFI. Each composed value is
the sum of the existing two byte lerp table results. Reject impossible
sum >255 before destination writes. Output uses original RGBA byte order,
force alpha255 exactly as C++ partial path, and leaves row padding alone.
Bounds, strides, spans and disjoint address ranges checked before
borrowing. Original C++ owner now additionally checks null, widened
geometry/stride arithmetic, actual range alias, and balances successful
null lock as in other bounded image kernels.

We tested an explicit x86 AVX2 gather implementation of the composed rows,
but measured about 1.5–1.7× baseline instead of about 2.1–2.9× for the
simple scalar row map. Gather was **discarded**. Retained Rust uses no
hardware-feature requirement and supports all Android ABIs.

## Exactness and linkage

- Two standalone Rust tests: exact composition/strides and impossible
  LUT sum rejected without output mutation, passed.
- Exact original C++ float LUT generation and partial scan vs actual
  Rust FFI: 65,524 cases and 100,468,660 output bytes including guard
  padding, all 254 partial alpha values × 256 tint channels × every
  backdrop component and random mixed RGB/padding.
- Both GCC and actual NDK r27c clang18 host target: exact production
  R1/current complete JNI owners compiled with production fast-math,
  loop-unroll, alias/errno flags. Each mode (default, absent optional
  symbol, ABI2, explicit reject, actual ABI1): **65,546 exact owner/tint
  cases, 436,255,924 output bytes incl guards**, identical source
  buffers, full padded output, exact lock/unlock counts. Exhaustive
  partial alpha × channel row × backdrop bytes at 1024-pixel eligible
  minimum, 500 random mixed RGB/color/geometry/stride cases,
  opaque/transparent input (including nonopaque source alpha for exact
  transparent copy), tiny partial and valid above-bound 4097×4096
  legacy fallback, full 4096² candidate, invalid metadata/format,
  lock/null/overlap.
- ABI1 native and explicit reject each record 65,487 Rust-call attempts;
  default/missing/mismatch record 0. Tiny, above-bound, opaque and
  transparent paths skip the optional ABI probe entirely. Test wrapper
  records calls then forwards to identical Rust code with only the
  exported symbol renamed in a temporary archive; actual NDK
  link probes use production symbol unchanged.
- Real NDK API21 owner + isolated Rust archive cross-link on four Android
  ABIs × absent/ABI1/ABI2: **12 successful ELF objects**, 48 LOAD
  segments align ≥16 KiB, exact JNI, optional strong/weak symbols checked.
  No actual Android APK execution, wallpaper pixels or frame timing
  inferred from isolated cross-links.

## Measured host complete owner + composition + optional FFI timing

NDK clang18.0.3 host target, CPU affinity3, seven warmed alternating
rounds, median µs/invocation. Same original and candidate owner calls,
synthetic AndroidBitmap locking, actual existing C++ LUTs initialized
before timing. Includes precomposition and C ABI validation; excludes
GPU shader/render, Android screen and actual bitmap lifecycle. All bytes
equal on each tested pair.

| Size | Tint alpha | R1 C++ | R9 | Ratio |
|---|---:|---:|---:|---:|
| 60×80 | 1 | 11.387 | 5.342 | 2.13x |
| 60×80 | 127 | 11.107 | 5.128 | 2.17x |
| 60×80 | 254 | 10.673 | 4.991 | 2.14x |
| 256×256 | 1 | 156.455 | 99.382 | 1.57x |
| 256×256 | 127 | 152.028 | 66.220 | 2.30x |
| 256×256 | 254 | 154.562 | 67.701 | 2.28x |
| 1024×1024 | 1 | 3103.879 | 1272.906 | 2.44x |
| 1024×1024 | 127 | 2471.146 | 1083.439 | 2.28x |
| 1024×1024 | 254 | 2542.231 | 1121.494 | 2.27x |

Single synthetic host run with other concurrent activity. Typical 60×80
gradient changes save about 6µs in this fixture; larger operations have
greater absolute gains. Opaque/transparent deliberately unchanged and
not claimed as Rust improvements. Android visual parity, real bitmap
lock/renderer timing, battery, cache invalidation frequency and physical
device A/B results still need testing before default activation.

## Reproduce

```sh
python Tools/rust-migration/check_softlight_candidate.py
python Tools/rust-migration/check_softlight_owner_r9.py
# CXX may point to a wrapper around NDK clang++ --target=x86_64-linux-gnu.
taskset -c <allowed-cpu> python Tools/rust-migration/check_softlight_owner_r9.py --bench
python Tools/rust-migration/check_softlight_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Root integration: Rust module `image_softlight`, optional symbol
`yumi_core_softlight_partial_v1`, aggregate/ABI/probe and CMake QA define
`YUMI_CORE_IMAGE_SOFTLIGHT_EXPERIMENT=1`. Ordinary build retains legacy
C++ path. No change to unrelated gradient rendering.
