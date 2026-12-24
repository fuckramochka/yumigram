package org.telegram.ui.Cells;

/** Geometry and non-overshooting timing for the Profile V2 bio preview. */
final class ProfileBioCellLayout {
    private ProfileBioCellLayout() {}

    static boolean usePreview(int lineCount, boolean disabled) {
        return !disabled && lineCount > 4;
    }

    static boolean fitsInline(float lineLeft, float lineRight, int width, int moreWidth,
                              int gap, boolean rtl) {
        return (rtl ? lineLeft : width - lineRight) >= moreWidth + gap;
    }

    static int collapsedHeight(int bodyTop, int previewBodyHeight, int moreHeight,
                               int gap, int bottom, boolean inline, int fullHeight) {
        return Math.min(fullHeight, bodyTop + previewBodyHeight + bottom + (inline ? 0 : gap + moreHeight));
    }

    static int interpolateHeight(int collapsed, int full, float progress) {
        return Math.round(collapsed + (full - collapsed) * Math.max(0f, Math.min(1f, progress)));
    }

    static long animationDuration(float from, float to) {
        return Math.max(1L, Math.round(350f * Math.abs(from - to)));
    }
}
