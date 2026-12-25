package org.telegram.ui.Components.yumior;

import org.telegram.messenger.yumigram.style.ThemeRoles;
import org.telegram.ui.ActionBar.Theme;

/** Settings-only palette. Derive TIDE surfaces from the live Telegram theme; never store colors. */
public final class YumiorTokens {
    public static final int TITLE_SP = 23, LABEL_SP = 16, CAPTION_SP = 13, SECTION_SP = 14;
    public static final int MIN_TARGET_DP = 48, EDGE_DP = 16, ROW_GAP_DP = 10, PILL_RADIUS_DP = 26;
    public static final int ROW_MIN_DP = 48, ROW_ICON_DP = 22, ROW_LABEL_SP = 15, ROW_VALUE_SP = 13;
    public static final int HUB_SEAM_DP = 48, DETAIL_SEAM_DP = 44;
    public final int surface, rowSurface, sectionSurface, sectionInk, hero, headerSurface, ink, secondaryInk, heroInk, accent, onAccent,
            divider, controlOutline, selected, disabledInk, error, quickSurface, quickInk, heroAccent, quickAccent, seam;
    // Release text sits on its own tinted pill, not directly on the hero.
    public final int releaseSurface, releaseInk, releaseAccent;
    public final boolean dark, oled;

    public static YumiorTokens resolve(Theme.ResourcesProvider provider) {
        ThemeRoles r = ThemeRoles.resolve(provider);
        return fromColors(r.background, r.surface, r.primaryText, r.secondaryText, r.accent, r.outline, r.error);
    }

    // Pure function for validation and theme-preview use.
    public static YumiorTokens fromColors(int background, int dialog, int primary, int secondary,
                                           int brand, int outline, int error) {
        return new YumiorTokens(background, dialog, primary, secondary, brand, outline, error);
    }

    private YumiorTokens(int background, int dialog, int primary, int secondary, int brand, int outline, int error) {
        background = opaque(background);
        brand = over(brand, background);
        dark = luminance(background) < .28;
        oled = dark && luminance(background) < .006;
        // Use the selected theme as the ground, not as a heavy purple filter.
        // Lift the former near-black hero into a deep neutral plum for dark
        // non-OLED themes; retain the truly black OLED silhouette.
        int body = mix(background, over(dialog, background), .24);
        int tinted = mix(body, brand, dark ? (oled ? .06 : .055) : .035);
        surface = dark && !oled ? plumUndertone(tinted, body) : tinted;
        hero = oled ? background : dark ? mix(surface, 0xff000000, .42) : mix(surface, primary, .035);
        headerSurface = hero;
        sectionSurface = surface;
        int proposedRow = mix(surface, dark ? 0xffffffff : 0xff000000, dark ? .045 : .025);
        // A custom theme near the black/white contrast crossover may have
        // no shared neutral at 4.5:1. Keep its body and rows the same tone.
        rowSurface = sharedNeutralContrast(surface, proposedRow) >= 4.5 ? proposedRow : surface;
        ink = ensureOnBoth(over(primary, surface), surface, rowSurface, 4.5);
        secondaryInk = ensureOnBoth(over(secondary, surface), surface, rowSurface,
                sharedNeutralContrast(surface, rowSurface) >= 5 ? 5 : 4.5);
        heroInk = ensure(over(primary, hero), hero, 4.5);
        accent = ensureOnBoth(brand, surface, rowSurface, 4.5);
        onAccent = ensure(ink, accent, 4.5);
        sectionInk = ensure(mix(secondaryInk, accent, .17), sectionSurface,
                sharedNeutralContrast(sectionSurface, sectionSurface) >= 5 ? 5 : 4.5);
        controlOutline = ensureOnBoth(over(outline, surface), surface, rowSurface, 3);
        divider = mix(rowSurface, controlOutline, .30); // Decorative only, no state or focus reliance.
        selected = accent;
        disabledInk = ensureOnBoth(mix(secondaryInk, surface, .25), surface, rowSurface, 4.5);
        this.error = ensureOnBoth(over(error, surface), surface, rowSurface, 4.5);
        quickSurface = mix(surface, hero, .56);
        quickInk = ensure(over(primary, quickSurface), quickSurface, 4.5);
        heroAccent = ensure(brand, hero, 4.5);
        releaseSurface = mix(hero, heroAccent, .08);
        releaseInk = ensure(heroInk, releaseSurface, 4.5);
        releaseAccent = ensure(heroAccent, releaseSurface, 4.5);
        quickAccent = ensure(brand, quickSurface, 4.5);
        seam = mix(surface, accent, dark ? .16 : .13);
    }

