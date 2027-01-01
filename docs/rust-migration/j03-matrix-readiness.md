# J03 — readiness audit

**Disposition: NOT RUN / NOT VERIFIED.** Backlog J03 asks for a test-device inventory and scripts covering physical ARM64, emulator smoke, supported flavors, locale, and theme. The existing `device-locale-matrix.md` is a useful proposed matrix, but it contains no concrete device identity, executed command, APK digest, or result receipt.

## Evidence found

- The checkout has 43 files under `TMessagesProj_AppTests/src/androidTest`. This is source presence only. Focused candidates include `YumiorDashboardRtlRowsTest`, `YumiorPreviewDirectionTest`, `YumiorAppearanceContrastTest`, and the style/layout tests; none of their presence proves a run on a device or a complete locale matrix.
- Gradle declarations expose several app modules/flavors and `arm64-v8a` filters. `TMessagesProj_App` and `TMessagesProj_AppStandalone` also declare `localeFilters += ["zz"]`. These source declarations do not prove which variants are actually published or which translations are packaged in a particular APK/AAB.
- `device-locale-matrix.md` inventories resource directories including `uk`, `ru`, `ja`, `ar`, `fa`, `zh-rCN`, `zh-rTW`, and `pt-rBR`; resources on disk do not establish completeness, runtime selection, or fallback behavior. Its proposed `en/uk/ru` core plus RTL/CJK/Brazilian Portuguese cases have no execution receipts.
- The existing J04 inventory says no connected ADB devices were listed and no consolidated instrumentation receipt was found. It also records missing Java/CMake and no inspected baseline APK/AAB. This prevents claiming a current run; it does not tell us what devices may become available later.

## Missing evidence by dimension

| Dimension | Required receipt not found |
|---|---|
| Devices/API/ABI | Named physical ARM64 device and emulator; model, API/build fingerprint, ABI, density, and actual `adb` identity. No device/API combination has a J03 pass receipt. |
| Variant/artifact | Current supported/published flavor list tied to CI/workflow artifacts; exact package/version, signing certificate digest, and APK/AAB SHA for each tested variant. Gradle declarations alone are insufficient. |
| Locale and layout | Per-artifact results for core locales (`en`, `uk`, `ru`) plus agreed RTL (`ar`/`fa`), CJK, and `pt-BR`; app/system locale, font scale, display size, direction, screenshots/logs, and fallback/translation gaps. No locale-by-variant receipt found. |
| Theme/accessibility | Light/dark/custom accent and actual reduced-motion setting; portrait/landscape, large text/display scale, and TalkBack/accessibility findings tied to device and test IDs. Specs/tests exist, but no current execution receipt. |
| Install and test run | Exact install/smoke/instrumentation commands, named test methods, exit status and logs for each device/variant cell. No install-over or J03 matrix run is documented. |

## Next step to close

First determine the supported release variants from current CI artifacts/workflows and capture their exact digests. Then inventory available emulator and physical ARM64 targets. Run the existing locale/direction/layout instrumentation on the selected artifacts and add one receipt per tested configuration to `device-locale-matrix.md`; mark unexecuted cells `NOT RUN`. Until those receipts exist, J03 remains NOT VERIFIED and downstream J06/J05/J08/J09 cannot inherit a device or locale pass from this matrix.
