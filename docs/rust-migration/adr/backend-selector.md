# A07 — Backend selector facade contract

- Status: proposed contract only; implementation is gated on B05.
- Dependencies: A03 architecture boundaries, A06 FFI contract, B05 no-op capability handshake, and an approved feature slice with its oracle.
- Scope: define how a Java/Kotlin facade may select an existing implementation while keeping the user-visible feature available. This ADR does not create a Rust backend or approve rollout.

## Contract

The Android/domain facade remains the single owner of feature entry points, lifecycle, account identity/generation, cancellation, and side effects. The selector is per feature and per invocation; it does not replace process-wide engine selection, MTProto ownership, widget isolation, or wallet UniFFI.

Selection order is deterministic:

1. Use legacy when the feature flag is absent/false, the invocation is not eligible, the native library is unavailable, or B05 reports an incompatible ABI or missing capability.
2. Use the candidate only when the flag is explicitly enabled, the exact required capability is present, the input is within the slice's bounds, and the owner generation is current.
3. On a documented recoverable status error from a pure/idempotent computation, discard the entire candidate output and run legacy against the same immutable input snapshot. Do not retry stateful effects or replay callbacks.
4. Never attempt same-process fallback after abort, OOM, memory corruption, or another fatal native failure. Any later health policy must act on a clean process start and requires a separate decision.

The selector must not silently switch implementations mid-invocation. Every result is tagged internally with feature, backend, and owner generation so the facade can reject stale results before applying UI/domain effects. User-visible ordering, labels, callbacks, persistence, and error behavior remain the legacy contract.

## Flag and capability rules

- Default is legacy, including missing, malformed, or unknown flag values.
- Flags are independent of whether the feature itself is enabled. A user cannot lose the feature by turning off the candidate backend.
- Do not persist account-specific flags into a global namespace or vice versa. The owning product/configuration class must be specified for each slice.
- A capability result is immutable for one process/library load. Check ABI version, struct size/version where applicable, and the exact feature capability before the first candidate call; do not infer support from library presence alone.
- Unknown future status/capability values resolve to legacy before candidate execution.
- Do not log input payloads, account identifiers, message text, or private output during selection/fallback. If aggregate diagnostic counters are introduced, define privacy and cardinality separately.

## Invocation and ownership

The facade creates an immutable, bounded snapshot on the owner-approved thread. It associates that snapshot with owner identity, generation, and request sequence. The selector and backend receive no View, Activity, mutable storage object, callback, or live account object. Results return as values only. The facade checks lifecycle, owner generation, and request sequence before publishing them. Cancellation invalidates the generation/token; it does not rely on native cancellation to protect Java object lifetime.

Each feature contract must define maximum counts/bytes, string encoding, integer-width semantics, output bounds, and stable error mapping before an implementation exists. The selector cannot supply generic defaults for those values.

## Required tests before implementation acceptance

- Flag missing/false/true/invalid and unknown value behavior; legacy remains available in every non-candidate case.
- Library absent, ABI mismatch, missing capability, unsupported ABI, and each documented recoverable status select legacy before any candidate side effect.
- Candidate success publishes exactly one result; error discards all partial output and uses the same snapshot only for pure/idempotent operations.
- Oversized, malformed, boundary, empty, and short-output cases follow the slice's bounded contract without panic or partial publication.
- Owner switch, account slot reuse, close/dismiss, cancellation, and out-of-order completion reject stale generations.
- Thread-affinity and lifecycle tests prove Android effects run only at the original owner and UI behavior is unchanged.
- Differential oracle covers the whole slice, and bridge-inclusive benchmark shows a material end-to-end gain with no relevant regression before any non-legacy default is considered.
- A clean-process restart test demonstrates that any persisted disable/health decision cannot corrupt or suppress the legacy feature.

## Explicit gate

**Do not implement A07 or wire any existing Rust candidate into this selector until B05 passes**: the no-op capability handshake must link through the approved JNI/native path, report version and capability safely, and leave legacy behavior unchanged on unavailable or unsupported environments. B05 alone is insufficient for selecting a feature: that feature also needs its own parity oracle, bounded contract, lifecycle tests, and benchmark evidence. D06/D08/D09/F07/F08 candidates are therefore not enabled or routed by this document.

## Evidence and source

- `YUMIGRAM_RUST_BACKLOG.tsv`: A07 depends on A06 and B05 and requires legacy default, per-backend flags, safe failure, generation checks, and unchanged UX.
- `docs/rust-migration/adr/architecture.md`: Android facade owns lifecycle/side effects; legacy fallback remains until parity and benefit are proven.
- `docs/rust-migration/adr/ffi.md`: versioned capability handshake, status errors, bounds, ownership, and fatal `panic=abort` limits.
- `YUMIGRAM_RUST_MASTERPLAN.md` §§4–6 and gates G0–G9: narrow bridge and runtime/device evidence requirements.
