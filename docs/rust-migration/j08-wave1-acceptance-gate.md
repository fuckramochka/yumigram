# J08 Wave 1 candidate acceptance gate

**Disposition: BLOCKED / NOT SATISFIED.** J08 cannot pass until A08/J05 candidate evidence, H08, G08, and B09 receipts all bind to one exact candidate APK SHA. This checklist is source/readiness planning only; no build, install, test, or device check was run.

## Required order

1. **Freeze a candidate identity.** Record source commit and tree, recursive submodule SHAs, workflow/job, build inputs, APK provenance, recomputed byte size and SHA-256, package/version/flavor, signer schemes/certificate, supported ABIs, and packaged ELF build IDs/alignment. B04/B09 are not satisfied: CI #315 APK bytes and an independent rebuild are unavailable.
2. **Close J04 before Wave 1 integration.** Run the applicable host, JVM, instrumentation and Android regression suites on the frozen base. Keep exact commands, tool versions, exit codes and known failures. Current J04 inventory has no execution receipts; the host is missing Java/Gradle/CMake/Android SDK and no device is attached.
3. **Satisfy J05 for any Wave 1 code included in the candidate.** A08 integration stays blocked until its accepted parent, A03/A04 ownership, concrete A06/B05 bridge and A07 selector, reviewed D-wave patch set, D05 lifecycle, C06 paired measurement, J04 baseline, full build and same-APK smoke are all present. J05 remains NOT RUN / NOT SATISFIED. It is a prerequisite when the J08 candidate contains Wave 1 changes; it does not replace H08, G08 or B09.
4. **Run H08 against the frozen APK.** Bind settings backup/restore, plugin dispatch and updater scenarios to the candidate SHA. Include fixture IDs/hashes, DEX/JVM/runtime result, before/after synthetic state canaries, device/API/build/ABI, commands/exits and sanitized logs. H08 has only source/checker inventories; candidate-bound runtime receipts are missing.
5. **Run G08 against the same APK.** On a supported physical ARM64 device, capture voice, round video and music across handoffs, network failure/recovery, PiP/lifecycle and teardown; collect memory samples for the required soak duration. Bind fixture hashes, owner events, raw logs and memory data to the exact APK SHA. G08 has a 45-minute checklist but no attached-device soak receipt.
6. **Complete B09 for that candidate.** Retrieve immutable reference bytes and provenance, build/retrieve the independent artifact, recompute hashes, compare bytes as required, and inspect package, signer, ABI, ELF and alignment. B09 is a gate design only; no matching APK pair has been verified.
7. **Audit the joined receipts.** Confirm that H08, G08, B09, J04 and applicable J05 receipts all name the same candidate APK digest and compatible source/build identity. Keep failures, skips and missing fields explicit; never combine evidence from different candidates.

## J08 receipt skeleton

```yaml
gate: J08
verdict: NOT_RUN # NOT_RUN | BLOCKED | FAIL | PASS
candidate_set_id: NOT_SET
candidate_apk_sha256: NOT_RECORDED
source_tree_and_submodules: NOT_RECORDED
package_version_variant_signer_abis_elf: NOT_RECORDED
J04_regression_receipt: NOT_RUN
J05_wave1_receipt_if_wave1_in_candidate: NOT_RUN
H08_receipt_same_candidate_sha: NOT_RUN
G08_receipt_same_candidate_sha: NOT_RUN
B09_receipt_same_candidate_sha: NOT_RUN
reviewer_and_date: NOT_RECORDED
limitations_and_skips: NOT_RECORDED
```

`candidate_set_id` must match the enclosing J09 bundle index. It groups the reviewed artifact set; `candidate_apk_sha256` still binds this gate to exact APK bytes.

**Current gate result:** no shared candidate digest exists, and each required product or artifact receipt is missing. J08 remains **BLOCKED / NOT SATISFIED**. Passing this checklist would not by itself approve a release; J09 and the full release acceptance gates remain separate.
