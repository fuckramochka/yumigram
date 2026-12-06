package org.telegram.messenger.yumigram.style;

/** Component-local spacing rhythm. All values are dp and never affect unrelated screens. */
public final class SpacingTokens {

    public final int contentInset;
    public final int sectionInset;
    public final int sectionGap;
    public final int navigationInset;

    public SpacingTokens(int contentInset, int sectionInset, int sectionGap, int navigationInset) {
        this.contentInset = contentInset;
        this.sectionInset = sectionInset;
        this.sectionGap = sectionGap;
        this.navigationInset = navigationInset;
    }

    public static SpacingTokens telegram() {
        return new SpacingTokens(16, 7, 8, 12);
    }

    public static SpacingTokens yumi() {
        return new SpacingTokens(18, 10, 12, 10);
    }

    public static SpacingTokens md3() {
        return new SpacingTokens(16, 14, 16, 8);
    }

    public static SpacingTokens glass() {
        return new SpacingTokens(20, 16, 18, 12);
    }
}
