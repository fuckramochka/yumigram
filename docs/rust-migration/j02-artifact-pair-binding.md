# J02 — baseline/candidate artifact-pair binding

**Disposition: NOT RUN / NOT VERIFIED.** This is a receipt shape for future install-over evidence. No APK was installed and no device was used.

## Pair identity

Allocate one immutable `pair_id` per baseline/candidate comparison. Bind each role to its own retained bytes and manifest inspection; never record a digest copied from prose as a verified value.

| Field per APK | Baseline | Candidate |
|---|---|---|
| Artifact role and pair ID | `baseline` + same `pair_id` | `candidate` + same `pair_id` |
| Provenance object | Immutable URI or workflow run ID, attempt, job, artifact ID/name, creation/retrieval time and custodian | Same fields, independently populated |
| Byte identity | Filename, byte size, recomputed SHA-256, retained immutable bytes | Filename, byte size, recomputed SHA-256, retained immutable bytes |
| Build identity | Source commit/tree, recursive submodule SHAs, lockfile digests, dirty state, target variant/flavor and pinned toolchain versions | Same fields, independently populated |
| Observed package metadata | Application ID, version code/name, min/target SDK, flavor/variant and ABI set read from APK | Same fields, independently populated |
| Signing identity | Certificate SHA-256 and verified signing schemes from APK | Same fields, independently populated |
| Native payload | Packaged `.so` paths/ABIs and inspection summary, where required by the tested gate | Same fields, independently populated |

Before a real install-over run, compare inspected values and explicitly record: application IDs match; signer certificate SHA-256 matches; candidate version code is installer-compatible with the baseline; and the selected candidate ABI is supported by the device. Any mismatch blocks the run until the intended pairing is clarified. Do not infer package ID or signing identity from Gradle configuration or signing files.

The recorded T32 values (`13.5.0`, code `74949`, `.web` package and reported SHA) remain hypotheses from the historical record until APK bytes are inspected. The current checkout's configuration code `7494` is not itself proof of the historical APK code or its mapping.

## Install receipt binding

Each baseline seed, candidate install, preservation check, repeat and rollback is a distinct `run_id`, linked to the same `pair_id`. Every receipt must repeat both recomputed APK hashes, not just say “baseline” or “candidate.” Record the installed role/hash at each step so a log from one artifact cannot be attributed to the other.

```yaml
schema: yumigram.j02.install.v1
status: NOT_RUN # PASS | FAIL | BLOCKED | NOT_RUN
pair_id: NOT_SET
run_id: NOT_SET
iteration: NOT_SET # unique fresh synthetic state, e.g. 1 of 3
artifacts:
  baseline:
    provenance_uri_run_job_artifact: NOT_RECORDED
    filename_bytes_sha256_recomputed: NOT_RECORDED
    source_tree_submodules_locks_toolchain: NOT_RECORDED
    package_version_code_name_flavor_abi: NOT_VERIFIED
    signer_certificate_sha256_schemes: NOT_VERIFIED
  candidate:
    provenance_uri_run_job_artifact: NOT_RECORDED
    filename_bytes_sha256_recomputed: NOT_RECORDED
    source_tree_submodules_locks_toolchain: NOT_RECORDED
    package_version_code_name_flavor_abi: NOT_VERIFIED
    signer_certificate_sha256_schemes: NOT_VERIFIED
pair_checks:
  application_id_matches: NOT_RUN
  signer_certificate_matches: NOT_RUN
  version_code_install_compatible: NOT_RUN
  device_abi_supported: NOT_RUN
install_step:
  installed_role: NOT_RUN
  installed_apk_sha256: NOT_RUN
  install_source: NOT_RECORDED
  exact_command_and_exit: NOT_RUN
device:
  model_api_build_fingerprint_abi: NOT_RECORDED
  device_id_redacted: NOT_RECORDED
fixture_revision: NOT_RECORDED
canaries:
  before_receipt_ref_digest: NOT_RECORDED
  after_receipt_ref_digest: NOT_RECORDED
  comparison: NOT_RUN
launch_route_result: NOT_RUN
sanitized_log_trace_refs: []
failure_skip_notes: []
reviewer: NOT_RECORDED
```

For the baseline seed run, `installed_role` and `installed_apk_sha256` must identify the baseline. For the install-over run, they must identify the candidate, and the command must show `adb install -r` without uninstall/data-clear steps. The before/after canary references must share fixture revision and pair ID. Rollback gets its own run ID and artifact role/hash; it cannot inherit the candidate install result.

## Current binding gaps

- B04 does not currently provide retrievable baseline APK bytes or a complete immutable artifact-object tuple; the historical size/digest are not recomputed.
- There is no candidate APK identity or candidate provenance.
- No observed package/signer/version compatibility comparison exists for the pair; `7494` versus historical `74949` remains unresolved from bytes.
- J02's device receipt fields are still missing: pair/run IDs, both hashes, observed installed hash, device identity, command result, fixture revision and before/after canary references.
- No repeat or rollback run has an artifact-pair binding.

**Current result: NOT VERIFIED.** Populate this schema only from retained APK bytes and actual dedicated-device receipts. Do not perform installation as part of this note or treat a planned field as evidence.
