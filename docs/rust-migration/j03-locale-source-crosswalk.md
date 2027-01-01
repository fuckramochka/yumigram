# J03 locale and configuration source crosswalk

Status: source-only cross-check. No Gradle task, instrumentation, emulator, or device was run.

## Existing test entry points

- `YumiorDashboardRtlRowsTest.dashboardMetadataAndPinnedRowsUsePhysicalLocaleOrder` exercises RTL order and selected font scales with an in-memory `Configuration`; it is not an app-language installation test.
- `YumiorPreviewDirectionTest.physicalRtlPreservesLogicalOrderAndOffset` checks preview-strip ordering and scroll offset for both directions.
- `YumiorStatusRenderingTest` covers status-card rendering across direction/theme/font-scale combinations, including accessibility node text and large-scale layout assertions.
- `YumiorAppearanceContrastTest.tintedActualPreviewTitleAndTransparentOutline` checks themed colors and preview rendering.
- `YumiStylePickerRenderingTest.productionCardsMeasureLayoutAndDrawAtPhoneWidths` checks picker card layout at constrained phone widths and large font scale; it also checks accessibility click actions.
- `YumiDockHubAccessibilityTest.nativeHubExposesOnlyPrimaryClickInBothDirections` checks accessibility action exposure in both directions.

These methods provide useful component-level source coverage for RTL, font scaling, theme colors, and selected accessibility properties. They do not exercise system locale switching, packaged translation completeness, TalkBack speech/focus traversal, every requested locale, or all production variants. `YumiorPreviewDirectionTest` and status tests can set direction in memory, which is not equivalent to a real `LocaleController` language transition.

## Gradle target boundary

`TMessagesProj_AppTests` declares `testBuildType "debug"`, product flavor `afat`, `minSdk 26`, `targetSdk 36`, and `arm64-v8a`. The intended instrumentation task family is therefore the test module's `afatDebug` target (exact task name should be confirmed from Gradle when the toolchain is available). Its debug manifest points at the release app manifest, and debug application ID defaults to `${APP_PACKAGE}.web`; an optional `yumigramPickerSmokeKeystore` changes the test app ID to `.web.pickerqa`.

This is an isolated debug instrumentation setup. It does not itself establish parity for `TMessagesProj_App` or `TMessagesProj_AppStandalone` release-like variants. The J03 matrix should bind a receipt to both the test APK and tested target APK, including variant, package ID, version, certificate digest, and APK SHA.

## Corrections and unverified cells

- The matrix's `API 24/minSdk` cell does not match this test module's declared `minSdk 26`. If API 24 remains a supported app target, it needs a separately built supported target and compatible test configuration; the current instrumentation module cannot substantiate it as written.
- RTL and large font scale have source-level component tests, but physical Arabic/Persian locale, actual app-language selection, and configuration-change lifecycle receipts remain absent.
- Existing resource directories and `localeFilters += ["zz"]` are packaging configuration only; they do not prove each locale is present in a final APK or translated correctly.
- Light/dark themed rendering has source tests, but a full custom-accent and reduced-motion matrix is not represented by these method names alone.
- Accessibility assertions cover selected clickable actions/node text. They do not constitute TalkBack traversal, announcements, focus order, switch access, or device-service testing.
- No source method establishes large-screen/tablet behavior across supported release targets. The matrix still needs concrete device model/API/build fingerprint, density/font scale, orientation, theme, selected app locale, exact test names, and archived result/log receipts.

## Current disposition

J03 remains **NOT RUN / NOT VERIFIED**. Source tests exist for portions of RTL, font scaling, theme rendering, and accessibility semantics, but no receipt ties them to a built candidate or physical device. The API 24 entry should be reconciled with the test module's API 26 minimum before it is used as a required execution cell.
