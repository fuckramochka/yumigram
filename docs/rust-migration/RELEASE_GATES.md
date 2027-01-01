# A09 — staged rollout and rollback policy

**Status: POLICY DRAFTED / NOT READY / NO ROLLOUT AUTHORIZED.** This document defines the gates for a future bounded Rust backend rollout. It is not release approval, does not enable a backend, and does not authorize publishing or installing a production candidate. Current release acceptance is blocked; there is no identified candidate APK or completed set of candidate-bound receipts.

## Scope and operating rules

- Roll out one named, bounded backend slice at a time. A release must identify its Java/native reference path, feature flag, owner, affected flows, supported package/flavor/ABI set, and data contract.
- Keep the established implementation available. `RUST_DEFAULT` still requires a working legacy fallback. Do not combine slice rollouts behind a global “Rust on” switch.
- Feature flags are device-local and default to `LEGACY` in production. Debug-only switches must not leak into production behavior. No automatic production rollout is permitted by this policy.
- Keep the data schema backward-readable by the legacy implementation throughout this rollout. Schema changes, destructive downgrade, forced data/cache clearing, and concurrent dual writes are outside this policy and block rollout.
- Use only consented owner/tester devices and synthetic or otherwise authorized test data. Any metrics are opt-in, minimized, and contain no message/media payloads, tokens, or private identifiers.
- Every result and decision is bound to one immutable candidate APK SHA-256. A rebuilt or re-signed APK is a new candidate and must repeat every artifact-dependent gate.

## Entry gates

Before the first staged install, the release owner and independent reviewers must record `PASS` with evidence for all applicable gates below. `PARTIAL`, `NOT VERIFIED`, missing evidence, or an unresolved severity-one/security/data-integrity issue blocks entry.

| Gate | Required evidence before first cohort | Current disposition |
|---|---|---|
| Candidate identity and provenance | Immutable APK bytes and provenance; source commit/tree and recursive submodule SHAs; toolchain/lockfiles; package, version, flavor, ABI, signer certificate fingerprint, APK SHA-256, packaged native inventory and build IDs. Candidate identity is the exact APK digest. | **BLOCKED** — `release-acceptance.md` has no candidate APK identity/provenance. |
| Functional parity and correctness | Completed route-level parity inventory for the slice; differential tests against the legacy oracle; relevant property/fuzz/error-boundary results; all affected user flows pass on the candidate APK. No silent behavior or data loss. | **NOT VERIFIED** — see G0–G4 in `release-acceptance.md`. |
| Device, performance, and compatibility | Candidate-bound physical-device evidence on the agreed device/API/ABI matrix, with same-device baseline comparison, raw samples, thermal/network conditions, and accepted regression budgets. Emulator/host-only evidence is insufficient where physical behavior is relevant. | **NOT VERIFIED** — no candidate-bound physical A/B receipt is recorded. |
| Security, privacy, and packaging | Candidate/source-bound permissions, exported components, native bounds/lifetimes, dependency/license/provenance, privacy, supported ABI, and 16 KB alignment review with findings dispositioned. | **NOT VERIFIED** — no complete candidate-bound report. |
| Install and rollback readiness | Prove install-over, update, feature disable, and the exact rollback path below on a dedicated device using synthetic state. Verify account/settings canaries and data readability; record device/build fingerprint and exact artifact hashes. | **NOT VERIFIED** — G7 has no APK pair or device receipt. |
| Operational ownership and approval | Named slice owner, release operator, independent QA reviewer, security reviewer as applicable, monitoring/stop authority, support contact, and dated explicit owner approval tied to the exact APK SHA-256. | **NOT APPROVED** — no owner acceptance recorded. |

The existing release review's G0–G9 matrix remains the full acceptance source. Passing this rollout policy does not waive any applicable release-acceptance gate or dependency. In particular, A09 dependencies A08, H08, I08, and J08 must have their required evidence before entry; a plan or source audit is not a pass.

## Staged sequence

Advance only after the current stage has a written receipt and the owner records a go decision for the next stage. The cohorts below are sequential and consent-based; this policy sets no unapproved cohort size or automatic percentage ramp.

1. **Preflight rehearsal.** Use a dedicated device and synthetic fixture to install the exact candidate over the supported baseline, exercise the affected flow, disable the feature flag, and execute the documented rollback procedure. Capture hashes, commands, results, and sanitized logs. No production cohort starts if any step is untested or ambiguous.
2. **Owner-controlled devices.** Install only on explicitly consented owner/test devices. Keep the candidate in `SHADOW_COMPARE` first where the slice is pure and safe: legacy output remains authoritative, candidate has no repeated side effects, and discrepancies are counted without payload capture. Move to `RUST_CANDIDATE` only after parity and device evidence support it.
3. **Named tester cohort.** Expand only to named, consenting testers with the same immutable APK and bounded feature flag. Provide a clear way to report failures and disable the slice. Review crash, correctness, support, and opt-in aggregate metrics before any next-stage decision.
4. **Broader availability decision.** This is a separate owner decision after the prior stages meet their observation period and success criteria, evidence is reviewed, and rollback materials remain available. This document does not authorize broad or automatic production rollout. Any change in APK, feature slice, schema, signing, or supported ABI requires a new review.

