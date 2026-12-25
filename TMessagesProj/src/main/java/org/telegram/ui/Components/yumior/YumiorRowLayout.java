package org.telegram.ui.Components.yumior;

/** Integer-pixel widths for a native settings row; independent of Android view measurement. */
public final class YumiorRowLayout {
    public final int titleWidth;
    public final int valueWidth;
    public final boolean stackedValue;

    private YumiorRowLayout(int titleWidth, int valueWidth, boolean stackedValue) {
        this.titleWidth = titleWidth;
        this.valueWidth = valueWidth;
        this.stackedValue = stackedValue;
    }

    public static YumiorRowLayout plan(int contentWidth, float titleDesired, int valueDesired, int gap, boolean withValue) {
        int width = Math.max(1, contentWidth);
        int value = withValue ? Math.max(0, Math.min(width, valueDesired)) : 0;
        int spacing = Math.max(0, gap);
        boolean stacked = withValue && ((double) Math.max(0f, titleDesired) + Math.max(0, valueDesired)
                + spacing > width || value + (long) spacing >= width);
        int title = stacked || !withValue ? width : Math.max(1, width - value - spacing);
        return new YumiorRowLayout(title, value, stacked);
    }
}
