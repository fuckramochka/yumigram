package org.telegram.ui.Components.yumior;

import org.telegram.messenger.yumigram.style.ThemeRoles;
import org.telegram.ui.ActionBar.Theme;

/** Settings-only palette. Derive TIDE surfaces from the live Telegram theme; never store colors. */
public final class YumiorTokens {
    public static final int TITLE_SP = 24, LABEL_SP = 16, CAPTION_SP = 14, SECTION_SP = 15;
    public static final int MIN_TARGET_DP = 48, EDGE_DP = 20, ROW_GAP_DP = 12, PILL_RADIUS_DP = 28;
    public final int surface, hero, ink, secondaryInk, heroInk, accent, onAccent,
            divider, controlOutline, selected, disabledInk, error, quickSurface, quickInk, heroAccent, quickAccent, seam;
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
        // The board's near-black upper silhouette and muted tinted body, adapted to the active accent.
        hero = dark ? mix(background, 0xff000000, .80) : mix(background, primary, .075);
        int body = mix(background, over(dialog, background), .30);
        int tinted = mix(body, brand, dark ? (oled ? .10 : .13) : .07);
        // A restrained plum undertone belongs to the TIDE body, not the native accent.
        // Leave light, OLED and distinctly saturated custom bases untouched.
        surface = dark && !oled ? plumUndertone(tinted, body) : tinted;
        ink = ensure(over(primary, surface), surface, 4.5);
        secondaryInk = ensure(over(secondary, surface), surface, 4.5);
        heroInk = ensure(over(primary, hero), hero, 4.5);
        accent = ensure(brand, surface, 4.5);
        onAccent = ensure(ink, accent, 4.5);
        controlOutline = ensure(over(outline, surface), surface, 3);
        divider = mix(surface, controlOutline, .45); // Decorative only, no state or focus reliance.
        selected = accent; // Filled selected indicator.
        disabledInk = ensure(mix(secondaryInk, surface, .25), surface, 4.5);
        this.error = ensure(over(error, surface), surface, 4.5);
        quickSurface = mix(surface, hero, .58);
        quickInk = ensure(over(primary, quickSurface), quickSurface, 4.5);
        heroAccent = ensure(brand, hero, 4.5);
        quickAccent = ensure(brand, quickSurface, 4.5);
        seam = mix(surface, accent, dark ? .18 : .15);
    }

    static int plumUndertone(int tinted, int base) {
        int r = base >> 16 & 255, g = base >> 8 & 255, b = base & 255;
        int spread = Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b));
        double strength = .20 * Math.max(0, 1 - spread / 64.0);
        return mix(tinted, 0xff4b3348, strength);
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
