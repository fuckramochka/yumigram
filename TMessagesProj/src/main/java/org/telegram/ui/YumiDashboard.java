package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.DragEvent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;

import com.exteragram.messenger.badges.YumiBadgeDrawable;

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

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/** The shortcuts are account-specific. Assigning an existing shortcut swaps the two slots. */
final class YumiDashboard extends LinearLayout {
    private final YumiSettingsActivity owner;
    private final SharedPreferences prefs;
    private final int[] labels = {0, R.string.YumiSectionAI, R.string.YumiStyleShort,
            R.string.YumiMusicShort, R.string.YumigramBadgeTitle, R.string.YumiSectionPlugins};
    private final int[] icons = {0, R.drawable.yumi_category_ai,
            R.drawable.yumi_category_interface, R.drawable.yumi_category_player,
            R.drawable.yumi_category_badge, R.drawable.yumi_category_plugins};
    private final int[] slots = new int[3];
    private final int accent;
    private HomeComposition composition;
    private TextView releaseStatusView;
    private ProgressBar releaseProgressView;
    private View releasePanel;
    private LinearLayout nowPlayingPanel;
    private TextView nowPlayingTitle, nowPlayingArtist;
    private SeekBar nowPlayingProgress;
    private boolean nowPlayingSeeking;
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
        setPadding(dp(12), dp(10), dp(12), dp(10));
        accent = Theme.getColor(Theme.key_featuredStickers_addButton, owner.getResourceProvider());
        composition = HomeComposition.create(owner.getResourceProvider());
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

