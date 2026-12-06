package org.telegram.messenger.yumigram.style;

/** Measurements owned by the persistent audio panel. Values are in dp. */
public final class PlayerMetrics {

    public final int bottomPanelHeight;
    public final int coverSize;
    public final int horizontalInset;

    public PlayerMetrics(int bottomPanelHeight, int coverSize, int horizontalInset) {
        this.bottomPanelHeight = bottomPanelHeight;
        this.coverSize = coverSize;
        this.horizontalInset = horizontalInset;
    }

    public static PlayerMetrics telegram() {
        return new PlayerMetrics(179, 44, 20);
    }

    public static PlayerMetrics yumi() {
        return new PlayerMetrics(184, 48, 18);
    }

    public static PlayerMetrics md3() {
        return new PlayerMetrics(184, 48, 20);
    }

    public static PlayerMetrics glass() {
        return new PlayerMetrics(194, 52, 20);
    }
}
