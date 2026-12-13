package org.telegram.messenger.yumigram.style;

/** Component-local layout for the chat folder/space selector, in dp. */
public final class FilterTabsMetrics {
    public final float itemGap;
    public final float itemInset;
    public final float labelSize;
    public final int indicatorHeight;
    public final int indicatorRadius;
    public final int indicatorAlpha;
    public final boolean underlineIndicator;

    public FilterTabsMetrics(float itemGap, float itemInset, float labelSize,
                             int indicatorHeight, int indicatorRadius, int indicatorAlpha,
                             boolean underlineIndicator) {
        this.itemGap = itemGap;
        this.itemInset = itemInset;
        this.labelSize = labelSize;
        this.indicatorHeight = indicatorHeight;
        this.indicatorRadius = indicatorRadius;
        this.indicatorAlpha = indicatorAlpha;
        this.underlineIndicator = underlineIndicator;
    }

    public static FilterTabsMetrics telegram() { return new FilterTabsMetrics(24f, 12.5f, 14f, 28, 14, 31, false); }
    public static FilterTabsMetrics md3() { return new FilterTabsMetrics(20f, 10f, 14f, 3, 2, 255, true); }
    public static FilterTabsMetrics glass() { return new FilterTabsMetrics(24f, 12f, 14f, 30, 15, 36, false); }
    public static FilterTabsMetrics yumi() { return new FilterTabsMetrics(18f, 8f, 14f, 32, 12, 46, false); }
}
