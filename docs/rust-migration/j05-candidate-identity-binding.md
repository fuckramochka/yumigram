# J05 — candidate identity binding

**Disposition: NOT RUN / NOT SATISFIED.** No immutable Wave 1 candidate APK or candidate SHA is recorded, so J05 cannot bind lifecycle, performance, regression, build, or smoke evidence to one artifact.

## Required candidate tuple

For one candidate, retain all of these together:

- source commit and source-tree identity, dirty-state declaration, recursive submodule SHAs, and lockfile digests;
- workflow run, attempt, job, artifact object ID/name or immutable URI, retrieval time, and custodian;
- recomputed APK byte size and SHA-256;
- target, flavor/variant, package ID, version code/name, signer certificate SHA-256, signing schemes, and supported ABI set observed from the APK;
- every packaged native library path/ABI and ELF build ID, plus inspection commands, tool versions, exit codes, and sanitized receipt references.

Keep `reported` CI or masterplan values separate from `observed` values recomputed from retained APK bytes. An artifact name or historical digest alone does not establish identity.

## J05 evidence binding

Each J05 receipt row must repeat `candidate_apk_sha256` and reference the artifact-object tuple above. It must also retain its own evidence identity:

| Receipt | Required linkage |
|---|---|
| D05 lifecycle | Candidate SHA, exact source/fixture hashes, commands and outputs, host/device environment, per-scenario result and retained artifacts. |
| C06 A/B | Candidate SHA and separate baseline SHA; same device/profile/corpus; raw trace/sample references; invalid-iteration reasons and paired metrics. |
| J04 regression | Source/tree/submodule identity, pinned toolchain, exact commands/exits, and applicable candidate artifact identity for APK-dependent checks. |
| Build | Candidate SHA, build inputs, exact variant, command/exit, package/signing/ABI/ELF inspection. |
| Smoke | Same candidate SHA as the build receipt, device/API/ABI, commands, flows, fixture identity, logs and outcomes. |

Do not combine receipts if the candidate digest, source tree, fixture, or device-control conditions differ. A changed APK byte means a new candidate identity and requires affected receipts to be repeated.

## Current evidence

- B04's CI run #315 metadata reports an APK upload and a historical digest, but the APK bytes were not retrievable in the recorded audit. No recomputed APK size/SHA, observed manifest, signer, or ELF inventory exists.
- B09 has no retained reference/rebuild byte pair or independent comparison.
- J02 has no verified baseline/candidate pair or install/rollback device receipt.
- J08 has no common candidate digest tying H08, G08, and B09 receipts together.
- J05 has no candidate APK build or same-APK smoke receipt. D05, C06, and J04 are plans/readiness inventories rather than candidate-bound execution receipts.

The candidate tuple therefore remains `NOT_RECORDED`; all dependent J05 criteria remain `NOT RUN`. This crosswalk does not create an identity from the reported T32 digest and does not issue a Wave 1 verdict.
