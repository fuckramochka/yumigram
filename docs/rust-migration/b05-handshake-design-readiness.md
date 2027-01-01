# B05 — handshake design readiness

**Status: design only; implementation and integration are not started.** This cross-check covers `noop-capability-handshake.md`, A06/A03, and current Rust/CMake wiring. No implementation, build, or test was performed.

## Design fields still undecided

The documents require a versioned, fixed-width C ABI and a no-op capability result, but there is no concrete shared header or Rust declaration. Before implementation, A06 must settle:

- ABI major/minor constants and compatibility rule (including whether caller's minimum minor is inclusive and what a higher caller minor means).
- Exact C `struct_size` meaning: which side supplies it, minimum accepted prefix, whether future suffixes are allowed, and whether the function writes only the known prefix or requires full known size.
- Stable numeric `int32_t` status values and their exact mapping for null pointer, undersized structure, bad major/minor, and reserved/unsupported feature request. No numbers are specified today.
- Capability field width, bit assignments, reserved-bit rule, and exact no-op invariant (all known and reserved output bits zero).
- Function and type names, C/C++ linkage guards, calling convention, and whether the C symbol is internal to a JNI wrapper or exported from the final `.so`.
- Initialization rule on error: which output bytes are deterministic and whether the callee may write any output before returning non-OK.

Without these choices, the proposed error list is illustrative; it is not yet a caller/callee contract. A06 also requires slice-specific bounds, but this query has no variable-length inputs, so define a zero-input ABI rather than borrowing a global `MAX_INPUT`.

## Current Rust and native integration evidence

- `rust-bundle` is the existing aggregate `staticlib` (`TMessagesProj/jni/rust-bundle/Cargo.toml`); its `src/lib.rs` only imports the existing crates. There is no handshake module or declaration there. Release uses `panic = "abort"`.
- `TMessagesProj/jni/yumi-core` is a separate crate and is not a `rust-bundle` dependency. Adding the handshake there alone would not put it into the app's Rust archive.
- `TMessagesProj/jni/CMakeLists.txt` imports `${CMAKE_HOME_DIRECTORY}/prebuild/lib/${ANDROID_ABI}/libtgrust.a` as `tgrust`, then links it to `tgnet`. This is the existing integration point. No B05 CMake source, header, JNI wrapper, or handshake symbol reference is present in the inspected files.
- The bundle script can build an archive for four Android Rust targets when asked, while Gradle app filters constrain the inspected app configuration to ARM64. Neither archive target support nor source-level app filters prove a linked handshake symbol in an APK.
- The shared library build uses hidden visibility, section garbage collection, and `TMessagesProj/jni/exports.map`, which currently exports `Java_*`, `JNI_OnLoad`, and `JNI_OnUnload`, with other symbols local. A design must decide whether Java calls a JNI wrapper (then C ABI may remain internal) or whether the handshake itself needs a dynamic export. A C ABI function merely present in the archive is not proof it survives link-time dead stripping or is callable.
- `NativeLoader.java` has existing `System.loadLibrary` paths, but the handshake contract does not identify a facade owner/call site or demonstrate fallback behavior. The MTProto `EngineHost` ABI is a separate engine contract and must not be reused for feature capability negotiation.

## Evidence required after constants are approved

1. One header and matching `#[repr(C)]` definition with compile-time size/offset assertions and a documented numeric table.
2. Host C/C++ plus Rust tests covering supported negotiation, all invalid versions/capacities, null output, deterministic zero bits, repeated calls, and future-compatible struct sizing.
3. A reference from the intended JNI/native call site so the archive member survives linking; Android compile/link evidence for the supported app ABI; inspect the final `.so` symbol or JNI entry according to the chosen export model.
4. Facade test showing capability absence, missing library, or incompatible ABI selects the existing legacy path before any feature operation. No selector/default rollout is implied by B05.

Until these are resolved and evidenced, keep B05 **NOT_STARTED**. Existing `libtgrust.a` integration proves only that the current aggregate Rust archive is linked to `tgnet`; it is not handshake integration evidence.
