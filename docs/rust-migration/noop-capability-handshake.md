# B05 — no-op capability handshake: status and implementation gate

**Status: not implemented / not linked.** This note records the safe first-step contract and the evidence required to close B05. No application CMake, JNI, Java, or Rust bundle integration was changed here.

## Current tree evidence

- `TMessagesProj/jni/CMakeLists.txt` imports the prebuilt `libtgrust.a` and links it to `tgnet`; it already owns production Rust symbols for wallet, MTProto, and other bundled crates.
- `TMessagesProj/jni/rust-bundle/src/lib.rs` is the aggregate crate. `TMessagesProj/jni/yumi-core` is a separate pure crate and currently is not a member of `rust-bundle`; its manifest has no C ABI/JNI dependency.
- `tgnet/EngineHost.{h,cpp}` has its own MTProto engine ABI and fatal initialization policy. B05 must not modify or reuse that session handshake as a feature-kernel handshake.
- A06 is a proposed ABI, not an approved concrete C declaration. It requires version, `struct_size`, fixed-width fields, stable statuses, bounded inputs, and no unwind across C ABI. Release uses `panic = "abort"`, so an abort cannot fall back in-process.

## Proposed no-op contract

The handshake should be a pure query that has no account, database, network, cache, or UI effects. Its caller provides the required ABI major, minimum minor, and output-struct capacity. The callee returns only:

1. a stable status (`OK`, `UNSUPPORTED_ABI`, `INVALID_ARGUMENT`, `UNSUPPORTED_CAPABILITY`);
2. the supported ABI major/minor and struct size;
3. a fixed-width capability bitset, with all feature bits clear for this no-op milestone.

The implementation must initialize the entire output deterministically before returning success. It must reject null output, undersized `struct_size`, unknown major, and unsupported version without dereferencing fields beyond the caller-provided size. Unknown capability bits are ignored by the caller. A missing symbol/library or any non-OK handshake means the facade stays on the legacy path. This is not permission to add a selector or enable a Rust feature.

Do not export Rust `String`, `Vec`, Rust enums with unspecified layout, allocator-owned buffers, callbacks, or persistent handles. Do not allocate. Do not retain pointers. Avoid panic-prone operations entirely.

## Concrete evidence still needed

- A06 concrete C header and Rust `#[repr(C)]` declaration reviewed together; the exact version and status values are currently undecided.
- The handshake symbol included in the existing `tgrust` archive for each actually supported application ABI, with symbol inspection proving visibility and no duplicate Rust runtime.
- Host tests for supported/unsupported versions, null output, undersized structs, deterministic zero capability bits, and repeated calls.
- Android native compile/link and load test proving missing/old library falls back before any feature call.
- A Java/Kotlin facade test confirming default legacy selection and no externally visible behavior change.

## Safe next implementation sequence

1. Approve exact header constants and output layout as an A06 amendment.
2. Add the C header and pure Rust implementation to the existing `rust-bundle` workspace (not a second static runtime).
3. Add a host C/C++ ABI consumer and Rust unit tests using the same header; test bad versions and capacities.
4. Add the smallest owner-reviewed native load/capability check in the existing library loading path, with default legacy behavior.
5. Build an actual supported Android variant, inspect its exported symbol, and test absent/unsupported handshake fallback.

Until these steps have receipts, B05 remains NOT_STARTED. A standalone Rust crate compile cannot prove the symbol is linked into the shipped Android library or that the legacy fallback works.
