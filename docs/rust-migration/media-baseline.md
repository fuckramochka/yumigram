# G01 — voice / round-video baseline audit

Status: static source audit of `optimization` at `c350160e9`; no device run. This records behavior boundaries and existing evidence, not proof of end-to-end stability.

## Ownership and paths

- `TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java` is the Media3 `DataSource`/`FileLoadOperationStream` adapter. It opens a range load, waits for available bytes, handles file replacement as data arrives, reports incomplete EOF distinctly, supports interruption, and detaches its stream listener/closes the file on `close()`. This is an I/O lifecycle boundary, not a candidate to replace with a second downloader.
- `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java` owns ExoPlayer setup and media-source preparation. It has playback preparation generations and separate visualizer epoch/released state; the class exposes PCM and visualizer callbacks. Preserve callback thread, buffer, and release contracts if extracting pure computation.
- `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java` is the higher-level owner for voice, round video, music, playlists and player cleanup. `playerNum` is used as a generation token around async callbacks and cleanup. `playMessage` separates round/video from voice/audio routes; `cleanupPlayer` advances the generation when a player exists. Keep playback routing, Android audio focus/proximity/lifecycle and service ownership in this layer.

## Existing regression checks

`Tools/media-stability-tests/README.md` documents three scripts and their boundary:

- `check_round_stream.py` compiles and exercises exact production `FileStreamLoadOperation` with synthetic downloader/Android boundaries. It does not exercise a real decoder, network or hardware.
- `check_voice_visualizer.py` extracts exact `VideoPlayer` PCM sink and lifecycle methods into a Java harness; it can compare a candidate against a supplied baseline checkout. It does not cover full player, codec or device behavior.
- `check_playback_error_owner.py` covers error cleanup ownership and stale generation behavior with synthetic classes.

The README asks for device scenarios including local and uncached voice/round messages, sequential playback, seek, screen lock/unlock, rapid switching, chat/PiP transition, music handoff, network failure/retry, and optional native crash-report inspection. Those scenarios have not been evidenced by this source audit.

## Gaps before a baseline can be called complete

- No result receipts from the three scripts were collected for this audit.
- No physical Android device, codec, Media3 surface, audio focus, Bluetooth route, background service, or network interruption was exercised.
- Voice and round-video state transitions should be enumerated from callbacks and tested across owner changes; static generation checks do not prove every race.
- No latency, memory, playback stall, or battery measurements are present. Do not claim a Rust candidate is faster or more stable from this audit.
- Needed follow-up: run documented synthetic scripts in a JDK 17+ environment, retain exact command/output, then execute the README's device matrix against an approved APK and synthetic/local fixtures.

## Migration constraints derived from current ownership

1. Do not create a parallel media downloader or playback owner.
2. Any candidate must preserve stream range/read/close semantics and stale callback suppression.
3. Keep Android lifecycle, Media3, surfaces, audio focus and service interactions in their existing owners; evaluate only isolated pure kernels after profiling.
4. Keep evidence split between source-level tests, full Android tests, device runs and measured performance.
