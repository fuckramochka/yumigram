# Offline host smoke

Run from the project root:

```sh
python3 Tools/check_host_modules.py
python3 Tools/check_badge_tap.py
```

The first command needs Python 3, OpenSSL, and a Java 17+ runtime with the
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

## APK / device validation is separate

The production Docker workflow provisions JDK 17, Gradle 9.9.2, SDK / build-tools
36 / 36.0.0, NDK 27.2.12479018, CMake 3.22.1, Python 3.11, and checks out native
and media3 submodules recursively. The normal CI task is
`:TMessagesProj_AppStandalone:assembleAfatStandalone`; plugin-test uses
`:TMessagesProj_AppStandalone:assembleAfatDebug -PpluginTest`. CI then checks
packaged native runtime libraries and plugin SDK assets.

Without the SDK, media3/native submodules and APK/device, host checks do not
establish full Android compilation, account/profile rendering, font scaling
and RTL, touch behavior on a real phone, audio focus or background playback.
Do not use the badge publication workflow as a smoke test: it changes live
registry assignments when run with production credentials.