    private TextView text(String label, int size, boolean strong) {
        TextView t = new TextView(getContext());
        t.setText(label);
        if (composition == null) {
            t.setTextSize(size);
        } else {
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, UiStyleManager.scaledTextSize(size));
        }
        t.setTextColor(strong ? Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, owner.getResourceProvider()) : accent);
        if (strong) t.setTypeface(AndroidUtilities.bold());
        return t;
    }

    private LinearLayout panel(boolean vertical, int radius, float tint) {
        LinearLayout panel = new LinearLayout(getContext());
        panel.setOrientation(vertical ? VERTICAL : HORIZONTAL);
        panel.setGravity(vertical ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        int panelRadius = radius;
        int horizontalPadding = 10;
        int verticalPadding = 13;
        boolean hasVariantMaterial = composition != null;
        if (hasVariantMaterial) {
            org.telegram.messenger.yumigram.style.ShapeTokens shapes = UiStyleManager.shapes();
            org.telegram.messenger.yumigram.style.SpacingTokens spacing = UiStyleManager.spacing();
            panelRadius = shapes.cardRadius;
            horizontalPadding = spacing.sectionInset;
            verticalPadding = spacing.sectionInset;
        }
        panel.setPadding(dp(horizontalPadding),dp(verticalPadding),dp(horizontalPadding),dp(verticalPadding));
        GradientDrawable shape = hasVariantMaterial
                ? org.telegram.messenger.yumigram.style.StyleComponentFactory.createSurface(
                        owner.getResourceProvider(), composition.style,
                        org.telegram.messenger.yumigram.style.StyleComponentFactory.Surface.CARD)
                : new GradientDrawable();
        shape.setCornerRadius(dp(panelRadius));
        if (!hasVariantMaterial) shape.setColor(Theme.multAlpha(accent, tint));
        panel.setBackground(shape);
        panel.setForeground(Theme.createRadSelectorDrawable(Theme.multAlpha(accent, .14f), panelRadius, panelRadius));
        return panel;
    }

    private int quietDashboardInk(int preferred, double minimum) {
        Theme.ResourcesProvider provider = owner.getResourceProvider();
        return PickerStateColors.withContrast(preferred,
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider),
                Theme.getColor(Theme.key_windowBackgroundWhite, provider) | 0xff000000, minimum);
    }

    private void paintQuietTarget(View target, int focusInk, int height) {
        target.setBackground(null);
        target.setMinimumHeight(dp(height));
        StateListDrawable states = new StateListDrawable();
        GradientDrawable focus = new GradientDrawable();
        focus.setColor(Color.TRANSPARENT);
        focus.setCornerRadius(dp(10));
        focus.setStroke(dp(2), focusInk);
        GradientDrawable press = new GradientDrawable();
        press.setColor(Theme.multAlpha(focusInk, .12f));
        press.setCornerRadius(dp(10));
        states.addState(new int[]{android.R.attr.state_focused}, focus);
        states.addState(new int[]{android.R.attr.state_pressed}, press);
        states.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        target.setForeground(states);
    }

    private void addQuietDivider() {
        View divider = new View(getContext());
        divider.setBackgroundColor(Theme.getColor(Theme.key_divider, owner.getResourceProvider()));
        divider.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams bounds = new LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        bounds.leftMargin = bounds.rightMargin = dp(12);
        addView(divider, bounds);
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
        composition = HomeComposition.create(owner.getResourceProvider());
        removeAllViews();
        boolean quiet = composition != null && composition.style == InterfaceStyle.YUMI;
        int supporting = quiet ? quietDashboardInk(
                Theme.getColor(Theme.key_windowBackgroundWhiteGrayText2, owner.getResourceProvider()), 4.5) : accent;
        int focusInk = quiet ? quietDashboardInk(accent, 3) : accent;
        LinearLayout release = panel(false, 22, .11f);
        releasePanel = release;
        ImageView logo = new ImageView(getContext());
        if (quiet) {
            paintQuietTarget(release, focusInk, 56);
            release.setPadding(dp(12), dp(8), dp(12), dp(8));
            logo.setImageResource(R.drawable.yumi_category_update);
            logo.setColorFilter(supporting);
        } else {
            logo.setImageDrawable(new YumiBadgeDrawable(1));
            release.addView(logo,dp(40),dp(40));
        }
        logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout info = new LinearLayout(getContext());
        info.setOrientation(VERTICAL);
        if (!quiet) info.setPadding(dp(14),0,0,0);
        String releaseTitle = "Yumigram  " + YumiUpdateManager.CURRENT_VERSION;
        TextView releaseName = text(releaseTitle, quiet ? 16 : 18, true);
        releaseStatusView = text("",quiet ? 13 : 14,false);
        if (quiet) {
            int gravity = LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT;
            releaseName.setGravity(gravity);
            releaseStatusView.setGravity(gravity);
            releaseStatusView.setTextColor(supporting);
        }
        info.addView(releaseName);
        info.addView(releaseStatusView);
        releaseProgressView = new ProgressBar(getContext(), null, android.R.attr.progressBarStyleHorizontal);
        releaseProgressView.setMax(100);
        releaseProgressView.setIndeterminate(false);
        releaseProgressView.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        releaseProgressView.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.multAlpha(accent, .16f)));
        LayoutParams progressParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(3));
        progressParams.topMargin = dp(7);
        info.addView(releaseProgressView, progressParams);
        bindReleaseStatus();
        if (quiet) addQuietHorizontal(release, logo, info, null);
        else release.addView(info, new LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
        release.setFocusable(true);
        release.setClickable(true);
        release.setContentDescription(releaseTitle + ", " + releaseStatusView.getText());
        release.setOnClickListener(v -> owner.presentFragment(new YumiUpdateActivity()));
        addView(release);
        if (quiet) addQuietDivider();

        nowPlayingPanel = panel(true, 20, .09f);
        nowPlayingPanel.setPadding(dp(9), dp(8), dp(10), dp(8));
        LinearLayout nowPlayingRow = new LinearLayout(getContext());
        nowPlayingRow.setOrientation(HORIZONTAL);
        nowPlayingRow.setGravity(Gravity.CENTER_VERTICAL);
        nowPlayingCover = null;
        nowPlayingIcon = new ImageView(getContext());
        nowPlayingIcon.setImageResource(R.drawable.yumi_music_note);
        nowPlayingIcon.setColorFilter(accent);
        GradientDrawable nowPlayingArt = new GradientDrawable();
        nowPlayingArt.setColor(Theme.multAlpha(accent, .13f));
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
        nowPlayingTitle.setSingleLine(true);
        nowPlayingArtist = text("", 14, true);
        nowPlayingArtist.setSingleLine(true);
        nowPlayingArtist.setEllipsize(TextUtils.TruncateAt.END);
        nowPlayingCopy.addView(nowPlayingTitle, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingCopy.addView(nowPlayingArtist, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingRow.addView(nowPlayingCopy, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        nowPlayingToggle = new ImageView(getContext());
        nowPlayingGlyph = new PlayPauseDrawable(22);
        nowPlayingGlyph.setColorFilter(new android.graphics.PorterDuffColorFilter(accent,
                android.graphics.PorterDuff.Mode.SRC_IN));
        nowPlayingToggle.setImageDrawable(nowPlayingGlyph);
        nowPlayingGlyph.setParent(nowPlayingToggle);
        nowPlayingToggle.setBackground(Theme.createRoundRectDrawable(dp(18), Theme.multAlpha(accent, .12f)));
        nowPlayingToggle.setOnClickListener(v -> toggleNowPlaying());
        nowPlayingRow.addView(nowPlayingToggle, dp(38), dp(38));
        nowPlayingPanel.addView(nowPlayingRow, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        nowPlayingProgress = new SeekBar(getContext());
        nowPlayingProgress.setMax(1000);
        nowPlayingProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
        nowPlayingProgress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Theme.multAlpha(accent, .16f)));
        GradientDrawable seekThumb = new GradientDrawable();
        seekThumb.setShape(GradientDrawable.OVAL);
        seekThumb.setColor(accent);
        seekThumb.setSize(dp(10), dp(10));
        nowPlayingProgress.setThumb(seekThumb);
        nowPlayingProgress.setContentDescription(getString(R.string.YumiNowPlaying));
        nowPlayingProgress.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) nowPlayingSeeking = true;
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                nowPlayingSeeking = true;
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                nowPlayingSeeking = false;
                MessageObject track = MediaController.getInstance().getPlayingMessageObject();
                if (track != null && track.currentAccount == owner.getCurrentAccount() && track.isMusic()) {
                    MediaController.getInstance().seekToProgress(track, seekBar.getProgress() / 1000f);
                }
            }
        });
        LayoutParams nowPlayingProgressParams = new LayoutParams(LayoutParams.MATCH_PARENT, dp(18));
        nowPlayingProgressParams.topMargin = dp(7);
        nowPlayingPanel.addView(nowPlayingProgress, nowPlayingProgressParams);
        nowPlayingPanel.setFocusable(true);
        nowPlayingPanel.setClickable(true);
        nowPlayingPanel.setOnClickListener(v -> {
            if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
            Context activityContext = owner.getParentActivity();
            if (activityContext != null) new AudioPlayerAlert(activityContext, owner.getResourceProvider()).show();
        });
        addView(nowPlayingPanel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        LayoutParams nowPlayingParams = (LayoutParams) nowPlayingPanel.getLayoutParams();
        nowPlayingParams.topMargin = dp(7);
        nowPlayingPanel.setLayoutParams(nowPlayingParams);
        bindNowPlaying();

        LinearLayout quickHeader = new LinearLayout(getContext());
        quickHeader.setGravity(Gravity.CENTER_VERTICAL);
        quickHeader.setPadding(dp(6), dp(10), dp(2), dp(4));
        TextView quick = text(getString(R.string.YumiQuickAccess), 14, true);
        if (quiet) quick.setTextColor(supporting);
        quickHeader.addView(quick, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ImageView edit = new ImageView(getContext());
        edit.setImageResource(R.drawable.msg_edit);
        edit.setColorFilter(quiet ? supporting : accent);
        if (quiet) paintQuietTarget(edit, focusInk, 48);
        else edit.setBackground(Theme.createRadSelectorDrawable(Theme.multAlpha(accent, .14f), 18, 18));
        int editInset = quiet ? 14 : 9;
        edit.setPadding(dp(editInset), dp(editInset), dp(editInset), dp(editInset));
        edit.setContentDescription(getString(R.string.Edit) + " · " + getString(R.string.YumiQuickAccess));
        edit.setFocusable(true);
        edit.setClickable(true);
        edit.setOnClickListener(v -> editSlot());
        int editTarget = quiet ? 48 : 36;
        quickHeader.addView(edit, dp(editTarget), dp(editTarget));
        addView(quickHeader);
        boolean stacked = getResources().getConfiguration().fontScale >= 1.3f ||
                getResources().getConfiguration().screenWidthDp < 350;
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(stacked ? VERTICAL : HORIZONTAL);
        addView(row);
        for (int i = 0; i < slots.length; i++) {
            final int slot = i, action = slots[i];
            LinearLayout tile = panel(!stacked, 16, .075f);
            if (quiet) {
                paintQuietTarget(tile, focusInk, 56);
                tile.setPadding(dp(6), dp(4), dp(6), dp(4));
            }
            ImageView icon = new ImageView(getContext());
            icon.setImageResource(icons[action]);
            icon.setColorFilter(quiet ? supporting : accent);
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
            dragHandle.setColorFilter(quiet ? supporting : Theme.multAlpha(accent, .72f));
            dragHandle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            if (quiet) summary.setTextColor(supporting);
            if (quiet && stacked) {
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
                tile.addView(icon,dp(23),dp(23));
                tile.addView(label,stacked ? new LayoutParams(0,LayoutParams.WRAP_CONTENT,1)
                        : new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
                tile.addView(summary);
                LayoutParams handleParams = new LayoutParams(dp(16), dp(16));
                if (stacked) handleParams.setMarginStart(dp(5));
                else handleParams.topMargin = dp(quiet ? 2 : 5);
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
                        target.setScaleX(.97f);
                        target.setScaleY(.97f);
                        return true;
                    case DragEvent.ACTION_DRAG_EXITED:
                    case DragEvent.ACTION_DRAG_ENDED:
                        target.setAlpha(1f);
                        target.setScaleX(1f);
                        target.setScaleY(1f);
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
                    : new LayoutParams(0,LayoutParams.MATCH_PARENT,1);
            if (i > 0) { if (stacked) lp.topMargin = dp(quiet ? 2 : 6); else lp.setMarginStart(dp(quiet ? 4 : 7)); }
            row.addView(tile,lp);
        }
        if (quiet) addQuietDivider();
        java.util.Set<String> favorites = prefs.getStringSet("favoriteSettings", java.util.Collections.emptySet());
        if (!favorites.isEmpty()) {
            TextView pinned = text(getString(R.string.YumiPinnedSettings), 14, true);
            pinned.setPadding(dp(6), dp(16), dp(6), dp(8));
            addView(pinned);
            for (YumiSettingsRegistry.Entry entry : YumiSettingsRegistry.entries()) {
                if (!favorites.contains(entry.key)) continue;
                LinearLayout item = panel(false, 14, .055f);
                TextView title = text(getString(entry.title), 14, true);
                title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                item.addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
                Boolean enabled = YumiSettingsRegistry.getBoolean(entry.key);
                String state = getString(Boolean.TRUE.equals(enabled) ? R.string.YumiOn : R.string.YumiOff);
                TextView stateView = text(state, 13, false);
                stateView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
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
                itemParams.topMargin = dp(5);
                addView(item, itemParams);
            }
        }

        // Keep the same controls and persistence while giving each home style
        // a different information hierarchy: MD3 puts shortcuts before playback,
        // Glass leads with playback, and Yumi leads with release status.
        if (composition != null && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.MD3_PIXEL) {
            removeView(nowPlayingPanel);
            addView(nowPlayingPanel, Math.min(3, getChildCount()));
        } else if (composition != null
                && composition.style == org.telegram.messenger.yumigram.style.InterfaceStyle.LIQUID_GLASS_IOS) {
            removeView(nowPlayingPanel);
            addView(nowPlayingPanel, 0);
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

    private void bindNowPlaying() {
        if (nowPlayingPanel == null || nowPlayingTitle == null || nowPlayingArtist == null
                || nowPlayingProgress == null || nowPlayingToggle == null || nowPlayingGlyph == null) return;
        MessageObject track = MediaController.getInstance().getPlayingMessageObject();
        if (track == null || track.currentAccount != owner.getCurrentAccount() || !track.isMusic()) {
            setNowPlayingCover(null);
            nowPlayingPanel.setVisibility(View.GONE);
            return;
        }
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
        owner.showDialog(new AlertDialog.Builder(getContext()).setTitle(getString(R.string.YumiQuickAccess))
                .setItems(titles, (d, slot) -> {
                    if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
                    choose(slot);
                }).create());
    }

    private void choose(int slot) {
        if (!owner.isSettingsAccountCurrent()) { owner.showSettingsAccountChanged(); return; }
        String[] choices = new String[labels.length - 1];
        for (int i = 0; i < choices.length; i++) choices[i] = getString(labels[i + 1]);
        owner.showDialog(new AlertDialog.Builder(getContext()).setTitle(getString(R.string.YumiQuickAccess))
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
