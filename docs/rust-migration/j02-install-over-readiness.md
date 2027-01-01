# J02 — install-over readiness

**Status: NOT RUN / NOT VERIFIED.** The existing `install-over-baseline.md` is a useful test plan, not an upgrade receipt. There are no verified baseline/candidate APK bytes or connected device in the recorded evidence, so J02's backlog DoD (exact APK identity and preserved settings/data on synthetic accounts) is unmet.

## Artifact identity to establish first

Retrieve immutable baseline and candidate APKs with provenance. For each, retain bytes and record recomputed SHA-256, package/application ID, version name/code, flavor, ABI, signer certificate fingerprint, signing schemes, and retrieval/build source. Inspect the APK itself with package/manifest and signature tools; do not infer values from Gradle configuration or historical notes.

The current plan records a source configuration version code `7494`, expected production `.web` suffix, and historical T32 values `13.5.0` / `74949`. It also records a historical checksum prefix/suffix, but no local APK bytes to recompute it from. These values do not establish the test pair. Resolve the version/application-ID mapping from actual APKs before install. Baseline and candidate must share application ID and signer. Keep any signing material private.

## Required device receipts

Use a dedicated physical ARM64 test device with generated state only. Each row needs exact baseline/candidate SHA-256 values, device model, Android build fingerprint/API, ABI, install source, command, result, and sanitized evidence path.

| Step | Required receipt |
|---|---|
| Baseline install and seed | Clean synthetic profile; baseline install/launch result; generated fixture revision; canaries for synthetic account-slot count, folder IDs, settings, player state, and database fixture digest. No database contents or personal account data. |
| Install over baseline | Exact `adb install -r` command and exit/result, with no uninstall or data clear; candidate launch result; package/version/signer/digest observed on device. |
| Data preservation | Before/after canary comparison for settings and generated state; schema/version and readability result; affected route smoke results (synthetic chats/folders, media index, and plugin/updater where in scope); sanitized filtered log evidence. |
| Repeatability | At least three baseline → candidate attempts on fresh synthetic state, each with artifact hashes and preserved/failed canaries. Retain failures and skipped checks. |
| Feature fallback | On the candidate APK, disable the bounded backend, restart the process, verify flag persistence and legacy-path behavior. Record exact flag state and route result. This is the primary backend rollback path. |
| APK rollback, if needed | Retained rollback APK SHA, same package and signer, installer-compatible version code, known legacy behavior, candidate-data compatibility, install-over rehearsal and post-rollback canary/readability results. Do not use unsupported downgrade flags or clear data as a substitute. |

If there is no authorized candidate feature flag yet, mark fallback proof `NOT APPLICABLE / NOT IMPLEMENTED`, not passed. J02 does not establish broad G7 coverage by itself: `.yumpatch`, repair and the rest of the upgrade matrix remain separate receipts where applicable.

## Current blockers and next step

- B04's exact CI artifact is unavailable in the current record; its historical checksum is not recomputable without bytes.
- No candidate APK identity/provenance is recorded; no same-signer pair or actual package/version relationship is verified.
- The prior J02 plan records an empty `adb devices -l`; no physical-device install, launch, canary, or rollback result exists.
- No synthetic account fixture receipt or before/after state digest exists.

Next, obtain owner-approved immutable baseline and candidate APKs, verify their package/signer/version/ABI from bytes, and attach one dedicated device plus synthetic fixture. Only then run the install sequence and fill the receipts. Until those steps complete, J02 stays **NOT VERIFIED** and no upgrade compatibility or data preservation claim is supported. This readiness note performed no install, device action, build, or test.
