# E10 — source-method mapping

**Disposition: SOURCE-ONLY / NOT RUN.** This supplements the acceptance-area crosswalk with the exact native methods currently present. Method presence proves neither execution nor visual acceptance. The explicit isolated suite lists 18 methods in 14 classes; its report and Android receipt are absent.

| Acceptance area | Existing method-level source evidence | Remaining boundary |
|---|---|---|
| Gift orbit and hit testing | None among the 18 native Yumior methods. | ProfileGiftOrbit Java replay, numeric golden outputs, hit identity, Rust differential and device capture. |
| Yumior Depth Orbit motion | None among the 18 native Yumior methods. | Separate Yumior orbit motion/gesture oracle and candidate comparison. |
| Gesture ownership | `YumiorNativeGroupedRowsTest.delayedTouchDoesNotInvokeReplacementAtSamePosition`; `YumiorNativeGroupedRowsTest.fullRowNativeTouchRoutesDoNotRequireHittingTheIcon`. | No physical pointer transfer/cancel/interception receipt, nor orbit drag/cancel coverage. |
| Profile V2 routes/cards | None among these component methods. | Signed-in self/other/hidden/permission routes, lifecycle/back/rotation and exact route state. |
| Reduced motion/lifecycle | `YumiorNativeSwitchLifecycleTest.detachSettlesCheckedStateAndRetiresOnlyPlainMotion`. | One switch detach case only; no full screen attach/replace/hidden replay or comparative disabled-motion receipt. |
| Themes/locales/layout | `YumiorNativeControlsTest.actualControlsAcrossWidthFontDirectionAndTheme`; `YumiorNativeGroupedRowsTest.nativeRowsMeasureDrawAndRebindAtNarrowWidthLargeFontAndRtl`; `YumiorDashboardRtlRowsTest.dashboardMetadataAndPinnedRowsUsePhysicalLocaleOrder`; `YumiorPreviewDirectionTest.physicalRtlPreservesLogicalOrderAndOffset`; `YumiorHeaderRenderingTest.opaqueHeaderAndNativeListViewportStayAligned`. | Narrow component layouts are source-covered. Full four-language, theme/accent and all six page screenshots remain manual/unrun. |
| TalkBack/accessibility | `YumiorNativeGroupedRowsTest.explicitFlatNativeRowAccessibilityKeepsItsBoundStateDescription`; also `YumiorNativeControlsTest.actualControlsAcrossWidthFontDirectionAndTheme`. | Bound state description is not spoken utterances, focus traversal, actions or full-route TalkBack acceptance. |
| Render/performance | `YumiorProgressRasterTest.attachedTrackRendersOnlyMeasuredProgressAndMirrorsNativeRtl`; `YumiorStatusRenderingTest.updateStatusAndNativeBandRenderAtPhoneWidths`. | Isolated raster/view assertions do not provide same-device release-like baseline/candidate frame or allocation metrics. |
| Isolated native component suite | All 18 methods below are source declarations. | Target-ID guards do not amount to an executed suite; no runner receipt exists. |
| Hub/detail pages/scrolling | `YumiorHeaderRenderingTest.opaqueHeaderAndNativeListViewportStayAligned`; `YumiorDashboardRtlRowsTest.dashboardMetadataAndPinnedRowsUsePhysicalLocaleOrder`. | No method opens hub/detail pages through the running app, exercises real async status updates, or captures all six pages. |
| Appearance/forms | `YumiorAppearanceContrastTest.tintedActualPreviewTitleAndTransparentOutline`; `YumiorNativeWheelControlsTest.realWheelRtlLargeTextAndInactiveApply`; `YumiorNativeFormsTest.syntheticFormAndNativeModalAtShortViewportLargeTextRtl`; `YumiorFormActionStatesTest.nativeButtonRolesAndNonTintedStates`; `YumiorDisabledRowsTest.disabledSolidInkAndCurrentRoleRestoredAfterThemeAndFlatRebind`. | Component states are covered in source; preview cancel/apply screen flow, keyboard reachability and cancelled persistence need running-app receipts. |
| Search/lyrics | None in the 18 methods. | Live query reveal/back/rebuild and lyric continuity/reduced-motion playback are unrun. |
| Twenty design rules | Relevant assertions occur in the methods above but no method checks all 20 rules. | Rule-by-rule reviewer receipt against the running app is absent. |

## Explicit 18-method allowlist

| Class | Method |
|---|---|
| YumiorAppearanceContrastTest | `tintedActualPreviewTitleAndTransparentOutline` |
| YumiorDashboardRtlRowsTest | `dashboardMetadataAndPinnedRowsUsePhysicalLocaleOrder` |
| YumiorDisabledRowsTest | `disabledSolidInkAndCurrentRoleRestoredAfterThemeAndFlatRebind` |
| YumiorFormActionStatesTest | `nativeButtonRolesAndNonTintedStates` |
| YumiorHeaderRenderingTest | `opaqueHeaderAndNativeListViewportStayAligned` |
| YumiorNativeControlsTest | `actualControlsAcrossWidthFontDirectionAndTheme` |
| YumiorNativeFormsTest | `syntheticFormAndNativeModalAtShortViewportLargeTextRtl` |
| YumiorNativeGraySectionTest | `titleOnlyLargeTextRtlAndRetiredResetChild` |
| YumiorNativeGroupedRowsTest | `nativeRowsMeasureDrawAndRebindAtNarrowWidthLargeFontAndRtl`; `fullRowNativeTouchRoutesDoNotRequireHittingTheIcon`; `explicitFlatNativeRowAccessibilityKeepsItsBoundStateDescription`; `delayedTouchDoesNotInvokeReplacementAtSamePosition`; `keyboardActivatesFocusedNativeRowsOnceAndRestoresFlatFocus` |
| YumiorNativeSwitchLifecycleTest | `detachSettlesCheckedStateAndRetiresOnlyPlainMotion` |
| YumiorNativeWheelControlsTest | `realWheelRtlLargeTextAndInactiveApply` |
| YumiorPreviewDirectionTest | `physicalRtlPreservesLogicalOrderAndOffset` |
| YumiorProgressRasterTest | `attachedTrackRendersOnlyMeasuredProgressAndMirrorsNativeRtl` |
| YumiorStatusRenderingTest | `updateStatusAndNativeBandRenderAtPhoneWidths` |

Source: `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` and `TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui/Yumior*Test.java`. No tests, emulator, screenshots or device were used for this mapping.
