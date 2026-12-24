package org.telegram.ui.Cells;

/** Personal Profile V2 grouped rows, following ProfileModel at upstream iOS 4334a025. */
public final class ProfileV2GroupedLayoutMetrics {
    public static final int ACTION_MIN_HEIGHT_DP = 52;
    public static final int ACTION_TITLE_SIZE_SP = 17;
    public static final int HORIZONTAL_INSET_DP = 16;
    public static final int ACTION_ICON_SLOT_DP = 29;
    public static final int ACTION_ICON_SPACING_DP = 16;
    public static final int CARD_SPACING_DP = 16;
    public static final int CONTENT_BOTTOM_SPACING_DP = 24;

    private ProfileV2GroupedLayoutMetrics() {}

    public static int sectionSpacingDp(boolean terminal) {
        return terminal ? CONTENT_BOTTOM_SPACING_DP : CARD_SPACING_DP;
    }

    static int actionHeight(int minPx, float actualLineHeightPx, float defaultLineHeightPx) {
        return minPx + Math.max(0, (int) Math.ceil(actualLineHeightPx) - (int) Math.ceil(defaultLineHeightPx));
    }

    static int titleWidth(int width, int leading, int trailing) {
        return Math.max(0, width - leading - trailing);
    }
}
