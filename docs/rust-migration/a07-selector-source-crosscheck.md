# A07 selector source cross-check

**Disposition: proposed contract only; no selector or selector entry point is implemented.** This read-only check compares `adr/backend-selector.md` with A06/B05 readiness and the current candidate APIs. No build or test was run.

## Source facts

- `rust-bundle` is a `staticlib` aggregate of existing crates. Its current C surface is a collection of crate-specific APIs; A06 confirms there is no common capability query or feature selector.
- CMake imports a prebuilt `libtgrust.a`. B05 found no handshake declaration, implementation, JNI wrapper/call site, or symbol reference. Existing MTProto ABI versioning is engine-specific and is not a generic feature capability contract.
- The `yumi-core` and `yumi-search-index` candidates expose Rust functions/types, but they are separate crates and do not establish an app-connected FFI surface. Their current APIs do not implement feature flags, native availability negotiation, per-invocation backend choice, or legacy fallback.
- Release panic behavior for the aggregate bundle is `panic = "abort"`; A06 correctly limits fallback to normally returned, recoverable errors from a pure/idempotent operation. A selector cannot recover in-process from an abort or memory fault.

## A07 decisions that still need a concrete slice

1. **Flag owner and persistence:** name the Java/Kotlin configuration owner and whether the flag is global or account-scoped; source does not define one for a Rust candidate.
2. **Capability mapping:** settle B05 ABI/version/struct rules and assign the exact capability bit to an approved slice. No current handshake or bit mapping exists.
3. **Eligibility and bounds:** define input snapshot fields, encoding, width, size/count limits, output validation, and error mapping for the selected candidate. A07 explicitly leaves these slice-specific; generic defaults would be unsafe.
4. **Stale-result identity:** connect owner identity, generation and request sequence to the actual Java owner/cancellation path. Existing Java controllers have local request/lifecycle checks, but the sources reviewed for I05 do not provide a general account-generation contract usable as a selector token.
5. **Fallback safety:** prove that the slice is pure/idempotent, that candidate output is discarded atomically on recoverable failure, and that legacy can consume the same immutable snapshot without replaying effects. No candidate is currently wired, so this behavior is unproven.
6. **Bridge and packaging:** choose JNI wrapper versus direct C export, add the symbol to the archive/link-retention path, and prove the supported ABI in the final Android artifact. B05/A06 have no such evidence today.

## Gate

Keep legacy selected. B05 must first implement and link the no-op handshake, but passing B05 alone does not authorize a feature selector. A07 also needs a named feature slice, Java differential oracle, bounded contract, lifecycle/stale-result tests, and bridge-inclusive performance evidence. Current D06/D08/D09/F07/F08 candidates remain unselected and unwired.
