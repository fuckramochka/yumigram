# G10 — retirement criteria cross-check

**Disposition: no retirement criteria conflict found; G10 remains deferred.** This note records only wording that needs reconciliation between `media-retirement-review.md`, the A10 retirement crosswalk, and the latest G04/G05/G06/G08/G09 evidence. It does not authorize removal or change any production code.

## Stale or conflicting rows

| G10 location | Cross-check | Required correction |
|---|---|---|
| Readiness map — **G04** | G10 says the Rust helper covers arithmetic only and has no Java differential; [G04 parity gaps](g04-range-io-gap-audit.md) adds an explicit semantic difference: Rust's `saturating_sub` can clamp to zero where Java ordinary subtraction can yield negative `bytesRemaining`, affecting EOF behavior. | Keep status **Candidate-only**, and when describing this row, call out that the subtraction/EOF discrepancy is still unresolved. Do not treat 14 crate tests as stream parity. |
| Readiness map — **G05** | G10 says the required physical device run is absent. [G05 stress audit](g05-stress-evidence-audit.md) confirms nine planned scenarios but no populated Android lifecycle receipt; host fake callbacks do not exercise ExoPlayer/Surface lifecycle. | No verdict change. Prefer “nine-scenario matrix; no Android lifecycle/device receipt” so the evidence boundary is explicit. |
| Readiness map — **G06** | G10 refers to `surface-memory-ownership.md` as a source audit. [G06 call-site crosswalk](g06-callsite-crosswalk.md) is a later source index and explicitly says release/setter snippets do not prove complete detachment or runtime race/leak absence. | No verdict change. Add the call-site crosswalk as supporting source evidence and retain **Partial source review**. |
| Readiness map — **G08** | G10's date and 45-minute receipt status agree with [G08](media-soak-gate.md), but G08 currently has no app-ingestible fixture, APK identity, run, or measurements. The backlog allows 30–60 minutes, while 45 minutes is the prepared target. | No verdict change. Describe 45 minutes as the prepared target within the 30–60 minute gate; do not present it as an executed duration. |
| Readiness map — **G09** | G10 says 11 source-backed scenarios are all `NOT RUN`. [G09](record-call-compatibility.md) confirms that status and requires G08 dependency plus applicable rows on the accepted candidate. | No verdict change. State that the matrix is not a receipt and cannot close G09 without the applicable G08/device evidence. |
| Reopen criteria — item 6 | G10 requires two stable release histories, supported ABI/device evidence, rollback, no regression, and owner approval. [A10](a10-retirement-evidence-crosswalk.md) is stricter in sequencing: the bounded slice must reach `RUST_DEFAULT` with parity/device/performance/package/rollback evidence first, then have two stable release records and exact caller/deletion inventory reviewed by the owner. | Align the sequence and add the exact caller/deletion inventory requirement. A fallback policy or a statement that code is unused is not proof of safe retirement. |

## Confirmed aligned criteria

- A10 and G10 both reject deleting existing Java/native owners based on isolated candidates, source audits, or planned device matrices.
- A10's two-stable-release requirement is compatible with G10's requirement, but A10 clarifies that those release records follow a bounded slice reaching `RUST_DEFAULT` with applicable gates satisfied.
- Latest G04/G05/G06/G08/G09 evidence continues to support keeping current ownership paths and leaving G10 **DEFERRED / NOT SATISFIED**. No newer result changes a gate disposition.

## Decision

Only the wording updates in the table are needed. The current G10 decision to defer retirement remains consistent with A10. This cross-check does not establish any new pass, authorize a patch, or remove any implementation.
