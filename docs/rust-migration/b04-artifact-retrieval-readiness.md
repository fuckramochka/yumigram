# B04 — Artifact retrieval readiness

**Disposition: PARTIAL / NOT RETRIEVABLE in this checkout.** This note records the evidence already captured in `artifact-baseline.md`; it does not independently verify APK contents.

## Known from recorded baseline

- CI reference: GitHub Actions run **#315**, ID `53116465856`, workflow `Build Yumigram`, exact reported source SHA `c350160e9194215f36eabc895b7c34a916b4791c`.
- Recorded control-plane status: run and `Build Yumigram APK` job completed successfully; APK discovery, checksum generation, and upload steps reported success.
- Recorded T32 lookup values: tree `fe844f9a3d520a5a073f98ded5bfcce105487af9`; package `me.yumigram.app.web`; ARM64; 89,739,313 bytes; reported APK SHA-256 `2c251317f8fe14153a31538e051c8f10cad31e23fea857ebaa7aa70f80c8ee5f`.
- Recorded retrieval attempt obtained only `yumigram-build-log/yumigram-build.log` (401,215 bytes, SHA-256 `ac67e81189ee8216a522f4f3ceff4596e53c29a3047ded07d86a150345a3918f`); named APK artifact lookups returned no match. Local workspace search found no APK/AAB.

## Still missing

- The APK bytes themselves and an immutable provenance link to CI #315 or an owner-provided archive.
- Recomputed APK size and SHA-256. The reported digest is a target for matching, not current local proof.
- Signer certificate digest, manifest/package metadata, packaged ABI/native ELF IDs and alignment, and artifact-to-source/toolchain reproducibility evidence.

## Safe next step

Have the artifact owner provide the original #315 APK or an immutable object URL with provenance. Keep the supplied file immutable, record how and when it was obtained, then calculate size and SHA-256 before inspection. Continue only if they match the reported T32 values; if they do not, label it as a different artifact and preserve the original baseline report. Do not request or expose signing keys, tokens, or account data.

Until the bytes are available, B04 cannot be promoted to verified and cannot support APK identity, signer, ELF, install-over, or reproducibility claims.
