package org.telegram.ui.Components.yumior;

/** Integer-pixel widths for a native settings row; independent of Android view measurement. */
public final class YumiorRowLayout {
    public final int titleWidth;
    public final int valueWidth;
    public final boolean stackedValue;
    public final boolean wrappedValue;

    private YumiorRowLayout(int titleWidth, int valueWidth, boolean stackedValue, boolean wrappedValue) {
        this.titleWidth = titleWidth;
        this.valueWidth = valueWidth;
        this.stackedValue = stackedValue;
        this.wrappedValue = wrappedValue;
    }

    public static YumiorRowLayout plan(int contentWidth, float titleDesired, int valueDesired, int gap, boolean withValue) {
        return plan(contentWidth, titleDesired, valueDesired, gap, withValue, false);
    }

    public static YumiorRowLayout plan(int contentWidth, float titleDesired, int valueDesired, int gap,
                                       boolean withValue, boolean explicitLineBreak) {
        int width = Math.max(1, contentWidth);
        int value = withValue ? Math.max(0, Math.min(width, valueDesired)) : 0;
        int spacing = Math.max(0, gap);
        boolean wrapped = withValue && (valueDesired > width || explicitLineBreak);
        if (wrapped) value = width;
        boolean stacked = wrapped || (withValue && ((double) Math.max(0f, titleDesired) + Math.max(0, valueDesired)
                + spacing > width || value + (long) spacing >= width));
        int title = stacked || !withValue ? width : Math.max(1, width - value - spacing);
        return new YumiorRowLayout(title, value, stacked, wrapped);
    }
}