    static int plumUndertone(int tinted, int base) {
        int r = base >> 16 & 255, g = base >> 8 & 255, b = base & 255;
        int spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        double strength = .18 * Math.max(0, 1 - spread / 64.0);
        return mix(tinted, 0xff332334, strength);
    }

    private static double minContrast(int color, int first, int second) {
        return Math.min(contrast(color, first), contrast(color, second));
    }

    static double sharedNeutralContrast(int first, int second) {
        return Math.max(minContrast(0xff000000, first, second), minContrast(0xffffffff, first, second));
    }

    /** Ensure one ink remains legible on both settings-local tonal surfaces. */
    static int ensureOnBoth(int foreground, int first, int second, double ratio) {
        foreground = over(foreground, opaque(first));
        if (minContrast(foreground, first, second) >= ratio) return foreground;
        int target = minContrast(0xff000000, first, second) >= minContrast(0xffffffff, first, second)
                ? 0xff000000 : 0xffffffff;
        double low = 0, high = 1;
        for (int i = 0; i < 16; i++) {
            double mid = (low + high) * .5;
            if (minContrast(mix(foreground, target, mid), first, second) >= ratio) high = mid;
            else low = mid;
        }
        int candidate = mix(foreground, target, high);
        return minContrast(candidate, first, second) >= ratio ? candidate : target;
    }

    static int opaque(int c) { return c | 0xff000000; }

    static int over(int foreground, int background) {
        return mix(background, opaque(foreground), (foreground >>> 24) / 255.0);
    }

    public static int mix(int from, int to, double t) {
        t = Math.max(0, Math.min(1, t));
        return 0xff000000 | channel(from, to, 16, t) << 16 | channel(from, to, 8, t) << 8 | channel(from, to, 0, t);
    }

    private static int channel(int from, int to, int shift, double t) {
        return (int) Math.round((from >> shift & 255) * (1 - t) + (to >> shift & 255) * t);
    }

    private static double linear(int v) {
        double f = v / 255.0;
        return f <= .04045 ? f / 12.92 : Math.pow((f + .055) / 1.055, 2.4);
    }

    public static double luminance(int color) {
        return .2126 * linear(color >> 16 & 255) + .7152 * linear(color >> 8 & 255) + .0722 * linear(color & 255);
    }

    public static double contrast(int first, int second) {
        double a = luminance(first), b = luminance(second);
        return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
    }

    /** Find the closest progression toward the higher-contrast neutral, preserving hue where possible. */
    public static int ensure(int foreground, int background, double ratio) {
        foreground = over(foreground, opaque(background));
        if (contrast(foreground, background) >= ratio) return foreground;
        int target = contrast(0xff000000, background) >= contrast(0xffffffff, background) ? 0xff000000 : 0xffffffff;
        double low = 0, high = 1;
        for (int i = 0; i < 16; i++) {
            double mid = (low + high) * .5;
            if (contrast(mix(foreground, target, mid), background) >= ratio) high = mid;
            else low = mid;
        }
        int candidate = mix(foreground, target, high);
        return contrast(candidate, background) >= ratio ? candidate : target;
    }
}
