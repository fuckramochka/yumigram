# R3 bounded image inversion scan (experimental)

## Why this candidate

`ImageLoader.java` calls `Utilities.needInvert` at two image-load sites
(lines 1450 and 1620 at R1) to classify dark/transparent images. The second
site downsamples images above 150×150 to 100×100 first. The native owner
locks a contiguous pixel buffer and scans at most 22,500 RGBA-like pixels.
It previously performed three float multiplications, per-pixel brightness
and saturation calculations, and a float division for saturation. This
bounded, synchronous, allocation-free operation is a useful narrow Rust
candidate. It does not alter Bitmap use, the cache, any drawing or image
codec, nor the Java/JNI API or final inversion rule.

The candidate Rust function accepts a borrowed contiguous byte range plus
caller-owned stats and bounds a fast-math uncertainty; the existing C++
owner acquires/releases AndroidBitmap and decides whether to invert.
One call per eligible bitmap (at least 64 pixels), no per-pixel FFI or
copy. Invalid pointers/ranges, missing symbols, ABI mismatch, rejection or
impossible stats, and uncertain final threshold fall back to the original
C++ scan. The previous width/height/stride check now uses uint64 arithmetic
to avoid metadata-product wrap; a successful lock with null pixels is
balanced with unlock. No changes to valid-input legacy scan semantics.

## Important precision finding

Simply replacing saturation `(max-min)/max < 0.1f` with
`10*(max-min)<max` **failed** the actual NDK Clang 18 host oracle even
though GCC tests passed. Production `-ffast-math` vectorization emits
approximate reciprocal instructions (e.g. x86 rcpps plus refinement) and
can round exactly-equal saturation toward either side of its strict
threshold. This was detected before integration.

Instead:
- Scale extrema by alpha using an exact integer division by 255.
  `(x+1+(x>>8))>>8` is exact for **all 65,026 possible products**
  0..65,025. It lets the compiler emit SIMD u16 operations.
- Return both definite matching and threshold-equal ambiguous counts, plus
  nontransparent total and alpha flag. A candidate match count is an
  interval [matching, matching+ambiguous], never a claimed exact
  compiler-independent float rounding at equality.
- C++ accepts the interval only when both bounds imply the same final
  decision strictly more than one pixel away from the 85% ratio boundary.
  It retains the original final float expression. Near/crossing threshold,
  it reuses the exact legacy scan. Completely opaque and fully transparent
  blocks produce exact flags/counts with no second scan.
- A single candidate denominator is always bounded <=22,500. The
  owner validates the reported stats before multiplication and comparison.
  New kernel state is immutable after return and does not hold resources.

## Correctness receipt

Pinned Rust 1.99.1 unit test: 3/3 (including all product values and
nonmutating FFI rejection). Actual exact R1 `needInvert` C++ oracle and
actual current production C++ extraction, compiled with the same native
fast-math, loop-unroll, alias and errno flags. Synthetic AndroidBitmap
lock boundary on Linux only. For each alpha/raw-min/raw-max combination
(8,421,376 cases), compare scalar and 16-pixel vectorized batches
with channel permutations: C's match count must lie within Rust's
uncertainty interval and alpha/total must be identical. Compare final
inversion and lock/unlock counts for 400 random sized images, 5 max-size
threshold edges, all nearest 85% counts for totals 1..128, three explicit
uncertainty-straddling large images, tiny, malformed metadata including
overflow cases, successful null lock, unavailable metadata/lock, and
invalid pointer/overlapping range rejection.

Actual NDK r27c clang 18.0.3 run (host `--target=x86_64-linux-gnu`):
- legacy 923 checks
- weak missing 923 checks
- ABI2 mismatch 1,837 checks
- rejected bridge 923 checks
- malformed bridge result 923 checks
- ABI1 native 16,844,589 checks

All passed. The native run proves the interval and the exact final
decision, not a false claim that ambiguous raw counts are identical.
The rejected/malformed modes are explicit test stubs (actual Rust
in ABI1/mismatch). The one-pixel wrapper does not probe ABI. Null and
malformed inputs fail closed; no out-of-bounds fixture is dereferenced.

Real NDK r27c / API21 Android compile/link of exact current C++ owner using
real JNI and AndroidBitmap headers plus independent Rust static archive:
4 ABIs × missing, ABI1, ABI2 = **12 successful real Android ELF links**.
All exact JNI and strong/weak optional symbols verified; all 36 LOAD
segments checked >=16 KiB alignment. Weak missing symbols remain
unresolved normally; ABI1/ABI2 exports are concrete. This is not a full
native aggregate, APK or Android runtime/device test. Rust standalone code
compiled against all four Android targets; AArch64 assembly contains
vector umin/umax, u16 products and shifts. That is compile evidence, not
ARM throughput measurement.

## Paired host scan benchmark, inclusive optional C ABI overhead

Actual old and current C++ owners are called as separate compiled functions
with identical buffers, each retaining fixture lock/unlock. NDK r27c clang
18.0.3 host target, seven alternating warm batches, 1,000 repeats per
10,000/22,500-pixel batch, CPU affinity 7. Median per invocation (µs).
Patterns use arbitrary synthetic bytes, not user media. Both systems share
the same tiny-size fallback.

| Pixels | Pattern | Exact R1 C++ | Candidate | Ratio |
|---:|---|---:|---:|---:|
| 10000 | opaque/random RGB | 33.667 | 19.814 | 1.70x |
| 10000 | fully transparent | 26.680 | 15.518 | 1.72x |
| 10000 | mostly opaque, some zero alpha | 28.202 | 16.065 | 1.76x |
| 10000 | dark varying RGBA | 40.853 | 25.815 | 1.58x |
| 10000 | arbitrary RGBA | 39.351 | 22.518 | 1.75x |
| 22500 | opaque/random RGB | 61.328 | 36.349 | 1.69x |
| 22500 | fully transparent | 81.729 | 55.128 | 1.48x |
| 22500 | mostly opaque, some zero alpha | 74.721 | 41.411 | 1.80x |
| 22500 | dark varying RGBA | 67.410 | 47.396 | 1.42x |
| 22500 | arbitrary RGBA | 82.192 | 36.548 | 2.25x |

One synthetic host run; timing varies under concurrent agents. 256 px
patterns were 1.65–1.91×; one-pixel calls remain C++ (sub-20 ns), not a Rust
comparison and no claim of tiny-call improvement. The actual Android
bitmap locking, image decoding, worker scheduling, scrolling and battery
effect, uncertain-threshold fallback frequency, and ARM performance
remain unmeasured. No production-default activation based on host-only
timing.

## Reproduce

```sh
python Tools/rust-migration/check_image_invert_r3.py
# CXX may point to a wrapper around NDK clang++ --target=x86_64-linux-gnu
taskset -c <allowed-cpu> python Tools/rust-migration/check_image_invert_r3.py --bench
python Tools/rust-migration/check_image_invert_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Enable only in the opt-in build that defines
`YUMI_CORE_IMAGE_INVERT_EXPERIMENT=1` and links the new `yumi_core`
symbol. A compatible old archive and ordinary builds preserve the original
C++ algorithm; new owner checks are safe for invalid metadata. Android
real-world screenshot and dark/transparent asset regression, A/B image-load
timing on physical devices, plus full signed APK identity are required
before any default rollout.
