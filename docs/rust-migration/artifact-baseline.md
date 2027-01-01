# B04 — APK / ELF baseline

Status: **PARTIAL — CI confirms the APK build/upload steps succeeded, but the APK artifact is no longer retrievable through `gh run download`; only the diagnostic log was obtained.** This is not a release or signature verification.

## Reported T32 reference (from `YUMIGRAM_RUST_MASTERPLAN.md`, §1)

| Field | Reported value | Local evidence status |
|---|---|---|
| Source commit | `c350160e9194215f36eabc895b7c34a916b4791c` | Masterplan says verified; this checkout HEAD is newer/different only if the current baseline manifest confirms it. |
| Source tree | `fe844f9a3d520a5a073f98ded5bfcce105487af9` | Reported in masterplan; artifact-to-source reproducibility not established here. |
| Telegram base | 13.5.0 (74949) | Reported, not extracted from APK in this task. |
| Package | `me.yumigram.app.web` | Reported, not extracted from APK in this task. |
| ABI | ARM64 | Reported; no APK contents to inspect. |
| Signed APK size | 89,739,313 bytes | Reported; no local file stat. |
| APK SHA-256 | `2c251317f8fe14153a31538e051c8f10cad31e23fea857ebaa7aa70f80c8ee5f` | Reported; cannot recompute without artifact. |
| CI reference | GitHub Actions run #315, ID `53116465856` | `gh run view` reports completed/success, workflow `Build Yumigram`, exact `headSha` T32. The `Build Yumigram APK` job succeeded; “Find & list generated APK”, “Generate APK checksums”, and “Upload APK Artifact” steps succeeded. |

## Retrieval evidence (2027-01-01)

- `gh run download 53116465856 --repo fuckramochka/yumigram --dir /tmp/yumigram-ci315-artifacts` downloaded only `yumigram-build-log/yumigram-build.log` (401,215 bytes; SHA-256 `ac67e81189ee8216a522f4f3ceff4596e53c29a3047ded07d86a150345a3918f`). The log ends `BUILD SUCCESSFUL in 8m 6s`.
- Explicit attempts with artifact names `Yumigram APK` and `APK Artifact` both returned `no artifact matches any of the names or patterns provided`.
- Thus the CI control plane proves the workflow uploaded an APK at run time, but GitHub currently exposes no downloadable APK artifact by these names. The downloaded log is not a substitute for APK bytes, signer certificate, or ELF inspection.
- Local workspace search found no APK/AAB; packaged `.so` files in the repository are source-tree dependencies and cannot stand in for the reference APK.

## Missing evidence

- Exact APK file and its provenance from CI #315 or an owner-provided archive.
- Independently recomputed file size and SHA-256.
- APK signer certificate SHA-256 and signing scheme verification; do not inspect/export private signing material.
- Extracted manifest: application ID, version code/name, min/target SDK, supported ABIs, permissions, exported components, providers and intent filters.
- Every packaged native ELF: ABI/path, ELF class/machine, GNU build ID, SONAME, needed libraries, load segments and 16 KB alignment/page-size compatibility.
- Link from exact artifact to exact source/submodule/toolchain build inputs and reproducibility result.

## Inspection recipe (when exact APK is available)

1. Copy the APK into a controlled evidence directory; record source URL/job/artifact name, download timestamp and operator. Keep the original immutable. Never put signing keys, tokens or account data in the report.
2. Record `stat -c '%s %n' app.apk` and `sha256sum app.apk`; compare to the reported values above. Mismatch means a distinct artifact, not a reason to overwrite baseline facts.
3. Run `apksigner verify --verbose --print-certs app.apk` and retain output with certificate digests and scheme results only. Never use or print keystore credentials/private keys.
4. Run `apkanalyzer manifest application-id app.apk`, `apkanalyzer manifest version-code app.apk`, `apkanalyzer manifest version-name app.apk`, `apkanalyzer manifest min-sdk app.apk`, `apkanalyzer manifest target-sdk app.apk`, and `apkanalyzer manifest permissions app.apk`; also save `apkanalyzer manifest print app.apk` for component/exported/provider/intent-filter review.
5. List APK entries with `unzip -l app.apk`; extract only `lib/<abi>/*.so` into a temporary directory. For each library, record `file`, `llvm-readelf -h -n -d -l`, and `llvm-readelf -lW` output (or equivalent NDK readelf). Capture build ID, machine, SONAME/NEEDED and PT_LOAD alignment. Run the repository's supported 16 KB checker if present and retain command/version/result.
6. Tie results to `git rev-parse HEAD`, `git rev-parse HEAD^{tree}`, `git submodule status --recursive`, pinned SDK/NDK/AGP/JDK/Rust/CMake/Gradle and Cargo.lock. Compare with the CI job's exact source SHA and artifact digest. A successful build alone does not establish artifact identity.
7. Store sanitized outputs, command versions/exit status and APK digest in the evidence bundle; do not commit the APK unless repository policy explicitly requires it.

## Completion rule

B04 remains **PARTIAL** until an exact reference APK is obtained and all applicable fields above are independently verified. Next retrieval path: ask the artifact owner to provide the original CI #315 APK or an immutable archive/object URL plus provenance. Recompute its size/SHA before any inspection; reject a candidate that does not match the reported digest unless the owner explicitly identifies it as a different baseline artifact. The reported T32 values are lookup targets, not evidence of bytes currently present. Do not use this report to claim G0/G3/G7 or install-over compatibility.
