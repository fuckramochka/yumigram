# C02 — APK identity and unresolved macrobenchmark DSL map

## Source-derived variant map

`APP_PACKAGE` is `me.yumigram.app` (`gradle.properties`). The app module is
`:TMessagesProj_AppStandalone`; its only declared product flavor is `afat`,
under dimension `minApi`. Its build types are `debug` and `standalone`.
`TelegramBuildAppPlugin` keeps non-release variants only for `afat`, so these
are the relevant source variants:

| Product variant | Source-derived target application ID | Source configuration | C02 implication |
| --- | --- | --- | --- |
| `afatDebug` | `me.yumigram.app.web` by default; `me.yumigram.app.plugintest` when the `pluginTest` Gradle property is present | `debuggable=true`, no minification, debug signing config; `pluginTest` is detected by property presence | Practical smoke target candidate, but the property must be fixed/recorded and the resolved APK identity still needs inspection. |
| `afatStandalone` | `me.yumigram.app.web` | `debuggable=false`, minification and resource shrinking enabled, release signing config, `matchingFallbacks=['release']` | Source-level release-like candidate only. It has the same default ID as `afatDebug`, so the two cannot be installed side by side under the default property state. C01 signing/install constraints must be resolved before selecting it. |

Both build types select
`TMessagesProj/config/release/AndroidManifest_standalone.xml`. That source
manifest's launcher aliases target `org.telegram.ui.LaunchActivity`. This is
not evidence of the merged APK's final manifest or profileability; inspect the
built target APK before depending on either for Macrobenchmark.

`settings.gradle` explicitly includes `:TMessagesProj_AppStandalone` and
`:TMessagesProj_AppTests`, but no benchmark module. The existing app-tests
module is an application module, not an established `com.android.test`
pattern. There is no `androidx.benchmark` dependency in the tree. The setup
proposal in `macrobenchmark-setup.md` is therefore still a proposal, not
verified working DSL.

## Unresolved module wiring

The proposed isolated module is `:TMessagesProj_Macrobenchmark`, using AGP
`com.android.test` and targeting `:TMessagesProj_AppStandalone`. Do not treat
the following as settled until checked against AGP 9.5.2 behavior:

- Exact Groovy DSL placement and supported values for `targetProjectPath` and
  `targetVariant`; the setup note proposes `targetProjectPath =
  ':TMessagesProj_AppStandalone'` and the `afatDebug` variant.
- How to constrain/select the target variant so the module does not silently
  target a different property-dependent app variant.
- The benchmark test APK's own application ID and whether/how it must be set
  in this AGP version. This is separate from the target application's ID.
- Instrumentation runner wiring. The proposal names
  `androidx.test.runner.AndroidJUnitRunner`; actual module DSL and resolved
  runner remain unverified.
- A compatible pinned version of
  `androidx.benchmark:benchmark-macro-junit4`, declared only for benchmark
  instrumentation. No version is currently chosen or present in the repo.
- Whether the target variant's merged manifest satisfies Macrobenchmark's
  profileability requirements, and whether install/signing behavior works on
  the intended physical ARM64 device.

## Identity and evidence still required

For any first smoke run, record the exact Gradle property set (especially
presence/absence of `pluginTest`), selected variant, target APK package name,
benchmark test APK package name, signing certificate fingerprints, merged
manifest profileability, SDK/device build fingerprint, and install outcome.
The repository source predicts the target IDs above; it does not establish
the identities emitted by a built APK. No build, merged-manifest inspection,
device install, or benchmark run was performed for this map. No dependency or
Gradle wiring was changed.
