package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.text.TextUtils;
import android.view.DragEvent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.AudioPlayerAlert;
import org.telegram.ui.Components.PlayPauseDrawable;
import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.ui.Components.yumior.YumiorDashboardLayout;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorGeometry;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/** The shortcuts are account-specific. Assigning an existing shortcut swaps the two slots. */
final class YumiDashboard extends LinearLayout implements Theme.Colorable {
    private final YumiSettingsActivity owner;
    private final SharedPreferences prefs;
    private final int[] labels = {0, R.string.YumiSectionAI, R.string.YumiStyleShort,
            R.string.YumiMusicShort, R.string.YumigramBadgeTitle, R.string.YumiSectionPlugins};
    private final int[] icons = {0, R.drawable.yumior_tide_ai,
            R.drawable.yumior_tide_interface, R.drawable.yumior_tide_music,
            R.drawable.yumior_tide_badge, R.drawable.yumior_tide_plugins};
    private final int[] slots = new int[3];
    private int accent;
    private YumiorTokens tokens;
    private final java.util.ArrayList<Runnable> paletteBindings = new java.util.ArrayList<>();
    private int activeThemeAccent;
    private int renderedWidthDp = -1;
    private boolean widthRefreshPending;
    private TextView releaseStatusView;
    private TextView releaseNameView;
    private LinearLayout releaseCopy;
    private ProgressBar releaseProgressView;
    private View releasePanel;
    private LinearLayout nowPlayingPanel;
    private TextView nowPlayingTitle, nowPlayingArtist;
    private SeekBar nowPlayingProgress;
    private boolean nowPlayingSeeking;
    private MessageObject nowPlayingBoundTrack;
    private MessageObject nowPlayingSeekTrack;
    private ImageView nowPlayingIcon;
    private ImageView nowPlayingToggle;
    private PlayPauseDrawable nowPlayingGlyph;
    private Bitmap nowPlayingCover;
    private int nowPlayingIconInset;
    private final Handler releaseStatusHandler = new Handler(Looper.getMainLooper());
    private Runnable releaseStatusPoll;

    private boolean canPollReleaseStatus() {
        return owner != null && owner.isDashboardPollingCurrent(this)
                && isAttachedToWindow() && isShown() && getWindowVisibility() == View.VISIBLE;
    }

    void stopReleaseStatusPolling() {
        if (releaseStatusPoll != null) {
            releaseStatusHandler.removeCallbacks(releaseStatusPoll);
            releaseStatusPoll = null;
        }
    }

