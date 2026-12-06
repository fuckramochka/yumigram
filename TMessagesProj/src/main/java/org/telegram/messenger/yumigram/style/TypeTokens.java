package org.telegram.messenger.yumigram.style;

/** Typography tokens. Font assets are the ones already bundled in Telegram. */
public final class TypeTokens {

    public final String regularAsset;
    public final String mediumAsset;
    public final boolean systemFont;
    public final int mediumWeight;
    public final float textScale;

    public TypeTokens(String regularAsset, String mediumAsset, boolean systemFont,
                      int mediumWeight, float textScale) {
        this.regularAsset = regularAsset;
        this.mediumAsset = mediumAsset;
        this.systemFont = systemFont;
        this.mediumWeight = mediumWeight;
        this.textScale = textScale;
    }

    public static TypeTokens telegram() {
        return new TypeTokens(null, null, false, 500, 1f);
    }

    /** Yumi uses the bundled text family with a little more room in dense conversations. */
    public static TypeTokens yumi() {
        return new TypeTokens("fonts/rregular.ttf", "fonts/rmedium.ttf", false, 500, 1.02f);
    }

    /** Pixel/MD3: bundled Roboto with a slightly heavier emphasis weight. */
    public static TypeTokens md3() {
        return new TypeTokens("fonts/rregular.ttf", "fonts/rmedium.ttf", false, 600, 1.01f);
    }

    /** iOS-like: system typeface (SF on Apple platforms, Roboto on Android), medium weight. */
    public static TypeTokens glass() {
        return new TypeTokens(null, null, true, 500, 1.02f);
    }
}
