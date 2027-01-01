# B04 — Artifact provenance receipt fields

**Status: checklist only / NOT VERIFIED.** This records what a B04 evidence receipt must identify. It does not imply that CI #315 APK bytes are available or that the reported digest was recomputed.

## Required identity fields

| Area | Receipt fields | Current gap |
|---|---|---|
| Artifact bytes | Immutable local path/evidence ID, filename, byte size, independently calculated SHA-256 | CI #315 APK bytes are unavailable; size and digest remain reported baseline values. |
| CI provenance | Repository, workflow path, run ID and URL, producing job, artifact ID/name, creation and retrieval timestamps, event/ref, run conclusion, head SHA | Run #315 and reported successful job/steps are documented; artifact ID and downloadable APK are missing. |
| Source state | Commit SHA, tree SHA, clean/dirty status, recursive submodule SHAs, relevant lockfile hashes | T32 commit/tree are reported; no artifact-to-source linkage can be rechecked from APK bytes. |
| Build inputs | Gradle task, app ID/flavor/build variant, runner OS, container image digest, JDK, Gradle wrapper/distribution, AGP, SDK/build-tools, NDK, CMake, Rust toolchain/targets | Historical exact inputs are incomplete; mutable image tag/caches are not byte-level proof. |
| Package identity | Package/application ID, version code/name, min/target SDK, manifest digest, permissions, exported components/providers/intent filters | Reported package is `me.yumigram.app.web`; APK manifest is unavailable for inspection. |
| Signing identity | APK signing scheme verification result and signer certificate SHA-256 fingerprint(s) | No APK bytes available for verification. Never include keys or credential material. |
| Native contents | Supported ABI list; each `lib/<abi>/*.so` path, ELF class/machine, build ID, SONAME/NEEDED, PT_LOAD alignment/page-size result | No APK contents available; reported ARM64 is not an extracted inventory. |
| Reproducibility | Reference artifact SHA-256; independent clean rebuild SHA-256; build input manifest; verifier/tool versions and exit status | B09 has no reference APK or independently reproduced build comparison. |

## Receipt skeleton

```yaml
artifact:
  evidence_id: ""
  filename: ""
  bytes: null
  sha256_independent: ""
  obtained_at_utc: ""
  provenance_uri_or_owner_receipt: ""
ci:
  repository: "fuckramochka/yumigram"
  workflow_path: ""
  run_id: "53116465856"
  run_url: "https://github.com/fuckramochka/yumigram/actions/runs/53116465856"
  producing_job: ""
  artifact_id: ""
  artifact_name: ""
  event_ref: ""
  head_sha: ""
source:
  tree_sha: ""
  clean_checkout: null
  recursive_submodules: []
  lockfile_hashes: {}
build:
  task: ""
  flavor_variant: ""
  runner_os: ""
  container_digest: ""
  tool_versions: {}
package:
  application_id: ""
  version_code: ""
  version_name: ""
  min_sdk: null
  target_sdk: null
  manifest_sha256: ""
signing:
  verification_result: ""
  certificate_sha256: []
native_libraries: []
rebuild:
  sha256_independent: ""
  byte_identical: null
  verifier_version: ""
  exit_status: null
```

## Acceptance rule

Populate fields only from the exact APK, CI metadata, and preserved build outputs. Mark unavailable values `UNKNOWN` or leave them blank; never copy a masterplan lookup value into an observed field. The historical reported T32 digest is `2c251317f8fe14153a31538e051c8f10cad31e23fea857ebaa7aa70f80c8ee5f`, with reported size 89,739,313 bytes; both require recomputation from supplied bytes. B04 stays partial until identity, signer, manifest, and native-content fields are verified. B09 additionally requires an independently produced rebuild and comparison. J09 must bind all applicable acceptance receipts to the same exact APK SHA-256; CI success metadata alone is insufficient.
