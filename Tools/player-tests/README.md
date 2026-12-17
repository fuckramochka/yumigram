# Yumigram player host checks

Run `bash Tools/player-tests/run.sh` with Java 17+ including the `jdk.compiler` module. This compiles and exercises the pure controllers and Java-17 parses their Android integration points. No build server, Android SDK, device, account, or network is used. Also run `python3 Tools/check_host_modules.py` for the existing cross-module smoke checks.

These checks do not typecheck the Android app against its dependencies and do not prove ExoPlayer, audio routing, UI gestures, or playback on a phone. After building the APK, verify on-device:

1. Start track A in a queue. Drag the seek bar and change track via media controls before releasing; track B should retain its own position. Repeat with a held skip button, and with an interrupted drag. Try TalkBack's progress action separately.
2. Interrupt networking mid-track and wait at least five seconds. While the decoder buffers, timestamps and lyrics should not advance. Resume the stream, change speed, seek back to zero, and check the app resumes updating at the actual decoder position.
3. Set **End of current track** on a local or streamable track. Let it end naturally, then start it again. Set it again and manually skip to B, then cross a cast/source switch; B or the cast session must not be paused. Confirm ordinary minutes-based timers independently.
4. Open a long local track with a saved resume position, then immediately seek to zero while it is preparing. Confirm zero is honored when duration becomes available. Repeat offline against one cached item and one uncached item; the uncached item must not fake a successful seek.
5. In a separate test account, open the music library with local favorites; verify the sheet stays responsive and results correspond to that account. Change account while a library load is in flight. Leave roaming/music preload disabled and check no speculative next-file download starts; opt in and verify forward, reversed, repeat-one, and explicitly forced loop cases.

### Music library search and tabs (offline)

Run `bash Tools/player-tests/run-library.sh` with JDK 17 on PATH. It compiles
and runs the real dialog projection/lifecycle helper with synthetic rows. The
100-track scenario checks one metadata read per field per load, no metadata
reads during editing, preserved playlist order, sorted groups and rejection of
stale tab/dismiss callbacks. The elapsed numbers cover host projection only;
they exclude Android DiffUtil, binding/layout, and device frame times.

Device follow-up: use 100 local favorites, type and clear a query rapidly while
switching between Favorites, Downloads, Artists and Albums, and open a named
playlist from Albums. Confirm the last query wins, playlist order stays intact
with no stale selected tab, and closing/reopening the dialog cannot show a
previous load. Record a frame trace before claiming responsiveness on weak
hardware.

### Accessible queue edits (offline)

`bash Tools/player-tests/run-queue-accessibility.sh` tests actual queue
action binding, valid directions at the first/last row, active-track
protection, recycled holders and stale live queues, and the same
`PendingQueueRemoval` Undo. It also syntax-checks the native queue view.
This does not exercise Android's accessibility event delivery.

On an Android device with TalkBack: focus an upcoming row and open its
Actions menu. Try moving it up/down and removing it, then choose Undo.
Confirm the active row has no edit actions and tapping another row still
plays it. With an action menu open, change playback or scroll/recycle the
row; a stale action must never edit a different track.

### Full player playback interruptions and selected-account changes (device)

Use two disposable signed-in accounts and a locally available track in A.
1. Open the full player directly from the mini player. Pause/resume from
   the system notification while the dialog remains open. Check that the
   button and cover scale follow playback, the elapsed time and lyrics stop
   advancing while paused, and the clock reanchors without rebinding the
   cover simply for a pause. Close the dialog and check the mini player's
   button/position; reopen and try next/previous from the notification.
2. Test a local wired output disconnect and a second app requesting permanent,
   transient, or duckable audio focus. Check that the UI follows the actual
   paused/playing state. Do not require automatic resume on every focus gain:
   Telegram's audio policy still owns recovery, not the full player.
3. While either paused or playing, switch from A to B with the directly shown
   dialog still visible (e.g. drive the account change through a second window/
   app entry on a test tablet). The old full-screen cover and controls must
   close even if the transport still has A; no new pause, resume, or seek
   should be sent by the dialog. Switch back and reopen for the current track.
   Repeat using one dialog opened from the mini player and one from the music
   library. This account-switch check requires real signed-in UI coverage.
