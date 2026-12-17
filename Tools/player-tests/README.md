# Yumigram player host checks

Run `bash Tools/player-tests/run.sh` with Java 17+ including the `jdk.compiler` module. This compiles and exercises the pure controllers and Java-17 parses their Android integration points. No build server, Android SDK, device, account, or network is used. Also run `python3 Tools/check_host_modules.py` for the existing cross-module smoke checks.

These checks do not typecheck the Android app against its dependencies and do not prove ExoPlayer, audio routing, UI gestures, or playback on a phone. After building the APK, verify on-device:

1. Start track A in a queue. Drag the seek bar and change track via media controls before releasing; track B should retain its own position. Repeat with a held skip button, and with an interrupted drag. Try TalkBack's progress action separately.
2. Interrupt networking mid-track and wait at least five seconds. While the decoder buffers, timestamps and lyrics should not advance. Resume the stream, change speed, seek back to zero, and check the app resumes updating at the actual decoder position.
3. Set **End of current track** on a local or streamable track. Let it end naturally, then start it again. Set it again and manually skip to B, then cross a cast/source switch; B or the cast session must not be paused. Confirm ordinary minutes-based timers independently.
4. Open a long local track with a saved resume position, then immediately seek to zero while it is preparing. Confirm zero is honored when duration becomes available. Repeat offline against one cached item and one uncached item; the uncached item must not fake a successful seek.
5. In a separate test account, open the music library with local favorites; verify the sheet stays responsive and results correspond to that account. Change account while a library load is in flight. Leave roaming/music preload disabled and check no speculative next-file download starts; opt in and verify forward, reversed, repeat-one, and explicitly forced loop cases.
