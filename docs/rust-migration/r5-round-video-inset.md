# R5: round-video morph/resize inward-offset geometry

## Production scope

`RoundVideoRenderer.InsetContour.update` builds the progress-track and shadow
inward silhouettes (512 samples) when geometry, shape or inset changes. The
existing `valid` and exact shape/geometry cache is untouched: a stable video
does not rebuild these on every frame. During morphing/resizing the existing
algorithm searches 128 segments for each ray and can make four additional
128-segment distance-to-edge passes. This is a materially larger CPU kernel
than the small artwork and orbit geometry candidates.

QA builds create a `RoundVideoInsetKernel` per InsetContour owner. Java
computes the original normals, offsets and ray radii via the exact original
Math.hypot operations to preserve rounding. Rust consumes these bounded
float arrays, precomputes reusable per-segment starts/differences/squared
lengths and intersection numerator, avoids modulo and impossible second
divisions, and performs the same ordered 128-segment scans and gap iterations.
No approximation, geometry/shape changes, reduction of sample count, media
decoder data, Android view, Path, Bitmap, account, or callbacks cross the
boundary. Result publication requires a successful finite native output.
No JNI heap allocation or array pins: bounded C scratch (~18 KiB) and Rust
segment scratch (~20 KiB) are local to the invocation, with one small reusable
1536-float Java ray buffer per QA owner. The two owners do not share buffers.

The unchanged original Java `offsetInwards` and `distanceToEdge` methods
remain the default path and fallback. QA shape/missing/ABI/invalid native
failure falls back to exact Java; native capability failure is retired per
owner to prevent repetitive JNI and preprocessing attempts during a morph.
The existing no-inset/undersized branch, Path building, state and shape cache,
shadow/progress colors, rendering, and interaction remain unchanged.

## Actual evidence

`Tools/rust-migration/r5-round-inset/run.sh` uses the exact Java source
extracted from immutable `f04ace45b68add2621f5ff475fdb7a090ba56f4c`, original
actual RoundVideoShapes generation, and actual production Java/kernel/FFI/JNI
files. It asserts original Java method bodies and first-loop prep are
unchanged. Results:

- 2,098,176 raw-bit output/scratch/failure comparisons across 1024 cases:
  real circle, heart, hexagon, squircle, mixed morph weights, synthetic
  radial deformations and degenerate center/duplicate segments, varied
  centers, sizes and insets. Invalid JNI length, NaN and oversized input
  verify output is not published.
- 774,144 exact extracted InsetContour geometry/path coordinates **each**
  with linked JNI and without JNI, using synthetic Android Path operations.
  Verified shadow/track independent ownership, ordinary-vs-QA gate and
  unchanged early cache hit (no redundant rebuild).
- 3,072 fallback/no-retry/no-modification checks **each** no-JNI,
  ABI-v1 missing capability and incompatible ABI with aborting trap.
- Two Rust pure/FFI unit tests, including null/misalignment and malformed
  ray rejection.
- `check-android-link.sh` uses real NDK r27c/API21 on arm64-v8a,
  armeabi-v7a, x86 and x86_64: four isolated native ELF links, all 16 LOAD
  segments 16 KiB aligned and expected JNI export.

Actual full bridge timing of latest optimized production candidate: three
fresh OpenJDK 21 JVMs; 128 mixed actual morph/shape frames, fixed-seed
randomized backend order, 800 warmups and 301 paired samples. Both backends
use the same edge/ray owner fixtures, and timing includes Java preprocessing,
JNI copies, Rust scan and validation (does not include original shared
RoundVideoShapes.contour or Android Path/GPU work).

| Measurement | Exact Java | Rust + Java preparation + JNI |
|---|---:|---:|
| Per-run median | 0.9497–0.9819 ms | 0.3758–0.3836 ms |
| Per-run p95 | 1.5661–1.6212 ms | 0.5787–0.6528 ms |
| Per-run p99 | 1.6416–1.6449 ms | 0.6336–0.7646 ms |

~2.5× speedup for this qualified host geometry kernel, about 0.57–0.60 ms
saved per contour rebuild. A frame that needs both shadow and track rebuilds
could save more than 1 ms of the measured host geometry work; not a guaranteed
phone frame-time saving or any proof that the existing decoder/round-video
playback freezes are fixed. QA-only pending physical-device renderer testing.

## Shared integration

- `pub mod round_inset;` in yumi-core/src/lib.rs
- `mod yumi_round_inset_bridge;` in rust-bundle/src/lib.rs
- `yumi-core/bridge/round_inset_jni.c` in CMake with Yumi bridge sources
- `round_inset_project_v1` in complete-new-bundle required exports.

Export is `yumi_core_round_inset_project_v1` matched by existing prelink
wildcard; JNI `Java_org_telegram_utils_roundvideo_RoundVideoInsetKernel_nativeProject`
matched by Java_* linker script. No shared header change required, existing
ABI version and optional weak symbol keep old prebuilts link-compatible.
