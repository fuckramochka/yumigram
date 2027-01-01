# B05 symbol export review

**Status: design only; no handshake symbol exists or has been linked.** This review joins the B05 handshake inventory with the A06 export-path crosswalk. No CMake edits, builds, symbol dumps, or tests were performed.

## Export contract to settle

- Choose one call path. The narrower candidate is a Java `native` facade calling a JNI adapter in `tmessages.49`; that adapter calls an internal Rust C ABI entry. In this model the Rust symbol must survive the archive pipeline and be link-resolvable, while the JNI entry is the dynamic export. A direct C caller instead requires an explicit `exports.map` entry. A separate `.so` would need its own target, packaging, load order, and failure contract.
- Give the Rust C entry a stable prefix and matching header/declaration, fixed-width fields, `#[repr(C)]` layout, calling convention and deterministic status/output behavior. B05 has not selected names, ABI version rules, `struct_size` semantics, status numbers, capability width, or reserved-bit behavior; no-op means every known and reserved output capability bit is zero, but this invariant still needs an approved numeric layout.
- Preserve the entry at each distinct stage: add its prefixed global to `build_rust_bundle.sh`'s `llvm-objcopy --keep-global-symbol` allowlist; make a concrete CMake object reference so the archive member survives LTO/section GC; and, for direct C access only, expose the symbol through `exports.map`. Archive presence, CMake linking, and dynamic visibility are separate claims.
- A JNI path must specify the Java method signature/registration, wrapper source and target, error mapping, and `System.loadLibrary` owner/order. Merely finding `NativeLoader` or the current `libtgrust.a`→`tgnet` link does not establish a callable handshake or fallback.

## Evidence required for no-op on unsupported environments

1. Freeze the exact ABI table and export model in one C header/Rust declaration, with size/offset assertions and a status/capability table. Define output initialization on every error path and reject invalid version/size inputs deterministically.
2. Prove supported behavior and no-op behavior separately: valid supported request, unknown/reserved feature bits, unsupported ABI/version, undersized/null request/output, repeated calls, and absent library. Every unsupported or unavailable case must yield zero capabilities (or fail before the operation) and select the existing legacy path.
3. Show the facade checks capability/library status before invoking a feature operation. Cover ABI mismatch, load/link failure, and no-op response; do not claim recovery after a Rust `panic=abort` or process failure.
4. Build each actually supported Android app ABI, inspect the final artifact's JNI entry/DEX descriptor and (for direct C only) exported dynamic symbol, and bind results to the exact APK SHA. Verify archive retention and final symbol visibility independently.
5. Keep the fallback operation on the same supported legacy owner and input snapshot. B05's handshake has no variable-length payload, so it needs no global input bound; any later slice must define its own limits and fallback safety.

## Current disposition

The existing archive is linked into `tgnet`, but there is no B05 header, Rust function, JNI wrapper/call site, selector, or final-artifact proof. Hidden visibility and the existing version script make a direct C export impossible without an explicit export rule; the objcopy allowlist can also remove an unlisted feature symbol before CMake sees it. B05 remains **NOT STARTED** and unsupported environments cannot yet be claimed to return a no-op or preserve legacy behavior.
