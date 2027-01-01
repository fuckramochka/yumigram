# G05 — playback-owner stress evidence audit

**Disposition: NOT RUN / NOT SATISFIED.** The current G05 artifact is a useful source inventory and nine-scenario test design. It does not meet the backlog requirement for Android lifecycle tests or prove playback-owner race safety.

## What the related evidence establishes

- G01 records static ownership: `FileStreamLoadOperation` handles stream I/O; `VideoPlayer` owns ExoPlayer preparation and callbacks; `MediaController` routes playback and uses `playerNum` as an async generation token. Its three documented regression scripts are synthetic/source-extracted checks, and no receipts were collected in that audit.
- G03 is a Python stream/player-generation simulation with five passing deterministic tests. It models range availability, wake/close/replacement and stale error ownership, but not Android scheduling, real player callbacks, surfaces, decoder behavior, or network/device state.
- G05 adds nine required lifecycle scenarios. The report says no Android device is attached and no codec/network/device run occurred. The listed host tests use fake callbacks and do not exercise the actual ExoPlayer/Surface lifecycle.

## Required scenarios and missing evidence

| Scenario | Evidence still needed |
|---|---|
| Rapid start → stop → start | Device callback trace with owner/generation IDs proving retired player cannot publish or resume |
| Surface attach/detach/recreate | Device lifecycle trace across rotation/recreation proving only current Surface is used and detached once |
| Release racing pending decoder callbacks | Deterministic Android callback hooks plus device receipt for prepared, buffering, first-frame and error teardown paths |
| A → B → C message switch during pending load/decode | Device playback result plus synthetic stream receipt showing stale A/B result cannot change C state or retry policy |
| Chat/PiP transition | Device receipt for single render owner, audio/video behavior and listener count |
| Network interruption/recovery | Local and uncached remote synthetic media receipt with network profile, current owner ID and retry outcome |
| Voice/round ↔ music handoff | Device callback/focus trace showing one completed handoff and no stale pause/resume |
| Screen lock/unlock | Device lifecycle receipt with current generation, listener ownership and resumed playback/UI state |
| Repeated teardown | Device soak/leak/native logs showing release counts and no callbacks after owner retirement |

For each applicable run, bind evidence to source revision/tree, exact APK SHA/package/ABI, device/API/build fingerprint, fixture ID/hash, network profile, scenario/repetition, owner generation and event timestamps. Keep crash/native logs and mark unsupported or unrun cases explicitly. The current G05 matrix's receipt fields already cover these identities; none has a populated run receipt.

## Gate and next step

First collect exact receipts for the three documented G01 synthetic scripts in a JDK 17+ environment, preserving command/output and their explicitly limited scope. Then add safe deterministic Android lifecycle hooks and run the nine G05 scenarios on a supported device using synthetic/local fixtures and the exact APK receipt. G03's five unit tests are not a substitute for these runs. Until then, keep G05 **NOT RUN / NOT SATISFIED** and do not infer safety from source presence or simulation results.
