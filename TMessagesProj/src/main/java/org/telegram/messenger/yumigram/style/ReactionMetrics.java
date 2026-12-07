package org.telegram.messenger.yumigram.style;

/** Geometry for reaction and saved-tag chips rendered below messages. */
public final class ReactionMetrics {
    public final int chipHeight;
    public final int chipGap;
    public final int chipRadius;

    public ReactionMetrics(int chipHeight, int chipGap, int chipRadius) {
        this.chipHeight = chipHeight;
        this.chipGap = chipGap;
        this.chipRadius = chipRadius;
    }

    public static ReactionMetrics telegram() {
        return new ReactionMetrics(26, 4, 13);
    }

    public static ReactionMetrics yumi() {
        return new ReactionMetrics(28, 5, 11);
    }

    public static ReactionMetrics md3() {
        return new ReactionMetrics(28, 6, 9);
    }

    public static ReactionMetrics glass() {
        return new ReactionMetrics(30, 7, 15);
    }
}
