<div align="center">

<img src="docs/brand/hero.svg" alt="Yumigram — independent Android client" width="100%" />

# Yumigram

**An independent, customizable Telegram client for Android.**
Your messages. Your interface. Your rhythm.

[![Android](https://img.shields.io/badge/Android-native-32A852?style=flat-square&logo=android&logoColor=white)](#getting-started)
[![Source](https://img.shields.io/badge/Source-open-E5486B?style=flat-square&logo=github)](#source--credits)
[![Builds](https://img.shields.io/github/actions/workflow/status/fuckramochka/yumigram/build.yml?style=flat-square&label=CI&branch=master)](https://github.com/fuckramochka/yumigram/actions)
[![Stars](https://img.shields.io/github/stars/fuckramochka/yumigram?style=flat-square&color=E5486B)](https://github.com/fuckramochka/yumigram/stargazers)

[Explore the features](#what-makes-yumigram-different) · [Development builds](#getting-started) · [Report a bug](https://github.com/fuckramochka/yumigram/issues/new/choose)

</div>

## What makes Yumigram different

| | |
| :--- | :--- |
| **01 · Make it yours** | Choose between four interface styles, tune appearance and animation, and keep familiar Telegram behavior. |
| **02 · Music, built in** | A dedicated music experience with a native player, library navigation and custom controls. |
| **03 · Profile V2** | A visual profile experience inspired by the iOS client, with native Android interactions. |
| **04 · Extend the experience** | A Python plugin runtime and SDK for optional extensions. Only install plugins you trust. |

### In development

**Yumior** brings living, layered orbit navigation to settings. **Rust R9** explores measured native optimizations for local media, rendering and data processing with Java fallbacks. The combined development branch is available as [`yumior-rust`](https://github.com/fuckramochka/yumigram/tree/yumior-rust). These are experimental features; a successful build is not a guarantee of device performance.

## Getting started

- **Try a build:** [GitHub Actions](https://github.com/fuckramochka/yumigram/actions) lists builds and their status; artifacts are for testing and may require sign-in. The separate [Miogram releases repository](https://github.com/fuckramochka/miogram/releases) hosts previously published APKs.
- **Install safely:** check the package and signing identity before upgrading. Do not uninstall an existing installation just to try an experimental build.
- **Build from source:** read the [build guide](docs/BUILDING.md) and [plugin SDK guide](PLUGIN_SYSTEM.md).

## Development

| Branch | Purpose |
| :--- | :--- |
| [`master`](https://github.com/fuckramochka/yumigram/tree/master) | Main source and project home. |
| [`yumior-rust`](https://github.com/fuckramochka/yumigram/tree/yumior-rust) | Integrated Yumior + Rust development preview. |
| [`optimization`](https://github.com/fuckramochka/yumigram/tree/optimization) | Performance experiments and Rust QA snapshots. |
| [`yumior`](https://github.com/fuckramochka/yumigram/tree/yumior) | Yumior UI development history. |

[Contributing](CONTRIBUTING.md) · [Documentation](docs/README.md) · [Interface styles](INTERFACE_STYLES.md) · [Security](SECURITY.md)

## Source & credits

Yumigram is an **unofficial** Telegram client, not affiliated with Telegram Messenger LLP. It is based on [Telegram for Android](https://github.com/DrKLO/Telegram) and incorporates work from [exteraGram](https://github.com/exteraSquad/exteraGram). Thank you to their authors, contributors and the Android open-source community.

See [LICENSE](LICENSE), [ADDITIONAL_TERMS.md](ADDITIONAL_TERMS.md), and the licenses of individual dependencies. The Telegram API and its terms apply to this client.

If Yumigram is useful to you, a star or a thoughtful issue helps other Android developers discover the project.
