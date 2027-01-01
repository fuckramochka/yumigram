# H07 — YUMPAT01 bounded delta kernel readiness

Status: **not implemented; exact cross-language golden vectors are not checked in as a shared fixture yet**. This review is source-only; Java updater tests were not run here.

## Confirmed contract

- `Tools/YUMPATCH.md` defines the 96-byte big-endian header, COPY/ADD encodings, caps, byte-exact base/target SHA-256 checks, exact output fill and EOF requirement.
- `YumiDeltaPatch.java::readHeader/applyOperations` and `Tools/yumpatch.py::decode_header/reconstruct` implement matching streaming reconstruction rules. Java also checks cancellation, rechecks the base, syncs and rereads the staged output, and removes failed staging files.
- Scope for a Rust kernel can only be parsing/validating bounded operations and reconstructing bytes into caller-owned staging. ZIP span discovery/generation, Android package and signer policy, file publication and installer handoff must stay outside it.

## Why H07 remains gated

Java's `DeltaPatchTest.java` builds synthetic patches dynamically with local helpers (`patch`, `copy`, `add`, `bytes`); Python's tests generate their own fixtures. They cover many cases, but there is no checked-in shared golden corpus with expected header bytes, operation stream, reconstructed bytes, and expected rejection class for all implementations. The Java suite also has not been executed in this environment because Java is unavailable. A Rust parser now would have tests written against itself or against prose, not a proven differential oracle.

## Required next evidence

1. Extract a small deterministic valid fixture and malformed fixture matrix into a language-neutral file format from the existing Java/Python test logic.
2. Run existing Java and Python suites against those vectors and record exact outcomes.
3. Implement Rust only for the bounded pure reconstruction kernel; keep filesystem staging, cancellation callback policy and installer trust outside unless separately specified.
4. Differentially compare accepted output bytes and rejection categories across Java/Python/Rust; include signed-boundary values, truncation at every field, COPY end bounds, ADD cap, under/overfill, digest mismatch, trailing bytes and cancellation boundaries.
5. Run fuzz/property tests with strict memory/output caps before considering any application integration.

No Rust/app files were changed for H07. Existing YUMPAT01 implementations and tests remain authoritative until the shared-vector gate is met.
