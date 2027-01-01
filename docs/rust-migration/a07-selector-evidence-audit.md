# A07 — selector evidence audit

**Disposition: NOT STARTED / BLOCKED.** Existing ADR is a proposed contract; there is no selector implementation or feature routing to review. This audit checked the A07 backlog row, `adr/backend-selector.md`, `noop-capability-handshake.md`, and the A08/J05 gates.

## What the contract already specifies

- Legacy is the default for absent/invalid flags, unavailable library, incompatible ABI, missing capability, ineligible/bounds-invalid calls, and documented recoverable pure-compute errors.
- Selection is per feature and invocation. Candidate output is all-or-nothing; no same-process retry after fatal native failure.
- Immutable bounded input snapshots and results carry owner generation/request sequence. The facade rejects stale results and remains the sole owner of lifecycle and side effects.
- Unknown capability/status values fall back to legacy; no private payload/account data should be logged.

These are design statements only. No code or test receipts establish them.

## Evidence blockers

1. **B05 is not implemented or linked.** The no-op handshake note leaves concrete ABI constants/layout undecided and reports no symbol-in-archive, supported-ABI link/load, or missing-library fallback receipt. A standalone crate or Rust tests would not close this.
2. **A06 is proposed, not an approved concrete ABI.** The selector cannot safely call a handshake until the exact C header, Rust representation, version/status values, and ownership review are fixed.
3. **No eligible feature slice is proven.** Candidate slices lack an accepted full parity oracle, bounded input/output contract, lifecycle/device evidence, and bridge-inclusive gain. The ADR explicitly says B05 alone does not authorize feature selection.
4. **No facade/flag/generation implementation exists.** There are no receipts for missing/false/invalid flags, independent per-feature configuration, stale owner rejection, one-result publication, recoverable fallback, or unchanged UI behavior.
5. **J05/A08 remain blocked.** J05 has no device A/B receipts, D05 lifecycle proof, J04 baseline sweep, exact candidate APK, or smoke. A08 therefore cannot treat A07 as an integration-ready prerequisite.

## Required closure sequence

1. Review and freeze A06 concrete ABI declaration and B05 no-op handshake constants/layout.
2. Implement B05 in the existing native bundle path and capture host ABI tests, supported-ABI symbol/link/load receipts, and absent/unsupported legacy fallback evidence.
3. Select one owner-approved feature slice only after its exact oracle, bounds, lifecycle rules, and bridge-inclusive measurement gate are available.
4. Implement the facade and per-feature flag with legacy default, generation/request rejection, and documented recoverable-error fallback; add the ADR's flag, capability, boundary, stale-result, and UX parity receipts.
5. Re-evaluate J05 with same-candidate receipts before A08 integration. Until then keep A07 and A08 blocked and do not route existing isolated Rust candidates.
