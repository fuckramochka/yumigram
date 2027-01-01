# G10 — media retirement review

**Decision: DEFER retirement; keep all current production media implementations and ownership paths.** No legacy media implementation is eligible for removal. No Rust media adapter is approved, wired, or demonstrated useful end to end. The safe no-op proposal for this checkpoint is to make no production media ownership or codec change while the G01–G09 evidence remains incomplete.

This is an evidence review, not a device acceptance result. No playback, recording, call, Surface, memory, or performance test was run for this review.

## Readiness map

| Gate | Current evidence | Readiness for retirement decision |
|---|---|---|
| G01 — voice / round baseline | `media-baseline.md` records source ownership and test boundaries. Its status is a static source audit; no device, codec, audio-focus, Bluetooth, background-service, or network interruption receipt exists. | **Partial.** Good ownership inventory, not runtime parity or stability evidence. Preserve `FileStreamLoadOperation`, `VideoPlayer`, and `MediaController` as current owners. |
| G02 — fixture corpus | Deterministic short WAV and individual PPM fixtures plus manifest/hash evidence exist. The PPMs are not a playable round-video/container fixture, and `media-soak-gate.md` says the corpus is not established as directly app-ingestible. | **Partial for host/synthetic checks.** Not sufficient for end-to-end playback or call acceptance. Prepare synthetic fixtures usable by the app before G08. |
| G03 — stream state model | Isolated Python simulation and five model tests are documented in `stream-state-model.md`. The report explicitly excludes actual Android/FileLoader/Media3 scheduling, descriptor replacement races, codec, network, and device behavior. | **Candidate-only.** It does not replace or justify retiring the Java stream owner. |
| G04 — range math | Isolated Rust arithmetic is in `range-math-candidate.md`; crate tests are reported 14/14, with no Java differential run. The candidate omits availability, replacement, wakeups, timeout, locking, and I/O errors. | **Candidate-only.** Not wired and not proof of stream equivalence. No reason to remove the existing range/read implementation. |
| G05 — playback owner stress | Nine-scenario matrix in `playback-owner-stress.md`; extracted-source/fake callback checks are described, but the required supported Android device run is absent. Surface identity and actual ExoPlayer/decoder lifecycle are not proven. | **Not satisfied.** Device lifecycle stress remains a blocker. |
| G06 — memory / Surface ownership | `surface-memory-ownership.md` is a source audit; it identifies View/Surface/Bitmap owners and race/leak risks. No actual leak, release-count, allocation, or Surface lifecycle measurements exist. | **Partial source review.** No memory/Surface retirement evidence. Keep Android resources and release ordering with current owners. |
| G07 — media adapter | `media-adapter-boundary.md` says proposal only, not owner-approved, implemented, or wired. G04 range math has no accepted I/O seam; D09 waveform lacks decoder-derived golden vectors, bounded snapshot agreement, and owner approval. | **Not ready / not wired.** No Rust adapter is eligible for default or retirement evaluation. |
| G08 — device soak | `media-soak-gate.md` records an empty ADB inventory on 2027-01-01 and a `NOT RUN / NOT SATISFIED` verdict. No exact APK, ingestible fixture, codec/network run, memory samples, or 45-minute soak receipt exists. | **Not satisfied.** Physical-device soak and exact artifact identity are absent. |
| G09 — recording / call compatibility | `record-call-compatibility.md` contains 11 source-backed scenarios; every row is `NOT RUN`. No live account, call, Bluetooth route, background, recording, or WebRTC path was exercised. | **Not satisfied.** Compatibility remains a test matrix, not a pass. |
| C09 — memory profile input to G10 | `media-memory-profile.md` is explicitly `NOT MEASURED`; no PSS, Java/native heap, RSS, energy, stalls, or playback measurements were collected. | **Not satisfied.** No baseline or candidate memory/performance comparison can support retirement. |

## Candidate disposition

