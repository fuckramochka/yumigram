# Offline host smoke

Run the same complete offline matrix as CI from the project root. Put JDK 17
on `PATH` and provide existing JUnit 4.13.2, Hamcrest Core 1.3 and org.json
20240303 JARs:

```sh
HOST_JUNIT_CLASSPATH="/path/to/junit.jar:/path/to/hamcrest.jar:/path/to/json.jar" \
  bash Tools/run_host_checks.sh
```

The separate `Yumigram host checks` workflow calls this runner on `master`
pushes after verifying its pinned test JARs, without initializing Android
submodules or publishing anything. The matrix includes the player, profile
toggle, artwork, badge tap/accessibility/contrast/motion/preview, queue gestures,
resource/localization checks, and the JUnit allowlist below. The same gate now also runs the Glass fallback policies, Standard Settings page
switch, Yumi Spaces folder identity, MD3 dock sizing, profile-photo text contrast,
large-font previews, searchable music library and guarded queue actions. Some tests
exercise real pure Java code against synthetic inputs; others inspect Android
wiring, not live activities. The retained-dialogs compose regression runs the
production visibility and rebuild logic with surrogate buttons on the JVM. A separate retained-folder fixture checks owner identity, stable folder IDs and fallback when a folder disappears. The Studio fling fixture checks the production logical-page resolver for left-to-right and right-to-left tab layouts. It does not inject Android touch input. The picker APK guard checks the arm64 shared C++ runtime in the actual isolated target before handing it to ADB; its fast archive/ELF fixtures do not execute JNI. The screenshot/ADB guard and APK-localization
fixtures use synthetic data, no emulator, APK, production key or account.
Standalone isolation fixtures exercise delayed system services, reject active default or specific routes, and distinguish guest-kernel failures from ADB transport failures. The disposable Ethernet branch rejects unexpected privilege, images and remaining routes; it never edits host networking. The no-APK preflight fixture drives the shared shell entry point against command fakes, checking the master Interface-only restriction and that boot/route verification never calls signing or installation. It does not run Android. No standalone publisher or device/network tests are called.

`check_host_modules.py` needs Python 3, OpenSSL, and a Java 17+ runtime with the
`jdk.compiler` module. It writes only to a temporary directory. It executes
actual Java style geometry, player queue/clock/lyrics and TikTok link/album
logic; invokes the same SVG compiler as Gradle, checks deterministic output
and rejection of duplicate parts, and instantiates the three generated badge
designs on the host. Only the Android draw object's constructor is substituted:
the test does not draw badges or launch Android.

It also exercises the real badge registry publisher and OpenSSL signature code
using a new temporary key and an in-process fake GitHub transport. Grant,
revoke, duplicate/no-op, a concurrent edit/retry, and rejection of a changed
payload are checked without calling `gh`, reading an account token or touching
the actual badge registry.

## Actual JVM unit tests

```sh
HOST_JUNIT_CLASSPATH="/path/to/junit.jar:/path/to/hamcrest.jar:/path/to/json.jar" \
  bash Tools/run_host_junit.sh
```

The script uses a fixed allowlist of **real** JUnit 4 classes: Dock order,
LRC parsing, lyrics matching, queue order and pending removals, cross-player and deferred favorite writes,
music formatting, style selection and tokens, settings text measurement, and TikTok links/albums. It compiles their
production Java sources, with the real org.json dependency for style profiles.
No test runner stubs, Gradle configuration, or network requests run locally.
A missing classpath, source or dependency fails the job instead of skipping tests.
Broadcast simulation/fixtures, Android instrumentation and UI classes are
outside this Yumigram host scope. Add a new pure test to the allowlist when it
should be part of the gate.

Actions obtains three pinned libraries (JUnit 4.13.2, Hamcrest Core 1.3,
org.json 20240303) into a temporary directory, verifying each SHA-256. A local
run supplies existing JARs; artifacts and class files are not committed.

The resource text check scans only the default, Russian and Ukrainian
`strings.xml` files for stray text between direct children of `<resources>`.
It has a fixture for the historical backslash after `StoragePathFreeExternal`;
XML comments and text inside any resource are allowed. This is not a substitute
for AAPT2 compile/link or for the Gradle-generated resources pipeline.

The scoped localization audit validates the changed picker and badge strings,
plus reused player/picker labels touched by the same changes. It checks all
three bundled locales for unique definitions and expected plain text/format
arguments, the generated-localization input patterns, and Java name hashes
and stable-ID namespace capacity for the Standalone variant. Badge labels need
to be included in the asset generator because `LocaleController` does not read
Android resources directly. This projects the Gradle task's IDs: it does not
assert that a given numeric APK ID survives additions to the sorted namespace.

## APK / device validation is separate

The production Docker workflow provisions JDK 17, Gradle 9.9.2, SDK / build-tools
36 / 36.0.0, NDK 27.2.12479018, CMake 3.22.1, Python 3.11, and checks out native
and media3 submodules recursively. The normal CI task is
`:TMessagesProj_AppStandalone:assembleAfatStandalone`; plugin-test uses
`:TMessagesProj_AppStandalone:assembleAfatDebug -PpluginTest`. CI then checks
packaged native runtime libraries and plugin SDK assets.

After a standalone APK has already been downloaded, check its actual shipped
badge text offline:

```sh
python3 Tools/check_apk_badge_localization.py --self-test
python3 Tools/check_apk_badge_localization.py --apk /local/path/to/Yumigram.apk
```

This checks the Java-name hash in the runtime ID map and exact EN/RU/UK strings
for About, sample name, preview caption, and Replay in the three bundled binary
dictionaries. It does not extract files, install the APK, inspect Android
resource config, check signatures, or test rendering/accessibility on a device.
Only the parser fixtures run in host CI. Checking an actual APK needs its local path and Python 3.

Without the SDK, media3/native submodules and APK/device, host checks do not
establish full Android compilation, account/profile rendering, font scaling
and RTL, touch behavior on a real phone, audio focus or background playback.
Do not use the badge publication workflow as a smoke test: it changes live
registry assignments when run with production credentials.
