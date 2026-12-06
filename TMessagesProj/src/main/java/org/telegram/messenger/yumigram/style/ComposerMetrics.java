package org.telegram.messenger.yumigram.style;

/** Measurements owned by the message composer. Values are in dp. */
public final class ComposerMetrics {

    public final int minimumInputHeight;
    public final int verticalInset;

    public ComposerMetrics(int minimumInputHeight, int verticalInset) {
        this.minimumInputHeight = minimumInputHeight;
        this.verticalInset = verticalInset;
    }

    public static ComposerMetrics telegram() {
        return new ComposerMetrics(44, 0);
    }

    public static ComposerMetrics md3() {
        return new ComposerMetrics(48, 2);
    }

    public static ComposerMetrics glass() {
        return new ComposerMetrics(52, 4);
    }

    public static ComposerMetrics yumi() {
        return new ComposerMetrics(48, 3);
    }
}
