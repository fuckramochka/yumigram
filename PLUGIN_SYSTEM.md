# Yumigram plugin system

Yumigram embeds Python 3.11 with Chaquopy in the `TMessagesProj` library and includes the
exteraGram plugin SDK as APK assets. The current native ABI filter and packaged SDK are
`arm64-v8a`; other ABIs are not supported by this integration yet. The plugin system is managed
from **Yumigram settings → Ghost mode & privacy → Plugins**. Safe mode starts the client without
loading plugins and restores the SDK from the APK.

## Runtime layout

- `TMessagesProj/src/main/java/com/exteragram/messenger/plugins/` contains the Kotlin plugin
  manager, Python runtime, hook APIs, catalog, package manager, analyzer, and SDK updater.
- `plugins-pysdk/src/` contains the Python SDK imported by plugin authors; `.plugin` files use the
  metadata convention shown in `plugins-pysdk/examples/partial_hooks_demo.plugin`.
- The client wires request/response, update, and send-message hooks into the Telegram execution
  paths, plus application lifecycle events (`app_start`, `app_resume`, `app_pause`, `app_stop`),
  plugin submenus in the chat, message-context and profile menus, and `.plugin` files shared as
  Telegram documents. Hook failures are logged and skipped so a plugin error does not stop the
  client pipeline.
- `IntentsController` routes plugin repository links, plugin-setting links, safe-mode requests, and
  external `.plugin` files into the corresponding Yumigram screens.
- Git catalog indexes are capped at 1 MiB and 5,000 entries; plugin archives are limited to 64 MiB,
  require HTTPS and a matching SHA-256, and duplicate plugin IDs invalidate the index.
- `plugins-pysdk/tools/check_engine_contract.py` checks that every method in Kotlin's
  `PluginsController.PluginsEngine` interface has a Python `@joverride`. The SDK task runs this
  check before packaging the SDK.

## Local build prerequisites

Use the Android SDK/NDK versions in the repository's compilation guide and install Python 3.11.
Chaquopy installs the runtime packages declared in the root `build.gradle`. If Python 3.11 is not
on `PATH`, set `python.build` in `local.properties` or `BUILD_PYTHON` in the environment.

The Gradle SDK task packages SDK bytecode under `plugins_pysdk/` in the app assets. The app modules
consume the same `TMessagesProj` library, so the plugin runtime ships in the single APK. The
project's current `abiFilters` restrict native code and the SDK asset to `arm64-v8a`.

## Native hook runtime

The vendored ExteraHook AAR supplies static Prefab archives. Yumigram ships the JNI
shared library alongside them so Android can load it at startup. When upgrading the
vendored hook dependencies, regenerate it with the matching Android NDK r29.

```sh
Tools/build_exterahook.sh /path/to/android-ndk-r29
```

The ordinary app and internal build package the same arm64 library. The APK workflow
checks that the runtime, ShadowHook and the shared C++ library are present before upload.

## SDK OTA signing

SDK updates are accepted only when their P-256 signature matches the public key pinned in
`TMessagesProj/src/main/java/com/exteragram/messenger/plugins/utils/SdkSignature.kt`. The signed
payload is `extera-pysdk|<version>|<abi>|<sha256>`. Updates are restricted to the runtime ABI and
to archives no larger than 128 MiB. Python dependency wheels are limited to pure-Python artifacts
from `files.pythonhosted.org`, require a SHA-256 digest, and install with rollback of the previous
package directory on failure. The update is staged and verified before it replaces the
pending archive. The signing private key must be provided out of band to `plugins-pysdk/tools/sign-sdk.sh`;
never store it in this repository.

## Source notices

The plugin implementation and SDK retain their exteraGram source notices. Their license terms are
in [`ADDITIONAL_TERMS.md`](ADDITIONAL_TERMS.md), with the GPL v3 text at
[`exteraGram/LICENSE`](exteraGram/LICENSE). Yumigram identifies the exteraGram plugin-system
origin in its settings and links to the upstream project.

## Testing exteraGram compatibility

Install the internal APK alongside Yumigram on an arm64 device. Run **Build Yumigram** in
GitHub Actions with the `plugin-test` target, or build it locally:

```sh
./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PpluginTest --build-cache
```

Keep that APK installed for Python SDK changes. With ADB and Python 3.11:

```sh
python3 plugins-pysdk/tools/plugin-dev.py
```

On a phone without ADB, extract `sdk-arm64-v8a.zip` from the SDK workflow artifact. Select it
under **Plugins → Import test Python SDK**, then force-stop the test client from Android App info and reopen it. The SDK row
shows the first 12 characters of the active archive's SHA-256 after startup. For a local ZIP,
run `build_sdk.py` as documented in [the SDK README](plugins-pysdk/README.md).

If initialization fails, force-stop and reopen the app to return to the previous working SDK.
**Restore SDK from APK** and safe mode clear the test SDK after restart. Plugin files and
settings stay in the test client. The test client uses a separate Android application ID
and runs without Firebase push.

### Record and export a test session

In the regular or internal client, open **Plugins → Start plugin test recording**, then
repeat the same actions with the original plugins in exteraGram and Yumigram. After a crash, reopen
Yumigram and continue recording or save the report. Use **Stop plugin test recording**
when done, then **Save plugin test report** to create a text file you can send to the team.
Recording is off until you start a session. Starting a new recording replaces the previous session.

The report groups retained errors and includes plugin IDs and versions, SDK versions,
hook and menu events, exception types and stack frame names. It excludes raw app logs,
exception messages and callback arguments. The recorder retains two rotating files of
roughly 512 KiB each and limits repeated events. Android 11 and newer can also supply
recent crash and ANR times from its process history. Include the exteraGram version,
the action and the expected result when sending the file.

### Publish an SDK update for the regular client

Bump the SDK version, run the manual `sdk` target and sign the archive with the existing
`stable` target. Publish the ZIP and generated caption to the configured SDK update channel.
People on compatible Yumigram releases can check for it from **Plugins → Python SDK**.
This workflow packages only the SDK ZIP.

### Publish a test SDK update

Bump the SDK version and run **Build Yumigram → sdk-test**. This packages the Python SDK
with its beta flag set and skips the APK build. Sign the resulting archive with the
project's pinned signing key using the `test` distribution target.

```sh
SDK_SIGNING_KEY_FILE=/path/to/sdk-signing-key.pem \
  bash plugins-pysdk/tools/sign-sdk.sh sdk-arm64-v8a.zip <version> arm64-v8a test
```

Post the ZIP with the generated `.message.txt` caption in the configured Telegram SDK
update channel. If needed, add an app version or build-code filter to the caption.
The test client checks this channel at startup and from **Check for test SDK update**. Tapping
**Update now** downloads the archive, verifies the signature and restarts the plugin
engine. An SDK bootstrap failure triggers recovery with the previous working SDK.
A process crash during startup triggers recovery on the next launch.

Changes limited to `plugins-pysdk/` produce a ZIP on branch pushes and pull requests. The
manual `sdk` target packages a ZIP from any selected branch without an APK build.
For changes to the Android bridge, reuse the Gradle and native build caches and repeat the
test APK build without `clean`. If Python reports that an app class is missing from a
release, run `python3 Tools/check_chaquopy_refs.py <release.apk>` against that APK.
