package org.telegram.messenger.yumigram.style;

/**
 * The four interface variants shipped by Yumigram.
 *
 * <p>An interface style is orthogonal to the color theme: it controls only shapes, sizes,
 * positions, materials, typography and motion. Colors, accents and {@code .attheme} files are
 * never modified. The style is persisted in {@link org.telegram.messenger.yumigram.YumiConfig}.</p>
 */
public enum InterfaceStyle {

    /** Material Design 3 / Pixel OS inspired look. */
    MD3_PIXEL("md3_pixel"),
    /** Apple Liquid Glass inspired look, built on Telegram's GlassEngine. */
    LIQUID_GLASS_IOS("liquid_glass_ios"),
    /** The current Yumigram look, captured as a first class style. */
    YUMI("yumi"),
    /** The existing Standard baseline, with the new variant-specific presentation disabled. */
    STANDARD_TELEGRAM("standard_telegram");

    public final String key;

    InterfaceStyle(String key) {
        this.key = key;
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
