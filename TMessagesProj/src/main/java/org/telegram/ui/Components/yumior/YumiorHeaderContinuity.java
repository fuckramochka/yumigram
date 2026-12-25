package org.telegram.ui.Components.yumior;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;

import org.telegram.ui.ActionBar.SimpleActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.utils.glass.fade.GlassFadeBlurredDrawable;

import java.lang.ref.WeakReference;

/**
 * Built-in settings only. Keep BaseFragment's native, GlassEngine-registered fade as the first
 * layer; paint the continuous TIDE hero over it only when native rendering needs no fallback.
 * Never change SimpleActionBar's text/icon colors, its search/menu state or navigation.
 */
public final class YumiorHeaderContinuity {
    private YumiorHeaderContinuity() {}

    /** Call after the native BaseFragment.onViewCreated hook; idempotent for a given header. */
    public static void install(SimpleActionBar header, Theme.ResourcesProvider provider) {
        if (header == null || header.getBackground() instanceof HeaderLayer) return;
        Drawable nativeFade = header.getBackground();
        // Do not replace a custom action-bar background, including plugins and unrelated screens.
        if (!(nativeFade instanceof GlassFadeBlurredDrawable)) return;
        HeaderLayer layer = new HeaderLayer(nativeFade, new HeroOverlay(header, provider));
        header.setBackground(layer);
        // View.setBackground clears the former Drawable callback; LayerDrawable was
        // constructed before that call, so reconnect the same registered native fade.
        nativeFade.setCallback(layer);
    }

    static boolean compatibleHero(int hero, int primary, int secondary, int statusBackground) {
        // Preserve the native light/dark status icon decision (BaseFragment.isLightStatusBar).
        return YumiorTokens.contrast(YumiorTokens.over(primary, hero), hero) >= 4.5
                && YumiorTokens.contrast(YumiorTokens.over(secondary, hero), hero) >= 4.5
                && (YumiorTokens.luminance(hero) > .7)
                   == (YumiorTokens.luminance(statusBackground) > .7);
    }

    static boolean shouldShowHero(boolean compatible, boolean searchVisible, float searchFactor,
                                  boolean actionMode, float actionModeFactor, boolean nativeBackAction) {
        return compatible && !searchVisible && searchFactor == 0f && !actionMode
                && actionModeFactor == 0f && !nativeBackAction;
    }

    /** LayerDrawable preserves native bounds, callback, state, alpha and drawable ownership. */
    private static final class HeaderLayer extends LayerDrawable implements Theme.Colorable {
        private final HeroOverlay overlay;

        HeaderLayer(Drawable nativeFade, HeroOverlay overlay) {
            super(new Drawable[] {nativeFade, overlay});
            this.overlay = overlay;
            setPaddingMode(PADDING_MODE_STACK);
        }

        @Override public void updateColors() {
            overlay.updateColors();
        }
    }

    private static final class HeroOverlay extends Drawable {
        private final WeakReference<SimpleActionBar> header;
        private final Theme.ResourcesProvider provider;
        private final Paint paint = new Paint();
        private boolean compatible;
        private int hero;
        private int alpha = 255;

        HeroOverlay(SimpleActionBar header, Theme.ResourcesProvider provider) {
            this.header = new WeakReference<>(header);
            this.provider = provider;
            updateColors();
        }

        void updateColors() {
            YumiorTokens tokens = YumiorTokens.resolve(provider);
            int primary = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider);
            int secondary = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider);
            int statusBackground = provider == null
                    ? Theme.getNonAnimatedColor(Theme.key_windowBackgroundGray)
                    : provider.getColorOrDefault(Theme.key_windowBackgroundGray);
            hero = tokens.hero;
            compatible = compatibleHero(hero, primary, secondary, statusBackground);
            paint.setColor(hero);
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void draw(Canvas canvas) {
            SimpleActionBar bar = header.get();
            // Keep original fade and search text throughout both enter and exit transitions,
            // action mode and menu overlay. No polling, animation or invalidation from draw.
            if (alpha == 255 && bar != null && shouldShowHero(compatible, bar.isSearchFieldVisible(), bar.getSearchFactor(),
                    bar.isActionModeShowed(), bar.getActionModeFactor(), bar.hasBackAction())) {
                canvas.drawRect(getBounds(), paint);
            }
        }

        @Override public void setAlpha(int alpha) {
            this.alpha = Math.max(0, Math.min(255, alpha));
            paint.setAlpha(this.alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
