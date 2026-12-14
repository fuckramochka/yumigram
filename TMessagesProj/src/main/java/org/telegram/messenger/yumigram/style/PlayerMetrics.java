package org.telegram.messenger.yumigram.style;

/** Measurements owned by the persistent audio panel. Values are in dp. */
public final class PlayerMetrics {

    public final int bottomPanelHeight;
    public final int coverSize;
    public final int horizontalInset;
    public final int coverRadius;
    public final int expandedCoverRadius;
    public final int speedSliderRadius;
    public final int queueRowHeight;
    public final int queueCoverSize;
    public final int queueActionSize;

    public PlayerMetrics(int bottomPanelHeight, int coverSize, int horizontalInset,
                         int coverRadius, int expandedCoverRadius, int speedSliderRadius,
                         int queueRowHeight, int queueCoverSize, int queueActionSize) {
        this.bottomPanelHeight = bottomPanelHeight;
        this.coverSize = coverSize;
        this.horizontalInset = horizontalInset;
        this.coverRadius = coverRadius;
        this.expandedCoverRadius = expandedCoverRadius;
        this.speedSliderRadius = speedSliderRadius;
        this.queueRowHeight = queueRowHeight;
        this.queueCoverSize = queueCoverSize;
        this.queueActionSize = queueActionSize;
    }

    public static PlayerMetrics telegram() {
        return new PlayerMetrics(179, 44, 20, 4, 8, 6, 56, 44, 42);
    }

    public static PlayerMetrics yumi() {
        return new PlayerMetrics(184, 48, 18, 12, 20, 8, 62, 48, 44);
    }

    public static PlayerMetrics md3() {
        return new PlayerMetrics(184, 48, 20, 8, 16, 4, 62, 48, 48);
    }

    public static PlayerMetrics glass() {
        return new PlayerMetrics(194, 52, 20, 18, 28, 10, 68, 52, 48);
    }
}
