# A09 — rollout evidence audit

**Disposition: POLICY DRAFTED / NOT READY / NO ROLLOUT AUTHORIZED.** The policy file is present, but backlog A09 is not complete: its dependencies A08, H08, I08, and J08 do not have the required accepted evidence, and there is no exact candidate APK or owner approval.

## Scope check

`RELEASE_GATES.md` covers the Masterplan §5 backend modes and fallback, §16 consent-based staged rollout, and §18 non-skippable G0–G9 gates. It requires a bounded slice, legacy fallback, production default `LEGACY`, exact APK SHA binding, explicit reviewers/owner approval, staged consent, stop conditions, and rehearsed rollback. It explicitly says this policy is not approval and no stage may start. No deployment, install, or release is authorized by the document.

## A09 dependencies

| Dependency | Evidence checked | Status for A09 |
|---|---|---|
| A08 | `a08-wave1-integration-checklist.md` requires accepted reviewed patches, candidate parent, full checks and J05 receipts before integration. The entry gate is blocked; no accepted integration candidate is evidenced. | NOT SATISFIED |
| H08 | `integrated-candidate-gate.md` reports no integrated build/device receipt; H05 is source-level only and H06 is inventory. | NOT SATISFIED |
| I08 | `network-ownership-candidate.md` is a source audit; existing Rust already owns MTProto and no bounded candidate is justified. Network/device conformance receipts are absent. | NOT VERIFIED |
| J08 | `integrated-candidate-gate.md` says H08, G08, and B09 are not satisfied; no common APK digest exists. | NOT SATISFIED |

## Entry evidence still missing

- Immutable candidate and baseline APK bytes, provenance, recomputed SHA-256, package/version/flavor/signer, supported ABI inventory, and matching native build IDs.
- Candidate-bound G0–G9 receipts, including completed route parity, differential/runtime checks, Android build and instrumentation, physical-device performance, visual/accessibility, install/upgrade/rollback, and final security/privacy/package review.
- A named bounded slice with its owner, flag, legacy fallback proof, data contract, affected flows, supported matrix, and all applicable dependency receipts tied to the same APK digest.
- A rehearsed exact rollback path with retained rollback artifact and device/data-readability receipt.
- Named operator, independent QA/security reviewers as applicable, stop authority, support contact, and dated explicit owner approval tied to the exact candidate SHA-256.

`release-acceptance.md` remains **BLOCKED / NOT APPROVED**. Its G0–G9 rows have no single candidate identity and it identifies J08, artifact, device, and owner-acceptance gaps. The J09 audit also confirms missing I09/E10/H10/J08 evidence. A policy scaffold, source audit, CI upload notice, or build success cannot substitute for these receipts.

## Closure condition

Keep A09 **NOT READY** until A08, H08, I08, and J08 supply accepted dependency evidence and every applicable entry gate is passed for one exact APK. Then record the explicit owner decision in the A09 stage receipt. This audit records no approval and authorizes no install, distribution, or production rollout.
