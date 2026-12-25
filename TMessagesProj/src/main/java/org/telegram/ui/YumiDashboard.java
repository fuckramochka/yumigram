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
    private final int[] icons = {0, R.drawable.yumi_category_ai,
            R.drawable.yumi_category_interface, R.drawable.yumi_category_player,
            R.drawable.yumi_category_badge, R.drawable.yumi_category_plugins};
    private final int[] slots = new int[3];
    private int accent;
    private YumiorTokens tokens;
    private final java.util.ArrayList<Runnable> paletteBindings = new java.util.ArrayList<>();
    private int activeThemeAccent;
    private TextView releaseStatusView;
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
            StateListDrawable states = new StateListDrawable();
            GradientDrawable focus = new GradientDrawable();
            focus.setColor(Color.TRANSPARENT);
            focus.setCornerRadius(dp(radius));
            focus.setStroke(dp(2), focusInk);
            states.addState(new int[]{android.R.attr.state_focused}, focus);
            states.addState(new int[]{android.R.attr.state_pressed},
                    YumiorStyle.rounded(Theme.multAlpha(focusInk, .15f), radius));
            states.addState(new int[0], YumiorStyle.ripple(Color.TRANSPARENT, focusInk, radius));
            target.setForeground(states);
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

    private void addAppearance() {
        TextView title = text(getString(R.string.YumiStyleTitle), 16, true);
        title.setPadding(0, dp(12), 0, dp(4));
        addInset(title);
        LinearLayout choices = panel(true);
        choices.setPadding(0, 0, 0, 0);
        InterfaceStyle[] styles = {InterfaceStyle.STANDARD_TELEGRAM, InterfaceStyle.MD3_PIXEL,
                InterfaceStyle.LIQUID_GLASS_IOS, InterfaceStyle.YUMI};
        int[] styleLabels = {R.string.YumiStyleStandard, R.string.YumiStyleMd3Pixel,
                R.string.YumiStyleLiquidGlass, R.string.YumiStyleYumi};
        InterfaceStyle active = UiStyleManager.getCurrent();
        int columns = styleColumnsForWidth(getResources().getConfiguration().screenWidthDp,
                effectiveTextScale());
        LinearLayout row = null;
        for (int i = 0; i < styles.length; i++) {
            if (i % columns == 0) {
                row = panel(false);
                row.setPadding(0, 0, 0, 0);
                row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
                choices.addView(row, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            }
            final InterfaceStyle style = styles[i];
            final boolean selected = style == active;
            TextView button = text((selected ? "✓  " : "") + getString(styleLabels[i]), 14, true);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(8), dp(8), dp(8), dp(8));
            bindPalette(() -> button.setTextColor(selected ? tokens.onAccent : tokens.ink));
            GradientDrawable fill = new GradientDrawable();
            fill.setCornerRadius(dp(22));
            bindPalette(() -> {
                fill.setColor(selected ? tokens.accent : tokens.surface);
                if (!selected) fill.setStroke(dp(1), tokens.controlOutline);
            });
            button.setBackground(fill);
            paintTarget(button, () -> selected ? tokens.onAccent : tokens.accent, 22);
            button.setSelected(selected);
            button.setContentDescription(getString(styleLabels[i]) + ", " + getString(selected
                    ? R.string.YumiStyleActive : R.string.YumiStylePreview));
            button.setOnClickListener(v -> owner.openStylePreview(style));
            LayoutParams bounds = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1);
            bounds.setMargins(dp(2), dp(3), dp(2), dp(3));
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
        TextView themeLabel = text(getString(R.string.ColorTheme), 15, true);
        ImageView palette = new ImageView(getContext());
        palette.setImageResource(R.drawable.msg_palette);
        bindPalette(() -> palette.setColorFilter(tokens.secondaryInk));
        palette.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addQuietHorizontal(theme, swatch, themeLabel, palette);
        paintTarget(theme, () -> tokens.accent, 18);
        theme.setContentDescription(getString(R.string.ColorTheme));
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
        loadSlots();
        resolveTokens();
        paletteBindings.clear();
        removeAllViews();
        LinearLayout hero = panel(true);
        hero.setPadding(dp(16), dp(5), dp(16), dp(6));
        bindPalette(() -> hero.setBackgroundColor(tokens.hero));
        ImageView brand = new ImageView(getContext());
        brand.setImageResource(R.drawable.yumior_tide_mark);
        bindPalette(() -> brand.setColorFilter(tokens.heroAccent));
        brand.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        hero.addView(brand, dp(36), dp(36));
        TextView brandTitle = text("Yumior", 28, true);
        bindPalette(() -> brandTitle.setTextColor(tokens.heroInk));
        brandTitle.setGravity(Gravity.CENTER);
        hero.addView(brandTitle, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        LinearLayout release = panel(true);
        releasePanel = release;
        release.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable releaseFill = new GradientDrawable();
        releaseFill.setCornerRadius(dp(24));
        bindPalette(() -> {
            releaseFill.setColor(tokens.hero);
            releaseFill.setStroke(dp(1), tokens.heroInk);
        });
        release.setBackground(releaseFill);
        paintTarget(release, () -> tokens.heroInk, 24);
        String releaseTitle = "Yumigram  " + YumiUpdateManager.CURRENT_VERSION;
        TextView releaseName = text(releaseTitle, 14, true);
        bindPalette(() -> releaseName.setTextColor(tokens.heroInk));
        releaseName.setGravity(Gravity.CENTER);
        releaseStatusView = text("", 13, false);
        bindPalette(() -> releaseStatusView.setTextColor(tokens.heroAccent));
        releaseStatusView.setGravity(Gravity.CENTER);
        releaseName.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        releaseStatusView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        release.addView(releaseName);
        release.addView(releaseStatusView);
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
        release.setContentDescription(releaseTitle + ", " + releaseStatusView.getText());
        release.setOnClickListener(v -> owner.openDashboardUpdate());
        LayoutParams releaseParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        releaseParams.topMargin = dp(6);
        hero.addView(release, releaseParams);
        addView(hero, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        View seam = new View(getContext());
        bindPalette(() -> seam.setBackground(YumiorStyle.seam(tokens, YumiorGeometry.HUB, LocaleController.isRTL)));
        seam.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(seam, LayoutParams.MATCH_PARENT, dp(44));

        nowPlayingSeeking = false;
        nowPlayingBoundTrack = nowPlayingSeekTrack = null;
        nowPlayingPanel = panel(true);
        nowPlayingPanel.setPadding(dp(9), dp(8), dp(10), dp(8));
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
        nowPlayingTitle = text(getString(R.string.YumiNowPlaying), 11, false);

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
        nowPlayingToggle.setFocusable(true);
        nowPlayingToggle.setOnClickListener(v -> toggleNowPlaying());
        nowPlayingRow.addView(nowPlayingToggle, dp(48), dp(48));
        nowPlayingPanel.addView(nowPlayingRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingProgress = new SeekBar(getContext());
        nowPlayingProgress.setMax(1000);
        bindPalette(() -> {
            nowPlayingProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
            nowPlayingProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.multAlpha(accent, .16f)));
        });
        GradientDrawable seekThumb = new GradientDrawable();
        seekThumb.setShape(GradientDrawable.OVAL);
        bindPalette(() -> seekThumb.setColor(accent));
        seekThumb.setSize(dp(10), dp(10));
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
        paintTarget(nowPlayingPanel, () -> tokens.accent, 18);
        nowPlayingPanel.setFocusable(true);
        nowPlayingPanel.setClickable(true);
        nowPlayingPanel.setOnClickListener(v -> {
            if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
            Context activityContext = owner.getParentActivity();
            if (activityContext != null) new AudioPlayerAlert(activityContext, owner.getResourceProvider()).show();
        });
        addInset(nowPlayingPanel);
        LayoutParams nowPlayingParams = (LayoutParams) nowPlayingPanel.getLayoutParams();
        nowPlayingParams.topMargin = dp(7);
        nowPlayingPanel.setLayoutParams(nowPlayingParams);
        bindNowPlaying();

        LinearLayout quickHeader = new LinearLayout(getContext());
        quickHeader.setGravity(Gravity.CENTER_VERTICAL);
        quickHeader.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        quickHeader.setPadding(0, 0, 0, 0);
        TextView quick = text(getString(R.string.YumiQuickAccess), 14, true);
        bindPalette(() -> quick.setTextColor(tokens.heroInk));
        quickHeader.addView(quick, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ImageView edit = new ImageView(getContext());
        edit.setImageResource(R.drawable.msg_edit);
        bindPalette(() -> edit.setColorFilter(tokens.heroAccent));
        paintTarget(edit, () -> tokens.heroInk, 24);
        int editInset = 14;
        edit.setPadding(dp(editInset), dp(editInset), dp(editInset), dp(editInset));
        edit.setContentDescription(getString(R.string.Edit) + " · " + getString(R.string.YumiQuickAccess));
        edit.setFocusable(true);
        edit.setClickable(true);
        edit.setOnClickListener(v -> editSlot());
        int editTarget = 48;
        quickHeader.addView(edit, dp(editTarget), dp(editTarget));
        hero.addView(quickHeader, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        boolean stacked = stackShortcutsForWidth(getResources().getConfiguration().screenWidthDp,
                effectiveTextScale());
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(stacked ? VERTICAL : HORIZONTAL);
        row.setLayoutDirection(LocaleController.isRTL ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LayoutParams quickRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        quickRowParams.leftMargin = quickRowParams.rightMargin = dp(16);
        // A decorative overlap only: the native rectangular hit targets remain
        // separate and do not overlap other controls. Stacked layouts keep the
        // seam wholly above the quick rows for large text.
        if (!stacked) quickRowParams.topMargin = -dp(10);
        addView(row, quickRowParams);
        for (int i = 0; i < slots.length; i++) {
            final int slot = i, action = slots[i];
            LinearLayout tile = panel(!stacked);
            if (stacked) bindPalette(() -> tile.setBackground(YumiorStyle.pill(tokens.quickSurface)));
            paintTarget(tile, () -> stacked ? tokens.quickAccent : tokens.accent, 28);
            tile.setMinimumHeight(dp(stacked ? 56 : 96));
            tile.setPadding(dp(stacked ? 8 : 0), dp(stacked ? 8 : 0), dp(stacked ? 8 : 0), dp(4));
            ImageView icon = new ImageView(getContext());
            icon.setImageResource(icons[action]);
            bindPalette(() -> icon.setColorFilter(tokens.quickAccent));
            icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView label = text(getString(labels[action]),14,true);
            label.setGravity(Gravity.CENTER);
            label.setPadding(dp(4),stacked ? 0 : dp(7),dp(4),dp(2));
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            TextView summary = text(value(action),12,false);
            summary.setGravity(Gravity.CENTER);
            summary.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            ImageView dragHandle = new ImageView(getContext());
            dragHandle.setImageResource(R.drawable.yumi_drag_handle);
            bindPalette(() -> dragHandle.setColorFilter(stacked ? tokens.quickInk : tokens.secondaryInk));
            dragHandle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            bindPalette(() -> label.setTextColor(tokens.quickInk));
            bindPalette(() -> summary.setTextColor(stacked ? tokens.quickInk : tokens.secondaryInk));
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
                LinearLayout well = panel(true);
                well.setPadding(dp(9), dp(20), dp(9), dp(12));
                well.setMinimumHeight(dp(88));
                bindPalette(() -> well.setBackground(YumiorStyle.drop(tokens.quickSurface)));
                well.addView(icon, dp(23), dp(23));
                well.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                well.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                tile.addView(well, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                tile.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
                LayoutParams handleParams = new LayoutParams(dp(16), dp(16));
                handleParams.topMargin = dp(3);
                tile.addView(dragHandle, handleParams);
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
        removeView(nowPlayingPanel);
        addInset(nowPlayingPanel);
        java.util.Set<String> favorites = prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet());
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

    private void bindReleaseStatus() {
        if (releaseStatusView == null || releaseProgressView == null) return;
        YumiUpdateManager.UpdateInfo latest = YumiUpdateManager.getCachedUpdate();
        YumiUpdateManager.DownloadSnapshot download = YumiUpdateManager.getDownloadSnapshot();
        if (latest != null && (!download.active || !latest.tagName.equals(download.tag)
                || !latest.sha256.equalsIgnoreCase(download.sha256))) {
            download = YumiUpdateManager.getDownloadSnapshot(latest);
        }
        if (download.active || download.paused) {
            int progress = download.total > 0
                    ? (int) Math.min(100, download.bytes * 100 / download.total) : 0;
            String status;
            if (download.verifying) {
                status = getString(R.string.YumiUpdateVerify);
            } else if (download.paused) {
                status = org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                        "YumiUpdatePausedProgress", R.string.YumiUpdatePausedProgress,
                        AndroidUtilities.formatFileSize(download.bytes),
                        AndroidUtilities.formatFileSize(download.total), progress);
            } else {
                status = org.telegram.messenger.yumigram.util.YumiLocale.formatString(
                        "YumiUpdateDownloading", R.string.YumiUpdateDownloading, progress,
                        AndroidUtilities.formatFileSize(download.bytes),
                        AndroidUtilities.formatFileSize(download.total));
            }
            releaseStatusView.setText(status);
            releaseProgressView.setProgress(progress);
            releaseProgressView.setVisibility(View.VISIBLE);
        } else {
            String status = latest != null && latest.isNewerThan(YumiUpdateManager.CURRENT_VERSION)
                    ? getString(R.string.YumiUpdateAvailable) + "  " + latest.tagName
                    : getString(R.string.YumiUpdateCheckButton);
            releaseStatusView.setText(status);
            releaseProgressView.setVisibility(View.GONE);
        }
        if (releasePanel != null) {
            releasePanel.setContentDescription("Yumigram  " + YumiUpdateManager.CURRENT_VERSION
                    + ", " + releaseStatusView.getText());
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
        nowPlayingTitle.setText(getString(R.string.YumiNowPlaying));
        nowPlayingArtist.setText(trackLabel);
        nowPlayingProgress.setContentDescription(getString(R.string.YumiNowPlaying) + ", " + trackLabel);
        if (!nowPlayingSeeking) nowPlayingProgress.setProgress(Math.max(0, Math.min(1000, Math.round(track.audioProgress * 1000f))));
        boolean paused = MediaController.getInstance().isMessagePaused();
        nowPlayingGlyph.setPause(!paused);
        nowPlayingToggle.setContentDescription(getString(paused ? R.string.AccActionPlay : R.string.AccActionPause));
        nowPlayingPanel.setContentDescription(getString(R.string.YumiNowPlaying) + ", " + trackLabel
                + ". " + getString(R.string.YumiMusicShort));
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
