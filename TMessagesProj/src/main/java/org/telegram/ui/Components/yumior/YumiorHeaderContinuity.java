package org.telegram.ui.Components.yumior;

import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.ActionBar;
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
 * keep the native insets and buttons, clip the list at its physical safe
 * viewport, and remove the decorative extra 6dp that previously overlapped the first row.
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
                && !(background instanceof GlassFadeBlurredDrawable)) {
            // A previously scoped bar may have received a custom background
            // during reuse. Restore its ordinary row position without styling it.
            header.setYumiorStableTopInset(-1);
            return;
        }
        list.setClipToPadding(true);
        header.setExtraHeight(0);
        if (background instanceof SolidHeader && ((SolidHeader) background).isOwnedBy(header, provider)) {
            ((SolidHeader) background).updateColors();
            return;
        }
        SolidHeader solid = new SolidHeader(header, provider);
        header.setBackground(solid);
        // Keep the native 46dp buttons, focus/ripple, search/menu and click
        // semantics. Only the high-contrast giant glass circles are toned down.
        header.setButtonsGlassColorProvider(solid);
    }

    /**
     * The settings hub has an opaque, fixed header, not a glass pane that
     * overdraws scrolling content. Give it a physical list viewport starting
     * below the toolbar instead of a negative top margin + oversized padding.
     * BaseFragment reapplies its native glass parameters on each inset
     * callback; this is deliberately recomputed from current insets and
     * native row metrics, never from a previously applied list padding.
     * The bottom overscan/dock reserve and both horizontal insets stay native.
     */
    public static void applyHubTopViewport(SimpleActionBar header, ViewGroup list, int systemTop) {
        applyTopViewport(header, list, systemTop, 0);
    }

    /** Stable, undecorated breathing room on every detail route, including search. */
    public static void applyDetailTopViewport(SimpleActionBar header, ViewGroup list, int systemTop) {
        applyTopViewport(header, list, systemTop, AndroidUtilities.dp(8));
    }

    private static void applyTopViewport(SimpleActionBar header, ViewGroup list, int systemTop, int topContentPadding) {
        if (header == null || list == null) return;
        if (!(header.getBackground() instanceof SolidHeader)) {
            header.setYumiorStableTopInset(-1);
            return;
        }
        if (!(list.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) return;
        // A list's physical origin and native toolbar's measured row must
        // agree even when the local stable inset is larger than the global
        // status-bar height. Keeping this on each inset replay also resets
        // the old local inset when the pane shrinks or rotates.
        header.setYumiorStableTopInset(Math.max(0, systemTop));
        ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) list.getLayoutParams();
        int top = hubTopMargin(systemTop, AndroidUtilities.statusBarHeight, header.getOccupyStatusBar(),
                ActionBar.getCurrentActionBarHeight(), header.getExtraHeight());
        if (margins.topMargin != top) {
            margins.topMargin = top;
            list.requestLayout();
        }
        if (list.getPaddingTop() != topContentPadding) {
            list.setPadding(list.getPaddingLeft(), topContentPadding, list.getPaddingRight(), list.getPaddingBottom());
        }
        list.setClipToPadding(true);
        // An actual fading framework scrollbar, aligned to the padded safe
        // viewport. No separate overlay, fast-scroll control, or content
        // position calculation. The parent consumes horizontal system insets
        // on VERTICAL edge-to-edge fragments; never apply them a second time.
        if (list.getScrollBarStyle() != View.SCROLLBARS_INSIDE_OVERLAY) {
            list.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        }
        if (!list.isVerticalScrollBarEnabled()) list.setVerticalScrollBarEnabled(true);
        if (!list.isScrollbarFadingEnabled()) list.setScrollbarFadingEnabled(true);
        int edge = YumiorStyle.isRtl(list) ? View.SCROLLBAR_POSITION_LEFT : View.SCROLLBAR_POSITION_RIGHT;
        if (list.getVerticalScrollbarPosition() != edge) list.setVerticalScrollbarPosition(edge);
    }

    // Matches BaseFragment#getSimpleGlassTopInset and SimpleActionBar#onMeasure,
    // without restoring a separate status-bar height on top of the stable inset.
    static int hubTopMargin(int systemTop, int statusHeight, boolean occupyStatusBar, int rowHeight, int extraHeight) {
        int inset = occupyStatusBar ? Math.max(systemTop, statusHeight) : systemTop;
        return (int) Math.min(Integer.MAX_VALUE, (long) Math.max(0, inset)
                + Math.max(0, rowHeight) + Math.max(0, extraHeight));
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

        boolean isOwnedBy(SimpleActionBar bar, Theme.ResourcesProvider provider) {
            return header.get() == bar && this.provider == provider;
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
