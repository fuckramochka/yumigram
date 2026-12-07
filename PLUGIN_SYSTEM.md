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
