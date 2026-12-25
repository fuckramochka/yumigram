package org.telegram.ui.Components.yumior;

/** Physical-pixel layout arithmetic shared by the live hub and host regression tests. */
public final class YumiorDashboardLayout {
    private YumiorDashboardLayout() {}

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

    /** Recompute from fresh insets, not the previous padding: repeatable inset/layout callbacks. */
    public static int bottomPadding(int systemBottom, int overscan, int dockReserve) {
        long result = (long) Math.max(0, systemBottom) + Math.max(0, overscan) + Math.max(0, dockReserve);
        return (int) Math.min(Integer.MAX_VALUE, result);
    }
}
