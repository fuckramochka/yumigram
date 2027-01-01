# B09 — reference and rebuild pairing checklist

**Current disposition: BLOCKED / NOT RUN.** This checklist joins the artifact-provenance, workflow-revision, toolchain, and byte-comparison requirements. It does not authorize retrieving, building, signing, installing, or publishing anything. No artifact fetch/build was performed while preparing it.

## Pair identity — fill before comparing bytes

The reference and rebuild must be entries in one receipt and point at the same declared build identity. Preserve APK bytes immutably and record:

| Field | Reference APK | Independent rebuild APK |
|---|---|---|
| Repository and source commit |  |  |
| Source tree hash |  |  |
| Recursive submodule paths and SHAs |  |  |
| Clean/dirty checkout status |  |  |
| CI run URL/ID, attempt, event, ref, producing job |  |  |
| Workflow path, workflow blob SHA, workflow revision |  |  |
| Artifact name and immutable artifact ID/URL |  |  |
| Artifact creation/retrieval timestamp and operator |  |  |
| Build target, Gradle task, variant/flavor |  |  |
| Input-manifest SHA-256 |  |  |
| APK byte size (recomputed) |  |  |
| APK SHA-256 (recomputed from bytes) |  |  |

For the documented T32 target, local Git binds `.github/workflows/build.yml` at commit `c350160e9194215f36eabc895b7c34a916b4791c` to blob `d210f7e8fa434de3a5003606f9fa5b111064c3a1`. The normal workflow artifact name is `Yumigram-arm64-v8a`; plugin-test uses `Yumigram-plugin-test-arm64-v8a`. The local checkout does not include raw Actions metadata for run #315 / ID `53116465856`, artifact IDs/retention, or APK/sidecar bytes. The masterplan reports #315 at T32, but that report is not itself the run API payload. Resolve the historical run artifact name and provenance from the run record before treating a reference as complete.

## Build-input manifest — require matching identities

Capture a sanitized manifest for both builds. It should include:

- `HEAD`, tree hash, recursive submodule status, repository dirty-state output, and source archive/checkout digest if used.
- Gradle task and target (`assembleAfatStandalone` for the normal app; plugin-test is a distinct target and must not be paired as equivalent).
- Gradle wrapper distribution URL and checksum; AGP version; JDK version/vendor; runner OS/image digest; Docker base image digest (not only the mutable tag).
- Android platform/build-tools, SDK command-line tools, app NDK, Media3 NDK, CMake, Rust toolchain and targets for every participating lock root, Python and package inputs, plus relevant environment/config flags.
- Hashes of all `Cargo.lock` files and other dependency lock/manifests actually consumed by the target. Record cache policy and prove the rebuild used a clean or isolated cache.
- Build command, environment variable names (redact values that are credentials), tool versions, stdout/stderr, exit status, and producing artifact path.

A version string alone does not pin a mutable image or downloaded package. Mark any unavailable immutable input identity explicitly as `MISSING`; do not call a matching APK hash a complete provenance pass if required input identity differs or is unknown.

## Byte-pair checks

1. Confirm both APK files are regular, non-empty files and preserve original bytes. Record `stat` size and independently compute SHA-256 for each. The co-produced `.apk.sha256` sidecar is only a transfer hint; verify it against bytes and do not use it as the independent result.
2. Require equal size and equal SHA-256. Optionally byte-compare files after the digest match. Do not unzip/repack, normalize ZIP timestamps, align, strip, or re-sign before the byte comparison.
3. Classify as `PASS` only if provenance/input identities are complete and equal **and** full APK bytes match. Unequal outputs are `FAIL`. Missing APK bytes, run metadata, input IDs, or required tools are `BLOCKED`/`NOT RUN`, never `PASS`.
4. A newer CI build is a new reference candidate; it cannot stand in for missing #315 bytes while retaining the old historical digest.

## Structural package and native checks

Perform after preserving originals and computing their hashes. Retain command versions, sanitized output, and exit codes for both pair members:

- `apksigner verify --verbose --print-certs`: signing schemes and signer certificate SHA-256. Never copy private key material.
- `apkanalyzer` manifest queries: application ID, version code/name, min/target SDK, permissions, and full manifest for exported components/providers/intent filters.
- List every `lib/<abi>/*.so`; compare the complete ABI set against the explicitly supported target matrix.
- For each native library: record ABI/path, ELF class/machine, GNU build ID, SONAME, `NEEDED`, load segments and alignment/page-size checks using pinned NDK tools. Bind symbols only when their archive and build IDs match the exact APK build.
- Compare package, signer, version, ABI and native-ELF fields between the pair and against the approved expected manifest. An exact byte match does not substitute for the required receipt fields.

## Receipt outcome and rerun rule

Use one immutable candidate identity (APK SHA-256) across B09 and dependent J08/J09 gates. Store reference/rebuild provenance manifests, both APK digests/sizes, sanitized inspection outputs, verifier version/source SHA, commands/exit codes, and a machine-readable receipt in an evidence bundle. Do not commit APKs unless repository policy requires it.

If either APK, build input, workflow revision, or approved target changes, create a new pair identity and rerun affected checks. Current known blockers include unavailable reference APK bytes, no raw #315 run metadata in the checkout, no local JDK/Gradle/Android SDK/NDK/CMake, no attached device, and no pinned immutable Docker image digest. Therefore the current result remains **BLOCKED / NOT RUN**; there is no reproducibility, signing, native-layout, install-over, or release claim.