| Existing or candidate component | Decision | Reason |
|---|---|---|
| `FileStreamLoadOperation` and current Media3/FileLoader read path | Keep authoritative. | Rust range math is only arithmetic and does not cover read/wait/wake/replace/EOF/close ownership. There is no approved adapter or Java differential proof. |
| Existing `VideoPlayer` / ExoPlayer route and `MediaController` playback, focus, routing, lifecycle | Keep authoritative. | G01/G05 source and test plans define these as owners; real codec, Surface, audio-focus, network, lock/PiP, and stale-callback compatibility remain unverified. |
| Existing recording path (`MediaController` → `AudioRecorderV2Controller` / `AudioRecordingSession` / native audio) | Keep authoritative. | G09 recording/focus/call interactions have no runtime receipts. No proposed Rust recorder or codec replacement is accepted. |
| Existing VoIP / group-call path (`VoIPService`, `NativeInstance`, tgcalls/WebRTC/system APIs) | Keep authoritative. | Call signaling, audio routes, Bluetooth, foreground service, camera/screen capture, and teardown are Android/native-owned. G09 has no authorized device/account evidence. No transport, codec, or WebRTC rewrite is in scope. |
| G03 stream model; G04 range arithmetic; D09 waveform kernel | Retain as isolated research artifacts only; do not wire or make default. | Their own docs state the limits and missing oracle/adapter/device gates. They do not establish an end-to-end benefit or complete contract. |
| Any proposed media Rust adapter/backend | No-op at this checkpoint. | G07 is not approved/wired; G08/G09/C09 are unsatisfied. Adding an adapter now would add a second execution path before parity and value are known. |

## Retirement / no-op determination

The evidence supports **no production retirement**. “No-op” here means defer adding or selecting a Rust media backend, not delete or bypass existing media code. Existing source stays in place and continues to own download/read, decode, recording, playback, calls, Android audio focus, MediaSession, Bluetooth, foreground service, Surface/Bitmap, callbacks, and teardown.

Do not remove the isolated candidates as part of this review; they are bounded research artifacts and do not alter production behavior. Do not mark G10 passed merely because the conclusion is “keep current code.” G10 remains **DEFERRED / NOT SATISFIED** until its dependency evidence is sufficient for an actual retirement review.

## Reopen criteria

Reopen G10 only after all applicable evidence is collected against the exact candidate artifact and current production baseline:

1. Close G01–G06 source/test gaps with exact-source differential and Android lifecycle receipts. Build app-ingestible synthetic voice, round-video and music fixtures with recorded hashes.
2. Obtain media owner approval for one narrowly bounded G07 adapter. Keep current implementations as default and fallback; establish precise output, bounds, owner generation, cancellation, error mapping and rollback behavior.
3. Run G08 physical-device soak on a supported ARM64 device with exact APK identity, 45-minute timeline, network recovery, memory samples, and retained logs. Invalid or skipped scenarios remain failures/NOT RUN.
4. Run applicable G09 record/call compatibility rows on disposable authorized accounts and supported route/API combinations, preserving focus, MediaSession, Bluetooth, foreground, WebRTC, Surface and teardown receipts.
5. Complete C09 matched baseline/candidate measurements including full bridge/snapshot/result cost, PSS/Java/native/RSS, stalls, drops, energy and regressions. Kernel-only timing is insufficient.
6. Retire a bounded legacy slice only if two stable release histories prove it is no longer called, supported ABI/device evidence is complete, rollback is tested, no exposed regression exists, and owners approve under `adr/retirement.md`. Otherwise retain legacy and record a no-op Rust decision for that slice.

## Review conclusion

At this snapshot, G10 has no basis to retire production media code or adopt a Rust backend. Preserve existing implementations and fallback routes pending G05/G08/G09 runtime receipts, G07 owner-approved wiring, and C09 measurements. The current evidence demonstrates an ownership map plus isolated candidate math/models, not media parity, performance improvement, or safe retirement.

## Sources

`YUMIGRAM_RUST_BACKLOG.tsv` G01–G10; `media-baseline.md`; `stream-state-model.md`; `range-math-candidate.md`; `playback-owner-stress.md`; `surface-memory-ownership.md`; `media-adapter-boundary.md`; `media-soak-gate.md`; `record-call-compatibility.md`; `media-memory-profile.md`; `player-kernel-integration-gate.md`; `adr/retirement.md`.
