package org.telegram.messenger.yumigram.style;

/** Material tokens. Only blur/glass behavior is changed — never theme or accent colors. */
public final class MaterialTokens {

    public final boolean glassEnabled;
    public final boolean blurEnabled;
    /** Multiplier for blur saturation/intensity; does not touch color keys. */
    public final float blurSaturation;

    public MaterialTokens(boolean glassEnabled, boolean blurEnabled, float blurSaturation) {
        this.glassEnabled = glassEnabled;
        this.blurEnabled = blurEnabled;
        this.blurSaturation = blurSaturation;
    }

    public static MaterialTokens plain() {
        return new MaterialTokens(false, false, 1f);
    }

    public static MaterialTokens md3() {
        return new MaterialTokens(false, false, 1f);
    }

    public static MaterialTokens glass() {
        return new MaterialTokens(true, true, 1.4f);
    }
}
