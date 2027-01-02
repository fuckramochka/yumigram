package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.DragEvent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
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
import org.telegram.messenger.yumigram.style.StyleSpec;
import org.telegram.messenger.yumigram.style.InterfaceLayout;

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
    private long renderedActions;
    private android.app.Dialog slotDialog;

    private static final class ShortcutDrag {
        final YumiDashboard dashboard;
        final long generation;
        final int source;
        final int[] snapshot;

        ShortcutDrag(YumiDashboard dashboard, long generation, int source, int[] snapshot) {
            this.dashboard = dashboard;
            this.generation = generation;
            this.source = source;
            this.snapshot = snapshot;
        }
    }

    private int accent;
    private YumiorTokens tokens;
    private final java.util.ArrayList<Runnable> paletteBindings = new java.util.ArrayList<>();
    private final java.util.ArrayList<Runnable> orbitStateBindings = new java.util.ArrayList<>();
    private YumiDepthOrbitPanel depthOrbitPanel;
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
    private boolean nowPlayingBoundPaused;
    private long nowPlayingActionGeneration;
    private MessageObject nowPlayingSeekTrack;
    private ImageView nowPlayingIcon;
    private ImageView nowPlayingToggle;
    private PlayPauseDrawable nowPlayingGlyph;
    private Bitmap nowPlayingCover;
    private int nowPlayingIconInset;
    private final Handler releaseStatusHandler = new Handler(Looper.getMainLooper());
    private Runnable releaseStatusPoll;
    private final YumiorReleaseSnapshot releaseSnapshots;

    private boolean canPollReleaseStatus() {
        return owner != null && owner.isDashboardPollingCurrent(this)
                && isAttachedToWindow() && isShown() && getWindowVisibility() == View.VISIBLE
                && ((releasePanel != null && releasePanel.isAttachedToWindow() && releasePanel.isShown())
                    || (nowPlayingPanel != null && nowPlayingPanel.isAttachedToWindow()
                        && nowPlayingPanel.isShown() && nowPlayingBoundTrack != null));
    }

    void onPlaybackChanged() {
        if (!isCurrentDashboard()) return;
        bindNowPlaying();
        updateReleaseStatusPolling(false);
    }

    void stopReleaseStatusPolling() {
        if (releaseSnapshots != null) releaseSnapshots.stop();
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

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // Child attach happens after parent attach; defer to the current view.
        post(() -> {
            if (isCurrentDashboard()) {
                setDepthOrbitActive(owner.isDepthOrbitCurrent(this));
                onPlaybackChanged();
            }
        });
    }

    @Override protected void onDetachedFromWindow() {
        stopReleaseStatusPolling();
        if (depthOrbitPanel != null) depthOrbitPanel.setHostActive(false);
        ++nowPlayingActionGeneration;
        nowPlayingSeeking = false;
        nowPlayingBoundTrack = null;
        nowPlayingSeekTrack = null;
        if (nowPlayingIcon != null) setNowPlayingCover(null);
        super.onDetachedFromWindow();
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
        // The queue may outlive this fragment; callbacks do not retain its View.
        java.lang.ref.WeakReference<YumiDashboard> dashboard = new java.lang.ref.WeakReference<>(this);
        Handler handler = releaseStatusHandler;
        releaseSnapshots = new YumiorReleaseSnapshot(
                task -> org.telegram.messenger.Utilities.globalQueue.postRunnable(task),
                handler::post, android.os.SystemClock::elapsedRealtime,
                () -> {
                    YumiDashboard view = dashboard.get();
                    return view != null && view.canPollReleaseStatus();
                },
                () -> {
                    YumiDashboard view = dashboard.get();
                    if (view != null && view.canPollReleaseStatus()) view.bindReleaseStatus();
                });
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
                retireSlotDialog();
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

    // Only meaningful top-level states are visible as supporting copy.
    // EQ state, feature listings, and generic "Manage" remain out of these
    // compact navigation controls; their full accessible descriptions remain.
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
            default -> "";
        };
    }

    private String shortcutSummary(int action, boolean wide) {
        return action == 1 || action == 2 ? (wide ? value(action) : compactValue(action)) : "";
    }

    private String compactLabel(int action) {
        return getString(action == 4 ? R.string.YumiTideQuickBadges : labels[action]);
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
                && a.rowSurface == b.rowSurface && a.releaseSurface == b.releaseSurface
                && a.releaseInk == b.releaseInk && a.releaseAccent == b.releaseAccent
                && a.divider == b.divider && a.controlOutline == b.controlOutline
                && a.quickSurface == b.quickSurface && a.quickInk == b.quickInk
                && a.heroAccent == b.heroAccent && a.quickAccent == b.quickAccent;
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

    private void paintTarget(View target, java.util.function.IntSupplier surface,
                             java.util.function.IntSupplier focusColor, float radius) {
        paintTarget(target, target, surface, focusColor, radius);
    }

    private void paintTarget(View target, View feedback, java.util.function.IntSupplier surface,
                             java.util.function.IntSupplier focusColor, float radius) {
        target.setMinimumHeight(dp(48));
        if (feedback != target) feedback.setDuplicateParentStateEnabled(true);
        // A filled foreground lowers text/icon contrast while held down,
        // especially on custom themes already corrected to the minimum ratio.
        // Use the same clear-centered focus/press feedback as native controls.
        bindPalette(() -> feedback.setForeground(YumiorStyle.outlineFeedback(
                surface.getAsInt(), focusColor.getAsInt(), radius)));
        target.setFocusable(true);
    }

    private int styleTileSurface(boolean selected) {
        return selected ? YumiorTokens.mix(tokens.surface, tokens.accent, .10) : tokens.surface;
    }

    private int nowPlayingToggleSurface() {
        int tint = Theme.multAlpha(accent, .12f);
        // Match the actual translucent button fill over the row surface.
        return YumiorTokens.mix(tokens.rowSurface, tint | 0xff000000, (tint >>> 24) / 255.0);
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
        int columnDp = (int) Math.ceil(156 * Math.max(1f, textScale)) + 4;
        int capacity = Math.max(0, widthDp - 32) / columnDp;
        if (widthDp >= 600 && capacity >= 4) return 4;
        return capacity >= 2 ? 2 : 1;
    }

    static boolean stackShortcutsForWidth(int widthDp, float textScale) {
        return textScale >= 1.3f || widthDp < 368;
    }

    /** Abstract, geometry-only cue from the real style spec; the full preview is the tap destination. */
    private final class StyleMiniature extends View {
        private final StyleSpec spec;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        StyleMiniature(Context context, StyleSpec spec) {
            super(context);
            this.spec = spec;
        }

        private void shape(android.graphics.Canvas canvas, float l, float t, float r, float b, float radius, int color) {
            paint.setColor(color);
            canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
        }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            if (getWidth() <= 0 || getHeight() <= 0) return;
            canvas.save();
            canvas.scale(getWidth() / 38f, getHeight() / 44f);
            final float radius = Math.max(2, Math.min(7, spec.shapes.cardRadius * .29f));
            final int line = tokens.controlOutline;
            shape(canvas, 0, 0, 38, 44, 7, line);
            shape(canvas, 1, 1, 37, 43, 6, tokens.rowSurface);
            shape(canvas, 6, 6, 19, 8, 1, tokens.ink);
            final boolean floating = spec.layout.chatList == InterfaceLayout.ChatList.FLOATING_SURFACE;
            final boolean spaces = spec.layout.chatList == InterfaceLayout.ChatList.SPACES;
            final boolean structured = spec.layout.chatList == InterfaceLayout.ChatList.STRUCTURED_ROWS;
            if (spaces) {
                shape(canvas, 5, 11, 15, 15, 2, tokens.accent);
                shape(canvas, 17, 11, 32, 15, 2, line);
            }
            for (int i = 0; i < (spaces ? 2 : 3); i++) {
                float y = (spaces ? 18 : 11) + i * 8;
                if (floating || structured || spaces) {
                    shape(canvas, 4, y - 1, 34, y + 7, radius, tokens.surface);
                }
                float avatar = Math.max(1, Math.min(2.5f, 2.5f * spec.shapes.avatarCornerFraction));
                shape(canvas, 6, y, 11, y + 5, avatar, i == 0 ? tokens.accent : line);
                shape(canvas, 14, y + .5f, 31, y + 2, .75f, tokens.secondaryInk);
                shape(canvas, 14, y + 3.2f, 25, y + 4.5f, .65f, line);
            }
            if (spec.layout.navigation == InterfaceLayout.Navigation.FLOATING_BAR) {
                shape(canvas, 10, 36, 28, 41, 2.5f, tokens.accent);
            } else if (spec.layout.navigation == InterfaceLayout.Navigation.YUMI_DOCK) {
                shape(canvas, 5, 36, 33, 41, 2.5f, line);
                shape(canvas, 9, 37, 15, 40, 1.5f, tokens.accent);
            } else {
                shape(canvas, 6, 36.5f, 32, 38, .75f, line);
                shape(canvas, 7, 39, 16, 40.5f, .75f, tokens.accent);
            }
            canvas.restore();
        }
    }

    private void addAppearance() {
        final long actionGeneration = renderedActions;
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
        // Each entry illustrates the actual style geometry and opens its real
        // staged preview. No segmented track, checkmark glyph in text, or
        // pretend chat content. The selected style alone receives tonal fill.
        final int columns = styleColumnsForWidth(dashboardWidthDp(), effectiveTextScale());
        LinearLayout row = null;
        for (int i = 0; i < styles.length; i++) {
            if (i % columns == 0) {
                row = panel(false);
                row.setPadding(0, 0, 0, 0);
                row.setGravity(Gravity.TOP);
                row.setBaselineAligned(false);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                choices.addView(row, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            }
            final InterfaceStyle style = styles[i];
            final boolean selected = style == active;
            LinearLayout button = panel(false);
            button.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            button.setPadding(dp(8), dp(7), dp(8), dp(7));
            StyleMiniature preview = new StyleMiniature(getContext(), StyleSpec.of(style));
            preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView label = text(getString(columns > 1 ? shortLabels[i] : styleLabels[i]), 14, true);
            label.setIncludeFontPadding(true);
            label.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ImageView indicator = new ImageView(getContext());
            indicator.setImageResource(R.drawable.yumior_tide_selected);
            indicator.setVisibility(selected ? View.VISIBLE : View.INVISIBLE);
            indicator.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bindPalette(() -> {
                int fill = styleTileSurface(selected);
                button.setBackground(YumiorStyle.rounded(fill, YumiorStyle.CHOICE_RADIUS_DP));
                label.setTextColor(YumiorTokens.ensure(tokens.ink, fill, 4.5));
                indicator.setColorFilter(YumiorTokens.ensure(tokens.accent, fill, 3));
                preview.invalidate();
            });
            // Framework RTL may be disabled by the manifest. Place the preview
            // and stable selection marker explicitly; never squeeze a label.
            if (LocaleController.isRTL) button.addView(indicator, dp(16), dp(16));
            else button.addView(preview, dp(38), dp(44));
            LayoutParams labelBounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            labelBounds.leftMargin = labelBounds.rightMargin = dp(6);
            button.addView(label, labelBounds);
            if (LocaleController.isRTL) button.addView(preview, dp(38), dp(44));
            else button.addView(indicator, dp(16), dp(16));
            paintTarget(button, () -> styleTileSurface(selected), () -> tokens.accent, YumiorStyle.CHOICE_RADIUS_DP);
            button.setMinimumHeight(dp(64));
            button.setSelected(selected);
            button.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            button.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host,
                        android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(android.widget.Button.class.getName());
                    info.setSelected(host.isSelected());
                }
            });
            button.setContentDescription(getString(styleLabels[i]) + ", " + getString(selected
                    ? R.string.YumiStyleActive : R.string.YumiStylePreview));
            final int accessibilityLabel = styleLabels[i];
            // Direct orbit apply may preserve this hub until the native safe
            // rebuild boundary. Keep the conventional preview tiles truthful.
            Runnable syncSelection = () -> {
                boolean activeNow = UiStyleManager.getCurrent() == style;
                int fill = styleTileSurface(activeNow);
                button.setSelected(activeNow);
                indicator.setVisibility(activeNow ? View.VISIBLE : View.INVISIBLE);
                button.setBackground(YumiorStyle.rounded(fill, YumiorStyle.CHOICE_RADIUS_DP));
                button.setForeground(YumiorStyle.outlineFeedback(fill, tokens.accent,
                        YumiorStyle.CHOICE_RADIUS_DP));
                label.setTextColor(YumiorTokens.ensure(tokens.ink, fill, 4.5));
                indicator.setColorFilter(YumiorTokens.ensure(tokens.accent, fill, 3));
                button.setContentDescription(getString(accessibilityLabel) + ", " + getString(activeNow
                        ? R.string.YumiStyleActive : R.string.YumiStylePreview));
            };
            bindPalette(syncSelection);
            orbitStateBindings.add(syncSelection);
            button.setOnClickListener(v -> {
                if (isRenderedActionCurrent(v, actionGeneration)) owner.openStylePreview(style);
            });
            LayoutParams bounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            bounds.setMargins(dp(2), dp(2), dp(2), dp(2));
            if (LocaleController.isRTL) row.addView(button, 0, bounds);
            else row.addView(button, bounds);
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
        paintTarget(theme, () -> tokens.surface, () -> tokens.accent, 18);
        theme.setContentDescription(getString(R.string.YumiTideAccentTheme));
        themeLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        theme.setOnClickListener(v -> {
            if (isRenderedActionCurrent(v, actionGeneration)) owner.openThemeSettings();
        });
        addInset(theme);
        addQuietDivider();
    }

    private static void alignDashboardText(TextView label, boolean rtl, boolean trailing) {
        // Use physical alignment, not START/END; Telegram's manifest does not
        // let the framework infer layout direction from the selected app locale.
        label.setGravity((rtl != trailing ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL);
        label.setTextDirection(rtl ? View.TEXT_DIRECTION_FIRST_STRONG_RTL : View.TEXT_DIRECTION_FIRST_STRONG_LTR);
    }

    private static void layoutNowPlayingHeader(LinearLayout nowPlayingRow, ImageView nowPlayingIcon,
            LinearLayout nowPlayingCopy, TextView nowPlayingTitle, TextView nowPlayingArtist,
            ImageView nowPlayingToggle, boolean rtl) {
        nowPlayingRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        nowPlayingCopy.setPadding(dp(rtl ? 8 : 10), 0, dp(rtl ? 10 : 8), 0);
        alignDashboardText(nowPlayingTitle, rtl, false);
        alignDashboardText(nowPlayingArtist, rtl, false);
        if (rtl) nowPlayingRow.addView(nowPlayingToggle, dp(48), dp(48));
        else nowPlayingRow.addView(nowPlayingIcon, dp(42), dp(42));
        nowPlayingRow.addView(nowPlayingCopy, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        if (rtl) nowPlayingRow.addView(nowPlayingIcon, dp(42), dp(42));
        else nowPlayingRow.addView(nowPlayingToggle, dp(48), dp(48));
    }

    static final class PinnedRow extends LinearLayout {
        TextView stateView;

        PinnedRow(Context context) {
            super(context);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), dp(8), dp(12), dp(8));
            setMinimumHeight(dp(48));
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            if (stateView != null) {
                int max = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE
                        : YumiorDashboardLayout.pinnedStateMaxWidth(MeasureSpec.getSize(widthSpec),
                        getPaddingLeft(), getPaddingRight(), dp(YumiorTokens.ROW_GAP_DP));
                if (stateView.getMaxWidth() != max) {
                    stateView.setMaxWidth(max);
                }
            }
            super.onMeasure(widthSpec, heightSpec);
        }
    }

    private static void layoutPinnedRow(LinearLayout item, TextView title, TextView stateView, boolean rtl) {
        item.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        alignDashboardText(title, rtl, false);
        alignDashboardText(stateView, rtl, true);
        if (item instanceof PinnedRow) ((PinnedRow) item).stateView = stateView;
        stateView.setSingleLine(false);
        LayoutParams titleBounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
        if (rtl) titleBounds.leftMargin = dp(YumiorTokens.ROW_GAP_DP);
        else titleBounds.rightMargin = dp(YumiorTokens.ROW_GAP_DP);
        if (rtl) item.addView(stateView);
        item.addView(title, titleBounds);
        if (!rtl) item.addView(stateView);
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
        final long actionGeneration = ++renderedActions;
        final boolean orbitPresentation = owner.isOrbitPresentation();
        renderedWidthDp = dashboardWidthDp();
        loadSlots();
        resolveTokens();
        paletteBindings.clear();
        orbitStateBindings.clear();
        if (depthOrbitPanel != null) depthOrbitPanel.setHostActive(false);
        stopReleaseStatusPolling();
        depthOrbitPanel = null;
        releasePanel = null; releaseNameView = null; releaseStatusView = null;
        releaseCopy = null; releaseProgressView = null;
        nowPlayingPanel = null; nowPlayingBoundTrack = null; nowPlayingSeekTrack = null;
        nowPlayingCover = null;
        removeAllViews();
        LinearLayout hero = panel(true);
        // This is content padding, not a second system inset. The parent
        // list still owns its action-bar/status-bar safe area.
        hero.setPadding(dp(16), dp(14), dp(16), dp(12));
        bindPalette(() -> hero.setBackgroundColor(tokens.hero));
        LinearLayout identity = panel(false);
        identity.setPadding(0, 0, 0, 0);
        ImageView brand = new ImageView(getContext());
        brand.setImageResource(R.drawable.yumior_tide_mark);
        bindPalette(() -> brand.setColorFilter(tokens.heroAccent));
        brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        TextView brandTitle = text("Yumior", 23, true);
        brandTitle.setIncludeFontPadding(true);
        androidx.core.view.ViewCompat.setAccessibilityHeading(brandTitle, true);
        brandTitle.setContentDescription("Yumior · " + getString(R.string.YumiSettings));
        bindPalette(() -> brandTitle.setTextColor(tokens.heroInk));
        brandTitle.setGravity(LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT);
        brandTitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        identity.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        if (!LocaleController.isRTL) identity.addView(brand, dp(28), dp(28));
        LayoutParams brandBounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        brandBounds.leftMargin = brandBounds.rightMargin = dp(8);
        identity.addView(brandTitle, brandBounds);
        if (LocaleController.isRTL) identity.addView(brand, dp(28), dp(28));
        // A single compact primary header. The explicit switch is always
        // reachable, unlike a hidden menu or gesture-only accessibility fallback.
        LinearLayout hubHeader = new LinearLayout(getContext());
        final boolean inlineHeader = YumiorDashboardLayout.inlineHeader(dashboardWidthDp(), effectiveTextScale());
        hubHeader.setOrientation(inlineHeader ? HORIZONTAL : VERTICAL);
        hubHeader.setGravity(Gravity.CENTER_VERTICAL);
        hubHeader.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LayoutParams brandParams = inlineHeader ? new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1)
                : new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hubHeader.addView(identity, brandParams);
        android.widget.Button modeButton = new android.widget.Button(getContext());
        modeButton.setAllCaps(false);
        modeButton.setText(getString(orbitPresentation ? R.string.YumiOrbitAllSettings : R.string.YumiOrbitReturn));
        modeButton.setTextSize(UiStyleManager.scaledTextSize(14));
        modeButton.setMinimumHeight(dp(48));
        modeButton.setMinHeight(dp(48));
        modeButton.setPadding(dp(12), dp(4), dp(12), dp(4));
        modeButton.setStateListAnimator(null);
        bindPalette(() -> {
            modeButton.setBackground(YumiorStyle.rounded(tokens.rowSurface, 12));
            modeButton.setTextColor(tokens.ink);
        });
        paintTarget(modeButton, () -> tokens.rowSurface, () -> tokens.accent, 12);
        modeButton.setOnClickListener(v -> {
            if (isRenderedActionCurrent(v, actionGeneration)) owner.toggleSettingsPresentation(this);
        });
        LayoutParams switchParams = new LayoutParams(inlineHeader ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT);
        if (inlineHeader) switchParams.setMarginStart(dp(8));
        else switchParams.topMargin = dp(6);
        hubHeader.addView(modeButton, switchParams);
        hero.addView(hubHeader, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        if (!orbitPresentation) {
            LinearLayout release = panel(true);
            releasePanel = release;
            release.setPadding(0, 0, 0, 0);
            GradientDrawable releaseFill = new GradientDrawable();
            releaseFill.setCornerRadius(dp(12));
            bindPalette(() -> {
                releaseFill.setColor(tokens.releaseSurface);
                // Flat tonal control; no ornamental ring.
            });
            releaseNameView = text(YumiUpdateManager.CURRENT_VERSION, 14, true);
            bindPalette(() -> releaseNameView.setTextColor(tokens.releaseInk));
            releaseNameView.setGravity(Gravity.CENTER);
            releaseNameView.setIncludeFontPadding(effectiveTextScale() >= 1.3f);
            releaseStatusView = text("", 13, false);
            bindPalette(() -> releaseStatusView.setTextColor(tokens.releaseAccent));
            releaseStatusView.setGravity(Gravity.CENTER);
            releaseStatusView.setIncludeFontPadding(true);
            releaseStatusView.setMinLines(2);
            releaseNameView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            releaseStatusView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            releaseCopy = new LinearLayout(getContext());
            releaseCopy.setOrientation(VERTICAL);
            releaseCopy.setGravity(Gravity.CENTER);
            releaseCopy.setPadding(dp(10), dp(7), dp(10), dp(7));
            releaseCopy.setMinimumHeight(dp(48));
            releaseCopy.setBackground(releaseFill);
            // Outline the actual card, not the independently visible 3dp progress
            // strip. Native parent state propagates to this non-interactive child.
            paintTarget(release, releaseCopy, () -> tokens.releaseSurface, () -> tokens.releaseInk, 12);
            releaseCopy.addView(releaseNameView, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            releaseCopy.addView(releaseStatusView, LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            release.addView(releaseCopy, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            releaseProgressView = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
            releaseProgressView.setMax(100);
            releaseProgressView.setIndeterminate(false);
            bindPalette(() -> {
                releaseProgressView.setProgressTintList(android.content.res.ColorStateList.valueOf(tokens.heroInk));
                releaseProgressView.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.multAlpha(tokens.heroInk, .25f)));
            });
            // Reserve a tiny progress slot even when idle, so the update check
            // does not push the rest of the hub down as a download begins.
            LinearLayout progressRow = panel(false);
            progressRow.setMinimumHeight(0);
            progressRow.setPadding(0, 0, 0, 0);
            progressRow.setGravity(Gravity.CENTER);
            release.addView(progressRow, new LayoutParams(LayoutParams.MATCH_PARENT, dp(3)));
            progressRow.addView(releaseProgressView, new LayoutParams(dp(120), dp(3)));
            bindReleaseStatus();
            release.setClickable(true);
            release.setOnClickListener(v -> {
                if (isRenderedActionCurrent(v, actionGeneration)) owner.openDashboardUpdate();
            });
            release.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (right - left == oldRight - oldLeft) return;
                // A weighted slot may be narrower than the configuration width.
                // Re-evaluate outside this layout pass; never update an old rebuilt view.
                post(() -> {
                    if (releasePanel == view && view.isAttachedToWindow()
                            && owner.isDashboardPollingCurrent(YumiDashboard.this)) bindReleaseStatus();
                });
            });
            LayoutParams releaseParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            releaseParams.topMargin = dp(8);
            hero.addView(release, releaseParams);
        }
        addView(hero, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);

        if (orbitPresentation) {
            depthOrbitPanel = new YumiDepthOrbitPanel(getContext(), owner, owner.getDepthOrbitSession(),
                    () -> owner.isDepthOrbitCurrent(this)
                            && isRenderedActionCurrent(depthOrbitPanel, actionGeneration),
                    () -> {
                        if (!owner.isDepthOrbitCurrent(this)
                                || !isRenderedActionCurrent(depthOrbitPanel, actionGeneration)) return;
                        for (Runnable binding : orbitStateBindings) binding.run();
                    }, tokens);
            YumiDepthOrbitPanel renderedOrbit = depthOrbitPanel;
            bindPalette(() -> renderedOrbit.updatePalette(tokens));
            addView(renderedOrbit, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            renderedOrbit.setHostActive(owner.isDepthOrbitCurrent(this));
        }

        nowPlayingSeeking = false;
        nowPlayingBoundTrack = nowPlayingSeekTrack = null;
        ++nowPlayingActionGeneration;
        nowPlayingPanel = panel(true);
        nowPlayingPanel.setPadding(dp(12), dp(10), dp(12), dp(4));
        bindPalette(() -> nowPlayingPanel.setBackground(YumiorStyle.rounded(tokens.rowSurface, 24)));
        LinearLayout nowPlayingRow = new LinearLayout(getContext());
        nowPlayingRow.setOrientation(HORIZONTAL);
        nowPlayingRow.setGravity(Gravity.CENTER_VERTICAL);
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
        LinearLayout nowPlayingCopy = new LinearLayout(getContext());
        nowPlayingCopy.setOrientation(VERTICAL);
        // Show the actual metadata instead of a redundant "Now playing"
        // eyebrow. Keep two physical text lines regardless of metadata length.
        // Full title and artist remain in the panel's accessible description.
        nowPlayingTitle = text("", 15, true);
        nowPlayingArtist = text("", 13, false);
        nowPlayingTitle.setSingleLine(true);
        nowPlayingArtist.setSingleLine(true);
        nowPlayingTitle.setEllipsize(TextUtils.TruncateAt.END);
        nowPlayingArtist.setEllipsize(TextUtils.TruncateAt.END);
        nowPlayingTitle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        nowPlayingArtist.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        nowPlayingCopy.addView(nowPlayingTitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingCopy.addView(nowPlayingArtist, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingToggle = new ImageView(getContext());
        nowPlayingGlyph = new PlayPauseDrawable(22);
        bindPalette(() -> nowPlayingGlyph.setColorFilter(new android.graphics.PorterDuffColorFilter(accent,
                android.graphics.PorterDuff.Mode.SRC_IN)));
        nowPlayingToggle.setImageDrawable(nowPlayingGlyph);
        nowPlayingGlyph.setParent(nowPlayingToggle);
        bindPalette(() -> nowPlayingToggle.setBackground(Theme.createRoundRectDrawable(dp(18), Theme.multAlpha(accent, .12f))));
        paintTarget(nowPlayingToggle, this::nowPlayingToggleSurface, () -> tokens.accent, 18);
        bindNowPlayingAction(nowPlayingToggle, actionGeneration, true);
        layoutNowPlayingHeader(nowPlayingRow, nowPlayingIcon, nowPlayingCopy,
                nowPlayingTitle, nowPlayingArtist, nowPlayingToggle, LocaleController.isRTL);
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
        paintTarget(nowPlayingPanel, () -> tokens.rowSurface, () -> tokens.accent, 24);
        nowPlayingPanel.setFocusable(true);
        nowPlayingPanel.setClickable(true);
        bindNowPlayingAction(nowPlayingPanel, actionGeneration, false);
        // The panel is attached once, below the main quick controls. Binding
        // doesn't require a parent; keep its intended 7dp gap on insertion.
        LayoutParams nowPlayingParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        nowPlayingParams.leftMargin = nowPlayingParams.rightMargin = dp(16);
        nowPlayingParams.topMargin = dp(7);
        bindNowPlaying();
        if (orbitPresentation) {
            // Actual current music is a useful exception, never a second settings menu.
            addView(nowPlayingPanel, nowPlayingParams);
            updateReleaseStatusPolling(false);
            return;
        }

        LinearLayout shortcutHeader = panel(false);
        shortcutHeader.setPadding(dp(2), dp(2), 0, 0);
        shortcutHeader.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView shortcutTitle = text(getString(R.string.YumiQuickAccess), 15, true);
        androidx.core.view.ViewCompat.setAccessibilityHeading(shortcutTitle, true);
        ImageView edit = new ImageView(getContext());
        edit.setImageResource(R.drawable.msg_edit);
        bindPalette(() -> edit.setColorFilter(tokens.accent));
        paintTarget(edit, () -> tokens.surface, () -> tokens.accent, 12);
        edit.setPadding(dp(14), dp(14), dp(14), dp(14));
        edit.setContentDescription(getString(R.string.Edit) + " · " + getString(R.string.YumiQuickAccess));
        edit.setFocusable(true);
        edit.setClickable(true);
        edit.setOnClickListener(v -> {
            if (isRenderedActionCurrent(v, actionGeneration)) editSlot();
        });
        if (LocaleController.isRTL) shortcutHeader.addView(edit, dp(48), dp(48));
        shortcutHeader.addView(shortcutTitle, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        if (!LocaleController.isRTL) shortcutHeader.addView(edit, dp(48), dp(48));
        addInset(shortcutHeader);

        boolean stacked = stackShortcutsForWidth(dashboardWidthDp(), effectiveTextScale());
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(VERTICAL);
        LayoutParams quickRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        quickRowParams.leftMargin = quickRowParams.rightMargin = dp(16);
        addView(row, quickRowParams);
        LinearLayout pair = panel(false);
        pair.setPadding(0, 0, 0, 0);
        pair.setBaselineAligned(false);
        pair.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        pair.setGravity(Gravity.TOP);
        for (int i = 0; i < slots.length; i++) {
            final int slot = i, action = slots[i];
            final boolean wide = stacked || slot == 0;
            LinearLayout tile = panel(false);
            // Quiet tonal lead card, with the two remaining shortcuts as
            // equal small actions. No three giant icon/label columns.
            bindPalette(() -> tile.setBackground(YumiorStyle.rounded(tokens.rowSurface, 12)));
            paintTarget(tile, () -> tokens.rowSurface, () -> tokens.accent, 12);
            tile.setMinimumHeight(dp(wide ? 56 : 60));
            tile.setPadding(dp(wide ? 12 : 8), dp(7), dp(wide ? 12 : 8), dp(7));
            ImageView icon = new ImageView(getContext());
            icon.setImageResource(icons[action]);
            bindPalette(() -> icon.setColorFilter(tokens.accent));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout copy = new LinearLayout(getContext());
            copy.setOrientation(VERTICAL);
            int gravity = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
            TextView label = text(wide ? getString(labels[action]) : compactLabel(action), 14, true);
            label.setIncludeFontPadding(true);
            label.setGravity(gravity);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            copy.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            String state = shortcutSummary(action, wide);
            if (!TextUtils.isEmpty(state)) {
                TextView summary = text(state, 13, false);
                orbitStateBindings.add(() -> summary.setText(shortcutSummary(action, wide)));
                summary.setIncludeFontPadding(true);
                summary.setGravity(gravity);
                summary.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                copy.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            }
            ImageView dragHandle = new ImageView(getContext());
            dragHandle.setImageResource(R.drawable.yumi_drag_handle);
            bindPalette(() -> dragHandle.setColorFilter(tokens.secondaryInk));
            dragHandle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            // Long-press on the entire shortcut is the drag action. A handle
            // on the large lead/stacked rows hints at reordering; narrower
            // actions reserve the space for their actual labels.
            addQuietHorizontal(tile, icon, copy, wide ? dragHandle : null);
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setContentDescription(getString(labels[action]) + ", " + value(action)
                    + ". " + getString(R.string.YumiDragToReorder));
            orbitStateBindings.add(() -> tile.setContentDescription(
                    getString(labels[action]) + ", " + value(action)
                            + ". " + getString(R.string.YumiDragToReorder)));
            tile.setOnClickListener(v -> {
                if (isRenderedActionCurrent(v, actionGeneration)) owner.openShortcut(action, v);
            });
            tile.setOnLongClickListener(v -> {
                if (!isRenderedActionCurrent(v, actionGeneration) || !slotSnapshotCurrent(slots)) return true;
                ShortcutDrag drag = new ShortcutDrag(this, actionGeneration, slot, slots.clone());
                ClipData data = ClipData.newPlainText("yumi-shortcut", Integer.toString(slot));
                View.DragShadowBuilder shadow = new View.DragShadowBuilder(v);
                if (android.os.Build.VERSION.SDK_INT >= 24) {
                    return v.startDragAndDrop(data, shadow, drag, 0);
                }
                return v.startDrag(data, shadow, drag, 0);
            });
            tile.setOnDragListener((target, event) -> {
                switch (event.getAction()) {
                    case DragEvent.ACTION_DRAG_STARTED:
                        return event.getClipDescription() != null
                                && TextUtils.equals("yumi-shortcut", event.getClipDescription().getLabel())
                                && isShortcutDragCurrent(target, event.getLocalState(), actionGeneration);
                    case DragEvent.ACTION_DRAG_ENTERED:
                        if (!isShortcutDragCurrent(target, event.getLocalState(), actionGeneration)) return false;
                        target.setPressed(true);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED:
                        target.setPressed(false);
                        return true;
                    case DragEvent.ACTION_DROP:
                        target.setPressed(false);
                        if (!isShortcutDragCurrent(target, event.getLocalState(), actionGeneration)) return false;
                        ShortcutDrag drag = (ShortcutDrag) event.getLocalState();
                        // The drag payload is tied to the exact rendered source
                        // and all three original slot actions, never just an index.
                        if (drag.source != slot) {
                            assignSlot(slot, drag.snapshot[drag.source], drag.snapshot);
                        }
                        return true;
                    default:
                        return true;
                }
            });
            LayoutParams lp = wide ? new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    : new LayoutParams(0, LayoutParams.MATCH_PARENT, 1);
            if (wide) {
                if (i > 0) lp.topMargin = dp(6);
                row.addView(tile, lp);
            } else {
                if (i == 1) {
                    LayoutParams pairParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                    pairParams.topMargin = dp(6);
                    row.addView(pair, pairParams);
                } else if (LocaleController.isRTL) lp.rightMargin = dp(6);
                else lp.leftMargin = dp(6);
                if (LocaleController.isRTL) pair.addView(tile, 0, lp);
                else pair.addView(tile, lp);
            }
        }
        // Style and Theme are real list destinations (and nested orbit
        // destinations); don't render a third copy of the style chooser here.
        // Keep conditional Now Playing below the user's quick shortcuts.
        addView(nowPlayingPanel, nowPlayingParams);
        // Retired keys stay in storage, but don't create an empty "Pinned"
        // section or resurrect a setting which no longer exists.
        java.util.Set<String> favorites = YumiSettingsRegistry.activeDashboardFavorites(
                prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet()));
        if (!favorites.isEmpty()) {
            TextView pinned = text(getString(R.string.YumiPinnedSettings), 14, true);
            androidx.core.view.ViewCompat.setAccessibilityHeading(pinned, true);
            pinned.setPadding(dp(6), dp(16), dp(6), dp(8));
            alignDashboardText(pinned, LocaleController.isRTL, false);
            addInset(pinned);
            for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
                if (!favorites.contains(entry.key)) continue;
                LinearLayout item = new PinnedRow(getContext());
                paintTarget(item, () -> tokens.surface, () -> tokens.accent, 14);
                TextView title = text(getString(entry.title), 14, true);
                title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

                Boolean enabled = YumiSettingsRegistry.getBoolean(entry.key);
                String state = getString(Boolean.TRUE.equals(enabled) ? R.string.YumiOn : R.string.YumiOff);
                TextView stateView = text(state, 13, false);
                stateView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                layoutPinnedRow(item, title, stateView, LocaleController.isRTL);
                item.setFocusable(true);
                item.setClickable(true);
                item.setContentDescription(getString(entry.title) + ", " + state);
                orbitStateBindings.add(() -> {
                    String persisted = getString(Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(entry.key))
                            ? R.string.YumiOn : R.string.YumiOff);
                    stateView.setText(persisted);
                    item.setContentDescription(getString(entry.title) + ", " + persisted);
                });
                item.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                    @Override public void onInitializeAccessibilityNodeInfo(View host,
                            android.view.accessibility.AccessibilityNodeInfo info) {
                        super.onInitializeAccessibilityNodeInfo(host, info);
                        info.setClassName(android.widget.Button.class.getName());
                        info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                                android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK,
                                getString(R.string.YumiFavoriteRemoveAction)));
                    }
                });
                item.setOnClickListener(v -> {
                    if (isRenderedActionCurrent(v, actionGeneration) && isFavorite(entry.key))
                        owner.openSetting(entry.section, entry.title, entry.key);
                });
                item.setOnLongClickListener(v -> {
                    // This is a Remove action, not a toggle. A stale callback
                    // from a rebuilt row must never re-add a removed pin.
                    if (isRenderedActionCurrent(v, actionGeneration) && isFavorite(entry.key))
                        toggleFavorite(entry.key);
                    return true;
                });
                LayoutParams itemParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                itemParams.topMargin = dp(3);
                itemParams.leftMargin = itemParams.rightMargin = dp(16);
                addView(item, itemParams);
            }
        }
        updateReleaseStatusPolling(false);
    }

    private void bindReleaseStatus() {
        if (releaseStatusView == null || releaseProgressView == null) return;
        YumiUpdateManager.UpdateInfo latest = YumiUpdateManager.getCachedUpdate();
        YumiUpdateManager.DownloadSnapshot download = releaseSnapshots.resolve(latest, YumiUpdateManager.getDownloadSnapshot());
        String fullStatus;
        String displayStatus;
        int screenWidth = dashboardWidthDp();
        float textScale = effectiveTextScale();
        boolean compactTransfer = download != null && (download.active || download.paused) && download.total > 0
                && screenWidth >= 350 && textScale < 1.3f;
        if (download != null && (download.active || download.paused)) {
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
                    2 * dp(16), 0, 0);
            int panelInsets = releasePanel.getPaddingLeft() + releasePanel.getPaddingRight();
            int progressWidth = YumiorDashboardLayout.releaseProgressWidth(panelWidth, panelInsets, dp(120));
            LayoutParams currentProgress = (LayoutParams) releaseProgressView.getLayoutParams();
            if (currentProgress != null && currentProgress.width != progressWidth) {
                currentProgress.width = progressWidth;
                releaseProgressView.setLayoutParams(currentProgress);
            }
            // Version and status always remain stacked, with two status
            // lines reserved. Only genuinely longer localized text can grow
            // the control; ordinary update progress never moves the hub.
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
            if (nowPlayingBoundTrack != null) ++nowPlayingActionGeneration;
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
        boolean hasTitle = !TextUtils.isEmpty(title);
        String visibleTitle = hasTitle ? title : trackLabel;
        String visibleArtist = hasTitle && !TextUtils.isEmpty(artist) ? artist : "";
        if (!sameTrack || !TextUtils.equals(nowPlayingTitle.getText(), visibleTitle)) nowPlayingTitle.setText(visibleTitle);
        if (!sameTrack || !TextUtils.equals(nowPlayingArtist.getText(), visibleArtist)) nowPlayingArtist.setText(visibleArtist);
        String progressDescription = playing + ", " + trackLabel;
        if (!sameTrack || !TextUtils.equals(nowPlayingProgress.getContentDescription(), progressDescription)) {
            nowPlayingProgress.setContentDescription(progressDescription);
        }
        if (!nowPlayingSeeking) nowPlayingProgress.setProgress(Math.max(0, Math.min(1000, Math.round(track.audioProgress * 1000f))));
        boolean paused = MediaController.getInstance().isMessagePaused();
        if (!sameTrack || nowPlayingBoundPaused != paused) ++nowPlayingActionGeneration;
        nowPlayingBoundPaused = paused;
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

    private static boolean isNowPlayingActivationKey(int key) {
        return key == KeyEvent.KEYCODE_DPAD_CENTER || key == KeyEvent.KEYCODE_ENTER
                || key == KeyEvent.KEYCODE_NUMPAD_ENTER || key == KeyEvent.KEYCODE_SPACE;
    }

    /** Preserve native View activation while retaining the action visible at
     * touch/key down, including across a delayed performClick or A-B-A bind.
     * TalkBack and direct performClick have no pending press and use the
     * currently rendered action. The deferred expiry never changes playback. */
    private void bindNowPlayingAction(View target, long pageGeneration, boolean toggle) {
        final long[] pending = {-1};
        final long[] sequence = {0};
        Runnable clearPending = () -> {
            pending[0] = -1;
            ++sequence[0];
        };
        Runnable begin = () -> {
            pending[0] = nowPlayingActionGeneration;
            ++sequence[0];
        };
        Runnable expireAfterRelease = () -> {
            final long released = sequence[0];
            target.postDelayed(() -> {
                if (released == sequence[0]) clearPending.run();
            }, ViewConfiguration.getPressedStateDuration() + 100L);
        };
        target.setOnTouchListener((view, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: begin.run(); break;
                case MotionEvent.ACTION_UP: expireAfterRelease.run(); break;
                case MotionEvent.ACTION_CANCEL: clearPending.run(); break;
            }
            // The actual native click, pressed handling and scroll behavior
            // remain View-owned, including accessibility and keyboard actions.
            return false;
        });
        target.setOnKeyListener((view, key, event) -> {
            if (isNowPlayingActivationKey(key)) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0
                        && event.hasNoModifiers()) begin.run();
                else if (event.getAction() == KeyEvent.ACTION_UP) {
                    if (event.isCanceled()) clearPending.run();
                    else expireAfterRelease.run();
                }
            }
            return false;
        });
        target.setOnClickListener(v -> {
            final long action = pending[0] < 0 ? nowPlayingActionGeneration : pending[0];
            clearPending.run();
            if (!isRenderedActionCurrent(v, pageGeneration) || !v.isShown()) return;
            if (action != nowPlayingActionGeneration) { bindNowPlaying(); return; }
            if (toggle) toggleNowPlaying();
            else openNowPlaying();
        });
    }

    private MessageObject currentRenderedNowPlaying(boolean checkPaused) {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return null; }
        if (!isCurrentDashboard()) return null;
        MediaController controller = MediaController.getInstance();
        MessageObject track = controller.getPlayingMessageObject();
        if (track == null || track != nowPlayingBoundTrack
                || track.currentAccount != owner.getCurrentAccount() || !track.isMusic()
                || (checkPaused && controller.isMessagePaused() != nowPlayingBoundPaused)) {
            bindNowPlaying();
            return null;
        }
        return track;
    }

    private void openNowPlaying() {
        if (currentRenderedNowPlaying(false) == null) return;
        Context activityContext = owner.getParentActivity();
        if (activityContext != null) new AudioPlayerAlert(activityContext, owner.getResourceProvider()).show();
    }

    private void toggleNowPlaying() {
        MessageObject track = currentRenderedNowPlaying(true);
        if (track == null) return;
        MediaController controller = MediaController.getInstance();
        if (nowPlayingBoundPaused) controller.playMessage(track);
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

    void setDepthOrbitActive(boolean active) {
        if (depthOrbitPanel != null) {
            depthOrbitPanel.setHostActive(active && owner.isDashboardPollingCurrent(this));
        }
    }

    boolean closeDepthScope(boolean invoked) {
        return depthOrbitPanel != null && isCurrentDashboard()
                && depthOrbitPanel.closeScope(invoked);
    }

    private boolean isCurrentDashboard() {
        return owner.isDashboardPollingCurrent(this) && isAttachedToWindow() && isShown();
    }

    private boolean isRenderedActionCurrent(View target, long generation) {
        return target != null && target.isAttachedToWindow()
                && generation == renderedActions && isCurrentDashboard();
    }

    private boolean slotSnapshotCurrent(int[] snapshot) {
        return snapshot != null && snapshot.length == slots.length
                && java.util.Arrays.equals(slots, snapshot)
                && java.util.Arrays.equals(YumiSettingsRegistry.dashboardSlots(prefs), snapshot);
    }

    private boolean isShortcutDragCurrent(View target, Object state, long generation) {
        return state instanceof ShortcutDrag drag
                && drag.dashboard == this && drag.generation == generation
                && drag.source >= 0 && drag.source < slots.length
                && isRenderedActionCurrent(target, generation)
                && slotSnapshotCurrent(drag.snapshot);
    }

    private void retireSlotDialog() {
        android.app.Dialog current = slotDialog;
        slotDialog = null;
        if (current != null && current.isShowing()) current.dismiss();
    }

    private boolean consumeSlotDialog(android.content.DialogInterface dialog, int[] snapshot) {
        if (!(dialog instanceof AlertDialog source) || source != slotDialog
                || source.isDismissed() || !source.isShowing()
                || !isCurrentDashboard() || !slotSnapshotCurrent(snapshot)
                || (owner.getVisibleDialog() != null && owner.getVisibleDialog() != source)) return false;
        // A native setItems callback runs before its automatic dismiss.
        // Retire only the exact old modal, before showing a second one.
        retireSlotDialog();
        return source.isDismissed() && !source.isShowing()
                && isCurrentDashboard() && slotSnapshotCurrent(snapshot);
    }

    private void assignSlot(int slot, int action, int[] snapshot) {
        if (!isCurrentDashboard() || !slotSnapshotCurrent(snapshot)
                || slot < 0 || slot >= slots.length || action <= 0 || action >= labels.length
                || slots[slot] == action) return;
        int previous = slots[slot];
        for (int i = 0; i < slots.length; i++) if (slots[i] == action) slots[i] = previous;
        slots[slot] = action;
        SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < slots.length; i++) editor.putInt("shortcut" + i, slots[i]);
        editor.apply();
        YumiSettingsRegistry.recordNamedChange(R.string.YumiQuickAccess,
                getString(labels[previous]), getString(labels[action]));
        // Retire old rendered callbacks as soon as the persisted order changes,
        // not only when the native drag dispatch has unwound to rebuild.
        final long generation = ++renderedActions;
        post(() -> {
            if (generation == renderedActions && isCurrentDashboard()) refresh();
        });
    }

    private void editSlot() {
        if (!isCurrentDashboard() || (owner.getVisibleDialog() != null && owner.getVisibleDialog().isShowing())) return;
        int[] snapshot = slots.clone();
        if (!slotSnapshotCurrent(snapshot)) return;
        String[] titles = new String[slots.length];
        for (int i = 0; i < slots.length; i++) titles[i] = getString(labels[snapshot[i]]);
        slotDialog = owner.showDialog(new AlertDialog.Builder(getContext(), owner.tideProvider()).setTitle(getString(R.string.YumiQuickAccess))
                .setItems(titles, (d, slot) -> {
                    if (slot < 0 || slot >= slots.length || !consumeSlotDialog(d, snapshot)) return;
                    choose(slot, snapshot);
                }).create());
    }

    private void choose(int slot, int[] snapshot) {
        if (!isCurrentDashboard() || !slotSnapshotCurrent(snapshot) || slot < 0 || slot >= slots.length
                || (owner.getVisibleDialog() != null && owner.getVisibleDialog().isShowing())) return;
        String[] choices = new String[labels.length - 1];
        for (int i = 0; i < choices.length; i++) choices[i] = getString(labels[i + 1]);
        slotDialog = owner.showDialog(new AlertDialog.Builder(getContext(), owner.tideProvider()).setTitle(getString(R.string.YumiQuickAccess))
                .setItems(choices, (dialog, selected) -> {
                    if (selected < 0 || selected >= choices.length || !consumeSlotDialog(dialog, snapshot)) return;
                    assignSlot(slot, selected + 1, snapshot);
                }).create());
    }
}
