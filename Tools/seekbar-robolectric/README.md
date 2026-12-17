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
