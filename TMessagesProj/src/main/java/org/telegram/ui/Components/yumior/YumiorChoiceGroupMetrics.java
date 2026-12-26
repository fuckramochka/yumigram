package org.telegram.ui.Components.yumior;

/** Pure width and native ID contract for TIDE's optional three-choice presentation. */
final class YumiorChoiceGroupMetrics {
    static final int COUNT = 3;
    static final int EDGE_DP = 20;
    static final int GAP_DP = 6;
    static final int MIN_WIDTH_DP = 360;
    static final int PREVIEW_WIDTH_DP = 60, PREVIEW_HEIGHT_DP = 40;
    static final int ROW_PREVIEW_WIDTH_DP = 46, ROW_PREVIEW_HEIGHT_DP = 30;
    static final float MAX_FONT_SCALE = 1.3f;
    private YumiorChoiceGroupMetrics() {}

    /** Pure width calculation also used by the host fixture. The width is the whole settings list. */
    static int columnWidth(int width, int edge, int gap) {
        long inner = Math.max(0L, (long) width - 2L * Math.max(0, edge) - 2L * Math.max(0, gap));
        return (int) Math.min(Integer.MAX_VALUE, inner / COUNT);
    }

    static boolean fitsGeometry(int width, float density, float fontScale) {
        if (width <= 0 || !Float.isFinite(density) || density <= 0 || !Float.isFinite(fontScale)
                || fontScale <= 0 || fontScale >= MAX_FONT_SCALE) return false;
        return width >= Math.ceil(MIN_WIDTH_DP * (double) density)
                && columnWidth(width, dp(EDGE_DP, density), dp(GAP_DP, density)) >= dp(PREVIEW_WIDTH_DP + 12, density);
    }

    static boolean validIds(int[] ids, int selectedId) {
        if (ids == null || ids.length != COUNT) return false;
        boolean selectedFound = false;
        for (int i = 0; i < COUNT; i++) {
            if (ids[i] <= 0) return false;
            if (ids[i] == selectedId) selectedFound = true;
            for (int j = 0; j < i; j++) if (ids[i] == ids[j]) return false;
        }
        return selectedFound;
    }

    static int dp(int value, float density) {
        return (int) Math.ceil(value * density);
    }

}