    void updateReleaseStatusPolling(boolean immediate) {
        // Visibility callbacks can occur during View construction.
        if (releaseStatusHandler == null) return;
        if (!canPollReleaseStatus()) {
            stopReleaseStatusPolling();
            return;
        }
        if (releaseStatusPoll != null) return;
        releaseStatusPoll = new Runnable() {
            @Override public void run() {
                if (releaseStatusPoll != this) return;
                if (!canPollReleaseStatus()) {
                    stopReleaseStatusPolling();
                    return;
                }
                bindReleaseStatus();
                if (releaseStatusPoll == this && canPollReleaseStatus()) {
                    bindNowPlaying();
                }
                if (releaseStatusPoll == this && canPollReleaseStatus()) {
                    releaseStatusHandler.postDelayed(this, 1200);
                } else if (releaseStatusPoll == this) {
                    stopReleaseStatusPolling();
                }
            }
        };
        if (immediate) releaseStatusPoll.run();
        else releaseStatusHandler.postDelayed(releaseStatusPoll, 1200);
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == View.VISIBLE) updateReleaseStatusPolling(true);
        else stopReleaseStatusPolling();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == View.VISIBLE) updateReleaseStatusPolling(true);
        else stopReleaseStatusPolling();
    }

    YumiDashboard(Context context, YumiSettingsActivity owner) {
        super(context);
        this.owner = owner;
        setOrientation(VERTICAL);
        setPadding(0, 0, 0, dp(6));
        resolveTokens();
        int account = owner.getCurrentAccount();
        long id = UserConfig.getInstance(account).getClientUserId();
        // A logged-out account slot must not share quick shortcuts with other
        // empty slots. Keep the historical owner key for signed-in accounts.
        String preferenceOwner = id != 0 ? Long.toString(id) : "slot" + account;
        prefs = context.getSharedPreferences("yumi_home_" + preferenceOwner, Context.MODE_PRIVATE);
        loadSlots();
        addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                updateReleaseStatusPolling(true);
            }
            @Override public void onViewDetachedFromWindow(View view) {
                stopReleaseStatusPolling();
            }
        });
    }

    private void loadSlots() {
        int[] migrated = YumiSettingsRegistry.dashboardSlots(prefs);
        boolean changed = false;
        for (int i = 0; i < slots.length; i++) {
            slots[i] = migrated[i];
            changed |= prefs.getInt("shortcut" + i, i + 1) != slots[i];
        }
        if (changed) {
            SharedPreferences.Editor editor = prefs.edit();
            for (int i = 0; i < slots.length; i++) editor.putInt("shortcut" + i, slots[i]);
            editor.apply();
        }
    }

    static String style() {
        int label = switch (UiStyleManager.getCurrent()) {
            case MD3_PIXEL -> R.string.YumiStyleMd3Pixel;
            case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
            case STANDARD_TELEGRAM -> R.string.YumiStyleStandard;
            case YUMI -> R.string.YumiStyleYumi;
        };
        return getString(label);
    }

    private String value(int action) {
        return switch (action) {
            case 1 -> !YumiConfig.isAiEnabled() ? getString(R.string.YumiOff)
                    : YumiConfig.isLocalAi() ? getString(R.string.YumiLocalShort) : getString(R.string.YumiAiModeCloud);
            case 2 -> style();
            case 3 -> getString(R.string.YumiEqualizer) + " · " + getString(YumiConfig.isEqualizerEnabled() ? R.string.YumiOn : R.string.YumiOff);
            case 4 -> getString(R.string.YumigramBadgeFrame) + " · " + getString(R.string.YumigramBadgeLayers)
                    + " · " + getString(R.string.YumigramBadgePixel);
            default -> getString(R.string.YumiPluginsOpen);
        };
    }

    // The full value remains in the native tile accessibility description and
    // in narrow/large-text rows. Compact phone shortcuts display only the
    // essential localized state, not the provider name or a three-line list.
    private String compactValue(int action) {
        return switch (action) {
            case 1 -> !YumiConfig.isAiEnabled() ? getString(R.string.YumiOff)
                    : YumiConfig.isLocalAi() ? getString(R.string.YumiLocalShort)
                    : getString(R.string.YumiTideQuickCloud);
            case 2 -> getString(switch (UiStyleManager.getCurrent()) {
                case STANDARD_TELEGRAM -> R.string.YumiTideStyleTelegram;
                case MD3_PIXEL -> R.string.YumiTideStylePixel;
                case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
                case YUMI -> R.string.YumiStyleYumi;
            });
            case 3 -> getString(R.string.YumiTideQuickEqualizer) + " · "
                    + getString(YumiConfig.isEqualizerEnabled() ? R.string.YumiOn : R.string.YumiOff);
            case 4 -> getString(R.string.YumiTideQuickBadgeStyles);
            default -> getString(R.string.YumiTideQuickManage);
        };
    }

    private String compactLabel(int action) {
        return getString(action == 4 ? R.string.YumiTideQuickBadges : labels[action]);
    }

    static boolean quickLabelsFit(int rowPx, int horizontalReservePx, float[] widths) {
        if (widths == null || widths.length != 3 || horizontalReservePx < 0
                || rowPx <= horizontalReservePx) return false;
        final int available = rowPx / widths.length - horizontalReservePx;
        if (available <= 0) return false;
        for (float width : widths) {
            if (!Float.isFinite(width) || width < 0 || width > available) return false;
        }
        return true;
    }

    private boolean compactQuickLabelsFit() {
        if (effectiveTextScale() >= 1.3f || dashboardWidthDp() < 350) return false;
        android.graphics.Paint measure = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        measure.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        measure.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                UiStyleManager.scaledTextSize(14), getResources().getDisplayMetrics()));
        float[] widths = new float[slots.length];
        for (int i = 0; i < slots.length; i++) widths[i] = measure.measureText(compactLabel(slots[i]));
        // The row owns 16dp side margins, two 6dp gaps, and each tile
        // has 3dp text insets plus 2dp rounding headroom. No fixed copy height.
        final int available = dp(dashboardWidthDp()) - 2 * dp(16) - 2 * dp(6);
        return quickLabelsFit(available, dp(6) + dp(2), widths);
    }

    private void resolveTokens() {
        tokens = YumiorTokens.resolve(owner.getResourceProvider());
        activeThemeAccent = org.telegram.messenger.yumigram.style.ThemeRoles.resolve(owner.getResourceProvider()).accent;
        accent = tokens.accent;
        setBackgroundColor(tokens.surface);
    }

    // The provider may change independently of the global theme generation.
    // Compare the actual colors so a no-op notification creates no drawables.
    static boolean samePalette(YumiorTokens a, YumiorTokens b) {
        return a != null && b != null
                && a.surface == b.surface && a.hero == b.hero && a.ink == b.ink
                && a.secondaryInk == b.secondaryInk && a.heroInk == b.heroInk
                && a.accent == b.accent && a.onAccent == b.onAccent
                && a.divider == b.divider && a.controlOutline == b.controlOutline
                && a.quickSurface == b.quickSurface && a.quickInk == b.quickInk
                && a.heroAccent == b.heroAccent && a.quickAccent == b.quickAccent
                && a.seam == b.seam;
    }

    @Override public void updateColors() {
        if (owner == null || paletteBindings == null) return;
        YumiorTokens next = YumiorTokens.resolve(owner.getResourceProvider());
        int raw = org.telegram.messenger.yumigram.style.ThemeRoles.resolve(owner.getResourceProvider()).accent;
        if (samePalette(tokens, next) && raw == activeThemeAccent) return;
        tokens = next;
        activeThemeAccent = raw;
        accent = tokens.accent;
        setBackgroundColor(tokens.surface);
        for (Runnable apply : paletteBindings) apply.run();
        invalidate();
    }

    private void bindPalette(Runnable apply) {
        paletteBindings.add(apply);
        apply.run();
    }

    private TextView text(String label, int size, boolean strong) {
        TextView t = new TextView(getContext());
        t.setText(label);
        YumiorStyle.text(t, UiStyleManager.scaledTextSize(size), strong ? tokens.ink : tokens.secondaryInk, strong);
        bindPalette(() -> t.setTextColor(strong ? tokens.ink : tokens.secondaryInk));
        return t;
    }

    private LinearLayout panel(boolean vertical) {
        LinearLayout panel = new LinearLayout(getContext());
        panel.setOrientation(vertical ? VERTICAL : HORIZONTAL);
        panel.setGravity(vertical ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(12), dp(8), dp(12), dp(8));
        panel.setMinimumHeight(dp(48));
        return panel;
    }

    private void paintTarget(View target, java.util.function.IntSupplier focusColor, float radius) {
        target.setMinimumHeight(dp(48));
        bindPalette(() -> {
            int focusInk = focusColor.getAsInt();
            StateListDrawable focusStates = new StateListDrawable();
            GradientDrawable focus = new GradientDrawable();
            focus.setColor(Color.TRANSPARENT);
            focus.setCornerRadius(dp(radius));
            focus.setStroke(dp(2), focusInk);
            focusStates.addState(new int[]{android.R.attr.state_focused}, focus);
            focusStates.addState(new int[0], YumiorStyle.rounded(Color.TRANSPARENT, radius));

            android.graphics.drawable.Drawable touch;
            if (YumiorStyle.motionAllowed()) {
                // Native ripple stays attached on down/up; selecting it only
                // in the idle state discards its hotspot and release animation.
                touch = YumiorStyle.ripple(Color.TRANSPARENT, focusInk, radius);
            } else {
                StateListDrawable pressed = new StateListDrawable();
                pressed.addState(new int[]{android.R.attr.state_pressed},
                        YumiorStyle.rounded(Theme.multAlpha(focusInk, .15f), radius));
                pressed.addState(new int[0], YumiorStyle.rounded(Color.TRANSPARENT, radius));
                touch = pressed;
            }
            // Keyboard focus remains visible while the same target is pressed.
            target.setForeground(new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{touch, focusStates}));
        });
        target.setFocusable(true);
    }

    private void addQuietDivider() {
        View divider = new View(getContext());
        bindPalette(() -> divider.setBackgroundColor(tokens.divider));
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams bounds = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        bounds.leftMargin = bounds.rightMargin = dp(16);
        addView(divider, bounds);
    }

    private void addInset(View view) {
        LayoutParams params = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        params.leftMargin = params.rightMargin = dp(16);
        addView(view, params);
    }

    // All four style buttons are previews. The interface page owns the local draft
    // and its Apply/Discard actions; opening the page never changes preferences.
    static int widthDpForBounds(int widthPx, float density, int fallbackDp) {
        if (widthPx <= 0 || !Float.isFinite(density) || density <= 0) return Math.max(0, fallbackDp);
        return Math.max(0, (int) Math.floor(widthPx / density));
    }

    private int dashboardWidthDp() {
        return widthDpForBounds(getWidth(), getResources().getDisplayMetrics().density,
                getResources().getConfiguration().screenWidthDp);
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Configuration width may overstate the actual list pane. Rebuild
        // only after a different measured width, outside the layout pass.
        if (w <= 0 || renderedWidthDp == dashboardWidthDp() || widthRefreshPending) return;
        widthRefreshPending = true;
        post(() -> {
            widthRefreshPending = false;
            if (owner != null && owner.isDashboardPollingCurrent(this) && isAttachedToWindow()
                    && renderedWidthDp != dashboardWidthDp()) refresh();
        });
    }

    private float effectiveTextScale() {
        return Math.max(1f, getResources().getConfiguration().fontScale)
                * Math.max(1f, UiStyleManager.scaledTextSize(1f));
    }

    static int styleColumnsForWidth(int widthDp, float textScale) {
        if (textScale >= 1.3f) return 1;
        int columnDp = (int) Math.ceil(135 * Math.max(1f, textScale)) + 4;
        int capacity = Math.max(0, widthDp - 32) / columnDp;
        if (widthDp >= 600 && capacity >= 4) return 4;
        return capacity >= 2 ? 2 : 1;
    }

    static boolean stackShortcutsForWidth(int widthDp, float textScale) {
        return textScale >= 1.3f || widthDp < 350;
    }

    static boolean compactStylesFit(int availablePx, int minimumTargetPx, int horizontalOverheadPx,
            float[] textWidths) {
        if (textWidths == null || textWidths.length != 4) return false;
        final int cell = availablePx / 4;
        if (cell < minimumTargetPx) return false;
        for (float width : textWidths) {
            if (!Float.isFinite(width) || width < 0 || width + horizontalOverheadPx > cell) return false;
        }
        return true;
    }

    private boolean compactStyleRowFits(int[] shortLabels, InterfaceStyle[] styles, InterfaceStyle active) {
        if (effectiveTextScale() >= 1.3f || dashboardWidthDp() < 350) return false;
        android.graphics.Paint measure = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        measure.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        measure.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,
                UiStyleManager.scaledTextSize(13), getResources().getDisplayMetrics()));
        float[] widths = new float[styles.length];
        for (int i = 0; i < styles.length; i++) {
            widths[i] = measure.measureText((styles[i] == active ? "✓ " : "") + getString(shortLabels[i]));
        }
        return compactStylesFit(dp(Math.max(0, dashboardWidthDp() - 32)),
                dp(52), dp(16), widths);
    }

    private void addAppearance() {
        TextView title = text(getString(R.string.YumiStyleTitle), 15, true);
        title.setIncludeFontPadding(effectiveTextScale() >= 1.3f);
        title.setPadding(0, dp(8), 0, dp(3));
        addInset(title);
        LinearLayout choices = panel(true);
        choices.setPadding(0, 0, 0, 0);
        InterfaceStyle[] styles = {InterfaceStyle.STANDARD_TELEGRAM, InterfaceStyle.MD3_PIXEL,
                InterfaceStyle.LIQUID_GLASS_IOS, InterfaceStyle.YUMI};
        int[] styleLabels = {R.string.YumiStyleStandard, R.string.YumiStyleMd3Pixel,
                R.string.YumiStyleLiquidGlass, R.string.YumiStyleYumi};
        int[] shortLabels = {R.string.YumiTideStyleTelegram, R.string.YumiTideStylePixel,
                R.string.YumiStyleLiquidGlass, R.string.YumiStyleYumi};
        InterfaceStyle active = UiStyleManager.getCurrent();
        final boolean compact = compactStyleRowFits(shortLabels, styles, active);
        int columns = compact ? 4 : Math.min(2, styleColumnsForWidth(
                dashboardWidthDp(), effectiveTextScale()));
        LinearLayout row = null;
        for (int i = 0; i < styles.length; i++) {
            if (i % columns == 0) {
                row = panel(false);
                row.setPadding(0, 0, 0, 0);
                row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                if (compact) {
                    GradientDrawable group = new GradientDrawable();
                    group.setCornerRadius(dp(24));
                    bindPalette(() -> {
                        group.setColor(tokens.surface);
                        group.setStroke(Math.max(1, dp(1)), tokens.divider);
                    });
                    row.setBackground(new android.graphics.drawable.InsetDrawable(group, 0, dp(4), 0, dp(4)));
                    row.setPadding(0, 0, 0, 0);
                }
                choices.addView(row, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            }
            final InterfaceStyle style = styles[i];
            final boolean selected = style == active;
            TextView button = text((selected ? "✓ " : "") + getString(compact ? shortLabels[i] : styleLabels[i]),
                    compact ? 13 : 14, true);
            button.setGravity(Gravity.CENTER);
            button.setIncludeFontPadding(!compact);
            bindPalette(() -> button.setTextColor(selected ? tokens.onAccent : tokens.ink));
            GradientDrawable fill = new GradientDrawable();
            fill.setCornerRadius(dp(22));
            bindPalette(() -> {
                fill.setColor(selected ? tokens.accent : compact ? Color.TRANSPARENT : tokens.surface);
                if (!selected && !compact) fill.setStroke(dp(1), tokens.controlOutline);
            });
            button.setBackground(compact
                    ? new android.graphics.drawable.InsetDrawable(fill, 0, dp(4), 0, dp(4)) : fill);
            button.setPadding(dp(compact ? 6 : 8), dp(8), dp(compact ? 6 : 8), dp(8));
            paintTarget(button, () -> selected ? tokens.onAccent : tokens.accent, 22);
            button.setSelected(selected);
            button.setContentDescription(getString(styleLabels[i]) + ", " + getString(selected
                    ? R.string.YumiStyleActive : R.string.YumiStylePreview));
            button.setOnClickListener(v -> owner.openStylePreview(style));
            LayoutParams bounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            bounds.setMargins(dp(2), dp(compact ? 0 : 3), dp(2), dp(compact ? 0 : 3));
            row.addView(button, bounds);
        }
        addInset(choices);
        // Display the actual active theme accent only. The native theme screen,
        // not a fictitious palette, owns theme/accent selection.
        LinearLayout theme = panel(false);
        theme.setPadding(dp(6), dp(4), dp(6), dp(4));
        View swatch = new View(getContext());
        GradientDrawable swatchFill = new GradientDrawable();
        swatchFill.setShape(GradientDrawable.OVAL);
        bindPalette(() -> {
            swatchFill.setColor(YumiorTokens.mix(tokens.surface, activeThemeAccent | 0xff000000,
                    (activeThemeAccent >>> 24) / 255.0));
            swatchFill.setStroke(dp(1), tokens.controlOutline);
        });
        swatch.setBackground(swatchFill);
        swatch.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TextView themeLabel = text(getString(R.string.YumiTideAccentTheme), 15, true);
        themeLabel.setIncludeFontPadding(effectiveTextScale() >= 1.3f);
        ImageView palette = new ImageView(getContext());
        palette.setImageResource(R.drawable.msg_palette);
        bindPalette(() -> palette.setColorFilter(tokens.secondaryInk));
        palette.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addQuietHorizontal(theme, swatch, themeLabel, palette);
        paintTarget(theme, () -> tokens.accent, 18);
        theme.setContentDescription(getString(R.string.YumiTideAccentTheme));
        themeLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        theme.setOnClickListener(v -> owner.openThemeSettings());
        addInset(theme);
        addQuietDivider();
    }

    private static void addQuietHorizontal(LinearLayout target, View icon, View copy, View trailing) {
        // Framework RTL is disabled in the manifest. Mirror position explicitly
        // from the app's language so clipped decor and reading order agree.
        boolean rtl = LocaleController.isRTL;
        target.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        if (rtl && trailing != null) target.addView(trailing, dp(16), dp(16));
        if (!rtl) target.addView(icon, dp(24), dp(24));
        LayoutParams content = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        content.leftMargin = content.rightMargin = dp(12);
        target.addView(copy, content);
        if (rtl) target.addView(icon, dp(24), dp(24));
        if (!rtl && trailing != null) target.addView(trailing, dp(16), dp(16));
    }

    void refresh() {
        renderedWidthDp = dashboardWidthDp();
        loadSlots();
        resolveTokens();
        paletteBindings.clear();
        removeAllViews();
        LinearLayout hero = panel(true);
        hero.setPadding(dp(16), dp(1), dp(16), dp(2));
        bindPalette(() -> hero.setBackgroundColor(tokens.hero));
        ImageView brand = new ImageView(getContext());
        brand.setImageResource(R.drawable.yumior_tide_mark);
        bindPalette(() -> brand.setColorFilter(tokens.heroAccent));
        brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hero.addView(brand, dp(28), dp(28));
        TextView brandTitle = text("Yumior", 24, false);
        brandTitle.setIncludeFontPadding(false);
        androidx.core.view.ViewCompat.setAccessibilityHeading(brandTitle, true);
        brandTitle.setContentDescription("Yumior · " + getString(R.string.YumiSettings));
        bindPalette(() -> brandTitle.setTextColor(tokens.heroInk));
        brandTitle.setGravity(Gravity.CENTER);
        hero.addView(brandTitle, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        LinearLayout release = panel(true);
        releasePanel = release;
        release.setPadding(0, dp(4), 0, dp(4));
        GradientDrawable releaseFill = new GradientDrawable();
        releaseFill.setCornerRadius(dp(24));
        bindPalette(() -> {
            releaseFill.setColor(tokens.releaseSurface);
            releaseFill.setStroke(Math.max(1, dp(1)), YumiorTokens.mix(tokens.hero, tokens.heroAccent, .32));
        });
        paintTarget(release, () -> tokens.heroInk, 24);
        releaseNameView = text(YumiUpdateManager.CURRENT_VERSION, 14, true);
        bindPalette(() -> releaseNameView.setTextColor(tokens.releaseInk));
        releaseNameView.setGravity(Gravity.CENTER);
        releaseNameView.setIncludeFontPadding(effectiveTextScale() >= 1.3f);
        releaseStatusView = text("", 13, false);
        bindPalette(() -> releaseStatusView.setTextColor(tokens.releaseAccent));
        releaseStatusView.setGravity(Gravity.CENTER);
        releaseStatusView.setIncludeFontPadding(effectiveTextScale() >= 1.3f);
        releaseNameView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        releaseStatusView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        releaseCopy = new LinearLayout(getContext());
        releaseCopy.setOrientation(VERTICAL);
        releaseCopy.setGravity(Gravity.CENTER);
        releaseCopy.setPadding(dp(14), dp(5), dp(14), dp(5));
        releaseCopy.setBackground(releaseFill);
        releaseCopy.addView(releaseNameView, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        releaseCopy.addView(releaseStatusView, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        release.addView(releaseCopy, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        releaseProgressView = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        releaseProgressView.setMax(100);
        releaseProgressView.setIndeterminate(false);
        bindPalette(() -> {
            releaseProgressView.setProgressTintList(android.content.res.ColorStateList.valueOf(tokens.heroInk));
            releaseProgressView.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.multAlpha(tokens.heroInk, .25f)));
        });
        LayoutParams progressParams = new LayoutParams(dp(120), dp(3));
        progressParams.topMargin = dp(5);
        release.addView(releaseProgressView, progressParams);
        bindReleaseStatus();
        release.setClickable(true);
        release.setOnClickListener(v -> owner.openDashboardUpdate());
        release.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left == oldRight - oldLeft) return;
            // A weighted slot may be narrower than the configuration width.
            // Re-evaluate outside this layout pass; never update an old rebuilt view.
            post(() -> {
                if (releasePanel == view && view.isAttachedToWindow()
                        && owner.isDashboardPollingCurrent(YumiDashboard.this)) bindReleaseStatus();
            });
        });
        LinearLayout heroActions = new LinearLayout(getContext());
        heroActions.setGravity(Gravity.CENTER_VERTICAL);
        heroActions.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        // Keep the version pill centered on ordinary phones. The balance
        // spacer is decorative; tight screens give all space to real actions.
        if (dashboardWidthDp() >= 375) {
            View balance = new View(getContext());
            balance.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            heroActions.addView(balance, dp(56), dp(48));
        }
        LayoutParams releaseParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        heroActions.addView(release, releaseParams);
        ImageView edit = new ImageView(getContext());
        edit.setImageResource(R.drawable.msg_edit);
        bindPalette(() -> edit.setColorFilter(tokens.heroAccent));
        paintTarget(edit, () -> tokens.heroInk, 24);
        edit.setPadding(dp(14), dp(14), dp(14), dp(14));
        edit.setContentDescription(getString(R.string.Edit) + " · " + getString(R.string.YumiQuickAccess));
        edit.setFocusable(true);
        edit.setClickable(true);
        edit.setOnClickListener(v -> editSlot());
        LayoutParams editParams = new LayoutParams(dp(48), dp(48));
        editParams.setMarginStart(dp(8));
        heroActions.addView(edit, editParams);
        LayoutParams heroActionsParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        heroActionsParams.topMargin = dp(2);
        hero.addView(heroActions, heroActionsParams);
        addView(hero, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        View seam = new View(getContext());
        bindPalette(() -> seam.setBackground(YumiorStyle.seam(tokens, YumiorGeometry.HUB, LocaleController.isRTL)));
        seam.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(seam, LayoutParams.MATCH_PARENT, dp(48));

        nowPlayingSeeking = false;
        nowPlayingBoundTrack = nowPlayingSeekTrack = null;
        nowPlayingPanel = panel(true);
        nowPlayingPanel.setPadding(dp(12), dp(10), dp(12), dp(4));
        bindPalette(() -> nowPlayingPanel.setBackground(YumiorStyle.rounded(tokens.rowSurface, 24)));
        LinearLayout nowPlayingRow = new LinearLayout(getContext());
        nowPlayingRow.setOrientation(HORIZONTAL);
        nowPlayingRow.setGravity(Gravity.CENTER_VERTICAL);
        nowPlayingRow.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        nowPlayingCover = null;
        nowPlayingIcon = new ImageView(getContext());
        nowPlayingIcon.setImageResource(R.drawable.yumi_music_note);
        bindPalette(() -> { if (nowPlayingCover == null) nowPlayingIcon.setColorFilter(accent); });
        GradientDrawable nowPlayingArt = new GradientDrawable();
        bindPalette(() -> nowPlayingArt.setColor(Theme.multAlpha(accent, .13f)));
        nowPlayingArt.setCornerRadius(dp(12));
        nowPlayingIcon.setBackground(nowPlayingArt);
        nowPlayingIcon.setClipToOutline(true);
        nowPlayingIconInset = dp(8);
        nowPlayingIcon.setPadding(nowPlayingIconInset, nowPlayingIconInset, nowPlayingIconInset, nowPlayingIconInset);
        nowPlayingIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        nowPlayingRow.addView(nowPlayingIcon, dp(42), dp(42));
        LinearLayout nowPlayingCopy = new LinearLayout(getContext());
        nowPlayingCopy.setOrientation(VERTICAL);
        nowPlayingCopy.setPadding(dp(10), 0, dp(8), 0);
        nowPlayingTitle = text(getString(R.string.YumiNowPlaying), 12, false);

        nowPlayingArtist = text("", 14, true);

        nowPlayingCopy.addView(nowPlayingTitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingCopy.addView(nowPlayingArtist, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingRow.addView(nowPlayingCopy, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        nowPlayingToggle = new ImageView(getContext());
        nowPlayingGlyph = new PlayPauseDrawable(22);
        bindPalette(() -> nowPlayingGlyph.setColorFilter(new android.graphics.PorterDuffColorFilter(accent,
                android.graphics.PorterDuff.Mode.SRC_IN)));
        nowPlayingToggle.setImageDrawable(nowPlayingGlyph);
        nowPlayingGlyph.setParent(nowPlayingToggle);
        bindPalette(() -> nowPlayingToggle.setBackground(Theme.createRoundRectDrawable(dp(18), Theme.multAlpha(accent, .12f))));
        paintTarget(nowPlayingToggle, () -> tokens.accent, 18);
        nowPlayingToggle.setOnClickListener(v -> toggleNowPlaying());
        nowPlayingRow.addView(nowPlayingToggle, dp(48), dp(48));
        nowPlayingPanel.addView(nowPlayingRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingProgress = new SeekBar(getContext());
        nowPlayingProgress.setMax(1000);
        bindPalette(() -> {
            nowPlayingProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            nowPlayingProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(tokens.controlOutline));
        });
        GradientDrawable seekThumb = new GradientDrawable();
        seekThumb.setShape(GradientDrawable.OVAL);
        bindPalette(() -> seekThumb.setColor(accent));
        seekThumb.setSize(dp(14), dp(14));
        nowPlayingProgress.setThumb(seekThumb);
        nowPlayingProgress.setContentDescription(getString(R.string.YumiNowPlaying));
        nowPlayingProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                // Keyboard and accessibility actions produce user progress
                // without touch tracking. Commit each distinct callback once.
                if (fromUser && seekBar == nowPlayingProgress && !nowPlayingSeeking) {
                    seekNowPlaying(nowPlayingBoundTrack, progress);
                }
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                if (seekBar != nowPlayingProgress) return;
                nowPlayingSeeking = true;
                nowPlayingSeekTrack = nowPlayingBoundTrack;
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                if (seekBar != nowPlayingProgress) return;
                MessageObject expected = nowPlayingSeekTrack;
                nowPlayingSeeking = false;
                nowPlayingSeekTrack = null;
                if (expected != null) seekNowPlaying(expected, seekBar.getProgress());
                else if (owner.isDashboardPollingCurrent(YumiDashboard.this)) bindNowPlaying();
            }
        });
        LayoutParams nowPlayingProgressParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(48));
        nowPlayingProgressParams.topMargin = dp(7);
        nowPlayingPanel.addView(nowPlayingProgress, nowPlayingProgressParams);
        paintTarget(nowPlayingPanel, () -> tokens.accent, 24);
        nowPlayingPanel.setFocusable(true);
        nowPlayingPanel.setClickable(true);
        nowPlayingPanel.setOnClickListener(v -> {
            if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
            Context activityContext = owner.getParentActivity();
            if (activityContext != null) new AudioPlayerAlert(activityContext, owner.getResourceProvider()).show();
        });
        // The panel is attached once, below the main quick controls. Binding
        // doesn't require a parent; keep its intended 7dp gap on insertion.
        LayoutParams nowPlayingParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nowPlayingParams.leftMargin = nowPlayingParams.rightMargin = dp(16);
        nowPlayingParams.topMargin = dp(7);
        bindNowPlaying();

        boolean stacked = stackShortcutsForWidth(dashboardWidthDp(),
                effectiveTextScale()) || !compactQuickLabelsFit();
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(stacked ? VERTICAL : HORIZONTAL);
        row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LayoutParams quickRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        quickRowParams.leftMargin = quickRowParams.rightMargin = dp(16);
        // Transparent native quick targets start below the decorative seam.
        addView(row, quickRowParams);
        for (int i = 0; i < slots.length; i++) {
            final int slot = i, action = slots[i];
            LinearLayout tile = panel(!stacked);
            paintTarget(tile, () -> tokens.accent, 18);
            if (!stacked) tile.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            tile.setMinimumHeight(dp(stacked ? 56 : 80));
            tile.setPadding(dp(stacked ? 8 : 0), dp(stacked ? 8 : 0), dp(stacked ? 8 : 0), dp(3));
            ImageView icon = new ImageView(getContext());
            icon.setImageResource(icons[action]);
            bindPalette(() -> icon.setColorFilter(tokens.accent));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView label = text(stacked ? getString(labels[action]) : compactLabel(action), 14, true);
            label.setIncludeFontPadding(stacked);
            label.setGravity(Gravity.CENTER);
            label.setPadding(dp(3), stacked ? 0 : dp(4), dp(3), dp(1));
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView summary = text(stacked ? value(action) : compactValue(action), 12, false);
            summary.setIncludeFontPadding(stacked);
            summary.setGravity(Gravity.CENTER);
            summary.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ImageView dragHandle = new ImageView(getContext());
            dragHandle.setImageResource(R.drawable.yumi_drag_handle);
            bindPalette(() -> dragHandle.setColorFilter(tokens.secondaryInk));
            dragHandle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bindPalette(() -> label.setTextColor(tokens.ink));
            bindPalette(() -> summary.setTextColor(tokens.secondaryInk));
            if (stacked) {
                LinearLayout copy = new LinearLayout(getContext());
                copy.setOrientation(VERTICAL);
                int gravity = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
                label.setGravity(gravity);
                label.setPadding(0, 0, 0, 0);
                summary.setGravity(gravity);
                copy.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                copy.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                addQuietHorizontal(tile, icon, copy, dragHandle);
            } else {
                // A transparent decorative icon row, no static shape or slab.
                // The whole native tile retains its focus, press and drag target.
                android.widget.FrameLayout glyphRow = new android.widget.FrameLayout(getContext());
                glyphRow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                android.widget.FrameLayout.LayoutParams iconBounds = new android.widget.FrameLayout.LayoutParams(
                        dp(24), dp(24), Gravity.CENTER);
                glyphRow.addView(icon, iconBounds);
                android.widget.FrameLayout.LayoutParams handleBounds = new android.widget.FrameLayout.LayoutParams(
                        dp(9), dp(9), Gravity.CENTER_VERTICAL
                                | (LocaleController.isRTL ? Gravity.LEFT : Gravity.RIGHT));
                if (LocaleController.isRTL) handleBounds.leftMargin = dp(4);
                else handleBounds.rightMargin = dp(4);
                glyphRow.addView(dragHandle, handleBounds);
                LayoutParams glyphParams = new LayoutParams(dp(76), dp(30));
                glyphParams.gravity = Gravity.CENTER_HORIZONTAL;
                tile.addView(glyphRow, glyphParams);
                tile.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                tile.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            }
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setContentDescription(getString(labels[action]) + ", " + value(action)
                    + ". " + getString(R.string.YumiDragToReorder));
            tile.setOnClickListener(v -> owner.openShortcut(action, v));
            tile.setOnLongClickListener(v -> {
                if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return true; }
                ClipData data = ClipData.newPlainText("yumi-shortcut", Integer.toString(slot));
                View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    return v.startDragAndDrop(data, shadow, slot, 0);
                }
                return v.startDrag(data, shadow, slot, 0);
            });
            tile.setOnDragListener((target, event) -> {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return event.getClipDescription() != null
                                && TextUtils.equals("yumi-shortcut", event.getClipDescription().getLabel());
                    case DragEvent.ACTION_DRAG_ENTERED:
                        target.setAlpha(.72f);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED:
                        target.setAlpha(1f);
                        return true;
                    case DragEvent.ACTION_DROP:
                        if (!owner.isSettingsAccountCurrent()) {
                            owner.showSettingsAccountChanged();
                            return false;
                        }
                        Object local = event.getLocalState();
                        if (!(local instanceof Integer)) return false;
                        int from = (Integer) local;
                        if (from < 0 || from >= slots.length) return false;
                        int to = slot;
                        if (from != to) {
                            int displaced = slots[to];
                            int value = slots[from];
                            slots[from] = slots[to];
                            slots[to] = value;
                            SharedPreferences.Editor editor = prefs.edit();
                            for (int slotIndex = 0; slotIndex < slots.length; slotIndex++)
                                editor.putInt("shortcut" + slotIndex, slots[slotIndex]);
                            editor.apply();
                            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                    R.string.YumiQuickAccess,
                                    getString(labels[displaced]), getString(labels[value]));
                            post(YumiDashboard.this::refresh);
                        }
                        return true;
                    default:
                        return true;
                }
            });
            LayoutParams lp = stacked ? new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT)
                    : new LayoutParams(0,LayoutParams.WRAP_CONTENT,1);
            if (i > 0) { if (stacked) lp.topMargin = dp(4); else lp.setMarginStart(dp(6)); }
            row.addView(tile,lp);
        }
        addAppearance();
        // Keep conditional Now Playing below the primary quick-access and style controls.
        addView(nowPlayingPanel, nowPlayingParams);
        // Retired keys stay in storage, but don't create an empty "Pinned"
        // section or resurrect a setting which no longer exists.
        java.util.Set<String> favorites = YumiSettingsRegistry.activeDashboardFavorites(
                prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet()));
        if (!favorites.isEmpty()) {
            TextView pinned = text(getString(R.string.YumiPinnedSettings), 14, true);
            pinned.setPadding(dp(6), dp(16), dp(6), dp(8));
            addInset(pinned);
            for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
                if (!favorites.contains(entry.key)) continue;
                LinearLayout item = panel(false);
                paintTarget(item, () -> tokens.accent, 14);
                TextView title = text(getString(entry.title), 14, true);
                title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

                Boolean enabled = YumiSettingsRegistry.getBoolean(entry.key);
                String state = getString(Boolean.TRUE.equals(enabled) ? R.string.YumiOn : R.string.YumiOff);
                TextView stateView = text(state, 13, false);
                stateView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                item.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                item.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
                item.addView(stateView);
                item.setFocusable(true);
                item.setClickable(true);
                item.setContentDescription(getString(entry.title) + ", " + state);
                item.setOnClickListener(v -> owner.openSetting(entry.section, entry.title, entry.key));
                item.setOnLongClickListener(v -> {
                    if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return true; }
                    toggleFavorite(entry.key);
                    refresh();
                    return true;
                });
                LayoutParams itemParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                itemParams.topMargin = dp(3);
                itemParams.leftMargin = itemParams.rightMargin = dp(16);
                addView(item, itemParams);
            }
        }

    }

    static boolean releaseFitsInline(int availablePx, float measuredPx, float textScale) {
        return availablePx > 0 && Float.isFinite(measuredPx) && measuredPx >= 0
                && measuredPx <= availablePx && textScale < 1.3f;
    }

    private void bindReleaseStatus() {
        if (releaseStatusView == null || releaseProgressView == null) return;
        YumiUpdateManager.UpdateInfo latest = YumiUpdateManager.getCachedUpdate();
        YumiUpdateManager.DownloadSnapshot download = YumiUpdateManager.getDownloadSnapshot();
        if (latest != null && (!download.active || !latest.tagName.equals(download.tag)
                || !latest.sha256.equalsIgnoreCase(download.sha256))) {
            download = YumiUpdateManager.getDownloadSnapshot(latest);
        }
        String fullStatus;
        String displayStatus;
        String sizingStatus = null;
        boolean transferring = download.active || download.paused;
        int screenWidth = dashboardWidthDp();
        float textScale = effectiveTextScale();
        boolean compactTransfer = transferring && download.total > 0 && screenWidth >= 350 && textScale < 1.3f;
        if (download.active || download.paused) {
            boolean knownTotal = download.total > 0;
            int progress = knownTotal
                    ? (int) Math.min(100, download.bytes * 100 / download.total) : 0;
            String received = AndroidUtilities.formatFileSize(download.bytes);
            if (download.verifying) {
                fullStatus = displayStatus = getString(R.string.YumiUpdateVerify);
            } else if (!knownTotal) {
                // A response without a content length still has a real byte count,
                // but no meaningful percentage. Keep the full state visible.
                fullStatus = displayStatus = org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                        download.paused ? "YumiTidePausedBytes" : "YumiTideDownloadingBytes",
                        download.paused ? R.string.YumiTidePausedBytes : R.string.YumiTideDownloadingBytes,
                        received);
            } else {
                if (download.paused) {
                    fullStatus = org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                            "YumiUpdatePausedProgress", R.string.YumiUpdatePausedProgress,
                            received, AndroidUtilities.formatFileSize(download.total), progress);
                } else {
                    fullStatus = org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                            "YumiUpdateDownloading", R.string.YumiUpdateDownloading, progress,
                            received, AndroidUtilities.formatFileSize(download.total));
                }
                displayStatus = fullStatus;
                if (compactTransfer) {
                    String key = download.paused ? "YumiTidePausedPercent" : "YumiTideDownloadingPercent";
                    int res = download.paused ? R.string.YumiTidePausedPercent : R.string.YumiTideDownloadingPercent;
                    displayStatus = org.telegram.messenger.yumigram.util.YumiLocale.formatString(key, res, progress);
                    sizingStatus = org.telegram.messenger.yumigram.util.YumiLocale.formatString(key, res, 100);
                }
            }
            if (knownTotal && releaseProgressView.getProgress() != progress) releaseProgressView.setProgress(progress);
            releaseProgressView.setVisibility(knownTotal ? View.VISIBLE : View.GONE);
        } else {
            String status = latest != null && latest.isNewerThan(YumiUpdateManager.CURRENT_VERSION)
                    ? getString(R.string.YumiUpdateAvailable) + "  " + latest.tagName
                    : getString(R.string.YumiUpdateCheckButton);
            fullStatus = status;
            displayStatus = latest != null && latest.isNewerThan(YumiUpdateManager.CURRENT_VERSION)
                    ? status : getString(R.string.YumiTideCheckShort);
            releaseProgressView.setVisibility(View.GONE);
        }
        if (!TextUtils.equals(releaseStatusView.getText(), displayStatus)) releaseStatusView.setText(displayStatus);
        if (releasePanel != null) {
            String description = "Yumigram  " + YumiUpdateManager.CURRENT_VERSION + ", " + fullStatus;
            if (!TextUtils.equals(releasePanel.getContentDescription(), description)) {
                releasePanel.setContentDescription(description);
            }
        }
        if (releasePanel != null && releaseCopy != null && releaseNameView != null) {
            int dashboardPx = getWidth() > 0 ? getWidth() : dp(screenWidth);
            int panelWidth = YumiorDashboardLayout.releasePanelWidth(releasePanel.getWidth(), dashboardPx,
                    2 * dp(16), dp(48) + dp(8), screenWidth >= 375 ? dp(56) : 0);
            int panelInsets = releasePanel.getPaddingLeft() + releasePanel.getPaddingRight();
            int available = YumiorDashboardLayout.releaseTextWidth(panelWidth, panelInsets,
                    releaseCopy.getPaddingLeft() + releaseCopy.getPaddingRight());
            int progressWidth = YumiorDashboardLayout.releaseProgressWidth(panelWidth, panelInsets, dp(120));
            LayoutParams currentProgress = (LayoutParams) releaseProgressView.getLayoutParams();
            if (currentProgress != null && currentProgress.width != progressWidth) {
                currentProgress.width = progressWidth;
                releaseProgressView.setLayoutParams(currentProgress);
            }
            float statusWidth = releaseStatusView.getPaint().measureText(displayStatus);
            if (sizingStatus != null) {
                statusWidth = Math.max(statusWidth, releaseStatusView.getPaint().measureText(sizingStatus));
            }
            float measured = releaseNameView.getPaint().measureText(releaseNameView.getText().toString())
                    + statusWidth + dp(8);
            // Full byte-count labels stay stacked while transferring: crossing a
            // digit boundary must not reflow the entire dashboard during a drag.
            int orientation = (!transferring || compactTransfer)
                    && displayStatus.indexOf('\n') < 0 && displayStatus.indexOf('\r') < 0
                    && releaseFitsInline(available, measured, textScale) ? HORIZONTAL : VERTICAL;
            if (releaseCopy.getOrientation() != orientation) {
                releaseCopy.setOrientation(orientation);
                LayoutParams statusParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (orientation == HORIZONTAL) statusParams.setMarginStart(dp(8));
                releaseStatusView.setLayoutParams(statusParams);
            }
        }
    }

    private void seekNowPlaying(MessageObject expected, int progress) {
        if (!owner.isSettingsAccountCurrent()) {
            owner.showSettingsAccountChanged();
            return;
        }
        if (!owner.isDashboardPollingCurrent(this)) return;
        MediaController controller = MediaController.getInstance();
        MessageObject current = controller.getPlayingMessageObject();
        // Only the track that the slider was bound to may receive the action.
        // A newly selected song or replaced account must not inherit a drag.
        if (expected == null || current != expected || current.currentAccount != owner.getCurrentAccount()
                || !current.isMusic()) {
            bindNowPlaying();
            return;
        }
        if (!controller.seekToProgress(current, Math.max(0, Math.min(1000, progress)) / 1000f)) {
            bindNowPlaying();
        }
    }

    private void bindNowPlaying() {
        if (nowPlayingPanel == null || nowPlayingTitle == null || nowPlayingArtist == null
                || nowPlayingProgress == null || nowPlayingToggle == null || nowPlayingGlyph == null) return;
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        if (track == null || track.currentAccount != owner.getCurrentAccount() || !track.isMusic()) {
            nowPlayingBoundTrack = null;
            nowPlayingSeekTrack = null;
            setNowPlayingCover(null);
            nowPlayingPanel.setVisibility(View.GONE);
            return;
        }
        // Invalidate the original drag even if the playlist later cycles
        // back to precisely the same MessageObject before touch release.
        // Keep the tracking flag until release so remaining touch moves
        // cannot be mistaken for direct accessibility/keyboard actions.
        if (nowPlayingSeeking && nowPlayingBoundTrack != track) nowPlayingSeekTrack = null;
        boolean sameTrack = nowPlayingBoundTrack == track;
        nowPlayingBoundTrack = track;
        String title = track.getMusicTitle();
        String artist = track.getMusicAuthor();
        String trackLabel = TextUtils.isEmpty(title) ? artist : TextUtils.isEmpty(artist) ? title : title + " · " + artist;
        if (TextUtils.isEmpty(trackLabel)) trackLabel = getString(R.string.Music);
        Bitmap cover = null;
        org.telegram.messenger.audioinfo.AudioInfo audioInfo = MediaController.getInstance().getAudioInfo();
        if (audioInfo != null) {
            Bitmap candidate = audioInfo.getCover();
            if (candidate != null && !candidate.isRecycled()) cover = candidate;
        }
        setNowPlayingCover(cover);
        String playing = getString(R.string.YumiNowPlaying);
        if (!sameTrack || !TextUtils.equals(nowPlayingTitle.getText(), playing)) nowPlayingTitle.setText(playing);
        if (!sameTrack || !TextUtils.equals(nowPlayingArtist.getText(), trackLabel)) nowPlayingArtist.setText(trackLabel);
        String progressDescription = playing + ", " + trackLabel;
        if (!sameTrack || !TextUtils.equals(nowPlayingProgress.getContentDescription(), progressDescription)) {
            nowPlayingProgress.setContentDescription(progressDescription);
        }
        if (!nowPlayingSeeking) nowPlayingProgress.setProgress(Math.max(0, Math.min(1000, Math.round(track.audioProgress * 1000f))));
        boolean paused = MediaController.getInstance().isMessagePaused();
        nowPlayingGlyph.setPause(!paused, YumiorStyle.motionAllowed());
        String action = getString(paused ? R.string.AccActionPlay : R.string.AccActionPause);
        if (!sameTrack || !TextUtils.equals(nowPlayingToggle.getContentDescription(), action)) {
            nowPlayingToggle.setContentDescription(action);
        }
        String description = playing + ", " + trackLabel + ". " + getString(R.string.YumiMusicShort);
        if (!sameTrack || !TextUtils.equals(nowPlayingPanel.getContentDescription(), description)) {
            nowPlayingPanel.setContentDescription(description);
        }
        nowPlayingPanel.setVisibility(View.VISIBLE);
    }

    private void setNowPlayingCover(Bitmap cover) {
        boolean available = cover != null && !cover.isRecycled();
        if (available) {
            if (nowPlayingCover != cover) {
                nowPlayingIcon.setImageBitmap(cover);
                nowPlayingIcon.setPadding(0, 0, 0, 0);
                nowPlayingIcon.clearColorFilter();
            }
            nowPlayingCover = cover;
        } else if (nowPlayingCover != null) {
            nowPlayingCover = null;
            nowPlayingIcon.setImageResource(R.drawable.yumi_music_note);
            nowPlayingIcon.setPadding(nowPlayingIconInset, nowPlayingIconInset,
                    nowPlayingIconInset, nowPlayingIconInset);
            nowPlayingIcon.setColorFilter(accent);
        }
    }

    private void toggleNowPlaying() {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        if (track == null || track.currentAccount != owner.getCurrentAccount() || !track.isMusic()) {
            bindNowPlaying();
            return;
        }
        MediaController controller = MediaController.getInstance();
        if (controller.isMessagePaused()) controller.playMessage(track);
        else controller.pauseMessage(track);
        bindNowPlaying();
    }

    boolean toggleFavorite(String key) {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return false; }
        java.util.HashSet<String> updated = new java.util.HashSet<>(prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet()));
        boolean removed = !updated.add(key);
        if (removed) updated.remove(key);
        prefs.edit().putStringSet("favoriteSettings", updated).apply();
        YumiSettingsRegistry.Entry entry = null;
        for (YumiSettingsRegistry.Entry candidate : YumiSettingsRegistry.entries())
            if (candidate.key.equals(key)) { entry = candidate; break; }
        if (entry != null) YumiSettingsRegistry.recordNamedChange(entry.title,
                getString(removed ? R.string.YumiPinnedShort : R.string.YumiUnpinnedShort),
                getString(removed ? R.string.YumiUnpinnedShort : R.string.YumiPinnedShort));
        refresh();
        return !removed;
    }

    boolean isFavorite(String key) {
        return prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet()).contains(key);
    }

    boolean hasCustomPreferences() {
        if (!YumiSettingsRegistry.activeDashboardFavorites(prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet())).isEmpty()) return true;
        int[] current = YumiSettingsRegistry.dashboardSlots(prefs);
        for (int i = 0; i < current.length; i++) if (current[i] != i + 1) return true;
        return false;
    }

    void resetPreferences() {
        SharedPreferences.Editor editor = prefs.edit().remove("favoriteSettings");
        for (int i = 0; i < slots.length; i++) {
            slots[i] = i + 1;
            editor.remove("shortcut" + i);
        }
        editor.apply();
    }

    boolean matchesPreferences(java.util.List<Integer> shortcuts, java.util.Set<String> favorites) {
        if (shortcuts == null || shortcuts.size() != slots.length || favorites == null) return false;
        int[] current = YumiSettingsRegistry.dashboardSlots(prefs);
        for (int i = 0; i < current.length; i++) if (current[i] != shortcuts.get(i)) return false;
        return YumiSettingsRegistry.activeDashboardFavorites(prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet())).equals(favorites);
    }

    private void editSlot() {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
        String[] titles = new String[slots.length];
        for (int i = 0; i < slots.length; i++) titles[i] = getString(labels[slots[i]]);
        owner.showDialog(new AlertDialog.Builder(getContext(), owner.tideProvider()).setTitle(getString(R.string.YumiQuickAccess))
                .setItems(titles, (d, slot) -> {
                    if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
                    choose(slot);
                }).create());
    }

    private void choose(int slot) {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
        String[] choices = new String[labels.length - 1];
        for (int i = 0; i < choices.length; i++) choices[i] = getString(labels[i + 1]);
        owner.showDialog(new AlertDialog.Builder(getContext(), owner.tideProvider()).setTitle(getString(R.string.YumiQuickAccess))
                .setItems(choices, (dialog, selected) -> {
                    int action = selected + 1;
                    if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
                    String previousAction = getString(labels[slots[slot]]);
                    for (int i = 0; i < slots.length; i++) if (slots[i] == action) slots[i] = slots[slot];
                    slots[slot] = action;
                    SharedPreferences.Editor editor = prefs.edit();
                    for (int i = 0; i < slots.length; i++) editor.putInt("shortcut" + i, slots[i]);
                    editor.apply();
                    if (!previousAction.equals(getString(labels[action])))
                        YumiSettingsRegistry.recordNamedChange(R.string.YumiQuickAccess,
                                previousAction, getString(labels[action]));
                    refresh();
                }).create());
    }
}
