package org.telegram.messenger.yumigram.style;

import android.util.SparseIntArray;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.ui.ActionBar.Theme;

/**
 * Single entry point for applying an {@link InterfaceStyle}.
 *
 * <p>The style is orthogonal to the color theme. Color changes are published through
 * {@link Theme#setStyleOverlay(SparseIntArray)} from {@link #refreshOverlay(SparseIntArray, Theme.ThemeAccent, boolean)},
 * which is called by {@link Theme#refreshThemeColors()} so every accent/night-theme change is
 * restyled automatically. Geometry is mirrored into {@link SharedConfig#bubbleRadius} (all
 * existing bubble renderers read it) and exposed through {@link #shapes()} for new code.</p>
 */
public final class UiStyleManager {

    private static volatile InterfaceStyle cachedStyle;
    private static volatile StyleSpec cachedSpec;

    private UiStyleManager() {}

    public static InterfaceStyle getCurrent() {
        if (cachedStyle == null) {
            cachedStyle = YumiConfig.getInterfaceStyle();
        }
        return cachedStyle;
    }

    public static StyleSpec spec() {
        InterfaceStyle style = getCurrent();
        if (cachedSpec == null || cachedSpec.style != style) {
            cachedSpec = StyleSpec.of(style);
        }
        return cachedSpec;
    }

    public static ShapeTokens shapes() {
        return spec().shapes;
    }

    public static MaterialTokens material() {
        return spec().material;
    }

    public static TypeTokens type() {
        return spec().type;
    }

    public static MotionTokens motion() {
        return spec().motion;
    }

    /** Helpers for consumers that need to reset cached typefaces after a style switch. */
    public static String boldFontAsset() {
        TypeTokens type = type();
        return type.systemFont ? null : type.mediumAsset;
    }

    public static String regularFontAsset() {
        TypeTokens type = type();
        return type.systemFont ? null : type.regularAsset;
    }

    public static float scaledTextSize(float size) {
        return size * type().textScale;
    }

    public static long duration(long base) {
        return motion().duration(base);
    }

    /** Radius for 52dp avatars; fractions keep the current circle look for Yumi/Telegram. */
    public static int avatarRadius(int defaultRadiusDp) {
        return shapes().avatarRadius(defaultRadiusDp);
    }

    /**
     * Applies a style: persists it, applies its baseline theme once, mirrors geometry and glass
     * flags into Telegram's own settings, then rebuilds colors and notifies the UI.
     */
    public static void setStyle(InterfaceStyle style) {
        if (style == null) {
            return;
        }
        saveSnapshotIfNeeded();
        YumiConfig.setInterfaceStyle(style);
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);

        StyleSpec spec = cachedSpec;
        if (!YumiConfig.isUiStyleBaselineApplied(spec.style)) {
            applyBaselineTheme(spec);
            YumiConfig.setUiStyleBaselineApplied(spec.style, true);
        }
        applyShapes(spec);
        applyMaterial(spec);
        invalidateFonts();
        Theme.refreshThemeColors();
    }

    /** Restores the style stored in preferences; used once during application startup. */
    public static void restore() {
        InterfaceStyle style = YumiConfig.getInterfaceStyle();
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);
        applyShapes(cachedSpec);
        applyMaterial(cachedSpec);
    }

    private static void saveSnapshotIfNeeded() {
        if (YumiConfig.hasUiStyleSnapshot()) {
            return;
        }
        YumiConfig.saveUiStyleSnapshot(
                SharedConfig.bubbleRadius,
                LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS),
                LiteMode.isEnabledSetting(LiteMode.FLAG_CHAT_BLUR)
        );
    }

    private static void applyBaselineTheme(StyleSpec spec) {
        String name = Theme.isCurrentThemeDark() ? spec.baselineNightTheme : spec.baselineDayTheme;
        if (name == null || Theme.themes == null) {
            return;
        }
        for (Theme.ThemeInfo info : Theme.themes) {
            if (name.equals(info.name)) {
                Theme.applyTheme(info, false, Theme.isCurrentThemeDark());
                break;
            }
        }
    }

    private static void applyShapes(StyleSpec spec) {
        int bubble = spec.shapes.bubbleRadius;
        if ((spec.style == InterfaceStyle.YUMI || spec.style == InterfaceStyle.STANDARD_TELEGRAM) && YumiConfig.hasUiStyleSnapshot()) {
            int[] snapshot = YumiConfig.getUiStyleSnapshot();
            if (snapshot != null) {
                bubble = snapshot[0];
            }
        }
        if (SharedConfig.bubbleRadius != bubble) {
            SharedConfig.bubbleRadius = bubble;
            MessagesController.getGlobalMainSettings().edit().putInt("bubbleRadius", bubble).apply();
        }
    }

    private static void applyMaterial(StyleSpec spec) {
        boolean glass = spec.material.glassEnabled;
        boolean blur = spec.material.blurEnabled;
        if (glass || blur) {
            saveSnapshotIfNeeded();
            LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, true);
            LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, true);
        } else if (YumiConfig.hasUiStyleSnapshot()) {
            int[] snapshot = YumiConfig.getUiStyleSnapshot();
            if (snapshot != null) {
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, snapshot[1] != 0);
                LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, snapshot[2] != 0);
            }
        }
        // Applies flag changes to GlassEngine / wallpapers (LiteMode.setAllFlags does not).
        LiteMode.loadPreference();
    }

    private static void invalidateFonts() {
        AndroidUtilities.mediumTypeface = null;
    }

    /**
     * Called by {@link Theme#refreshThemeColors()} with the freshly computed table before the
     * style overlay is merged in. {@code baseColors} therefore never contains a previous overlay.
     */
    public static synchronized void refreshOverlay(SparseIntArray baseColors, Theme.ThemeAccent accent, boolean dark) {
        StyleSpec spec = spec();
        if (spec.colorStrategy == ColorStrategy.NONE) {
            Theme.setStyleOverlay(null);
            return;
        }
        if (spec.colorStrategy == ColorStrategy.MD3_TONAL) {
            int seed = accent != null ? accent.accentColor : 0;
            if (seed == 0) {
                seed = baseColors.get(Theme.key_dialogButton, Theme.getDefaultColor(Theme.key_dialogButton));
            }
            Theme.setStyleOverlay(Md3Palette.build(seed, dark));
        } else {
            Theme.setStyleOverlay(GlassPalette.build(baseColors, spec.material.surfaceAlpha));
        }
    }
}
