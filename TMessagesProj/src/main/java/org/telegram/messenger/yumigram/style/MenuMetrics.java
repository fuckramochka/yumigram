package org.telegram.messenger.yumigram.style;

/** Geometry for client-owned contextual and action-menu rows. */
public final class MenuMetrics {

    public final int itemHeight;
    public final int itemRadius;
    public final int horizontalInset;

    public MenuMetrics(int itemHeight, int itemRadius, int horizontalInset) {
        this.itemHeight = itemHeight;
        this.itemRadius = itemRadius;
        this.horizontalInset = horizontalInset;
    }

    public static MenuMetrics telegram() {
        return new MenuMetrics(48, 0, 18);
    }

    public static MenuMetrics yumi() {
        return new MenuMetrics(50, 20, 18);
    }

    public static MenuMetrics md3() {
        return new MenuMetrics(52, 16, 16);
    }

    public static MenuMetrics glass() {
        return new MenuMetrics(54, 24, 20);
    }
}
