# B04 — CI artifact source scope

**Disposition: source configuration supports build-time APK/checksum artifact upload; it does not establish currently retrievable bytes for CI #315 or independently verified provenance.** This pass reads the checked-in workflow and compares it with the existing B04/J02/J09 records. No artifact download or APK inspection was performed.

## What the workflow defines

- For the normal build target, Docker runs `:TMessagesProj_AppStandalone:assembleAfatStandalone`. For `plugin-test`, it runs `assembleAfatDebug -PpluginTest`.
- The workflow searches for generated APKs, then opens each APK to check required plugin libraries/SDK assets and runs `Tools/check_chaquopy_refs.py`. A missing APK or required file fails this validation step.
- Unless the target is `plugin-test`, `Generate APK checksums` writes a sidecar `*.apk.sha256` for each APK found.
- The upload step uses the exact name `Yumigram-arm64-v8a` for the normal target, or `Yumigram-plugin-test-arm64-v8a` for plugin-test. It includes both `*.apk` and `*.apk.sha256` under `TMessagesProj/build/outputs/apk/**` and fails if no files match.
- A tag release job downloads `Yumigram-arm64-v8a` and the changelog, then publishes the APK and checksum files as release assets. The workflow has no explicit native-symbol archive upload or build-ID pairing.
- The always-run diagnostic log is uploaded separately as `yumigram-build-log`.

## What this does and does not prove for #315

The source identifies the expected normal APK artifact name as `Yumigram-arm64-v8a`. The recorded #315 retrieval attempts mentioned `Yumigram APK` and `APK Artifact`, which do not match this checked-in workflow naming. That is a reason to distinguish the failed named lookups from a confirmed absence of the correctly named artifact; it does not establish that the artifact is still retained or that this exact workflow revision was used at run #315. The workflow source should be tied to the recorded run SHA before drawing that conclusion.

Even a successful upload step and checksum sidecar do not provide the APK bytes, prove that the sidecar was independently recomputed, verify signer or manifest contents, or establish ELF/build-ID/page-alignment evidence. The source's package checks prove only that required named runtime files were present and the Chaquopy reference checker returned successfully for the APKs processed by that run.

## Relation to the current gates

- B04 remains **PARTIAL** until the exact reference APK and provenance are obtained and the digest is recomputed from bytes. Check the correct artifact name against the run's workflow revision before stating that retrieval was attempted exhaustively.
- J02 remains **NOT VERIFIED**: no exact baseline/candidate APK pair or device install-over receipts exist. Workflow artifact configuration cannot substitute for install, data-preservation, or rollback evidence.
- J09 remains **NOT VERIFIED**: a CI upload definition does not supply candidate-bound G0–G9 receipts, signer/ELF results, reproducibility, or owner acceptance.

## Next evidence to collect

Use the workflow revision associated with CI #315 to confirm the job's artifact name and path. If the artifact remains retained, obtain the APK and sidecar with run provenance, preserve the original bytes, and independently record `stat` and `sha256sum`. If it is unavailable, record an owner-provided immutable archive URL and provenance. Do not treat the log or workflow source as a replacement for APK bytes.
