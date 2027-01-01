# G10 — stable-release and deletion gate

**Current state: DEFERRED / NOT SATISFIED.** Existing reports define the evidence required for a future media-retirement proposal. No Rust media backend is wired, no bounded slice has an accepted end-to-end parity/performance packet, and no deletion is approved.

## Release sequence required for retirement

1. Name one bounded user-visible slice, its callers, owner, candidate replacement, and exact parity IDs. Preserve all unrelated media, recording, playback, stream, call, plugin and shared-engine owners.
2. Reach `RUST_DEFAULT` for that slice only after the applicable G04–G09 gates pass on the same candidate APK identity. The Java/native fallback remains available in this state.
3. For each of **two distinct stable production releases** after `RUST_DEFAULT`, retain a separate receipt with release/version/date, source tree and recursive submodule SHAs, exact APK SHA-256, package/flavor/signer/ABI/native inventory, exposure denominator and duration, and privacy-safe evidence that measures legacy calls for the complete slice. The evidence must establish zero legacy calls; absent telemetry, partial rollout, a call, or a mismatched artifact does not satisfy the gate.
4. Run and retain the applicable rollback and data-compatibility rehearsal with the exact retained APK, supported device/API/build, commands and exit codes, before/after synthetic canaries, launch/route/schema checks and sanitized logs. A flag-only fallback does not replace an install-over rehearsal where install-over is required.
5. Freeze the proposed removal change set after the two release receipts. Inventory all direct, reflective, JNI/native and build-variant callers; bind each source/symbol and replacement to the exact diff. Hash the binary patch and changed-path manifest. Bind the pre-removal `RUST_DEFAULT` APK and proposed post-removal APK to their exact digests and package/signing/ABI/native-symbol evidence.
6. Obtain independent parity, Android/API, native/build, QA/device and security/privacy reviews as applicable. The release owner then records an explicit decision against the exact post-removal APK digest and exact deletion-diff hash.

## Gate conditions

| Check | Required evidence | Current disposition |
|---|---|---|
| Scope and callers | One named slice; complete, reviewed caller/symbol inventory including dynamic and variant references | Preliminary media caller inventory only |
| Candidate acceptance | Applicable G04–G09 parity, lifecycle, fallback and bridge-inclusive performance receipts tied to one APK SHA | No integrated candidate; gates are helper/source plans or NOT RUN |
| Stable release 1 | Independent receipt proving full intended exposure and zero legacy calls for this slice | Missing |
| Stable release 2 | A second, non-overlapping stable release with its own exact APK and zero-call evidence | Missing |
| Rollback and data | Exact retained artifact and supported-device rehearsal with readable state and route checks | Missing |
| Exact deletion set | Immutable patch, changed-path manifest, hashes, replacement mapping, ABI and compatibility review | Missing |
| Independent decision | Required reviewers, unresolved finding disposition and owner approval naming exact post-removal APK SHA and diff hash | Missing |

## Decision rule

Do not infer zero calls from a missing event, unobserved path, source search or default flag. Do not combine telemetry from different APKs or releases. Any observed legacy call, incomplete exposure, unresolved compatibility/security finding, failed rollback, unbound receipt, or missing reviewer keeps the decision at `NOT READY`.

`RUST_DEFAULT` means the candidate is the selected backend while a working fallback remains. `RETIRED` is a later state, reached only after all conditions above pass. Two release receipts and the exact deletion review are mandatory for that transition. No removal is authorized by this checklist.

The plugin ABI facade, Telegram/native shared engines, unrelated media/call owners and all callers outside the named slice remain out of scope for a retirement diff.

Source cross-check: `g10-retirement-change-set-fields.md`, `g10-retirement-gate-crosswalk.md`, `a10-owner-review-checklist.md`, and `g10-criteria-crosscheck.md`.
