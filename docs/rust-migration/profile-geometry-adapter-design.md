# E06 — optional profile geometry adapter design

**Status:** design only; not ready to wire. No JNI, Gradle, CMake, or production source changes were made.

## Current evidence

- E04 has no physical-device trace proving orbit/profile geometry is a bottleneck. It identifies `ProfileGiftOrbit.step()` and `ProfileGiftsView` as measurement targets, not a justified migration yet.
- E05 currently has an isolated `yumi-core` geometry candidate: three ring constants, gift-to-ring assignment, and `ring_point` projection. Its two Rust tests exercise ring assignment and finite/cardinal projections.
- The E05 candidate does **not** implement `formation`, `strike`, `push`, spring stepping, gift insertion/removal, gesture state, collision response, or the complete output state. It has no executed Java oracle or differential trajectory harness. It is therefore insufficient for the backlog E06 requirement of source-equivalent motion and does not support an adapter call yet.
- A06 FFI ADR requires a versioned, bounded, fixed-width batch interface, synchronous input lifetime, explicit status, no per-gift JNI calls, and legacy fallback on ordinary failure. There is no approved `yumi-ffi` symbol or Android facade in this tree.

## Candidate boundary after E05 is complete

Keep `ProfileGiftsView`, `ProfileGiftOrbit` as the default oracle/backend, `Gift` instances, Android `MotionEvent`, accessibility, lifecycle, rendering, and callbacks in Java. The only possible Rust payload is a pure batch projection from an immutable snapshot of stable gift IDs plus numeric ring geometry and angles to packed point outputs `(id, x, y, z, ring_index)`. Do not pass `View`, `Gift`, Java object pointers, strings, or callbacks through JNI. Java retains all ownership and applies outputs only when the snapshot generation still matches.

The proposed call shape is conceptual, not an ABI declaration:

```text
project_profile_batch(abi_version, struct_size,
  input_ptr, input_len, output_ptr, output_capacity,
  out_written, out_status)
```

Inputs and outputs must use fixed-width `repr(C)` records, checked lengths, a feature-specific maximum batch, and caller-owned buffers. Validate duplicate IDs and output capacity before modifying output. Return stable status codes; do not panic on input. The Rust function must not retain pointers after return. One call handles the full visible snapshot, never one call per gift/frame.

## Facade and fallback sequence

1. Keep legacy selected by default. A future opt-in feature flag is separate from the feature itself.
2. At a stable render/update point, Java builds one immutable primitive snapshot and records its owner and generation.
3. If library/capability/version checks fail, use the current Java projection for the same snapshot.
4. If the batch status is non-OK or output validation fails, discard the whole candidate result and run the Java oracle; do not apply partial results.
5. Before applying a successful result, verify owner, generation, count, stable ID order and finite coordinates. Drop stale results without callbacks or state mutation.
6. Since the A06 release profile uses `panic=abort`, a Rust abort or native memory fault cannot fall back in the same process. This is why bounds and pure-kernel differential evidence are prerequisites.

## Gates before wiring

- Complete E05 with full numeric kernel semantics from Java `ProfileGiftOrbit`, including formation/collision/spring update, or narrow E06 formally to a geometry-only batch after showing that it can improve the measured hot path.
- Add a test-only Java oracle and deterministic replay fixtures for insertion/removal, ring reordering, multiple step rates, collision/strike, reduced motion and stable IDs; compare every contract field after each event.
- Obtain E04 device traces and show the candidate affects the dominant measured cost. Include JNI conversion, snapshot construction, allocations and whole-frame cost in AB/BA results.
- Review the concrete ABI, bounds, generation ownership and failure behavior against A06; add hostile-length/overflow/short-buffer tests and unsafe review if applicable.
- Run gesture, accessibility, reduced-motion, RTL and visual replay acceptance before enabling any flag. The Java path remains available.

## Disposition

E06 is **not implemented**. The current E05 ring projection can be explored in a host-only harness, but it is not a source-equivalent orbit solver, and the app has no approved facade/bridge. Do not add CMake/JNI wiring or change default behavior until the gates above have evidence.
