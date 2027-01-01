# G09 — receipt owners

All rows remain **NOT RUN**. This map assigns who should produce evidence and who can observe it after an authorized device run; it does not name a currently approved owner.

| Row | Producer | Independent observer | Privacy-safe receipt |
|---|---|---|---|
| R01 | Disposable-account tester + `MediaController` recorder owner | Android QA | APK/device IDs, fixture hash, opaque recorder ID, start/stop/result/resource counts; no audio bytes or chat identifiers. |
| R02 | Tester + recording/music owners | Android audio QA | Preference state, opaque player/recorder IDs, timestamped focus transitions, terminal states; no media content. |
| R03 | Tester + call/recording owners | Android QA | Synthetic call kind, opaque call/recorder IDs, focus and state transitions, denial/stop result; no phone number, account ID, signaling, or audio. |
| R04 | Playback tester + `MediaController`/`VideoPlayer` owners | Android media QA | Opaque player/message IDs, command sequence, callback owner/generation, seek/progress/error/end states; no message text or media bytes. |
| R05 | Tester + `MediaController` and `VoIPService` audio-focus owners | Android audio QA | Ordered owner transitions and focus gain/loss/abandon events with monotonic timestamps; no conversation or call content. |
| R06 | Tester + `TelegramMediaSession` owner | Android integration QA | Transport action, selected opaque account slot, queue generation/count, resulting player state; no title, artist, or queue item identifiers. |
| R07 | Tester + `VoipAudioManager`/`VoIPService` owners | Android device QA | API level, abstract route class (speaker/wired/Bluetooth), selected-device type, reconnect/end transitions; redact device name/address and audio. |
| R08 | Tester + `VoIPService` owner | Android lifecycle QA | Screen/lock/background phase, foreground-notification state, opaque call state, resume/teardown timestamps; no notification text or caller identity. |
| R09 | Disposable-account tester + `VoIPService`/native call-engine owner | Independent VoIP QA | Private/group mode, opaque call/instance IDs, reconnect/mute/end transitions and callback-after-stop counts; no peer IDs, SDP, ICE, signaling, or media. |
| R10 | Tester + VoIP capture/Surface owners | Android graphics QA | Opaque Surface generation, attach/detach/release counts, capture permission state and audio-call state; no screenshots or captured frames unless separately approved and scrubbed. |
| R11 | Test harness + recorder/player/call lifecycle owners | Independent QA reviewer | Injected fault label, opaque operation IDs, terminal event order/count, stale-callback count and cleanup result; no stack payloads with user data or native call dumps. |

## Common receipt envelope

Bind each receipt to source HEAD/tree, APK SHA-256 and signer, ABI, device/API/build fingerprint, fixture hash, scenario ID, repetition, timestamp, and disposition. Prefer opaque run-local IDs over account, chat, peer, message, headset, or file identifiers. Keep raw audio/video, message metadata, credentials, signaling, and device addresses out of the report. The producing owner records the observed events; the independent observer checks completeness and whether the artifact/scenario match. Both roles remain unassigned until the project owner names them.
