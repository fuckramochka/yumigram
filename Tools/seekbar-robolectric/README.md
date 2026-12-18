# Optional offline API 30 seekbar event replay

Runs the existing instrumentation replay against the unchanged production
`YumiSeekBar` in Robolectric's instrumented AOSP API 30 framework. The only
project stand-in is `AndroidUtilities.dp(float)` with the original ceil
rounding and actual test context density, so the detached view does not load
the entire Telegram application. It uses real AndroidX Core ColorUtils and
Robolectric framework View/KeyEvent/MotionEvent/AccessibilityNodeInfo APIs,
without an ADB server, APK, TalkBack, or window. No frame rendering result
is asserted.

Provision once (roughly 570 MB including Maven; not part of CI). Use JDK 21.
From this directory on a host with Maven and network access:

```sh
mvn org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies
```

Put these Maven Central `org.robolectric:android-all-instrumented` jars in a
private directory, verifying the published checksums before use:

- `android-all-instrumented-11-robolectric-6757853-i7.jar` (executed API 30)
- `android-all-instrumented-16-robolectric-13921718-i7.jar` (compile-time Android resources)

Use Android SDK platform 36's `android.jar` for javac, and get the `core-1.16.0.aar`
from Google's Android Maven repository, same AndroidX Core version as the app.

```sh
export YUMI_ROBO_DEPS="$PWD/target/dependency"
export YUMI_ROBO_FRAMEWORKS=/path/to/private/framework-jars
export YUMI_ANDROID_JAR="$ANDROID_HOME/platforms/android-36/android.jar"
export YUMI_ANDROIDX_CORE_AAR=/path/to/core-1.16.0.aar
bash ./run.sh
bash ./run.sh 8be81a7e^   # intentional failure: pre-fix DPAD_RIGHT was not handled
```

The fixed replay should report `OK (1 test)`; it covers both LTR and RTL,
progress action routing, pointer owner/index reorder, system CANCEL, and a
fresh successful commit. The old view should fail specifically at
`right must seek, not jump focus`. Actual media playback, a screen reader,
keyboard focus traversal and physical-device behavior are separate tests.

### Picker focus and contrast

Run `Tools/seekbar-robolectric/run-picker.sh` with the same dependency settings,
an API 30+ compile jar, and the API 30 Robolectric instrumented framework
(`android-all-instrumented-11-robolectric-6757853-i7.jar`). Works on JDK 17.
Exercises the production focus helper with actual framework views and the
production contrast helper with AndroidX. Does not drive the picker activity,
capture rendering, or use a signed-in account.

## Full player dialog lifecycle (2026-12-17)

Same dependencies, same offline runner, no application APK:

```sh
bash ./run.sh --dialog
bash ./run.sh --dialog 555a5320c   # baseline: first frame and owner-close tests both fail
```

The harness compiles the production `YumiMusicPlayer.show` and
`syncFrameTicker` methods verbatim plus the exact account capture, global
observer register/remove, close branch and frame cleanup source lines.
It inserts them into a real Android framework Dialog, using a small synthetic
account-event bus and playing/paused flag in place of Telegram's application.
Current code should report `OK (2 tests)`: first frame without a second
play-state event, and paused-dialog closure with balanced registration,
idempotent dismissal and no stale reopen. This does not exercise the full
dialog hierarchy, production notification dispatch, or audio/decoder behavior.

## Full-player long-press seek

`bash ./run.sh --hold` compiles the production long-press method into a
framework Dialog/View/Handler harness with a synthetic media controller.
The replay checks ACTION_LONG_CLICK (exactly one step), physical hold repeats,
the brief hint and generation guards, track replacement, and dialog dismissal.
`bash ./run.sh --hold 3a606568` is a deliberate red baseline: the View reports
the accessibility action consumed, but the playhead is unchanged. Neither
replay tests a real audio decoder or a physical TalkBack session.

## Device-only audio position marks

With the same dependencies, run `bash ./run.sh --storage-marks` and
`bash ./run.sh --mark-gesture`. The first runs AtomicFile with the Android API 30
runtime and substitutes only application context/account configuration; it
checks owner isolation, exclusion from backup and bounded marks. The second
dispatches taps, a drag and cancellation on the production seekbar and asserts
exact mark milliseconds in both layout directions. Neither exercises the full
player, chat touch ownership, a real decoder, Cast or a signed-in account.

The mark-gesture replay also checks the accessibility actions on the real
seekbar View: only action-eligible marks are listed, the selected action sends
exact milliseconds, and an action issued after the mark set changes is rejected
until a fresh node snapshot is built. Fake labels/IDs are test resource stubs.
The in-chat controls and TalkBack service still require an installed app check.

Run `bash Tools/seekbar-robolectric/run-dock.sh` with the same offline
dependencies to exercise the real player dock views on API 30: their named
button role, independent keyboard/accessibility activation, one selected panel,
and stable caption dimensions under large text in dark and light themes.
The same command exercises the expanding dock at 320 by 360 dp, including its
non-sizing indicator and the measured height of all captions at 200% text.

Run `bash Tools/seekbar-robolectric/run-settings.sh` with the same offline
framework dependencies to measure the existing avatar shape choice in the
production Settings radio cell at 320 dp, in EN/RU/UK and app LTR/RTL. Theme
colors and radio decoration are stubs; the text layout and strings are real.

The rapid panel-toggle regression exercises the production indicator method
with the real AndroidX animation implementation. Set
`YUMI_ANDROIDX_SPRING_AAR` to the project-pinned
`androidx.dynamicanimation:dynamicanimation:1.0.0` AAR and
`YUMI_ANDROIDX_COLLECTION_JAR` to `androidx.collection:collection:1.0.0`, then run
`bash Tools/seekbar-robolectric/run-dock-motion.sh` with the dependencies above.

Run `bash Tools/seekbar-robolectric/run-mini-player-touch.sh` to replay touch
dispatch at two compact card widths against the production mini-player bounds.
This verifies isolated play and scrub targets, not a media session.
The settings suite also checks the real opt-in radio row at 200% text and
its reset to the regular valued layout after reuse in both directions.
