# Offline style picker instrumentation smoke test

`YumiStylePickerRenderingTest` calls the same carousel factory used by
`YumiInterfaceSettingsActivity.fillItems`, using the production localized
synthetic preview data. It measures/layouts at 320 dp / 200% font and 412 dp /
100%, asserts the four distinct card/nav structures and accessible selection,
and paints the real cards to Android software Canvas. It neither starts an
activity, opens the Studio, nor applies a style. No login, fixture account,
server, or production test hook is used. By default nothing is written. See the optional private render export below. This is not
a test of authenticated app navigation, GPU Glass effects, TalkBack utterances,
RTL, or real window insets.

## One command on a disposable local AVD

On a host capable of running an arm64 AVD with the required SDK/NDK already
installed:

```sh
ANDROID_HOME=/path/to/sdk Tools/android-smoke/run_picker_app_tests.sh \
  --new-offline-avd 'system-images;android-36;google_apis;arm64-v8a'
```

The command builds just the two AppTests APKs, creates a throwaway AVD and
private loopback ADB server, and installs only after verifying the AVD name,
ABI, airplane mode, lack of IPv4/IPv6 default routes, and absence of the two
packages. It never selects an existing ADB serial or reuses an Android user.
The fresh guest does not have a Google or Telegram account. The command does
not remotely publish/upload; normal Gradle dependency resolution can access
the host's configured artifact repositories. The guest is taken offline
before installing either APK. If complete boot-time network isolation is
required, also isolate the emulator process at the host firewall.

The command uses `-PyumigramPickerSmokeKeystore=<absolute throwaway key path>`.
Only the AppTests debug variant changes, to package
`me.yumigram.app.web.pickerqa` (runner suffix `.test`); AGP signs the runner
with the target's debug signer and the script verifies both APK signatures
before touching the guest. Without the flag, the module and all other apps
retain their normal package and signing settings. The temporary key and AVD
are removed on exit; locally compiled APKs stay under the AppTests build
outputs and are not release artifacts. Existing devices, AVDs and snapshots
are intentionally not accepted.

### Linux x86_64 runner and the existing Docker builder

The only accepted x86 image is **Google APIs API 30 x86_64**. It must advertise
`arm64-v8a`, `x86_64` as primary ABI, API 30, and
`ro.dalvik.vm.native.bridge=libndk_translation.so` at runtime. Checking these
properties does not replace running the production JNI-backed APK.

```sh
# Build on the usual local CI-style builder, then run the emulator on the host:
docker build -f Dockerfile -t yumigram-builder .
ANDROID_HOME=/path/to/host/sdk Tools/android-smoke/run_picker_app_tests.sh \
  --new-offline-avd 'system-images;android-30;google_apis;x86_64' \
  --docker-builder yumigram-builder
```

The host needs the matching emulator image, command-line/platform tools and
Build Tools 36.0.0 for signer verification; the image builder provides the
compile SDK, NDK and CMake. It sees the source read-only, and passes only
the two APKs plus package name to a temporary host directory. No Docker
registry or artifact upload is needed. The Docker option removes the APK
handoff directory when it exits. KVM is required by default; only if it is
unavailable, the owner can explicitly add `--allow-tcg` (with a 20-minute
boot limit). On a usable KVM host that option still uses KVM.

The `Picker Android smoke (manual)` workflow is a separate manual operator
entry point using the x86_64 image with KVM on `ubuntu-latest`. It does not
trigger automatically or upload APKs.

## Hosted isolation preflight

The master-only opt-in workflow checks the same disposable API 30 / KVM
image before the Docker toolchain and test APK build. This first gate
does not read, sign, install or start an APK. It catches route-isolation
failures before native compilation. If it passes, the actual APK test
still boots a new disposable guest and independently checks its identity,
ARM bridge, radios and routing before installing. Standalone cold start
retains its separate original-APK signer and foreground checks.

Failure summaries contain only a fixed predicate, safe per-family route
categories and whether the one-time Ethernet action completed. Never
interpret a preflight pass as an APK launch or a rendered View test.

## Manual APK pair and run

