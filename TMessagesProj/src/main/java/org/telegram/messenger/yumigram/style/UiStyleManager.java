package org.telegram.messenger.yumigram.style;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Build;
import android.util.TypedValue;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LiteMode;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.ui.LaunchActivity;
import org.telegram.utils.glass.GlassEngine;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Single entry point for applying an {@link InterfaceStyle}.
 *
 * <p><b>A style never changes colors or the color theme.</b> It only changes geometry, sizes,
 * positions, materials, typography and motion:</p>
 * <ul>
 *   <li>component geometry is selected through {@link InterfaceLayout} and {@link ShapeTokens};
 *       density conversion is not scaled by an interface variant;</li>
 *   <li>variant radii are resolved at component render time; Standard reads the user's Telegram
 *       {@link SharedConfig#bubbleRadius};</li>
 *   <li>{@link MaterialTokens} describes requested material; existing LiteMode preferences and
 *       device support decide which effects can be rendered;</li>
 *   <li>typefaces and motion are exposed through {@link #type()} / {@link #motion()}.</li>
 * </ul>
 */
public final class UiStyleManager {

    private static volatile InterfaceStyle cachedStyle;
    private static volatile StyleSpec cachedSpec;
    private static volatile InterfaceStyle cachedProfileStyle;
    private static volatile UiVariantProfile cachedProfile;
    private static final AtomicInteger pendingViewRebuild = new AtomicInteger();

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
        return isReducedMotionEnabled()
                ? MotionTokens.reduced() : spec().motion;
    }

    public static boolean isReducedMotionEnabled() {
        return isSystemMotionReductionEnabled()
                || getCurrent() != InterfaceStyle.STANDARD_TELEGRAM && profile().reducedMotion;
    }

    /** Honor Android's system animation scale in every variant and in the style preview. */
    private static boolean isSystemMotionReductionEnabled() {
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                return !ValueAnimator.areAnimatorsEnabled();
            }
            return AndroidUtilities.getAnimatorDurationScale() <= 0f;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    public static InterfaceLayout layout() {
        return spec().layout;
    }

    public static SpacingTokens spacing() {
        return spec().spacing;
    }

    public static ChatListMetrics chatList() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? spec().chatList : spec().chatList.withDensity(profile().density);
    }

    public static ChatListMetrics chatList(Context context) {
        ChatListMetrics metrics = chatList();
        if (getCurrent() == InterfaceStyle.STANDARD_TELEGRAM || context == null) {
            return metrics;
        }
        float textScale = scaledTextSizePx(context, 16f)
                / (16f * context.getResources().getDisplayMetrics().density);
        return metrics.withTextScale(textScale);
    }

    /** Returns the saved customization for any variant, including one that is only being previewed. */
    public static UiVariantProfile profile(InterfaceStyle style) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        return target == getCurrent() ? profile() : YumiConfig.getUiVariantProfile(target);
    }

    /** Chat-list metrics for an isolated preview without activating the target variant. */
    public static ChatListMetrics chatList(Context context, InterfaceStyle style) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        StyleSpec targetSpec = StyleSpec.of(target);
        if (target == InterfaceStyle.STANDARD_TELEGRAM) {
            return targetSpec.chatList;
        }
        UiVariantProfile targetProfile = profile(target);
        ChatListMetrics metrics = targetSpec.chatList.withDensity(targetProfile.density);
        if (context != null) {
            float scale = targetSpec.type.textScale * targetProfile.textScale.multiplier;
            float textScale = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f * scale,
                    context.getResources().getDisplayMetrics())
                    / (16f * context.getResources().getDisplayMetrics().density);
            metrics = metrics.withTextScale(textScale);
        }
        return metrics;
    }

    public static ComposerMetrics composer() {
        return spec().composer;
    }

    public static PlayerMetrics player() {
        return spec().player;
    }

    /** Radius for grouped media tiles; Standard keeps Telegram's configured bubble geometry. */
    public static int compactMediaRadius() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? Math.max(0, bubbleRadius() - 2) : spec().messages.compactMediaRadius;
    }

    public static FilterTabsMetrics filterTabs() {
        return spec().filterTabs;
    }

    public static ProfileMetrics profileMetrics() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? spec().profile : spec().profile.withHeaderStyle(profile().profileHeaderStyle);
    }

    public static SettingsMetrics settingsMetrics() {
        return spec().settings;
    }

    public static MenuMetrics menuMetrics() {
        return spec().menu;
    }

    public static AppBarMetrics appBarMetrics() {
        return spec().appBar;
    }

    public static UiVariantProfile profile() {
        InterfaceStyle style = getCurrent();
        if (cachedProfile == null || cachedProfileStyle != style) {
            cachedProfile = YumiConfig.getUiVariantProfile(style);
            cachedProfileStyle = style;
        }
        return cachedProfile;
    }

    /** Returns the profile header customization for this variant; Standard remains untouched. */
    public static UiVariantProfile.ProfileHeaderStyle profileHeaderStyle() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? UiVariantProfile.ProfileHeaderStyle.STYLE_DEFAULT : profile().profileHeaderStyle;
    }

    public static boolean isGlassEffectAllowed() {
        if (getCurrent() == InterfaceStyle.STANDARD_TELEGRAM) {
            return true;
        }
        if (!material().glassEnabled) {
            return false;
        }
        return profile().glassEffects != UiVariantProfile.GlassEffects.OFF
                && LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS);
    }

    /** Render the translucent variant material only when its glass/blur is actually available. */
    public static boolean useTranslucentGlassSurface(InterfaceStyle style) {
        UiVariantProfile target = profile(style);
        return GlassSurfaceMaterial.useTranslucency(
                Build.VERSION.SDK_INT,
                target.glassEffects != UiVariantProfile.GlassEffects.OFF,
                LiteMode.isEnabled(LiteMode.FLAG_LIQUID_GLASS),
                SharedConfig.chatBlurEnabled(),
                isSystemMotionReductionEnabled() || target.reducedMotion);
    }

    /** Theme roles are resolved on demand to honor theme animations and chat-local providers. */
    public static ThemeRoles theme(org.telegram.ui.ActionBar.Theme.ResourcesProvider provider) {
        return ThemeRoles.resolve(provider);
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
        float profileScale = getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? 1f : profile().textScale.multiplier;
        return size * type().textScale * profileScale;
    }

    /** Uses Telegram's original dp text sizing in Standard; variants follow Android font scaling. */
    public static int textSizeUnit() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? TypedValue.COMPLEX_UNIT_DIP : TypedValue.COMPLEX_UNIT_SP;
    }

    /** Pixel size for custom-painted text that cannot consume a TextView unit directly. */
    public static float scaledTextSizePx(Context context, float size) {
        return TypedValue.applyDimension(textSizeUnit(), scaledTextSize(size),
                context.getResources().getDisplayMetrics());
    }

    /** Keeps media overlay chips visually consistent across timestamps and duration labels. */
    public static float mediaOverlayRadiusPx(float radiusPx) {
        return switch (getCurrent()) {
            case MD3_PIXEL -> Math.min(radiusPx, AndroidUtilities.dp(5));
            case LIQUID_GLASS_IOS -> Math.min(AndroidUtilities.dp(12), Math.max(radiusPx, AndroidUtilities.dp(7)));
            case YUMI -> Math.min(AndroidUtilities.dp(9), Math.max(radiusPx, AndroidUtilities.dp(5)));
            case STANDARD_TELEGRAM -> radiusPx;
        };
    }

    public static long duration(long base) {
        return motion().duration(base);
    }

    /** Resolves motion for an inactive style without changing the live interface. */
    public static long duration(InterfaceStyle style, long base) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        if (isSystemMotionReductionEnabled()
                || target != InterfaceStyle.STANDARD_TELEGRAM && profile(target).reducedMotion) {
            return 1;
        }
        return StyleSpec.of(target).motion.duration(base);
    }

    /** Radius for 52dp avatars; fraction 1 keeps the current circle look. */
    public static int avatarRadius(int defaultRadiusDp) {
        if (getCurrent() != InterfaceStyle.STANDARD_TELEGRAM) {
            UiVariantProfile.AvatarShape avatarShape = profile().avatarShape;
            if (avatarShape == UiVariantProfile.AvatarShape.CIRCLE) {
                return defaultRadiusDp;
            } else if (avatarShape == UiVariantProfile.AvatarShape.SOFT_SQUARE) {
                return Math.max(3, Math.round(defaultRadiusDp * 0.36f));
            }
        }
        return shapes().avatarRadius(defaultRadiusDp);
    }

    public static int avatarRadius(InterfaceStyle style, int defaultRadiusDp) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        if (target == InterfaceStyle.STANDARD_TELEGRAM) {
            return StyleSpec.of(target).shapes.avatarRadius(defaultRadiusDp);
        }
        UiVariantProfile.AvatarShape avatarShape = profile(target).avatarShape;
        if (avatarShape == UiVariantProfile.AvatarShape.CIRCLE) {
            return defaultRadiusDp;
        } else if (avatarShape == UiVariantProfile.AvatarShape.SOFT_SQUARE) {
            return Math.max(3, Math.round(defaultRadiusDp * 0.36f));
        }
        return StyleSpec.of(target).shapes.avatarRadius(defaultRadiusDp);
    }

    public static int bubbleNearRadius() {
        if (getCurrent() == InterfaceStyle.STANDARD_TELEGRAM) {
            return Math.min(6, SharedConfig.bubbleRadius);
        }
        switch (profile().messageShape) {
            case COMPACT: return Math.min(4, bubbleRadius());
            case ROUNDED: return Math.max(shapes().bubbleNearRadius, bubbleRadius() - 10);
            case STYLE_DEFAULT:
            default:
                switch (layout().messageGrouping) {
                    case GROUPED: return Math.min(5, bubbleRadius());
                    case CONTINUOUS: return Math.min(2, bubbleRadius());
                    case MODULAR: return Math.max(7, shapes().bubbleNearRadius);
                    case TELEGRAM:
                    default: return shapes().bubbleNearRadius;
                }
        }
    }

    public static int bubbleTightRadius() {
        return getCurrent() == InterfaceStyle.STANDARD_TELEGRAM
                ? Math.min(5, SharedConfig.bubbleRadius) : bubbleNearRadius();
    }

    /** Uses the user's Telegram value in Standard and a component-local radius in variants. */
    public static int bubbleRadius() {
        if (getCurrent() == InterfaceStyle.STANDARD_TELEGRAM) {
            return SharedConfig.bubbleRadius;
        }
        switch (profile().messageShape) {
            case COMPACT: return 12;
            case ROUNDED: return getCurrent() == InterfaceStyle.LIQUID_GLASS_IOS ? 30 : 26;
            case STYLE_DEFAULT:
            default: return shapes().bubbleRadius;
        }
    }

    /** Applies the style and rebuilds fragment views so new sizes/positions take effect. */
    public static void setStyle(InterfaceStyle style) {
        if (style == null) {
            return;
        }
        migrateLegacySnapshot(getCurrent());
        YumiConfig.setInterfaceStyle(style);
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);
        refreshMaterial();
        AndroidUtilities.mediumTypeface = null;
        rebuildViews();
    }

    public static void applyProfileChanges() {
        InterfaceStyle style = getCurrent();
        cachedSpec = StyleSpec.of(style);
        cachedProfile = YumiConfig.getUiVariantProfile(style);
        cachedProfileStyle = style;
        refreshMaterial();
        AndroidUtilities.mediumTypeface = null;
        rebuildViews();
    }

    /** Restores the persisted style during application startup. */
    public static void restore() {
        boolean hasExistingAccount = false;
        for (int account = 0; account < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT; account++) {
            if (org.telegram.messenger.UserConfig.getInstance(account).isClientActivated()) {
                hasExistingAccount = true;
                YumiSpacePreferences.migrateLegacyAccount(account);
            } else {
                YumiSpacePreferences.discardUnownedLegacyAccount(account);
            }
        }
        int selectedAccount = org.telegram.messenger.UserConfig.selectedAccount;
        if (selectedAccount >= 0 && selectedAccount < org.telegram.messenger.UserConfig.MAX_ACCOUNT_COUNT
                && org.telegram.messenger.UserConfig.getInstance(selectedAccount).isClientActivated()) {
            org.telegram.messenger.yumigram.YumiGhostController.forAccount(selectedAccount);
        }
        InterfaceStyle style = YumiConfig.migrateMissingInterfaceStyle(hasExistingAccount);
        migrateLegacySnapshot(style);
        cachedStyle = style;
        cachedSpec = StyleSpec.of(style);
        refreshMaterial();
    }

    /** One-time migration for the previous manager, which wrote variant geometry into Telegram preferences. */
    private static void migrateLegacySnapshot(InterfaceStyle style) {
        if (YumiConfig.isUiStyleSnapshotMigrated()) {
            return;
        }
        int[] snapshot = YumiConfig.getUiStyleSnapshot();
        if (snapshot != null) {
            boolean legacyStyleRadius = SharedConfig.bubbleRadius == ShapeTokens.yumi().bubbleRadius
                    || SharedConfig.bubbleRadius == ShapeTokens.md3().bubbleRadius
                    || SharedConfig.bubbleRadius == ShapeTokens.glass().bubbleRadius;
            if (legacyStyleRadius && SharedConfig.bubbleRadius != snapshot[0]) {
                SharedConfig.bubbleRadius = snapshot[0];
                MessagesController.getGlobalMainSettings().edit().putInt("bubbleRadius", snapshot[0]).apply();
            }
            boolean liquidGlass = LiteMode.isEnabledSetting(LiteMode.FLAG_LIQUID_GLASS);
            boolean chatBlur = LiteMode.isEnabledSetting(LiteMode.FLAG_CHAT_BLUR);
            if (style == InterfaceStyle.LIQUID_GLASS_IOS && liquidGlass && chatBlur
                    && (snapshot[1] == 0 || snapshot[2] == 0)) {
                LiteMode.toggleFlag(LiteMode.FLAG_LIQUID_GLASS, snapshot[1] != 0);
                LiteMode.toggleFlag(LiteMode.FLAG_CHAT_BLUR, snapshot[2] != 0);
                LiteMode.loadPreference();
            }
        }
        YumiConfig.markUiStyleSnapshotMigrated();
    }

    private static void refreshMaterial() {
        // Interface variants may request materials, but must never override the user's LiteMode
        // choices. Glass consumers resolve those choices and device capability at render time.
        LiteMode.loadPreference();
        GlassEngine.getCurrentGlassSettings();
    }

    /** The profile header and its stock actions are constructed together in createView. */
    public static void onUserProfileLayoutChanged() {
        rebuildViews();
    }

    private static void rebuildViews() {
        // Keep the fragment stack, drafts, and a live voice recording intact. The new profile is
        // persisted immediately; only view recreation waits for the recording's safe boundary.
        // Rapid style changes replace the pending rebuild instead of recreating every fragment
        // once for each intermediate selection.
        int generation = pendingViewRebuild.incrementAndGet();
        AndroidUtilities.runOnUIThread(() -> rebuildViewsWhenSafe(generation), 150);
    }

    private static void rebuildViewsWhenSafe(int generation) {
        if (generation != pendingViewRebuild.get()) return;
        if (org.telegram.messenger.MediaController.getInstance().isRecordingAudio()) {
            AndroidUtilities.runOnUIThread(() -> rebuildViewsWhenSafe(generation), 500);
            return;
        }
        if (LaunchActivity.instance != null) {
            LaunchActivity.instance.rebuildAllFragments(true);
        }
    }

    public static int bubbleRadius(InterfaceStyle style) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        if (target == InterfaceStyle.STANDARD_TELEGRAM) {
            return SharedConfig.bubbleRadius;
        }
        UiVariantProfile.MessageShape messageShape = profile(target).messageShape;
        switch (messageShape) {
            case COMPACT: return 12;
            case ROUNDED: return target == InterfaceStyle.LIQUID_GLASS_IOS ? 30 : 26;
            case STYLE_DEFAULT:
            default: return StyleSpec.of(target).shapes.bubbleRadius;
        }
    }

    /** Near edge radius for a message group while rendering an inactive-style preview. */
    public static int bubbleNearRadius(InterfaceStyle style) {
        InterfaceStyle target = style == null ? getCurrent() : style;
        int radius = bubbleRadius(target);
        if (target == InterfaceStyle.STANDARD_TELEGRAM) return Math.min(6, radius);
        UiVariantProfile.MessageShape shape = profile(target).messageShape;
        if (shape == UiVariantProfile.MessageShape.COMPACT) return Math.min(4, radius);
        if (shape == UiVariantProfile.MessageShape.ROUNDED)
            return Math.max(StyleSpec.of(target).shapes.bubbleNearRadius, radius - 10);
        switch (StyleSpec.of(target).layout.messageGrouping) {
            case GROUPED: return Math.min(5, radius);
            case CONTINUOUS: return Math.min(2, radius);
            case MODULAR: return Math.max(7, StyleSpec.of(target).shapes.bubbleNearRadius);
            case TELEGRAM:
            default: return StyleSpec.of(target).shapes.bubbleNearRadius;
        }
    }
}
