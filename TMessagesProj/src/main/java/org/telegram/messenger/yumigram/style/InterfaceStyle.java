package org.telegram.messenger.yumigram.style;

/**
 * The four interface variants shipped by Yumigram.
 *
 * <p>An interface style is orthogonal to the color theme: it controls shapes, materials,
 * typography, motion and (optionally) a color overlay that is applied on top of the user's
 * {@code .attheme}. The style is persisted in {@link org.telegram.messenger.yumigram.YumiConfig}.</p>
 */
public enum InterfaceStyle {

    /** Material Design 3 / Pixel OS inspired look. */
    MD3_PIXEL("md3_pixel"),
    /** Apple Liquid Glass inspired look, built on Telegram's GlassEngine. */
    LIQUID_GLASS_IOS("liquid_glass_ios"),
    /** The current Yumigram look, captured as a first class style. */
    YUMI("yumi"),
    /** Untouched Telegram look: built-in themes, no fork-specific overrides. */
    STANDARD_TELEGRAM("standard_telegram");

    public final String key;

    InterfaceStyle(String key) {
        this.key = key;
    }

    public boolean hasColorOverlay() {
        return this == MD3_PIXEL || this == LIQUID_GLASS_IOS;
    }

    public static InterfaceStyle fromKey(String key, InterfaceStyle fallback) {
        if (key != null) {
            for (InterfaceStyle style : values()) {
                if (style.key.equals(key)) {
                    return style;
                }
            }
        }
        return fallback;
    }
}