For each stage, record start/end time, cohort/device identifiers in a privacy-safe form, candidate SHA-256, flag mode, test coverage, observed failures, metric definitions and sample counts, reviewer, and decision. Do not claim success from missing reports or absence of telemetry.

## Stop and rollback triggers

Immediately stop expansion and return the affected slice to `LEGACY` when any of the following occurs:

- A reproducible parity mismatch, incorrect user-visible result, account/data isolation failure, corruption, or loss of user data.
- A crash, native load failure, crash loop, ANR, or material reliability regression plausibly linked to the candidate.
- A privacy/security issue, unexpected permission or data access, or diagnostics that expose payloads or identifiers.
- Regression beyond the pre-agreed, measured baseline budget, or evidence too noisy/incomplete to decide safely.
- The installed APK cannot be tied to the reviewed digest, the rollback package cannot be installed on the supported path, or a required gate receipt is invalidated.

The release operator records the trigger, affected exact APK SHA, scope, time, evidence, and action. Do not wait for a cohort-size threshold when correctness, safety, or data integrity is at risk. Freeze further distribution, disable the backend flag on affected devices, and follow the rollback procedure. A stop is not cleared until the cause is understood, the fix is reviewed, and a new exact candidate passes the invalidated gates.

## Exact APK and rollback policy

### Artifact custody

Retain immutable bytes for the approved baseline APK, candidate APK, and any prepared rollback APK in controlled evidence storage. For each, record filename, byte size, SHA-256 recomputed from the retained bytes, package/application ID, version name/code, flavor, ABI, signing certificate SHA-256 and signing schemes, build provenance, and retrieval/build time. Never treat a filename, CI message, historical checksum, or mutable URL as artifact identity. Do not commit signing keys or credentials.

Every device receipt must identify the installed APK SHA-256 and signer. Preserve sanitized output from `sha256sum`, `apksigner verify --verbose --print-certs`, manifest/package inspection, ABI inventory, and packaged-ELF/build-ID/alignment checks. Do not mix evidence across hashes.

### Rollback order

1. **Disable the bounded backend on the same installed APK**, returning to the legacy implementation. This is the primary rollback because Android may reject installation of an older APK whose `versionCode` is lower. Confirm the flag persists across process restart and the affected flow uses legacy behavior.
2. **If the installed APK itself must be replaced, install only a pre-reviewed rollback APK** with the same package/application ID and signing certificate, a version code accepted by Android's installer relative to the currently installed version, and a retained exact SHA-256. The rollback APK must contain the known legacy path, must be verified against the current candidate's data format, and must pass install-over and data-readability rehearsal on the supported device matrix.
3. **If neither path is safe**, halt distribution and escalate to the release owner. Do not uninstall, clear app data/cache, or force a downgrade to make installation succeed. Do not distribute an unsigned, re-signed, or unverified APK as rollback.

Any rollback APK built after the incident is a new artifact: identify and inspect its exact bytes and repeat the relevant signing, package, compatibility, and install/data validation before use. “Reinstall the old version” is not an acceptable procedure unless that exact APK is installable over the deployed version and the data compatibility path has been demonstrated. Do not assume same signing identity alone makes a lower version code installable.

### Required rollback receipt

Record the trigger and timestamp, affected candidate SHA-256, device/build fingerprint, current package/version/signer, selected rollback mechanism, rollback APK SHA-256 if used, exact commands/actions, flag state before and after, launch and affected-flow results, account/settings canary results, sanitized logs, and operator/reviewer. Mark each outcome `PASS`, `FAIL`, or `NOT VERIFIED`; retain failed attempts and do not describe them as successful recovery.

## Decision record template

Copy one record per stage and candidate; do not overwrite a prior decision.

```text
Slice / owner:
Stage / cohort and consent record:
Candidate APK SHA-256 / package / versionCode / signer SHA-256:
Source commit + tree / build provenance:
Feature flag and mode:
Entry-gate receipt links (all applicable G0–G9):
Baseline APK SHA-256:
Preflight install + rollback receipt:
Observation window / device matrix / sample counts:
Correctness, crash, privacy, support, and performance findings:
Open issues and disposition:
Decision: HOLD | STOP | ADVANCE
Decision owner / independent reviewer / date:
Next-stage approval (must be explicit and tied to candidate SHA-256):
```

## Current decision

**No rollout is authorized, and the rollout is not currently ready.** The repository's `docs/rust-migration/release-acceptance.md` says release acceptance is `BLOCKED / NOT APPROVED`: no exact candidate APK is identified, J08 is not satisfied, and candidate-bound artifact/device gates and owner acceptance are missing. Therefore no stage may start. Reopen this decision only with the required dependency receipts, a single exact APK identity, successful entry gates, a rehearsed exact rollback path, and explicit owner approval. This policy itself is not that approval.

## References

- `YUMIGRAM_RUST_MASTERPLAN.md` §§5, 10, 11, 16, 18: backend modes, fallback, consent-based staged rollout, artifact and release gates.
- `docs/rust-migration/release-acceptance.md`: current G0–G9 evidence scaffold and blocked verdict.
- `docs/rust-migration/adr/retirement.md`: legacy fallback and rollback-release requirements; no removal approval.
- `YUMIGRAM_RUST_BACKLOG.tsv`: A09 dependencies and deliverable.
