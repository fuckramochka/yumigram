# R4: bit-exact cached Yumior contour and QA render batch

## Exact production owner

The optimization branch's `YumiorDepthOrbitView.Stage` draws 49 point pairs
per membrane path (48 segments and closing pair); the chosen item also draws a
second contour with an extra scale of .09. `YumiorOrbitPhysics.contour` already
uses a fixed harmonic basis, but repeated the same wobble calculation for every
bubble and outline. This candidate caches only the common, pre-dent 48 radii
by the exact float bits of animation time and the reduced-motion flag. The
original expression and order of floating operations are unchanged; the
cached Java contour remains authoritative for all hit testing and for ordinary
rendering. Cache lives with the model, one 48-float array, no per-frame allocation.

The optional native path batches the visible-model body contours and exactly
the renderer-selected outline once per draw. It only allocates reusable Java
buffers in a QA build and for seven or more bubbles. Smaller lists, non-QA
builds, malformed/unsupported requests and missing/incompatible native libraries
continue through the Java contour. A failed native capability is retired for
that model, so an old prebuilt does not make a failed JNI call every frame.
Every draw clears the batch-ready flag in a finally block, never uses a prior
frame; outline identity is the view's selected index, not implicitly the
physics model's selected index. The renderer still builds exactly the same
Android Path operations in the same painter order. The state solver, springs,
drag/fling, hit testing, gestures, accessibility labels, settings mutations,
lifecycle gates and Canvas drawing are untouched.

Java computes all trig/hypot/scalar preparation exactly as the old contour.
Rust receives finite f32 basis/base values and 11 prepared scalars per
contour; no Android object, model handle, label, account or mutable callback.
The kernel runs only the exact arithmetic loop. JNI checks ABI v1 and the
optional export; finite/shape/divisor validation precedes computation,
result finiteness is checked before publishing, and malformed outputs stay in
the local native scratch. A bounded stack scratch of ~29 KiB is used instead
of native heap allocations or Java array pins in the frame path.

## Verification

`Tools/rust-migration/r3-orbit-contour/run.sh`: exact old source extracted and
renamed from immutable `f04ace45b68add2621f5ff475fdb7a090ba56f4c` (not a
handwritten oracle), actual current class and actual production Rust/JNI:

- 24,849,286 raw-bit contour, pose, hit and guard assertions. Seven model sizes
  1/3/4/7/12/24/64; 700 randomized frames per size including drag, release,
  spin, reduced mode, resize and invalid/capped elapsed. Native selected
  outline identity intentionally differs from physics selection.
- Existing engine tests 58,294 physics and 2,410,275 engine assertions passed.
- 658,560 actual extracted Stage Path coordinate checks **each** with linked
  JNI and without JNI, using synthetic Path operations and renderer-selected
  index; tests QA/tiny-count gate, selected outline, custom extra fallback,
  frame retirement and no stale path.
- 1,558 fallback/Java parity checks **each** no-JNI, ABI-v1 missing capability
  and incompatible ABI with an aborting native trap, including no repeated
  parameter packing after retirement. Two Rust pure/FFI guard tests.
- Actual NDK r27c/API21 cross-links: four target ELFs; 16 LOAD segments all
  16 KiB aligned, expected JNI export, no undefined linkage. Isolated proof,
  not full libtmessages/APK or physical Android execution.

## Paired host timing

OpenJDK 21, three fresh JVMs, 2,400 warmups/1,001 measured frames per
model size. Three independent models receive identical deterministic motion;
fixed-seed randomized order. The timed operation is the complete contour
calculation for every body plus selected outline, including Java cache refill,
parameter packing, JNI copying and native result validation, excluding the
Android Canvas/Path drawing and common motion update.

Latest exact production wrapper timing (per-run median range, microseconds):

| Model size | Original Java | Cached Java | Rust batch + JNI |
|---|---:|---:|---:|
| 7 | 6.221–6.882 | 5.009–5.330 | 2.194–3.287 |
| 12 | 11.021–11.281 | 8.426–8.626 | 4.568–4.959 |

Java cache saves about 20–24% of this contour calculation with exact bit
parity, including ordinary builds. Rust batch saves roughly 53–65% of the
original isolated contour calculation when its QA flag is enabled. Savings
are only ~3–7 µs/frame at these model sizes; not evidence of a device FPS,
startup, battery or total frame-time improvement. Android real hardware
and GPU/render-thread acceptance remains unverified; keep native path QA-only.

## Shared integration ownership

Integrator adds:
- `pub mod yumior_contour;` in yumi-core/src/lib.rs
- `mod yumi_yumior_bridge;` in rust-bundle/src/lib.rs
- `yumi-core/bridge/yumior_contour_jni.c` beside existing JNI sources in CMake
- `yumior_contour_batch_v1` to required symbol checks for new bundles.

Native export is `yumi_core_yumior_contour_batch_v1` (already matched by
prelink wildcard `yumi_core_*`), Java JNI export
`Java_org_telegram_ui_Components_yumior_YumiorOrbitPhysics_batchNative`
(already matched by Java_* version-script rule). C weak capability means
old prebuilts still link and load.
