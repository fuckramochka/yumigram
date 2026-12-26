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
        return plan(contentWidth, titleDesired, valueDesired, gap, withValue, explicitLineBreak, false);
    }

    /** Hub destinations reserve the dedicated status line consistently instead of
     * moving it beside the title whenever a new, shorter state arrives. */
    public static YumiorRowLayout plan(int contentWidth, float titleDesired, int valueDesired, int gap,
                                       boolean withValue, boolean explicitLineBreak, boolean preferStacked) {
        int width = Math.max(1, contentWidth);
        int value = withValue ? Math.max(0, Math.min(width, valueDesired)) : 0;
        int spacing = Math.max(0, gap);
        boolean wrapped = withValue && (valueDesired > width || explicitLineBreak);
        if (wrapped) value = width;
        boolean stacked = wrapped || (withValue && (preferStacked || (double) Math.max(0f, titleDesired) + Math.max(0, valueDesired)
                + spacing > width || value + (long) spacing >= width));
        int title = stacked || !withValue ? width : Math.max(1, width - value - spacing);
        return new YumiorRowLayout(title, value, stacked, wrapped);
    }

    static float groupInset(float width, float desired) {
        return Math.min(Math.max(0f, desired), Math.max(0f, width / 4f));
    }

    static float groupRadius(float width, float height, float desired) {
        return Math.min(Math.max(0f, desired), Math.max(0f, Math.min(width, height) / 2f));
    }

    /** Width for the genuine reset action; leave the heading its own column. */
    public static int sectionActionWidth(int available, int desired, int minimum) {
        final int width = Math.max(0, available);
        final int ceiling = Math.max(0, width / 2);
        return Math.min(ceiling, Math.max(Math.max(0, minimum), desired));
    }
}
