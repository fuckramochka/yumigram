# J03 API-level coverage review

Status: static Gradle/source review only; no Gradle task or device run.

## What the checked-in test target can cover

`TMessagesProj_AppTests` declares `minSdk 26`, `targetSdk 36`, and only the `afat` product flavor. Its `testBuildType` is `debug`, so the declared instrumentation target is `afatDebug`. The test module itself cannot install on an API 24 or 25 device. API 26 through the configured target is the nominal device range, subject to the tested app APK also supporting that API and the required ABI.

The locale/theme/RTL source tests are ordinary instrumentation in this module; their code does not lower the manifest minimum. In-memory `Configuration` changes inside a test can cover layout component behavior on a supported device, but do not make the test APK runnable below API 26.

## Matrix cells and current disposition

| J03 cell | Current executable status from source/config | Missing proof or correction |
|---|---|---|
| ARM64 physical phone, API 26+ | Potentially executable with the `afatDebug` test APK and compatible tested target | No exact device, APK pair, install, or test receipt is recorded. |
| ARM64 emulator, API 26+ | Potentially executable if the emulator image and target APK match | No emulator image/API/ABI or receipt is recorded. |
| API 24/minSdk | Not executable with the current `TMessagesProj_AppTests` manifest (`minSdk 26`) | Remove API 24 as a test-module cell or create a separately supported test configuration whose manifest and dependencies support it; verify target app support independently. |
| API 25 | Same limitation as API 24 | No current instrumentation target can substantiate this cell. |
| API 26 boundary | Nominally executable by test-module manifest | Requires compatible target variant/artifact and actual device receipt. |
| API 36/current target | Nominally executable by declared target level | Target SDK declaration is not proof of API 36 runtime coverage; no device receipt exists. |
| Large-screen tablet | Potentially executable on API 26+ if ARM64 and app target match | Resource qualifiers exist, but no tablet/model/width receipt or screenshot is recorded. |
| Release flavor/standalone target | Not established by `afatDebug` alone | Test module declares only `afat` and `testBuildType debug`; map each supported release artifact to a compatible test target or document a separate install-over acceptance procedure. |

## Execution boundary

The matrix should distinguish (1) API levels supported by the shipping app, (2) API levels where the test APK can install, and (3) API levels actually exercised. The current source proves only the test module's minimum and target declarations. It does not establish the shipping app's effective minimum for every published flavor, merged manifests, ABI availability, or any executed API cell.

J03 remains **NOT RUN / NOT VERIFIED**. Before claiming API 24 coverage, resolve the minSdk mismatch in the test setup. For every claimed cell, retain test APK and target APK identities, model/emulator image, API/build fingerprint, ABI, variant/package/certificate, locale/configuration, command, and instrumentation result artifact.
