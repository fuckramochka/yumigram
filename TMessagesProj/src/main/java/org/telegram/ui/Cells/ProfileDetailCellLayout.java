package org.telegram.ui.Cells;

/** Pixel geometry for the label-first Profile V2 information cell. */
final class ProfileDetailCellLayout {
    // ProfileInfoCardView.swift (iOS 4334a025) gives the glyph its
    // 30pt square at y=15 and trailing inset=12. Android requires a
    // larger accessible hit box; 48dp keeps the same visible geometry.
    static final int ACTION_TOUCH_SIZE_DP = 48;
    static final int ACTION_GLYPH_SIZE_DP = 30;
    static final int ACTION_GLYPH_TOP_DP = 15;
    static final int ACTION_GLYPH_TRAILING_DP = 12;
    static final int ACTION_BODY_GAP_DP = 8;

    private ProfileDetailCellLayout() {}

    static boolean stackLabels(int availableWidth, int labelWidth, int trailingLabelWidth, int gap) {
        return (long) labelWidth + trailingLabelWidth + gap > availableWidth;
    }

    static int trailingTop(int labelTop, int labelHeight, int gap, boolean stacked) {
        return stacked ? labelTop + labelHeight + gap : labelTop;
    }

    static int bodyTop(int labelTop, int labelHeight, int trailingHeight, int gap, boolean stacked) {
        return stacked
                ? trailingTop(labelTop, labelHeight, gap, true) + trailingHeight + gap
                : labelTop + Math.max(labelHeight, trailingHeight) + gap;
    }

    static int extraTop(int bodyTop, int bodyHeight) {
        return bodyTop + bodyHeight;
    }

    static int rowHeight(int minimum, int bodyTop, int bodyHeight, int bottomInset) {
        // The separator lies inside the row. It must not accumulate
        // a further physical pixel in every grouped row's height.
        return Math.max(minimum, bodyTop + bodyHeight + bottomInset);
    }

    static int actionPaddingLeading(int touchSize, int glyphSize) {
        return Math.max(0, touchSize - glyphSize) / 2;
    }

    static int actionPaddingTrailing(int touchSize, int glyphSize) {
        return Math.max(0, touchSize - glyphSize) - actionPaddingLeading(touchSize, glyphSize);
    }

    static int actionViewInset(int desiredGlyphInset, int internalPadding) {
        return Math.max(0, desiredGlyphInset - internalPadding);
    }

    static int actionTextTrailingInset(int touchSize, int viewTrailingInset, int gap) {
        return touchSize + viewTrailingInset + gap;
    }
}
