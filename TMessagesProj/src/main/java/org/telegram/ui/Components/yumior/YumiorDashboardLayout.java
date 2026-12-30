package org.telegram.ui.Components.yumior;

/** Physical-pixel layout arithmetic shared by the live hub and host regression tests. */
public final class YumiorDashboardLayout {
    public static final int IDENTITY_DP = 144, HEADER_GAP_DP = 12;

    private YumiorDashboardLayout() {}

    /** Keep the identity clear of the live update control; reserve both text columns. */
    public static boolean inlineHeader(int widthDp, float textScale) {
        return Float.isFinite(textScale) && textScale < 1.2f && widthDp >= 360
                && widthDp - 32 - IDENTITY_DP - HEADER_GAP_DP >= 155;
    }

    private static int widthAfter(int width, int... reserves) {
        long remaining = Math.max(0, width);
        for (int reserve : reserves) remaining -= Math.max(0, reserve);
        return (int) Math.max(0, remaining);
    }

    /** Prefer the actual measured weighted release slot; before layout use the exact native reserves. */
    public static int releasePanelWidth(int measuredPanel, int dashboard,
                                        int heroInsets, int editWithGap, int balanceSpacer) {
        return measuredPanel > 0 ? measuredPanel
                : widthAfter(dashboard, heroInsets, editWithGap, balanceSpacer);
    }

    /** Text and progress must remain inside the weighted slot and real child padding. */
    public static int releaseTextWidth(int panelWidth, int panelInsets, int copyInsets) {
        return widthAfter(panelWidth, panelInsets, copyInsets);
    }

    public static int releaseProgressWidth(int panelWidth, int panelInsets, int preferred) {
        return Math.min(Math.max(0, preferred), widthAfter(panelWidth, panelInsets));
    }

    /** A translated trailing value may wrap, without consuming the setting title. */
    public static int pinnedStateMaxWidth(int rowWidth, int leftPadding, int rightPadding, int gap) {
        int content = widthAfter(rowWidth, leftPadding, rightPadding, gap);
        return (int) ((long) content * 2 / 5);
    }

    /** Recompute from fresh insets, not the previous padding: repeatable inset/layout callbacks. */
    public static int bottomPadding(int systemBottom, int overscan, int dockReserve) {
        long result = (long) Math.max(0, systemBottom) + Math.max(0, overscan) + Math.max(0, dockReserve);
        return (int) Math.min(Integer.MAX_VALUE, result);
    }
}
