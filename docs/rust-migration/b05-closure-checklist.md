# B05 closure checklist

**Current state: NOT STARTED.** This checklist combines the B05 handshake review with the A06 export-path crosswalk. It records decisions and proofs still missing; no implementation or build was performed.

## Decisions to settle before coding

- [ ] ABI major/minor and compatibility rule.
- [ ] `struct_size` caller/callee contract: minimum prefix, future suffix policy, and write behavior.
- [ ] Stable numeric status table for invalid pointers, size/version failures, and unsupported requests.
- [ ] Capability width, bit assignments, reserved-bit behavior, and zero-capability no-op invariant.
- [ ] Function/type names, C/C++ linkage, calling convention, deterministic output state on errors.
- [ ] Call path: Java native method through an internal JNI wrapper, or a deliberately exported C symbol. Do not infer this from the existing MTProto ABI or `twidget` library.
- [ ] Supported app ABI set. Current app Gradle configuration filters to `arm64-v8a`; Rust bundle scripts and archives have broader ABI coverage, which is not app-package proof.

## Implementation and proof gates

- [ ] Add one authoritative C header and matching Rust `#[repr(C)]` definition with size/offset assertions and the settled status/capability table.
- [ ] Place the implementation in the aggregate `rust-bundle`; the separate `yumi-core` crate is not currently a bundle dependency.
- [ ] If using JNI wrapper: add adapter source to the intended CMake target, add Java declaration/call site, and keep JNI entry under the existing `Java_*` version-script export. If using direct dynamic C export: update both the Rust archive `llvm-objcopy --keep-global-symbol` allowlist and `exports.map` explicitly.
- [ ] Ensure CMake references the archive member so section GC/LTO retains it; verify the final shared object’s chosen JNI/C symbol and DEX declaration against the exact artifact.
- [ ] Verify repeated no-op calls deterministically return supported version/status and zero capability bits; test invalid size/version/null cases, reserved inputs, and error-output initialization.
- [ ] Prove missing library, incompatible ABI, or missing capability leaves legacy selected before any feature operation. B05 does not implement A07 selection or authorize a feature rollout.
- [ ] Record build/link and symbol/DEX evidence for each supported app ABI. No such Android evidence exists in this checkout; current export paths have not been built for B05.

## Current source boundaries

`libtgrust.a` is linked into `tgnet` and the final `tmessages.49` target, but that only proves the existing archive integration. The current archive allowlist and final version script are distinct retention/visibility gates. The script keeps named Rust symbol families global; the final map exports `Java_*`, `JNI_OnLoad`, and `JNI_OnUnload`, localizing other dynamic symbols. Release Rust panic behavior is `panic = "abort"`, so the handshake must return normally and must not promise recovery after a fatal native failure.
