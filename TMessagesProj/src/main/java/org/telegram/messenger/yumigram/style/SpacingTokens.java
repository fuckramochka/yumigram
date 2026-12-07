package org.telegram.messenger.yumigram.style;

/** Component-local spacing rhythm. All values are dp and never affect unrelated screens. */
public final class SpacingTokens {

    public final int contentInset;
    public final int sectionInset;
    public final int sectionGap;
    public final int navigationInset;
    public final int emptyStateInset;
    public final int emptyStateIllustrationSize;
    public final int emptyStateIllustrationGap;

    public SpacingTokens(int contentInset, int sectionInset, int sectionGap, int navigationInset,
                         int emptyStateInset, int emptyStateIllustrationSize, int emptyStateIllustrationGap) {
        this.contentInset = contentInset;
        this.sectionInset = sectionInset;
        this.sectionGap = sectionGap;
        this.navigationInset = navigationInset;
        this.emptyStateInset = emptyStateInset;
        this.emptyStateIllustrationSize = emptyStateIllustrationSize;
        this.emptyStateIllustrationGap = emptyStateIllustrationGap;
    }

    public static SpacingTokens telegram() {
        return new SpacingTokens(16, 7, 8, 12, 20, 150, 20);
    }

    public static SpacingTokens yumi() {
        return new SpacingTokens(18, 10, 12, 10, 22, 164, 24);
    }

    public static SpacingTokens md3() {
        return new SpacingTokens(16, 14, 16, 8, 24, 176, 24);
    }

    public static SpacingTokens glass() {
        return new SpacingTokens(20, 16, 18, 12, 26, 184, 28);
    }
}
