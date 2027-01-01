# J10 — Owner release handoff

**Handoff status: NOT READY.** This document is a checklist and proof-bundle layout, not a release acceptance, build receipt, or authorization. No release readiness is claimed here.

J10 depends on J09 (release acceptance), C10 (final performance scoreboard), and I10 (independent security review). The backlog currently lists J10 and those final reviews as `NOT_STARTED`. The J08 integrated-candidate gate also records `NOT RUN / NOT PASSED` because the exact APK and required execution receipts are absent. Keep this handoff blocked until the dependencies produce reviewable evidence for one identical candidate.

## Handoff rules

- Do not push publicly, build/sign a release artifact, publish, or distribute a release from this checklist. Those actions require explicit owner approval after the proof bundle is complete.
- Do not infer a pass from source inspection, compilation, CI upload messages, or a different APK. Every result must identify the exact source and artifact it tested.
- Use generated or synthetic fixtures and test accounts. Do not include real account data, private messages/media, signing secrets, tokens, or passwords in the bundle.
- Mark missing, skipped, unavailable, or unrun evidence `NOT VERIFIED` or `NOT RUN`; include a reason and owner. Never convert an unknown into a pass.
- Preserve the existing certificate/package identity and upgrade path. Signing material is handled by the authorized release owner and is never copied into this bundle.

## Required dependency verdicts

| Input | Required before owner review | Current handoff state |
|---|---|---|
| J09 — release acceptance | Complete parity and G0–G9 applicability matrix, physical-test receipts, blockers, all linked to the exact candidate APK SHA | BLOCKED / NOT PROVIDED |
| C10 — performance scoreboard | Frozen baseline and candidate, AB/BA results, device and workload details, variance/noise, raw result references, regression disposition | BLOCKED / NOT PROVIDED |
| I10 — independent security review | Final review covering data access, FFI bounds/lifetimes, unsafe code, secrets, dependencies, privacy and release checks; findings and disposition | BLOCKED / NOT PROVIDED |
| J08 — integrated candidate | Exact APK identity, supported ABI/flavor checks, applicable H08/G08/B09 receipts | NOT RUN / NOT PASSED per `integrated-candidate-gate.md` |

Any failed, unresolved, or inapplicable gate needs an explicit explanation and owner disposition. An inapplicable gate must say why it does not apply to this candidate; it is not silently treated as passed.

## Proof bundle layout

Create one immutable, access-controlled bundle for the reviewed candidate. The index below should link to retained artifacts; it must not embed secrets or personal data.

```text
owner-handoff/<candidate-id>/
  INDEX.md                         # this checklist, completed with links and verdicts
  source/                          # commit/tree, recursive submodule SHAs, lockfiles
  build/                           # pinned toolchain, commands, logs, reproducibility receipt
  artifact/                        # immutable APK/AAB, SHA-256, size, metadata, cert digest
  abi-native/                      # supported matrix, ELF/build IDs/alignment, symbol receipt
  gates/                           # J09 matrix and G0-G9 receipts or NOT VERIFIED reasons
  performance/                     # C10 scoreboard and raw, privacy-safe measurements
  security/                        # I10 report, dependency/license provenance, dispositions
  regression/                      # install/upgrade/repair/rollback and feature receipts
  changelog.md                     # user-facing changes and known limitations
  rollback.md                      # disable/revert steps, owner, triggers, data compatibility
  approval.md                      # owner decision and exact scope, added only after review
```

Retain the exact tested artifact, or a content-addressed immutable reference to it. A filename alone is not artifact identity. Do not store private signing keys or credentials in the bundle.

## Candidate identity record

Fill every field from inspection of the actual checkout and artifact. Do not copy expected values from an earlier report without re-verification.