Use the existing test module on an isolated emulator/profile with no Telegram
account or conflicting Yumigram install. The `afatDebug` app-test **target**
APK has package `me.yumigram.app.web` with the repository defaults; it is not the
store APK, nor the `TMessagesProj_AppStandalone` APK. The corresponding
runner APK defaults to `me.yumigram.app.web.test`. Use both products from the
same build; Android checks that the instrumentation and target share the
signing certificate. Use the project's configured development/test signer as
already provided by the build; do not change release signing, re-sign only one
APK, or uninstall a user app to resolve a signature conflict.

The test target is **arm64-v8a** only. Prefer an arm64 Android 26+ device/AVD;
an x86_64 image needs verified arm64 native translation because production
`ApplicationLoader` loads JNI on startup, even for this detached UI test. Keep
the test emulator offline after the APKs are built (host Gradle dependency
resolution is separate).

```sh
./gradlew :TMessagesProj_AppTests:assembleAfatDebug \
  :TMessagesProj_AppTests:assembleAfatDebugAndroidTest

# Pick each APK named by the corresponding output-metadata.json:
find TMessagesProj_AppTests/build/outputs/apk -name output-metadata.json -print
# Target metadata: afat/debug ; instrumentation metadata: androidTest/afat/debug
# Verify matching signer and actual manifest package names before installation:
apksigner verify --print-certs "$TARGET_APK"
apksigner verify --print-certs "$RUNNER_APK"
adb -s "$SERIAL" shell getprop ro.product.cpu.abilist
adb -s "$SERIAL" install "$TARGET_APK"
adb -s "$SERIAL" install "$RUNNER_APK"
adb -s "$SERIAL" shell pm list instrumentation
adb -s "$SERIAL" shell am instrument -w -r \
  -e class org.telegram.ui.YumiStylePickerRenderingTest \
  me.yumigram.app.web.test/androidx.test.runner.AndroidJUnitRunner
```

The runner should report `OK (1 test)`. If `APP_PACKAGE` is overridden, use
the component reported by `pm list instrumentation`. To use Gradle for the
device step instead (one isolated compatible device connected), run
`./gradlew :TMessagesProj_AppTests:connectedAfatDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.telegram.ui.YumiStylePickerRenderingTest`.


## Optional visual evidence

With the fresh, isolated `me.yumigram.app.web.pickerqa` target, the operator
can set `YUMI_PICKER_RENDER_DIR` to a **new** private local directory before
starting the test. The underlying instrumentation opt-in is
`-e yumiCapturePicker true`. This exports eight native, offscreen Android
software-Canvas renders: four actual picker cards at 320 dp / 200% and again
at 412 dp / 100%. They use the production picker and its bundled synthetic
labels/initials, not anyone's conversations, contacts, photos, or Spaces.
They are **not** screenshots of a live signed-in home screen, a GPU Glass
effect or a 320/412-pixel physical phone. The filenames indicate the simulated
viewport width in dp, not the image width in pixels.

The export only requests the eight fixed files in the isolated debug target's
private test-output directory, checks their PNG structure, and writes local
SHA-256 values. It refuses the regular client, a physical/remote device and
an existing output directory. There is no upload. With no option set no
evidence is exported from the guest.


## Opt-in repository CI scope

The `Android interface smoke (opt-in)` workflow uses only the standard
`ubuntu-latest` GitHub-hosted runner. A manual dispatch must be on `master`.
An ordinary `master` push does not build this expensive test target: its
commit message must explicitly contain `[yumi-native-qa]` and touch one of
the declared paths. No pull-request event, account credentials, APK or
screenshot upload is configured. Its single target install runs the
production picker cards, Yumi hub accessibility node/actions, Yumi seekbar
input events, tablet rail container at synthetic RTL/LTR positions, and Studio actions after a small-window resize.
The operator requires all six Android test cases, not just process exit 0.
The badge name layout case uses offline Android text measurement with synthetic
names and a generated badge; it does not need an account or a badge registry.
Feature packages and release signing remain untouched. Test duration here is
not a physical-phone performance measurement.
