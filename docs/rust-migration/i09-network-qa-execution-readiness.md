# I09 — network QA execution readiness

**Disposition: NOT READY TO EXECUTE / NOT SATISFIED.** This is a readiness review of the existing I09 plan and I08/I02 evidence. No network connection, account, device, or test was used.

## Owner and privacy boundary

I08 records that the existing Rust MTProto engine owns sessions and transport; the C++ `ConnectionsManager` retains account-level request admission, DC/permanent-key ownership, and caller-visible error policy. I09 must exercise that installed path and Android push/reconnect behavior. It must not introduce a second transport owner or bypass the production reconnect path.

Use only a named authorized QA environment, one synthetic recipient and a controlled sender. Receipts should contain opaque fixture IDs and non-sensitive marker IDs/timestamps only. Never include credentials, FCM tokens, account identifiers, message bodies, or raw private logs. Keep ordinary Android battery/background/notification protections for primary cases. The current plan explicitly forbids force-stop, data clear, repeated marker sends to turn a miss into a pass, and undocumented push/reconnect bypasses.

## Case coverage and missing receipts

| Area | Required observation | Readiness / missing evidence |
|---|---|---|
| Candidate and device identity | Exact APK SHA-256, package/version/variant, signer, ABI; device model, fingerprint/API, ABI | No immutable APK or physical device receipt is identified. Every run must bind to the same candidate digest. |
| Test fixture | Authorized isolated synthetic recipient/sender IDs, test environment, preserved settings, clock sync | Accounts are not provisioned; authorization owner, fixture IDs, app-state snapshot and synchronized clocks are absent. |
| Foreground baselines | One marker each on Wi-Fi and mobile data; notification and chat timestamps | R01/R02 are NOT RUN. |
| Locked background intervals | 10/20/30/60 minutes, Wi-Fi and mobile data, three independent fresh-marker repeats per interval | R03–R10 are NOT RUN. No timestamped notification or foreground catch-up evidence exists. |
| Network transitions | Wi-Fi↔mobile, offline restore without opening, restore while foregrounded, cross-network restore; capture transition/reconnect and notification/chat order | R11–R16 are NOT RUN. Transition timing and adaptive longer intervals are not evidenced. |
| Offline delivery and reconnect | Send once while disconnected; restore without opening; separately observe notification and eventual in-app catch-up | No receipt establishes reconnect, catch-up, ordering, duplicate suppression, or an explicit miss. Offline push itself is not a required success condition. |
| Account/lifecycle privacy | Confirm the synthetic recipient owner remains stable; switch between synthetic owners, logout/relogin slot reuse, and late completion boundaries where safe within the approved scenario | I02 identifies stale callback, logout, slot reuse, and cross-account access threats, but these are static source findings. I09's current matrix does not itself prove owner-generation enforcement. Add clearly labeled synthetic lifecycle cases or attach the relevant candidate-bound I07/J08 receipt. |
| Diagnostics | Sanitized failure evidence with interval, network and app state; verify no tokens, account IDs, or marker body leakage | No logs exist. H09/I10 static reviews do not substitute for observed redaction on this candidate. |

## Gate sequence

1. Resolve I08 and G09 dependencies with candidate-bound evidence or explicitly record their continued NOT SATISFIED status; do not claim I09 coverage from those plans.
2. Register one immutable APK, source/build provenance, signer, supported ABI, and physical test device. Provision the authorized synthetic fixture and evidence destination without putting secrets in this repository.
3. Execute the exact R01–R16 matrix from `i09-push-reconnect-device-qa.md`, including all three repeats for each steady-network interval and offline cases. Preserve misses, interruptions, and excluded runs as receipts.
4. For account-switch/logout/slot-reuse validation, use synthetic owners only and bind the check to the same candidate. Record stale-result rejection at the effect boundary and cleanup behavior; do not infer this from a normal notification run.
5. Have an independent reviewer inspect sanitized logs, privacy handling, exact artifact binding, and incomplete/failing cases. Update I09 and the release matrix only from retained receipts.

## Pass boundary

The existing I09 matrix is a plan and empty receipt scaffold. At present there is no APK identity, device fingerprint, provisioned synthetic account, run timestamp, push observation, reconnect trace, or sanitized log. Therefore no push delivery, reconnect correctness, account isolation, privacy behavior, or reliability result is established. Keep I09 **NOT RUN / NOT PASSED** until all applicable runs and independent review are recorded for the exact candidate.

Sources reviewed: `i09-push-reconnect-device-qa.md`, `network-ownership-candidate.md` (I08), `security.md` (I02), `i10-security-review-preparation.md`, `release-acceptance.md`, and backlog I09 (`I08,G09`).