| Field | Value / evidence link |
|---|---|
| Candidate ID | `NOT SET` |
| Source commit and tree SHA | `NOT VERIFIED` |
| Recursive submodule SHAs | `NOT VERIFIED` |
| Cargo.lock digest and pinned Rust toolchain | `NOT VERIFIED` |
| Build environment and exact build command | `NOT VERIFIED` |
| Artifact type, immutable location, byte size | `NOT VERIFIED` |
| Artifact SHA-256 | `NOT VERIFIED` |
| Package, version, flavor | `NOT VERIFIED` |
| Signer certificate digest (public fingerprint only) | `NOT VERIFIED` |
| Included ABIs and supported ABI/flavor coverage | `NOT VERIFIED` |
| Native ELF/build IDs/alignment result | `NOT VERIFIED` |
| Build reproducibility comparison | `NOT VERIFIED` |

All gate reports, performance results, and security findings must reference this same identity. If the artifact changes, create a new candidate ID and rerun affected checks.

## Gate and review index

For each gate, link its command or procedure, environment, timestamp, reviewer, raw receipt, verdict, failures/skips, and disposition. G0–G9 are defined in the masterplan; use `NOT APPLICABLE` only with a written rationale.

| Gate | Verdict | Evidence link | Reviewer / date | Open issues |
|---|---|---|---|---|
| G0 source, dependencies, baseline, reproducibility | NOT VERIFIED | — | — | — |
| G1 Rust, FFI, ownership and unsafe review | NOT VERIFIED | — | — | — |
| G2 differential, property/fuzz and negative tests | NOT VERIFIED | — | — | — |
| G3 Android build, native link and ABI/flavor matrix | NOT VERIFIED | — | — | — |
| G4 Android instrumentation on actual entry points | NOT VERIFIED | — | — | — |
| G5 visual, touch, locale and accessibility | NOT VERIFIED | — | — | — |
| G6 physical-device A/B performance and regressions | NOT VERIFIED | — | — | — |
| G7 install, upgrade, repair and rollback | NOT VERIFIED | — | — | — |
| G8 security, privacy, licensing and permissions | NOT VERIFIED | — | — | — |
| G9 exact artifact, changelog, limitations, owner acceptance | NOT VERIFIED | — | — | — |
| J09 final acceptance matrix | BLOCKED | — | — | Exact candidate evidence absent |
| C10 final performance scoreboard | BLOCKED | — | — | Final AB/BA evidence absent |
| I10 independent security review | BLOCKED | — | — | Final report absent |

## Changelog and known limitations

Prepare `changelog.md` from accepted changes only. For each entry, include the user-visible change, related ticket/commit, and verification link. List known limitations and unverified behavior plainly. Do not claim full parity, no data loss, performance gains, or security clearance without the corresponding accepted evidence.

## Rollback plan

Prepare `rollback.md` with:

1. The exact candidate identity and the prior known-good artifact/source checkpoint.
2. The feature flag or code revert path, responsible owner, and concrete rollback triggers.
3. Verified steps for install/upgrade/repair/rollback and data compatibility. Link J02/J07/G7 receipts where applicable.
4. Confirmation that rollback does not clear user data, change signing identity, or rely on an unverified storage reset.
5. Post-rollback checks and the evidence to retain.

If safe rollback or data compatibility is not proven, the handoff remains NOT READY.

## Owner decision (leave pending until review)

```text
Decision: PENDING — NOT READY
Approved candidate ID and SHA-256: NOT SET
Approval scope: NOT SET
Conditions / accepted limitations: NOT SET
Owner: NOT SET
Date: NOT SET
```

Only the owner may complete this decision after reviewing the exact proof bundle. An approval must name the candidate SHA and the precise permitted action. This file itself grants no approval.

## Current next actions

1. Complete and attach J09, C10, and I10 evidence for one exact candidate; resolve or explicitly disposition every blocker.
2. Obtain the J08 exact-artifact receipts and any applicable G0–G9 evidence, including physical-device checks.
3. Fill candidate identity, changelog, rollback plan, and proof-bundle links; independently check that each receipt names the same artifact SHA.
4. Present the complete bundle to the owner. Until the owner records an explicit decision, J10 remains **NOT READY** and no public push, release build, or publication is authorized by this document.
