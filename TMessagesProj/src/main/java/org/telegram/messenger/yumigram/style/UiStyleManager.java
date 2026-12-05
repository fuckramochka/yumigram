package org.telegram.messenger.yumigram.style;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.ui.LaunchActivity;
import org.telegram.utils.glass.GlassEngine;

/**
 * Single entry point for applying an {@link InterfaceStyle}.
 *
 * <p><b>A style never changes colors or the color theme.</b> It only changes geometry, sizes,
 * positions, materials, typography and motion:</p>
 * <ul>
 *   <li>{@link ShapeTokens#sizeScale} is mirrored into {@link AndroidUtilities#dpScale}, which
 *       scales all dp-based paddings, sizes and positions;</li>
 *   <li>{@link SharedConfig#bubbleRadius} and section/avatar radii feed the existing renderers;</li>
 *   <li>{@link MaterialTokens} drives Telegram's existing LiteMode glass/blur flags;</li>
 *   <li>typefaces and motion are exposed through {@link #type()} / {@link #motion()}.</li>
 * </ul>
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

    /** Radius for 52dp avatars; fraction 1 keeps the current circle look. */
    public static int avatarRadius(int defaultRadiusDp) {
        return shapes().avatarRadius(defaultRadiusDp);
    }

    /** Applies the style and rebuilds fragment views so new sizes/positions take effect. */
    public static void setStyle(InterfaceStyle style) {
        if (style == null) {
            return;
        }
        saveSnapshotIfNeeded();
        YumiConfig.setInterfaceStyle(style);
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);
        applyGeometry(cachedSpec);
        applyMaterial(cachedSpec);
        AndroidUtilities.mediumTypeface = null;
        rebuildViews();
    }

    /** Restores the persisted style during application startup. */
    public static void restore() {
        InterfaceStyle style = YumiConfig.getInterfaceStyle();
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);
        applyGeometry(cachedSpec);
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

    private static void applyGeometry(StyleSpec spec) {
        AndroidUtilities.dpScale = spec.shapes.sizeScale;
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
        // setAllFlags does not notify glass consumers: reload + explicit re-check.
        LiteMode.loadPreference();
        GlassEngine.getCurrentGlassSettings();
    }

    private static void rebuildViews() {
        // Small delay lets the settings row finish its click/update before views are recreated.
        AndroidUtilities.runOnUIThread(() -> {
            if (LaunchActivity.instance != null) {
                LaunchActivity.instance.rebuildAllFragments(true);
            }
        }, 150);
    }
}
