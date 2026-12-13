package org.telegram.messenger.yumigram.style;

/** Typography and title spacing for the shared screen app bar. */
public final class AppBarMetrics {

    public final float titleScale;
    public final float subtitleScale;
    public final int titleVerticalInset;

    public AppBarMetrics(float titleScale, float subtitleScale, int titleVerticalInset) {
        this.titleScale = titleScale;
        this.subtitleScale = subtitleScale;
        this.titleVerticalInset = titleVerticalInset;
    }

    public static AppBarMetrics telegram() {
        return new AppBarMetrics(1f, 1f, 8);
    }

    public static AppBarMetrics yumi() {
        return new AppBarMetrics(1.02f, 1f, 8);
    }

    public static AppBarMetrics md3() {
        return new AppBarMetrics(1.14f, 1.04f, 9);
    }

    public static AppBarMetrics glass() {
        return new AppBarMetrics(1f, 1f, 6);
    }
}
