# J09 — final receipt flow

**Status: NOT RUN / BLOCKED.** This is an ordered handoff for collecting and reviewing J09 evidence. No APK was retrieved, rebuilt, installed, or released for this flow.

## Receipt sequence

Use one immutable `candidate_set_id`. Give each artifact and each execution a separate ID. The same final candidate APK SHA-256 must appear in every applicable candidate-bound receipt; a new APK hash starts a new set and invalidates prior candidate-bound receipts.

| Step | Owner / source gate | Produce | Stop condition |
|---|---|---|---|
| 1. Resolve source candidate | Build owner; B01/B04 | Clean source commit/tree, recursive submodule SHAs, lock hashes, workflow path/run/job/artifact ID, build task/variant/flavor and pinned tool versions. Record dirty state and unavailable fields explicitly. | No trusted source/workflow/artifact tuple, dirty or mismatched inputs, or unknown variant: mark `BLOCKED`; do not claim artifact provenance. |
| 2. Retrieve the reference bytes | Artifact custodian; B04 | Immutable reference APK, original workflow artifact identity, retrieval timestamp, filename/size, independently recomputed SHA-256 and retained checksum/inspection outputs. | If the run #315 APK bytes/artifact ID cannot be recovered and tied to its run, B04 stays `BLOCKED`. A later artifact is a new reference candidate. |
| 3. Inspect reference package | Build/artifact verifier; B04 | Package/version/min+target SDK/manifest, signer certificate fingerprint and verified schemes, full ABI/native-library inventory, ELF/build IDs and required alignment receipt. Keep reported historical values separate from observed bytes. | Any value copied from notes instead of extracted APK bytes is `NOT VERIFIED`. A mismatch against the declared candidate is `FAIL` or `BLOCKED` pending owner disposition. |
| 4. Rebuild independently | Independent build owner; B09 | Fresh clean checkout/input manifest, matching recursive submodules and toolchain/build inputs, independent APK bytes/size/SHA, exact command/tool versions/exits, verifier output comparing full signed APK bytes. | Missing reference bytes, mismatched input identity, unavailable inspection tools, or unequal APK bytes: B09 is `BLOCKED`/`FAIL`; do not normalize or re-sign before comparison. |
| 5. Bind the install pair | Device owner; J02 | One `pair_id`; separately identified baseline/candidate APKs and recomputed hashes; package/signer/version install compatibility; device/API/build fingerprint/ABI; unique `run_id` for baseline seed, each candidate install/repeat and rollback; command/exit and observed installed APK role/hash; before/after synthetic canary references. | Do not install if APK pair is not verified or signer/package/version/device ABI compatibility is unresolved. Candidate install must be `adb install -r` with no uninstall/data-clear. |
| 6. Collect integrated gate receipts | Gate owners; H08/G08 and other applicable gates; J08 | H08 settings/plugin/updater state and device results; G08 media soak/memory/network results; each with exact candidate SHA, fixture IDs/hashes, device, command/exit, raw sanitized evidence references and reviewer. Include J05/C04/C05/J03/J04 evidence when the candidate includes those surfaces. | Any missing H08/G08/B09 receipt or any different candidate SHA keeps J08 `NOT SATISFIED`. No gate inherits another gate's result. |
| 7. Review the release bundle | Independent reviewer + release owner; J09/J10 | One index mapping every receipt to candidate set/artifact ID/run ID/SHA, disposition of failures/skips/limitations, G0–G9 findings, rollback evidence, reviewer identity/date and explicit owner decision. | Missing digest binding, unresolved failures, `NOT RUN` gates or absent owner decision: J09 remains `NOT VERIFIED / NOT PASSED`, J10 is not ready. |

## Required bundle index

Store the index beside immutable evidence; do not store APKs or private credentials in git unless repository policy explicitly requires it.

```yaml
schema: yumigram.j09.flow.v1
status: NOT_RUN # PASS | FAIL | BLOCKED | NOT_RUN
candidate_set_id: NOT_SET
reference_artifact_id: NOT_RECORDED
candidate_artifact_id: NOT_RECORDED
candidate_apk:
  filename: NOT_RECORDED
  bytes: NOT_RECORDED
  sha256_recomputed: NOT_RECORDED
  package_version_variant: NOT_VERIFIED
  signer_certificate_sha256: NOT_VERIFIED
  abi_elf_alignment_receipt: NOT_RECORDED
source_build:
  commit_tree: NOT_RECORDED
  recursive_submodules: NOT_RECORDED
  lockfile_hashes: NOT_RECORDED
  task_variant_toolchain_manifest: NOT_RECORDED
receipts:
  B04_reference: NOT_RECORDED
  B09_reference_rebuild_comparison: NOT_RECORDED
  J02_pair_install_repeat_rollback: NOT_RECORDED
  H08_candidate_flow: NOT_RECORDED
  G08_candidate_media_soak: NOT_RECORDED
  J08_integrated_gate: NOT_RECORDED
  other_applicable_G0_G9: NOT_RECORDED
receipt_bindings:
  # One row per populated receipt above; never inherit the bundle-level identity implicitly.
  - receipt_key: NOT_RECORDED
    receipt_uri: NOT_RECORDED
    candidate_set_id: NOT_SET
    artifact_id: NOT_RECORDED
    run_id: NOT_RECORDED
    candidate_apk_sha256: NOT_RECORDED
same_candidate_sha_verified_across_receipts: NOT_RUN
failures_skips_limitations: []
reviewer: NOT_RECORDED
reviewed_utc: NOT_RECORDED
owner_decision: NOT_RECORDED
```

Each `receipt_bindings` row must point to the immutable receipt and repeat its candidate-set, artifact, execution, and APK-byte identities. Reference/rebuild comparison receipts also retain both artifact roles and digests in their own payload; the shared candidate SHA does not replace that pair.

## Field-name reconciliation

H08's compact row header calls the digest `candidate_sha256`, while the J08 bundle and this index use `candidate_apk_sha256`. Treat these as the same value only after verifying it was independently computed from the exact installed candidate APK bytes. For new receipts and the bundle index, use the canonical key `candidate_apk_sha256`; preserve the original H08 field in archived receipts and record the mapping in the index. Do not rename or reinterpret any populated receipt without validating its referenced APK hash.

## Current flow state

- B04: the recorded run #315 claims are not bound to retrievable APK bytes/artifact metadata in this checkout; the historical digest and size are still reported values.
- B09: no reference/rebuild APK pair or byte comparison exists.
- J02: no verified baseline/candidate pair, install, repeat, canary comparison or rollback receipt exists. The historical and current version-code values remain unresolved from bytes.
- H08/G08/J08: no candidate APK SHA is available to bind their required device/runtime receipts; J08 remains `BLOCKED / NOT SATISFIED`.
- Therefore J09 is `NOT VERIFIED / NOT PASSED`; J10 cannot hand off a releasable candidate. This sequence grants no release approval.
