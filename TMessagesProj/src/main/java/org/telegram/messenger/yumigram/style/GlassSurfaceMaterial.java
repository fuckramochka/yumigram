package org.telegram.messenger.yumigram.style;

/** Flat Glass variant surfaces have a stable theme backing without live effects. */
public final class GlassSurfaceMaterial {
    private static final int RENDER_EFFECT_API = 31;

    private GlassSurfaceMaterial() {}

    static boolean useTranslucency(int api, boolean variantGlass, boolean liteGlass,
                                   boolean blur, boolean reducedMotion) {
        return api >= RENDER_EFFECT_API && variantGlass && liteGlass && blur && !reducedMotion;
    }

    /** Preserve the original tint over the list theme, not over moving content. */
    public static int dialogRowFill(int tint, int background, boolean liveGlass) {
        int alpha = (int) ((tint >>> 24) * .34f);
        if (liveGlass) {
            return (tint & 0xffffff) | (alpha << 24);
        }
        return 0xff000000
                | (mix(tint >>> 16, background >>> 16, alpha) << 16)
                | (mix(tint >>> 8, background >>> 8, alpha) << 8)
                | mix(tint, background, alpha);
    }

    private static int mix(int tint, int background, int alpha) {
        return ((tint & 255) * alpha + (background & 255) * (255 - alpha) + 127) / 255;
    }

    static int resolve(int themedColor, boolean message, boolean translucent) {
        if (!translucent) {
            return themedColor | 0xff000000;
        }
        int alpha = (int) ((themedColor >>> 24) * (message ? .78f : .68f));
        return (themedColor & 0x00ffffff) | (alpha << 24);
    }
}
