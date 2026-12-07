package org.telegram.messenger.yumigram.style;

/** Row measurements for preference and settings lists, in dp. */
public final class SettingsMetrics {

    public final int rowHeight;
    public final int checkRowHeight;
    public final int valueRowHeight;
    public final int detailRowHeight;
    public final int sectionHeaderHeight;
    public final int dividerInset;

    public SettingsMetrics(int rowHeight, int checkRowHeight, int valueRowHeight, int detailRowHeight,
                           int sectionHeaderHeight, int dividerInset) {
        this.rowHeight = rowHeight;
        this.checkRowHeight = checkRowHeight;
        this.valueRowHeight = valueRowHeight;
        this.detailRowHeight = detailRowHeight;
        this.sectionHeaderHeight = sectionHeaderHeight;
        this.dividerInset = dividerInset;
    }

    public static SettingsMetrics telegram() {
        return new SettingsMetrics(50, 50, 64, 64, 40, 20);
    }

    public static SettingsMetrics yumi() {
        return new SettingsMetrics(54, 54, 68, 68, 44, 24);
    }

    public static SettingsMetrics md3() {
        return new SettingsMetrics(56, 56, 70, 68, 48, 24);
    }

    public static SettingsMetrics glass() {
        return new SettingsMetrics(54, 54, 70, 70, 46, 28);
    }
}
