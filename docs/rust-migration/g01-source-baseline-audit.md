# G01 — fresh media source cross-check

**Status: source audit of `c350160e9`, matching the revision named in `media-baseline.md`. No runtime or device execution was performed.** This cross-check adds source details and tightens several ownership descriptions; it does not upgrade G01 to a runtime baseline.

## Findings against the existing baseline

### `FileStreamLoadOperation`

The baseline description is directionally correct: `FileStreamLoadOperation` implements both Media3 `DataSource` and `FileLoadOperationStream`, opens a `FileLoader.loadStreamFile` operation for the requested offset, queries downloaded availability before reading, wakes on `newDataAvailable`, and closes listener/file state in `close()`.

The following details matter for any future range-kernel boundary:

- `open()` rejects positions below zero or past `document.size` with `EOFException`; it captures `DataSpec.length`, starts transfer callbacks, and may open/seek a current file immediately.
- The read loop re-queries availability after asking `FileLoader` for a replacement operation. A replacement is installed while holding `fileLock`; the retired operation listener is removed and its current file descriptor is closed.
- A finalized path can replace a temp path while a read is active. The code opens/seeks the new path before closing the prior descriptor, caps remaining bytes by the originally requested length minus already transferred bytes, and then retires the old descriptor.
- Premature EOF for an incomplete download raises `EOFException`. A completed operation whose final file remains unavailable gets a five-second timeout. Active slow download has no equivalent fixed deadline; the wait wakes every second to recheck state.
- Interruption restores the thread interrupt flag and becomes `InterruptedIOException`. `close()` flips `opened` while synchronized, wakes waiters, removes the stream listener, closes the file, clears references and registry membership, and emits `transferEnded` only when it had been opened.

The existing baseline's phrase “reports incomplete EOF distinctly” is somewhat compressed: incomplete promised ranges that cannot be read throw `EOFException`; ordinary end-of-input is returned when no bytes remain or a finished operation reports EOF. Preserve this distinction and the bounded final-file failure path. G04's pure arithmetic cannot represent these lifecycle decisions.

### `VideoPlayer`

The baseline correctly identifies `VideoPlayer` as owner of ExoPlayer setup and Media3 source preparation. Source cross-check clarifies that:

- `preparePlayer` overloads increment `playbackPreparationGeneration`, update source/quality state, create or reuse the player, build the media source, and call `setMediaSource`/`prepare`.
- `onPlayerError` snapshots the failed `ExoPlayer` and generation and posts handling to the UI thread. `ownsFailedPlayback` requires both current player identity and generation equality before executing codec fallback/error handling. `releasePlayer` increments the generation and retires visualizer callbacks before releasing both player instances.
- `setSurfaceView`, `setSurface`, and `setTextureView` update the retained output and apply it to the live player. This is a surface ownership concern separate from range arithmetic and waveform math.
- `AudioPcmListener` receives `flush(sampleRate, channelCount, encoding)` and duplicated `ByteBuffer` callbacks from the playback-thread audio processor. Its contract is distinct from `MediaController.getWaveform(path)`, which decodes a complete Opus file in native code.

The baseline phrase “playback preparation generations” is accurate, but does not mean every VideoPlayer callback is guarded uniformly. The checked error path above is evidenced; do not infer complete callback race coverage from this field alone.

### `MediaController`

The baseline correctly calls `MediaController` the higher-level voice/round/music owner. `playMessage` routes message type and stream eligibility, reuses or cleans up owners, and coordinates player setup. `cleanupPlayer` increments `playerNum` when a media player exists before teardown. Selected callback paths capture `playerNum` and compare it before applying work; examples occur in voice/round setup and seek/restart callbacks.

This is not a blanket guarantee that every asynchronous callback is protected by one generation. `VideoPlayer.playbackPreparationGeneration` is a separate per-player guard, and some `MediaController` paths use identity, current-message checks, state checks, or other local policy. Audio focus state and proximity wake-lock behavior also live in `MediaController`; background/service and notification ownership spans its callers and connected service classes. The migration constraint remains to preserve these owners and their existing checks, not to assume a single token covers all work.

## Existing test boundary confirmation

`Tools/media-stability-tests/README.md` still scopes the three checks as synthetic/source-extracted checks, not real decoder, codec, network, hardware, or device results. It asks for local and uncached voice/round playback, sequence/seek, lock/unlock, rapid switching, chat/PiP transitions, music handoff and network failure/retry on Android. No receipts for those scenarios are present in the source baseline evidence reviewed here.

## Updated implications

1. Keep `FileStreamLoadOperation` authoritative for file/range availability, replacement, wakeup, interruption, EOF/error mapping and close. A pure range helper could at most replace arithmetic after exact differential evidence; it cannot change sequencing or state ownership.
2. Keep Media3 preparation, decoder callbacks, surfaces and release in `VideoPlayer`; keep message routing, selected generation checks, playback/service/audio-focus/proximity policy in their current owners.
3. Do not equate PCM in the live visualizer callback with PCM from full-file waveform extraction. They have different sources, lifetime and timing.
4. Treat all ownership statements as source evidence only. G01 still lacks collected harness receipts, full callback-route inventory, physical-device runs and latency/memory/stall/power measurements.

## References

`docs/rust-migration/media-baseline.md`; `TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java` (`open`, `read`, `close`, `newDataAvailable`); `TMessagesProj/src/main/java/org/telegram/ui/Components/VideoPlayer.java` (`preparePlayer`, `releasePlayer`, surface setters, PCM sink, `ownsFailedPlayback`/`onPlayerError`); `TMessagesProj/src/main/java/org/telegram/messenger/MediaController.java` (`playMessage`, `cleanupPlayer`, selected `playerNum` guarded callbacks); and `Tools/media-stability-tests/README.md`.
