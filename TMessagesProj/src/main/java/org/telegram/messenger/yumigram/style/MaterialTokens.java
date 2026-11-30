package org.telegram.messenger.yumigram.style;

/** Material/elevation tokens. Glass flags are mirrored into LiteMode in {@link UiStyleManager}. */
public final class MaterialTokens {

    public final boolean glassEnabled;
    public final boolean blurEnabled;
    /** Alpha applied to glass surfaces (0..255). */
    public final int surfaceAlpha;
    public final float blurSaturation;
    /** Tonal elevation in OKLCH lightness steps, used by the MD3 palette. */
    public final float tonalElevation;

    public MaterialTokens(boolean glassEnabled, boolean blurEnabled, int surfaceAlpha,
                          float blurSaturation, float tonalElevation) {
        this.glassEnabled = glassEnabled;
        this.blurEnabled = blurEnabled;
        this.surfaceAlpha = surfaceAlpha;
        this.blurSaturation = blurSaturation;
        this.tonalElevation = tonalElevation;
    }

    public static MaterialTokens plain() {
        return new MaterialTokens(false, false, 255, 1f, 0f);
    }

    public static MaterialTokens md3() {
        return new MaterialTokens(false, false, 255, 1f, 0.06f);
    }

    public static MaterialTokens glass() {
        return new MaterialTokens(true, true, 0xE6, 1.4f, 0f);
    }
}
