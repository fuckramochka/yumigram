# G05 — playback owner stress matrix

Status: test design/source inventory only. No Android device is attached (`adb devices -l` was empty in the latest recorded C04 check); no device run or codec/network result is claimed.

## Existing evidence

- `Tools/media-stability-tests/README.md` lists actual-source synthetic checks for playback error ownership, voice visualizer callback retirement, and round-stream handling. It explicitly excludes real decoder, codec, network, crash-stack, and device behavior.
- `Tools/player-tests/PlaybackEnduranceTest.java` exercises a fake scheduled callback loop, cancellation, generations, and stale callback suppression. `PlaybackProgressTickerTest.java` covers ticker start/stop behavior.
- `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java` owns the ExoPlayer wrapper and exposes `releasePlayer`, `setSurfaceView`, and `setSurface` (`VideoPlayer.java`, around lines 1465 and 1541–1552).
- `MediaController.java` has multiple playback-owner release paths (e.g. around lines 2477–2513, 3114–3127, 3707–3751, 4253). Source presence does not prove all lifecycle orderings are safe.
- Round-video pure utility tests cover timeline, insets, MP4 timescale, and display logging; they do not run the actual Android player against a Surface.

## Required stress matrix

| Scenario | Drive | Required observation | Evidence type |
|---|---|---|---|
| Start → stop → start rapidly | Repeat voice/round playback before prior async release completes | Only current owner receives state/error callbacks; no old player resumes or publishes UI state | Device test + callback owner IDs |
| Surface attach/detach/recreate | Attach Surface A, detach, rotate/recreate to Surface B while prepared/playing | Old Surface is detached once; current player renders only to B; no stale Surface reference or crash | Device test, lifecycle log |
| Release racing decoder callback | Trigger stop/release while prepared, buffering, first frame, and error callbacks are pending | One terminal owner; callbacks after release are ignored; release is idempotent | Device test + deterministic callback hooks |
| Rapid message switch | A → B → C with A/B decode or download still pending | Final visible frame/error belongs to C; stale failures do not clear C or trigger its retry policy | Device test + synthetic stream test |
| Chat/PiP transition | Enter/exit PiP and move between chat/player views during playback | Exactly one active render owner; audio/video policy preserved; no duplicate listeners | Device test |
| Network interruption/recovery | Local and uncached remote voice/round, interrupt and restore network | Retry belongs to current message; no false success; old request cannot replace current content | Device/network test |
| Switch to music | Stop round/voice then begin music, also reverse order | Ownership handoff completes once; music is not paused by a stale media callback | Device test |
| Screen lock/unlock | Lock while streaming, unlock and resume UI | No duplicate owner/listener; callbacks remain attached to current playback generation | Device test |
| Repeated teardown | Repeat attach/start/pause/stop/release cycles | No leaked Surface/player/listener and no callback after owner retirement | Device soak + leak/native logs |

## Receipt fields

Record exact commit, APK SHA-256/package/version/ABI, device model/API/build fingerprint, app flavor, media fixture ID (synthetic/local or disposable test account), network profile, scenario/repetition, owner generation, Surface identity, event timestamps, observed result, crash/native log, and pass/fail. Never include real account media or credentials in artifacts.

## Gate

The current repository contains useful synthetic ownership checks, but no deterministic instrumentation harness for Surface identity across actual ExoPlayer lifecycle. Add such hooks/tests only after choosing a safe test seam. The matrix cannot pass until each applicable scenario runs on a supported Android device with an exact APK receipt; host source checks alone do not satisfy G05.
