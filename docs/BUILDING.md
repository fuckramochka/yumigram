# Build Yumigram

This repository is an unofficial Telegram for Android client. The build inherits the upstream Telegram Android and exteraGram requirements.

## Toolchain

- Android Studio 2025.1.4 or a compatible Gradle/JDK environment
- Android SDK 36
- Android NDK 27.2.12479018

Use the wrapper and versions pinned in the branch you are building. Native Rust QA builds have additional pinned toolchain and artifact checks; use the [development branch documentation](https://github.com/fuckramochka/yumigram/tree/optimization/docs/rust-migration).

```bash
git clone --recursive --shallow-submodules https://github.com/fuckramochka/yumigram.git
cd yumigram
git submodule update --init --recursive --depth=1
```

Open the existing Gradle project in Android Studio (do not import it as a new project). Use the source branch's own Gradle tasks and [GitHub Actions build workflow](../.github/workflows/build.yml) for the available APK and SDK targets.

For your own distribution, obtain your own Telegram API ID and hash, configure the application-specific Firebase configuration if needed, and use your own release signing key. Configure those values locally using the project's build configuration; never commit a real private signing key, account token, or credential. Follow Telegram's [application requirements](https://core.telegram.org/api/terms), [security guidelines](https://core.telegram.org/mtproto/security_guidelines), and the relevant licenses. See [ADDITIONAL_TERMS.md](../ADDITIONAL_TERMS.md) for exteraGram-derived material.

## Documentation

- [Telegram API](https://core.telegram.org/api)
- [MTProto](https://core.telegram.org/mtproto)
- [Telegram reproducible builds](https://core.telegram.org/reproducible-builds)
- [Plugin system](../PLUGIN_SYSTEM.md)
