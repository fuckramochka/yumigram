package org.telegram.ui.Components.yumior;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.ViewGroup;

import org.telegram.ui.ActionBar.SimpleActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
import org.telegram.utils.glass.fade.GlassFadeBlurredDrawable;

import java.lang.ref.WeakReference;

/**
 * A fixed, opaque header for built-in Yumior settings only.
 *
 * BaseFragment's normal glass screens deliberately scroll through their padded
 * safe area beneath a translucent action bar. Settings opt out of that fade,
 * keep the native insets and buttons, clip the list at its existing padding,
 * and remove the decorative extra 6dp that previously overlapped the first row.
 */
public final class YumiorHeaderContinuity {
    private YumiorHeaderContinuity() {}

    /** Call after BaseFragment has attached and inset the native SimpleActionBar. */
    public static void install(SimpleActionBar header, ViewGroup list, Theme.ResourcesProvider provider) {
        if (header == null || list == null) return;
        Drawable background = header.getBackground();
        // Preserve an unrelated custom background. Native Yumior callers
        // explicitly disable the fade; tolerate the old native fade on reuse.
        if (background != null && !(background instanceof SolidHeader)
                && !(background instanceof GlassFadeBlurredDrawable)) return;
        list.setClipToPadding(true);
        header.setExtraHeight(0);
        if (background instanceof SolidHeader) {
            ((SolidHeader) background).updateColors();
            return;
        }
        SolidHeader solid = new SolidHeader(header, provider);
        header.setBackground(solid);
        // Keep the native 46dp buttons, focus/ripple, search/menu and click
        // semantics. Only the high-contrast giant glass circles are toned down.
        header.setButtonsGlassColorProvider(solid);
    }

    static boolean compatibleHeader(int candidate, int primary, int secondary, int statusBackground) {
        return YumiorTokens.contrast(YumiorTokens.over(primary, candidate), candidate) >= 4.5
                && YumiorTokens.contrast(YumiorTokens.over(secondary, candidate), candidate) >= 4.5
                && (YumiorTokens.luminance(candidate) > .7)
                   == (YumiorTokens.luminance(statusBackground) > .7);
    }

    static int chooseHeader(int candidate, int nativeSurface, int statusBackground, int primary, int secondary) {
        candidate = YumiorTokens.opaque(candidate);
        nativeSurface = YumiorTokens.opaque(nativeSurface);
        statusBackground = YumiorTokens.opaque(statusBackground);
        if (compatibleHeader(candidate, primary, secondary, statusBackground)) return candidate;
        if (compatibleHeader(nativeSurface, primary, secondary, statusBackground)) return nativeSurface;
        // A custom theme can make native foregrounds incompatible with its
        // own light-status threshold. Prefer its actual opaque status surface
        // over inventing foreground colors or changing system icon decisions.
        return statusBackground;
    }

    private static final class SolidHeader extends ColorDrawable
            implements Theme.Colorable, BlurredBackgroundColorProvider {
        private final WeakReference<SimpleActionBar> header;
        private final Theme.ResourcesProvider provider;
        private int button;

        SolidHeader(SimpleActionBar header, Theme.ResourcesProvider provider) {
            this.header = new WeakReference<>(header);
            this.provider = provider;
            updateColors();
        }

        @Override public void updateColors() {
            YumiorTokens tokens = YumiorTokens.resolve(provider);
            int primary = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider);
            int secondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider);
            int nativeSurface = Theme.getColor(Theme.key_windowBackgroundWhite, provider);
            int statusBackground = provider == null
                    ? Theme.getNonAnimatedColor(Theme.key_windowBackgroundGray)
                    : provider.getColorOrDefault(Theme.key_windowBackgroundGray);
            int color = chooseHeader(tokens.headerSurface, nativeSurface, statusBackground, primary, secondary);
            setColor(color);
            // Almost flush with the bar; the 46dp native hit target and
            // pressed selector remain native even as the idle chrome recedes.
            int proposed = YumiorTokens.mix(color, YumiorTokens.over(primary, color), .035);
            button = YumiorTokens.contrast(YumiorTokens.over(primary, proposed), proposed) >= 4.5 ? proposed : color;
            SimpleActionBar bar = header.get();
            if (bar != null && bar.getBackground() == this) bar.updateButtonsGlassColors();
        }

        @Override public int getBackgroundColor() { return button; }
        @Override public int getShadowColor() { return 0; }
        @Override public int getStrokeColorTop() { return 0; }
        @Override public int getStrokeColorBottom() { return 0; }
    }
}
