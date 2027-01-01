# J09 — APK field consistency review

**Disposition: NOT VERIFIED.** This review records binding fields that are missing or ambiguous between `j09-apk-identity-crosswalk.md` and B04's recorded artifact/retrieval evidence. It does not repeat fields already covered by the crosswalk.

## Missing or ambiguous bindings

| Binding field | Current ambiguity |
|---|---|
| Exact CI artifact object | B04 names run `53116465856` and attempted artifact names, but no artifact ID, immutable artifact URL/object URI, creation time or retained APK object exists. A successful upload step does not bind the log sidecar to a retrievable APK object. The crosswalk's generic artifact URI field should be populated with the actual object ID/URI and its artifact name, not only a run URL. |
| Run provenance tuple | The crosswalk groups run ID/URL/job, while B09 receipt separately requires artifact ID/name, creation/download timestamps and event ref. Preserve those as distinct fields, including run attempt where available, to disambiguate retries or multiple APK uploads from one workflow run. Current B04 has run ID/job metadata but not a complete artifact-level tuple. |
| APK-to-build-input link | B04 reports source commit/tree and lookup APK digest from the Masterplan, but the APK bytes are unavailable, so there is no cryptographic or retained receipt tying that commit/tree, recursive submodules, lockfiles, toolchain and target variant to those APK bytes. Keep `reported build source` distinct from `artifact-bound build inputs`; a source SHA in CI metadata alone does not establish the latter. |
| Artifact role and comparison set | The crosswalk lists `baseline`, `reference`, `rebuild`, and `candidate`, but does not require a `comparison_set_id` or identify which exact object plays each role. B04's CI #315 APK is a historical reference/baseline candidate; B09 compares reference vs rebuild; J02 compares installed baseline vs install candidate; J08/J09 use one candidate across dependency gates. Record role plus relation/set ID per object so a reference APK is not silently reused as a candidate or one receipt pair. |
| Reported vs recomputed values | B04 gives reported T32 package, ARM64, size and digest values, but has no APK bytes to recheck them. The shared identity must retain both `reported_*` and `recomputed_*` values with explicit verification status; never collapse the reported digest into `sha256_recomputed`. |
| Historical baseline release identity | B04 reports Telegram base `13.5.0 (74949)` and package `me.yumigram.app.web`, but neither is extracted from APK bytes. The crosswalk's general package/version fields do not state that expected historical values are metadata hypotheses until inspected. Keep reported base/version/package separate from observed manifest values. |
| Failed retrieval evidence | B04 records the successful log download and two failed artifact-name lookups. The crosswalk has no retrieval-result field for unavailable objects. For blocked identity, retain lookup command, timestamp, returned artifact list/error and the log object's own name/size/SHA separately; this establishes the retrieval attempt, not APK identity. |
| Device-install binding | J02 requires baseline/candidate hashes, package/version/signer/ABI and a device fingerprint, command/result, install source and canary receipt per attempt. The crosswalk's artifact identity fields do not bind an install row to its concrete device run. Add an explicit receipt/run ID→artifact role/SHA mapping in each J02 device record; keep device identity as run context rather than APK metadata. |

## Current evidence application

- CI #315 is a recorded successful workflow/job with reported APK lookup fields. The APK artifact itself is **not retrievable in the recorded B04 audit**, so its artifact ID/URI, bytes, recomputed size/SHA, observed manifest and signer remain missing.
- The downloaded `yumigram-build.log` has its own filename, size and digest. Those bind only the log and must not be used as APK bytes, checksum sidecar, or APK provenance proof.
- B09's receipt schema is the clearest artifact-object tuple, but every reference/rebuild field is still `NOT_RECORDED` or `NOT_RUN`.
- J02 and J08 describe the correct same-object binding rule but have no populated artifact IDs/hashes or device receipts.

**Result:** no claim that a reported T32 value belongs to verified APK bytes is supportable from the current record. Fill the object tuple and role/comparison relation only after immutable APK bytes with provenance are available; until then preserve all identity and device bindings as `NOT VERIFIED`.
