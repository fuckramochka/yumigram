package org.telegram.messenger.yumigram.style;

/** Geometry and emphasis for the shared destination-icon contract. */
public final class IconTokens {

    public final float navigationIconSize;
    public final float navigationIconTop;
    public final float navigationLabelTop;
    public final float selectedIconScale;

    public IconTokens(float navigationIconSize, float navigationIconTop,
                      float navigationLabelTop, float selectedIconScale) {
        this.navigationIconSize = navigationIconSize;
        this.navigationIconTop = navigationIconTop;
        this.navigationLabelTop = navigationLabelTop;
        this.selectedIconScale = selectedIconScale;
    }

    public static IconTokens telegram() {
        return new IconTokens(44, -6, 28.33f, 1f);
    }

    public static IconTokens md3() {
        return new IconTokens(40, -3, 26, 1.04f);
    }

    public static IconTokens glass() {
        return new IconTokens(42, -5, 27, 1.06f);
    }

    public static IconTokens yumi() {
        return new IconTokens(40, -4, 26, 1.08f);
    }
}
