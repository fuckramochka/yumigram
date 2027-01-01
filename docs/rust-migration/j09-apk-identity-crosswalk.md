# J09 — exact APK identity crosswalk

**Status: NOT VERIFIED.** This note aligns the APK identity fields required by J09, B04/B09, J02 and J08. It records no artifact inspection or device result.

## Identity fields shared by the gates

Every artifact-dependent receipt must bind to bytes, not a filename or a digest copied from prose. Record:

| Field | Required value/evidence |
|---|---|
| Artifact role | `baseline`, `reference`, `rebuild`, or `candidate`; do not conflate the roles. |
| Immutable location and provenance | Repository/workflow run ID and URL, job, artifact ID/name, retrieval time and custodian; or an owner-provided immutable object reference with provenance. |
| APK bytes | Filename, byte size, SHA-256 recomputed from the retained bytes. The SHA-256 is the candidate identity token used by dependent receipts. |
| Build inputs | Source commit and tree, recursive submodule SHAs, dirty state, lockfile digests, build target/variant/flavor, and pinned toolchain versions. |
| Package metadata | Application ID, version code/name, min/target SDK, flavor/variant and ABI set, inspected from the APK. |
| Signing identity | Signer certificate SHA-256 and verified signing schemes. Never include private signing material. |
| Native payload | Every packaged `.so` path/ABI, ELF machine/class, build ID, SONAME/NEEDED and load alignment/page-size result. |
| Inspection provenance | Tool name/version, exact command, exit code, sanitized output path and reviewer. |

For B09, retain this record separately for the CI `reference` and independent `rebuild` APKs, then record input identity match and full-byte SHA comparison. For J02, record separate `baseline` and `candidate` identities and verify compatible package ID and signer from both APKs. For J08/J09, all candidate-bound dependency receipts must name the exact same candidate SHA-256. One changed byte creates a new identity and invalidates artifact-dependent receipts from the old digest.

## Gate-specific use of the shared identity

| Gate | Identity relation it needs |
|---|---|
| B04 | Obtain the historical reference APK bytes and provenance; independently recompute size/SHA and inspect package, signer, ABI and native payload. CI success metadata is context, not proof of the bytes. |
| B09 | Compare the exact CI reference bytes to an independent rebuild with recorded, matching inputs; retain both APK identities and verifier receipt. |
| J02 | Bind install-over, canary preservation and rollback receipts to an explicit baseline/candidate pair, each with its own SHA, package/version, ABI and signer. |
| J08 | Bind H08, G08 and B09 receipts to one common candidate SHA and inspected package/signer/ABI/native inventory. |
| J09 | Use that candidate identity for the complete G0–G9 review and owner sign-off; do not combine receipts across hashes. |

## Missing evidence in this checkout

- **B04:** CI run #315 (`53116465856`) metadata says an APK upload succeeded, but the APK bytes were not retrievable in the recorded audit. The historical reported digest and size cannot be recomputed; package/signing/ELF inspection is therefore absent.
- **B09:** the reference/rebuild verifier is design-only. No retained reference APK, independent rebuild APK, input manifest, byte comparison or package/signer/native receipt exists.
- **J02:** no verified baseline/candidate APK pair or connected-device install-over, canary-preservation, repeatability or rollback receipt exists.
- **J08:** no candidate identity is set; H08, G08 and B09 do not have receipts tied to one common SHA-256.
- **J09:** the candidate identity table is still `NOT RECORDED`/`NOT AVAILABLE`; no gate receipt or sign-off can inherit an identity.

## Minimum receipt shape

```yaml
artifact_role: candidate
provenance:
  repository: NOT_RECORDED
  workflow_run_id_url_job: NOT_RECORDED
  artifact_id_name_or_immutable_uri: NOT_RECORDED
  retrieved_utc_custodian: NOT_RECORDED
bytes:
  filename: NOT_RECORDED
  size: NOT_RECORDED
  sha256_recomputed: NOT_RECORDED
build_inputs:
  source_commit_tree: NOT_RECORDED
  recursive_submodule_shas: NOT_RECORDED
  dirty_state: NOT_VERIFIED
  lockfile_digests: NOT_RECORDED
  target_variant_flavor: NOT_RECORDED
  toolchain_versions: NOT_RECORDED
package:
  application_id: NOT_VERIFIED
  version_code_name: NOT_VERIFIED
  min_target_sdk: NOT_VERIFIED
  abi_set: NOT_VERIFIED
signing:
  certificate_sha256: NOT_VERIFIED
  schemes: NOT_VERIFIED
native_payload:
  entries_build_ids_and_alignment: NOT_VERIFIED
inspection:
  tools_versions_commands_exit_codes: NOT_RECORDED
  sanitized_output_refs: NOT_RECORDED
  reviewer: NOT_RECORDED
```

**Disposition: BLOCKED / NOT VERIFIED.** Until the exact bytes and provenance are available, preserve the reported CI metadata as historical context only. Do not create a candidate identity from an unrecomputed digest, mix receipts across artifacts, or use this crosswalk as an approval.
