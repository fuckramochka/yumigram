# G03 — stream state model

Status: isolated deterministic simulation; not an Android/FileLoader/Media3 implementation.

## Source facts used

- `FileStreamLoadOperation.open()` validates the requested offset, starts/attaches a `FileLoadOperation`, tracks offset and remaining bytes, and can switch to a completed local file (`TMessagesProj/src/main/java/org/telegram/messenger/FileStreamLoadOperation.java`).
- `read()` waits when the requested range is unavailable, can replace an operation, rechecks after replacement, ignores stale operation outcomes by using the current operation, and wakes through a one-shot latch. It does not busy-spin; the fallback wait is one second. A finished operation with a missing finalized file errors after five seconds.
- `close()` sets `opened=false` while holding `fileLock`, wakes a pending read, detaches the stream listener, closes the descriptor, and removes the stream registration. Thus late callbacks must not revive a closed stream.
- `VideoPlayer` increments `playbackPreparationGeneration` when preparing/releasing. Its error path captures both the player reference and generation; `ownsFailedPlayback` rejects stale player errors before recovery.

## Isolated artifact and checked properties

`Tools/rust-migration/g03_stream_model.py` models stream range/availability, wait/wake, operation replacement, bounded missing-final-file failure, close, and player generation ownership. `Tools/rust-migration/test_g03_stream_model.py` has five deterministic tests for range/EOF, close versus late notification, retired-operation notification, five-second failure bound, and stale player error.

Command run: `python3 -m unittest discover -s Tools/rust-migration -p 'test_g03_stream_model.py' -v` — 5 tests passed.

## Limits and next evidence

The simulator is an abstraction, not differential verification against Android classes. It does not model actual file descriptor rename races, Media3 callback scheduling, thread interleavings, codecs, surfaces, retry policy, account-scoped FileLoader behavior, or audio/video synchronization. Physical-device and Android lifecycle tests remain required before any Rust range kernel/adapter. No production code or transport logic changed.
