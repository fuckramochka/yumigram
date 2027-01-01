# G09 — call and recording source map

Status: **NOT RUN**. This is a source-only map for the 11 rows in `record-call-compatibility.md`. No call, recording, route switch, or Android test was exercised. The map does not satisfy G09/G08.

| Rows | Source owners and useful seams | Source-level limit |
|---|---|---|
| R01, R03 | `MediaController.startRecording` / `startRecordingV2`; `AudioRecorderV2Controller`; `AudioCapture` (`AudioRecord` and encoder worker). `MediaController.callInProgress` and `VoIPService.isAnyKindOfCallActive()` feed recording guards. | Host seams can inspect controller/capture transitions; they cannot prove mic permission, usable capture, or exclusion during real telephony/VoIP. No matching instrumented receipt was found. |
| R02, R05 | `MediaController.requestRecordAudioFocus`, `checkAudioFocus`, focus-change listener; separate call focus and teardown in `VoIPService`. | Focus ownership spans MediaController and VoIPService. A source check cannot establish platform focus arbitration, ducking, route restoration, or duplicate-resume behavior. |
| R04, R10, R11 | `MediaController` selects and retires current message/player; `VideoPlayer` wraps ExoPlayer and exposes playback callbacks/Surface handoff. G05's nine scenarios are the nearest existing playback source test matrix. | No source-only test reproduces decoder timing, Surface destruction, callback races, or actual PiP/device behavior. Keep IDs tied to the selected message/player in any future receipt. |
| R06 | `TelegramMediaSession` owns one `MediaSessionCompat`, callbacks, selected-account state, and account-keyed music queues. | Existing source wiring is not an OS controller/headset test. No system MediaSession receipt or stale queue observation exists. |
| R07 | `VoipAudioManager` selects `setCommunicationDevice` on API 31+ and SCO on older Android; `VoIPService` owns registration/teardown. Recording/playback has separate `MediaController` route logic. | API source branches do not prove connected HFP/SCO/BLE devices, bidirectional audio, or route restoration. No route instrumentation receipt was found. |
| R08, R09 | `VoIPService` owns Android service/foreground lifecycle and private/group `NativeInstance` call state. Native signaling callbacks are gated around instance creation and stop/handover. | No host test proves service survival under OS background policy, live private/group setup, reconnect, camera, or native callback teardown. |

## Test and receipt boundary

- Relevant seams are Java owner/state methods and the G05 source matrix; they support targeted synthetic checks of policy and transition ordering only.
- No existing test in the inspected G09/G05 material binds recorder, player, call instance, account slot, focus change, and route device together for an Android run.
- Every R01–R11 row remains **NOT RUN**. Required proof still includes a candidate APK SHA, device/API, fixture, owner IDs, timestamped focus/route/state callbacks, and teardown result. Sensitive user call audio or signaling must not be attached to receipts.
- G09 still depends on G08's physical device soak. Source declarations, fake callbacks, and native ownership code are not evidence of runtime compatibility.
