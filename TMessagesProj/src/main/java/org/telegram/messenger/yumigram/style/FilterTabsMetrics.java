package org.telegram.messenger.yumigram.style;

/** Component-local layout for the chat folder/space selector, in dp. */
public final class FilterTabsMetrics {
    public final float itemGap;
    public final float itemInset;
    public final float labelSize;
    public final int indicatorHeight;
    public final int indicatorRadius;
    public final int indicatorAlpha;

    public FilterTabsMetrics(float itemGap, float itemInset, float labelSize,
                             int indicatorHeight, int indicatorRadius, int indicatorAlpha) {
        this.itemGap = itemGap;
        this.itemInset = itemInset;
        this.labelSize = labelSize;
        this.indicatorHeight = indicatorHeight;
        this.indicatorRadius = indicatorRadius;
        this.indicatorAlpha = indicatorAlpha;
    }

    public static FilterTabsMetrics telegram() { return new FilterTabsMetrics(24f, 12.5f, 14f, 28, 14, 31); }
    public static FilterTabsMetrics md3() { return new FilterTabsMetrics(20f, 10f, 14f, 32, 16, 42); }
    public static FilterTabsMetrics glass() { return new FilterTabsMetrics(24f, 12f, 14f, 30, 15, 36); }
    public static FilterTabsMetrics yumi() { return new FilterTabsMetrics(18f, 8f, 14f, 32, 12, 46); }
}
