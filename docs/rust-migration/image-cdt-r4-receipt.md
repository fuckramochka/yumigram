# R4 photo enhancement CDT histogram (experimental)

## Actual source path and contract

`FilterShaders.java` calls `Utilities.calcCDT` after GL reads the
HSV texture into its direct byte buffer, before uploading the 256×16
RGBA enhancement texture. The expensive old C++ loop visits every pixel,
computes a floating tile coordinate and increments one of 4×4×256
histogram bins. R4 uses one bounded call to Rust for just this stage.
The GL renderer, direct-buffer ownership, clip limit computation,
histogram clipping/redistribution, float CDF normalization, output layout
and JNI signature remain with the existing C++ owner.

The owner computes the three interior boundaries of each axis by binary
search over **the same float multiply and truncation** as the original
loop. Integer quarter division is not substituted: floating rounding can
differ at exact quarter boundaries. Rust receives the ten cut indices,
validates both partitions, and walks contiguous pixel runs tile by tile.
Each tile's 256 u32 counters remain hot; channel byte 2 is unchanged.
No heap allocation, pixel copy, Java reference, OpenGL handle or retained
pointer crosses the C ABI. The output is the original caller-owned 4096
u32 histogram region. Only after all Rust argument and nonoverlap checks
does the kernel clear/write this region; errors leave it untouched.
C++ falls back to the entire exact original histogram scan on absent
symbol, ABI mismatch, tiny/oversized candidate workload, or worker
rejection, before using the original clipping and CDF code.

Actual JNI owner now guards malformed inputs before touching memory:
nonpositive or sub-tile dimensions, wrapped/unrepresentable byte lengths,
null/non-direct/short buffers, misaligned u32 scratch, overlapping
direct ranges, and float tile coordinate out of bounds. The original
algorithm has no well-defined tile area for dimensions below four. These
checks do not replace valid large-image rendering: one >16M-pixel input
is explicitly tested to take the unchanged legacy path. The Rust path is
bounded to 1,024..16,777,216 pixels; normal build remains C++.

## Verification

- Rust isolated unit tests: 2/2, exact tile/channel counts and nonmutation
  after invalid lengths, malformed dimensions, reversed cuts and overlaps.
- Both GCC and **actual NDK r27c clang 18.0.3 host target**:
  real host JVM with JNI `-Xcheck:jni`, actual Java
  `ByteBuffer.allocateDirect` instances, and exact original/current
  extracted production JNI owners. Compare all 16 KiB of texture output
  and all 32,896 bytes of scratch including the final clipped histogram
  and CDFs, plus unchanged trailing sentinels. In native mode also
  compare raw, pre-clipping 4096 counter slots against exact original
  float-coordinate loop; no masked discrepancies due to later clipping.
  Compare input-buffer hashes for nonmutation.
- For each compiler/mode, exhaustive boundary search for every axis
  extent 4..8192 and every coordinate: **33,558,522** checks.
- 420 deterministic randomized dimensions/pixel distributions; 12 major
  sizes up through 4096×4096 and 5 different input patterns; one valid
  bigger-than-Rust-bound 4097×4096 fixture; explicit absent/null/heap,
  short and misaligned, overlapping, impossible-dimension buffer checks.
  Four actual JVM threads concurrently execute 15 distinct owner calls
  per thread on independently owned direct buffers.
- Per compiler: default 556 complete checks, missing 556, ABI2 556,
  bridge-reject 556, ABI1 native 1,097 complete output/scratch or raw
  histogram checks. All passed. ABI probes prove expected gate usage;
  tiny and above-bound cases are proved not to probe ABI.
- NDK API21 actual Android JNI cross-compile/link, all four ABIs with
  weak missing, ABI1 present, ABI2 mismatch: **12 isolated ELF links
  passed**, 44 LOAD segments >=16KiB aligned, expected concrete/weak
  exports confirmed. These are isolated real NDK links, not a full APK,
  hardware GL output comparison or physical phone performance result.

## Paired real host JVM JNI benchmark

Actual old and current complete JNI CDT entrypoints, same initialized direct
input and output buffers, C++ clipping/CDF identical. Includes the
candidate owner capacity/alignment/alias checks, tile search and single C
ABI call; excludes GL read/upload, image codec and screen rendering.
NDK clang 18.0.3 host target, pinned CPU 5, seven alternating warm rounds,
median ms/invocation. Three synthetic distributions: random bytes (R),
constant value channel zero (C), gradient-like deterministic value (G).
No downloaded/user media.

| Size | Distribution | R1 C++ (ms) | R4 (ms) | R1/R4 |
|---|---|---:|---:|---:|
| 256×256 | R | 0.0935 | 0.0464 | 2.02x |
| 256×256 | C | 0.1193 | 0.0458 | 2.60x |
| 256×256 | G | 0.0911 | 0.0440 | 2.07x |
| 640×480 | R | 0.7006 | 0.2285 | 3.07x |
| 640×480 | C | 0.4690 | 0.1706 | 2.75x |
| 640×480 | G | 0.3910 | 0.1567 | 2.50x |
| 1920×1080 | R | 2.6193 | 1.1321 | 2.31x |
| 1920×1080 | C | 2.6480 | 1.1928 | 2.22x |
| 1920×1080 | G | 2.5361 | 0.8858 | 2.86x |
| 1080×1920 | R | 2.7377 | 1.0284 | 2.66x |
| 1080×1920 | C | 2.6170 | 1.0309 | 2.54x |
| 1080×1920 | G | 4.4495 | 1.3530 | 3.29x |
| 3840×2160 | R | 10.7959 | 6.0513 | 1.78x |
| 3840×2160 | C | 15.7348 | 6.3814 | 2.47x |
| 3840×2160 | G | 18.1771 | 9.0267 | 2.01x |

A single synthetic host timing run; other concurrent activity can affect
absolute results. 100×100 1.14–1.52×. 16×16 stays legacy C++ and incurs
~2–3 µs owner validation overhead compared with R1; this is not a Rust
throughput comparison. No claim of app-wide or battery speedup, ARM
timing, or real photo/video editor UI benefit follows without physical
Android profiling and visual parity.

## Reproduce

```sh
python Tools/rust-migration/check_image_cdt_r4.py
# Set CXX to a wrapper around NDK clang++ --target=x86_64-linux-gnu
# if desired; with a JRE + separate JDK headers, provide --jni-headers.
taskset -c <allowed-cpu> python Tools/rust-migration/check_image_cdt_r4.py --bench
python Tools/rust-migration/check_image_cdt_android_link.py --ndk "$ANDROID_NDK_HOME"
```

Opt-in owner define `YUMI_CORE_IMAGE_CDT_EXPERIMENT=1`; matching ABI1
optional symbol `yumi_core_cdt_histogram_v1`. Add module `image_cdt`
to yumi-core aggregate and manifest/non-JNI capability probes as for R3.
Maintain default legacy selection until full signed APK and actual Android
photo/video editor screenshot + latency/memory A/B report.
