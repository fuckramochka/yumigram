# Native Android cold-launch acceptance

This is an optional operator test, not a ZIP inspection, a UI mock, or a performance benchmark. It does not boot a VM, create an account, publish an artifact, or sign into Telegram.

1. Start a **fresh, disposable emulator** in your test environment. Do not attach a physical phone or use an AVD containing personal data. Use a loopback-only ADB server. Before installation the script enables airplane mode and disables mobile data and Wi-Fi in that disposable guest. The guest must report support for the APK's actual ABI; an x86 guest without arm64-v8a translation cannot run the current standalone package.
2. Verify the intended APK against the checksum of its exact build. Supply the absolute paths to Google platform-tools' ADB and AAPT2 if they are not on PATH. Choose a new private output directory:

   ```sh
   YUMIGRAM_DISPOSABLE_EMULATOR=1 ADB=adb AAPT2=aapt2 \
     bash Tools/android-smoke/run.sh emulator-5554 /path/to/Yumigram-arm64-v8a.apk /tmp/yumigram-cold-start
   ```

   For a dedicated **local** ADB server on another TCP port, set `YUMI_LOCAL_ADB_PORT` (default 5037). The script rejects physical serials, non-QEMU guests, another package, missing arm64, and a pre-existing installation; it will not uninstall or replace an app.
3. Read `context.txt`, `start.txt`, `app-crash.txt`, the sanitized `ui-summary.txt` and **look at `startup.png`**. A reported success means Android installed and cold-started the APK, a matching activity kept focus with a stable PID, and the guest exposed app-owned interactive UI. It does not prove layout correctness in signed-in screens, frame rate, functional playback, or TalkBack. A technical start without an app-owned UI is recorded as incomplete.

Parser/guard tests (no emulator, app, network or real Android claim): `PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_capture.py`.

## Choosing a guest

The standalone build and its native plugin SDK are ARM64. An x86 host does not automatically mean an x86-only Android guest: [Google documents ARM translation on Android 11 Google APIs images](https://android-developers.googleblog.com/2020/03/run-arm-apps-on-android-emulator.html). Check the actual guest's `adb shell getprop ro.product.cpu.abilist`; a listed ARM64 ABI is a prerequisite, not proof that this APK works.

Use the [Android Emulator command-line reference](https://developer.android.com/studio/run/emulator-commandline) for headless operation and [acceleration guidance](https://developer.android.com/studio/run/emulator-acceleration). Lack of KVM can make software emulation drastically slower; some emulator versions explicitly disable TCG by default. A QEMU process, boot animation, or connected but offline ADB transport is **not** a successful app launch. Do not use emulation frame times to estimate physical-phone smoothness.

## Hosted standalone acceptance (explicit opt-in)

The repository workflow `Standalone Android smoke (opt-in)` accepts only a
successful same-repository push to `master` built by `Build Yumigram`, with the
literal `[yumi-native-qa]` token in the source head commit message. It checks
out that exact commit (no retained Git credentials), then downloads the single
arm64 artifact from that build, validates the original CI SHA-256 sidecar and
verifies the original signature using the pinned public signer fingerprint.
The pin was independently matched in two CI APKs; it is not a key and must not
be updated casually or substituted for publisher authorization.

The standard Linux runner needs writable KVM and existing Android SDK license
records. It owns only its temporary API 30 Google APIs x86_64 AVD and private
loopback ADB server. The guest must actually provide the ARM64 native bridge,
airplane mode, disabled data/Wi-Fi and no routable IPv4/IPv6 network before the
original APK is installed. There is no manual-dispatch or TCG fallback. If any
prerequisite is unavailable the check does not claim a native launch. It does
not publish an APK, screenshots, logs or UI content; only pass/fail and
optionally Activity Manager's emulator-only cold-launch time appear in the job
summary. Signed-in features, physical-device behavior, frame rate and TalkBack
remain out of scope.

Offline checks: `bash -n Tools/android-smoke/run_standalone_ci.sh` and
`PYTHONDONTWRITEBYTECODE=1 python3 Tools/android-smoke/test_standalone_artifact.py`.

## Troubleshooting the isolated runners

`picker_check_sources checkout` rejects missing or mismatched recursive
gitlinks. The hosted picker first checks out the exact pinned revisions for
three known upstream `test262` gitlinks that opt out of implicit recursion;
all recursive pins are still checked before the SDK or emulator is used.
The real local Git fixtures verify that only the missing gitlink is filled
and that a populated checkout at a different revision is never moved.

Both native workflows start a private ADB daemon with `-L tcp:PORT` and
without `-a`. Current Linux Platform-Tools reject a hostname inside that
listen specification. Before using the daemon, the harness verifies that the
child it owns is listening only on IPv4 loopback. On startup failure it
reports a bounded category and version without publishing the raw daemon log.

```sh
bash Tools/android-smoke/test_picker_operator_guards.sh
bash Tools/android-smoke/test_private_adb.sh
# Optional: exercise the same loopback check with an existing SDK binary.
bash Tools/android-smoke/test_private_adb.sh /absolute/path/to/adb
```

These are runner regressions; they do not boot Android or test the app.
