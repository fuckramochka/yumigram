# I10 — clearance evidence crosswalk

**Disposition: BLOCKED / NOT SATISFIED — NO FINAL CLEARANCE.** This independent static review reconciles the current I10 preparation with I02, I03, I09, H10 and the staged release gates. It does not inspect an APK, signing material, credentials, account data or runtime behavior. No tests were run.

## What the current records establish

| Review area | Current evidence | What a reviewer can conclude now | What remains unproved |
|---|---|---|---|
| Account ownership and teardown | `i02-threat-source-audit.md`, `i09-network-qa-execution-readiness.md`, and `i07-effect-owner-crosswalk.md` | The source has slot/user checks and request-local generations in some paths. Logout ordering differs by logout type; inspected helpers do not provide a global account generation. The I09 matrix is explicit about synthetic accounts and sanitized receipts. | Cross-account isolation under late callbacks, reused slots, process death and owner effects on a frozen candidate. No shared generation or drain guarantee is established. |
| Secret handling and signing | `i03-supply-chain-freshness.md`, `supply-chain-review.md`, `i10-security-review-preparation.md` | A credential-like tracked signing configuration remains an owner-triage concern; no secret value or signing file was inspected by these passes. | Authorized private history/use and release-access review, sanitized owner disposition, and signer fingerprint from exact candidate APK bytes. |
| Dependencies and provenance | `i03-supply-chain-freshness.md`, `b04-artifact-retrieval-readiness.md`, `b09-artifact-reproducibility-gate.md` | Gradle/Cargo pins and 29 uninitialized gitlinks are inventoried; CI metadata alone does not prove APK bytes or provenance. No SBOM/vulnerability/provenance workflow was found in the inspected workflows. | Candidate-bound complete dependency/prebuilt inventory, license and vulnerability dispositions, attestations, and reproducibility tied to retained APK bytes. |
| I09 push/reconnect and privacy | `i09-network-qa-execution-readiness.md` plus `i09-push-reconnect-device-qa.md` | I09 has a controlled synthetic-account procedure and receipt fields. It is marked NOT RUN; no candidate, device, authorized fixture, run timestamp or sanitized runtime log exists. | R01–R16 runs and the separate account-switch/logout/slot-reuse checks on one exact APK, with independent review of sanitized evidence. The matrix is not evidence of push correctness or privacy behavior. |
| Reducer, storage and integrated behavior | `h10-reducer-integration-readiness.md`, `i05-reducer-parity-gap-audit.md`, `i06-sqlite-integration-gap-audit.md`, `j07` rollback QA | H10 explicitly remains NOT SATISFIED and I10 blocked. The Rust reducer is a synthetic model; Java differential, production effect mapping and SQLite evidence are absent. J07 is a plan, not a crash/restart result. | Exact-candidate parity and ABI/localization diff, single-owner effect proof, isolated real SQLite/preferences runs, crash/restart/rollback receipts and candidate-bound runtime evidence. |
| Release gates and reviewer independence | `RELEASE_GATES.md`, `release-acceptance.md`, `j09-release-acceptance-audit.md` | Rollout is not authorized. Entry requires one immutable APK digest, all applicable G0–G9 receipts, named accountable reviewers and dated owner approval. I10 preparation records no assigned independent reviewer. | A reviewer register and signed/date-stamped dispositions tied to the same source tree, recursive submodule state and APK SHA-256. Static crosswalks cannot satisfy these release gates. |

## Independent reviewer’s present decision boundary

The reviewer can accept the reports as a **static inventory of risks, design constraints and missing evidence**. They can confirm that the current paperwork consistently says NOT RUN, NOT VERIFIED, or BLOCKED and can request owner-led signing triage without seeing secret values.

The reviewer cannot issue a security pass, say the candidate is safe, close I09, or authorize rollout. There is no frozen candidate identity, compiled package inspection, complete unsafe/FFI review, runtime receipt, independent findings register, or private signing disposition. The lack of a finding in these source notes is not evidence that the relevant behavior is safe.

## Minimum inputs to reopen I10

1. Freeze source commit/tree, recursive submodule SHAs, build/toolchain identity, supported package/flavor/ABI matrix, and exact APK bytes. Recompute APK SHA-256 and signer fingerprint from those bytes.
2. Have the authorized owner deliver a sanitized signing/history/access-policy disposition; do not include secrets in this repository.
3. Complete candidate-bound inventory and review of exported native symbols, JNI descriptors, `unsafe`, native pointer/length paths, package permissions/components, dependencies, licenses, vulnerabilities and provenance.
4. Attach applicable parity, account-isolation, storage/crash/restart, I09 network/privacy, ABI/package and release-gate receipts for that same APK digest.
5. Record an independent reviewer, review date, stable finding IDs, severity/owner/disposition and retest links. Keep unresolved high-risk items and missing applicable receipts as blockers.

If any source, submodule, dependency, build configuration or APK changes after review, invalidate the affected findings and bind the re-review to the new identity. Do not combine evidence from different candidate hashes.

## Current decision

| Item | State |
|---|---|
| Static evidence crosswalk reconciled | YES |
| Exact candidate APK/source identity | NOT FROZEN / NOT AVAILABLE |
| I09 candidate-bound runtime receipts | NOT RUN |
| H10 Java/storage/device and final diff evidence | NOT SATISFIED |
| Owner signing/access disposition | OPEN |
| Independent reviewer findings and date | NOT ASSIGNED / NOT RECORDED |
| I10 | **BLOCKED / NOT SATISFIED — NO FINAL CLEARANCE** |

Sources: `i10-security-review-preparation.md`, `i02-threat-source-audit.md`, `i03-supply-chain-freshness.md`, `i09-network-qa-execution-readiness.md`, `h10-reducer-integration-readiness.md`, `i05-reducer-parity-gap-audit.md`, `i06-sqlite-integration-gap-audit.md`, `j07` rollback QA, `RELEASE_GATES.md`, and `release-acceptance.md`.
