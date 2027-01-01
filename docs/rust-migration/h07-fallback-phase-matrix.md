# H07 — fallback by updater phase

**Status: design constraint only; H07 is not started.** The proposed Rust slice is pure bounded YUMPAT01 reconstruction. Java remains authoritative for app-private staging, package and signer policy, user confirmation, and installer handoff.

| Phase | Failure or condition | Route | Required guard |
| --- | --- | --- | --- |
| Selection, before Rust call | Rust capability absent, library not loaded, ABI/version handshake unavailable, or build does not export the entry point | Stay on the existing Java reconstruction path | Do not treat this as a patch-format failure; do not change caller-owned bytes. |
| Input capture, before staging | Input cannot be snapshotted or replayed exactly | Fail closed; do not invoke a second implementation on a partial stream | Java fallback is allowed only when the original base and patch can be reopened or retained byte-for-byte. |
| Input capture, before staging | Request cancelled, account/request token stale, or owner changed | Stop and return the cancellation/stale result | Do not restart the old request through Java; that would bypass the caller’s cancellation or freshness fence. |
| Pure reconstruction, before staging | Bridge/library infrastructure failure with no semantic result | Java reconstruction may be retried | Inputs must be replayable and unchanged; Rust must have had no filesystem or install side effect; retry once under the same request token. |
| Pure reconstruction, before staging | Candidate does not implement a format feature that the Java oracle accepts | Java reconstruction may be selected | Only after the shared corpus proves Java accepts this exact case and the candidate reports a distinct unsupported-capability result. |
| Pure reconstruction, before staging | Malformed/unknown format, wrong base, digest mismatch, invalid range/op, limit exceeded, underfill/overfill, or target digest mismatch | Return the semantic rejection; do not use fallback to turn it into success | These are patch-validation outcomes, not engine-availability failures. Mapped Java/Rust error parity must be established before integration. |
| Java-owned staging, after reconstruction bytes exist | Staging write, cancellation, cleanup, or base-recheck failure | Java importer owns cleanup and final result | No Rust cleanup or path mutation. A retry requires confirmed removal of the exact private staging file and a still-current request; no implicit publication. |
| Package admission, after reconstruction | Package, signer, version, min-SDK, split-APK, ABI, installed-base identity, or post-reconstruction base recheck fails | Reject in Java; do not fall back around the policy result | Rust output/digest cannot authorize or authenticate an APK. Keep the installed base unchanged and remove owned staging artifacts. |
| User confirmation and installer dispatch | User cancels, installer cannot resolve, URI grant/dispatch fails, or UI resumes | Stay with the Java/UI flow and report the actual state | Never auto-retry through another engine or claim that installer dispatch means installation succeeded. |
| Installer handoff / post-handoff | Installer opens, returns, or reports failure without confirmed installed package identity | Record handoff only; no fallback reconstruction | Verify installed package/version/signer independently before claiming update success. |
| Process-fatal Rust failure (`panic=abort`, crash, kill) | Process terminates | No in-process Java fallback is possible | This is a stop condition for the candidate; process-restart behavior needs a separate Android receipt. |

## Narrow fallback rule

Fallback is an engine-selection mechanism only for a recoverable infrastructure/feature-availability failure **before any staging or publication**, with byte-identical replayable inputs and the same live owner/request token. Cancellation, stale ownership, and semantic patch/policy rejections are terminal results. Once Java staging or policy checks begin, Java owns cleanup and the outcome; no alternative path may weaken that decision.

The distinction depends on a typed result that separates `Unavailable`/`UnsupportedByCandidate` from `InvalidPatch` and `PolicyRejected`. Do not infer fallback eligibility from a generic error string. Since H06 has no executed shared Python/Java corpus and H07 has no measured reason to move, this matrix does not authorize wiring or implementation.
