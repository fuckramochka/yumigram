package org.telegram.ui;

import android.content.Context;
import android.widget.LinearLayout;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.style.UiVariantProfile;
import org.telegram.messenger.yumigram.update.YumiUpdateManager;
import org.telegram.messenger.yumigram.util.YumiLocale;
import org.telegram.ui.Components.yumior.YumiorDepthOrbitView;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/** Native hierarchical settings navigation. Each down action belongs to one
 * rendered layer; only real binary preferences display an on/off state. */
final class YumiDepthOrbitPanel extends LinearLayout {
    private static final int PROFILE = 0, STYLE = 1, MUSIC = 2, THEME = 3, MOTION = 4, BADGES = 5;
    private static final int UPDATE = 0;
    private final YumiSettingsActivity owner;
    private final YumiDepthOrbitSession session;
    private final BooleanSupplier current;
    private final Runnable settingsChanged;
    private final YumiorDepthOrbitView orbit;
    private final YumiorOrbitUpdateCheck updateCheck;
    private YumiDepthOrbitSession.Scope renderedScope;
    private int itemCount;
    private boolean hostActive = true, updatePresentationChecking;

    YumiDepthOrbitPanel(Context context, YumiSettingsActivity owner,
                        YumiDepthOrbitSession session, BooleanSupplier current,
                        Runnable settingsChanged, YumiorTokens tokens) {
        super(context);
        this.owner = owner;
        this.session = session;
        this.current = current;
        this.settingsChanged = settingsChanged;
        setOrientation(VERTICAL);
        orbit = new YumiorDepthOrbitView(context);
        updateCheck = new YumiorOrbitUpdateCheck(this::isCurrentUpdateScope, new YumiorOrbitUpdateCheck.Listener() {
            @Override public void onChecking() {
                updatePresentationChecking = true;
                orbit.setItemCanToggle(UPDATE, false);
                orbit.setItemSubtitle(UPDATE, getString(R.string.YumiUpdateChecking));
                orbit.setUpdateChecking(true);
            }
            @Override public void onFinished(YumiUpdateManager.UpdateInfo info, boolean hasUpdate) {
                updatePresentationChecking = false;
                orbit.setItemCanToggle(UPDATE, true);
                orbit.setItemSubtitle(UPDATE, hasUpdate ? info.tagName : getString(R.string.YumiUpdateLatest));
                orbit.finishUpdateCheck(hasUpdate);
                owner.showOrbitUpdateResult(hasUpdate ? YumiLocale.formatString("YumiUpdateAvailableDetails",
                        R.string.YumiUpdateAvailableDetails, info.tagName) : getString(R.string.YumiUpdateLatest), false);
            }
            @Override public void onFailure() {
                updatePresentationChecking = false;
                orbit.setItemCanToggle(UPDATE, true);
                orbit.setItemSubtitle(UPDATE, getString(R.string.YumiUpdateCheckFailed));
                // Failure is not a successful check that found no update.
                orbit.setUpdateChecking(false);
                owner.showOrbitUpdateResult(getString(R.string.YumiUpdateCheckFailed), true);
            }
        });
        orbit.setListener(new YumiorDepthOrbitView.Listener() {
            @Override public void onSelected(int index) {
                if (isCurrentScope()) session.select(index, itemCount);
            }
            @Override public void onToggle(int index) {
                if (isCurrentScope() && index >= 0 && index < itemCount) actionDown(index);
            }
            @Override public void onDetails(int index) {
                if (isCurrentScope() && index >= 0 && index < itemCount) actionUp(index);
            }
        });
        addView(orbit, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        updatePalette(tokens);
        bindScope();
    }

    boolean closeScope(boolean invoked) {
        if (!isCurrentScope() || session.scope() == YumiDepthOrbitSession.Scope.ROOT) return false;
        if (invoked) {
            cancelUpdate();
            if (session.closeScope()) bindScope();
        }
        return true;
    }

    private boolean isCurrentScope() {
        return hostActive && current.getAsBoolean() && renderedScope == session.scope()
                && isAttachedToWindow() && isShown();
    }

    private boolean isCurrentUpdateScope() {
        return renderedScope == YumiDepthOrbitSession.Scope.OTHER && isCurrentScope();
    }

    private void cancelUpdate() {
        boolean checking = updatePresentationChecking;
        updatePresentationChecking = false;
        updateCheck.cancel();
        orbit.setUpdateChecking(false);
        if (checking && renderedScope == YumiDepthOrbitSession.Scope.OTHER) {
            orbit.setItemCanToggle(UPDATE, true);
            orbit.setItemSubtitle(UPDATE, YumiUpdateManager.CURRENT_VERSION);
        }
    }

    void updatePalette(YumiorTokens tokens) { orbit.setPalette(tokens); }

    void setHostActive(boolean active) {
        hostActive = active;
        if (!active) cancelUpdate();
        else if (updatePresentationChecking && !updateCheck.isChecking()) cancelUpdate();
        orbit.setHostActive(active);
    }

    @Override protected void onDetachedFromWindow() {
        cancelUpdate();
        super.onDetachedFromWindow();
    }

    private static String state(boolean value) { return getString(value ? R.string.YumiOn : R.string.YumiOff); }

    private static boolean enabled(String key) { return Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(key)); }

    private static String title(InterfaceStyle style) {
        return getString(switch (style) {
            case STANDARD_TELEGRAM -> R.string.YumiStyleStandard;
            case MD3_PIXEL -> R.string.YumiStyleMd3Pixel;
            case LIQUID_GLASS_IOS -> R.string.YumiStyleLiquidGlass;
            case YUMI -> R.string.YumiStyleYumi;
        });
    }

    private static int icon(InterfaceStyle style) {
        return switch (style) {
            case STANDARD_TELEGRAM -> R.drawable.telegram_logo;
            case MD3_PIXEL -> R.drawable.yumior_tide_interface;
            case LIQUID_GLASS_IOS -> R.drawable.msg_theme;
            case YUMI -> R.drawable.yumior_tide_mark;
        };
    }

    private static YumiorDepthOrbitView.Item route(int title, String summary, int icon) {
        return new YumiorDepthOrbitView.Item(getString(title), summary, icon,
                false, true, false, getString(R.string.YumiOrbitOpen), null, true);
    }

    private static YumiorDepthOrbitView.Item binary(int title, int icon, boolean value, boolean available, String summary) {
        return new YumiorDepthOrbitView.Item(getString(title), summary, icon,
                value, available, false, null, null);
    }

    private static int scopeTitle(YumiDepthOrbitSession.Scope scope) {
        return switch (scope) {
            case ROOT -> R.string.YumiSettings;
            case FUNCTIONS -> R.string.YumiOrbitFunctions;
            case VISUAL -> R.string.YumiOrbitVisual;
            case OTHER -> R.string.YumiOrbitOther;
            case STYLES -> R.string.YumiStyleTitle;
        };
    }

    private void bindScope() {
        renderedScope = session.scope();
        InterfaceStyle actual = UiStyleManager.getCurrent();
        ArrayList<YumiorDepthOrbitView.Item> items = new ArrayList<>();
        switch (renderedScope) {
            case ROOT -> {
                items.add(route(R.string.YumiOrbitFunctions, "", R.drawable.yumior_tide_plugins));
                items.add(route(R.string.YumiOrbitVisual, "", R.drawable.yumior_tide_interface));
                items.add(route(R.string.YumiOrbitOther, "", R.drawable.yumior_tide_diagnostics));
            }
            case FUNCTIONS -> {
                items.add(route(R.string.YumiSectionPlugins, "", R.drawable.yumior_tide_plugins));
                items.add(route(R.string.YumiMenuAI, "", R.drawable.yumior_tide_ai));
                items.add(route(R.string.PrivacySettings, "", R.drawable.msg_secret));
                items.add(route(R.string.NotificationsAndSounds, "", R.drawable.msg_notifications));
                items.add(route(R.string.YumiMusicFavorites, "", R.drawable.yumior_tide_favorite));
            }
            case VISUAL -> {
                boolean profile = enabled("profile_v2");
                items.add(binary(R.string.YumiProfileV2, R.drawable.msg_contact, profile, true, state(profile)));
                items.add(route(R.string.YumiStyleTitle, title(actual), R.drawable.yumior_tide_interface));
                items.add(route(R.string.YumiOrbitPlayer, "", R.drawable.yumior_tide_music));
                items.add(route(R.string.YumiTideAccentTheme, "", R.drawable.msg_palette));
                boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
                boolean reduced = custom && UiStyleManager.profile().reducedMotion;
                items.add(binary(R.string.YumiReducedMotion, R.drawable.msg_speed, reduced,
                        custom, custom ? state(reduced) : title(actual)));
                items.add(route(R.string.YumigramBadgeTitle, "", R.drawable.yumior_tide_badge));
            }
            case OTHER -> {
                items.add(new YumiorDepthOrbitView.Item(getString(R.string.YumiMenuUpdate),
                        YumiUpdateManager.CURRENT_VERSION, R.drawable.yumior_tide_update, false,
                        true, true, getString(R.string.YumiUpdateCheckButton), getString(R.string.YumiOrbitOpen), true));
                items.add(route(R.string.YumiDiagnosticsTitle, "", R.drawable.yumior_tide_diagnostics));
                items.add(route(R.string.YumiAboutApp, "", R.drawable.yumior_tide_about));
                items.add(route(R.string.YumiActionsTitle, "", R.drawable.msg_download_settings));
                items.add(route(R.string.YumiStorageBackup, "", R.drawable.yumior_tide_backup));
                items.add(route(R.string.YumiSettingsHistory, "", R.drawable.yumior_tide_history));
            }
            case STYLES -> {
                for (InterfaceStyle style : YumiDepthOrbitSession.STYLES) {
                    boolean active = actual == style;
                    items.add(new YumiorDepthOrbitView.Item(title(style),
                            active ? getString(R.string.YumiStyleActive) : getString(R.string.YumiStylePreview),
                            icon(style), active, style != InterfaceStyle.STANDARD_TELEGRAM || !active, true,
                            style == InterfaceStyle.STANDARD_TELEGRAM ? getString(R.string.YumiApplyInterfaceStyle) : null,
                            getString(R.string.YumiStylePreview)));
                }
            }
        }
        itemCount = items.size();
        // Keep user selection distinct from persisted setting state.
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
        orbit.setLayer(items, Math.max(0, Math.min(itemCount - 1, session.selectedIndex())), session.depth(),
                session.depth() == 0 ? null : () -> closeScope(true));
        YumiDepthOrbitSession.Scope parent = renderedScope.parent();
        orbit.setBackDescription(parent == null ? null : YumiLocale.formatString("YumiOrbitBack",
                R.string.YumiOrbitBack, getString(scopeTitle(parent))));
    }

    /** Re-read settings from their existing owners, never optimistically flip a state. */
    private void refreshStates() {
        InterfaceStyle actual = UiStyleManager.getCurrent();
        if (renderedScope == YumiDepthOrbitSession.Scope.STYLES) {
            for (int i = 0; i < YumiDepthOrbitSession.STYLES.length; i++) {
                boolean active = actual == YumiDepthOrbitSession.STYLES[i];
                orbit.setItemActive(i, active);
                orbit.setItemCanToggle(i, YumiDepthOrbitSession.STYLES[i] != InterfaceStyle.STANDARD_TELEGRAM || !active);
                orbit.setItemSubtitle(i, active ? getString(R.string.YumiStyleActive) : getString(R.string.YumiStylePreview));
            }
        } else if (renderedScope == YumiDepthOrbitSession.Scope.VISUAL) {
            boolean active = enabled("profile_v2");
            orbit.setItemActive(PROFILE, active);
            orbit.setItemSubtitle(PROFILE, state(active));
            orbit.setItemSubtitle(STYLE, title(actual));
            boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
            boolean reduced = custom && UiStyleManager.profile().reducedMotion;
            orbit.setItemCanToggle(MOTION, custom);
            orbit.setItemActive(MOTION, reduced);
            orbit.setItemSubtitle(MOTION, custom ? state(reduced) : title(actual));
        }
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
    }

    private void enterScope(YumiDepthOrbitSession.Scope next) {
        if (!isCurrentScope()) return;
        if (session.openScope(next, UiStyleManager.getCurrent())) bindScope();
    }

    private void actionDown(int index) {
        InterfaceStyle actual = UiStyleManager.getCurrent();
        switch (renderedScope) {
            case ROOT -> {
                switch (index) {
                    case 0 -> enterScope(YumiDepthOrbitSession.Scope.FUNCTIONS);
                    case 1 -> enterScope(YumiDepthOrbitSession.Scope.VISUAL);
                    case 2 -> enterScope(YumiDepthOrbitSession.Scope.OTHER);
                }
            }
            case FUNCTIONS -> {
                switch (index) {
                    case 0 -> owner.openShortcut(5, this);
                    case 1 -> owner.openShortcut(1, this);
                    case 2 -> owner.openOrbitPrivacy();
                    case 3 -> owner.openOrbitNotifications();
                    case 4 -> owner.openOrbitFavorites();
                }
            }
            case VISUAL -> {
                switch (index) {
                    case PROFILE -> toggleRegistry("profile_v2");
                    case STYLE -> enterScope(YumiDepthOrbitSession.Scope.STYLES);
                    case MUSIC -> owner.openShortcut(3, this);
                    case THEME -> owner.openThemeSettings();
                    case MOTION -> toggleMotion(actual);
                    case BADGES -> owner.openShortcut(4, this);
                }
            }
            case OTHER -> {
                switch (index) {
                    case UPDATE -> updateCheck.start();
                    case 1 -> owner.openOrbitDiagnostics();
                    case 2 -> owner.openOrbitAbout();
                    case 3 -> owner.openOrbitDeveloper();
                    case 4 -> owner.openOrbitBackup();
                    case 5 -> owner.openOrbitHistory();
                }
            }
            case STYLES -> applyStyle(actual, session.nestedToggleTarget(index, actual));
        }
    }

    private void actionUp(int index) {
        if (renderedScope == YumiDepthOrbitSession.Scope.STYLES)
            owner.openStylePreview(YumiDepthOrbitSession.STYLES[index]);
        else if (renderedScope == YumiDepthOrbitSession.Scope.OTHER && index == UPDATE)
            owner.openDashboardUpdate();
        // No upward action for groups, Profile V2 or direct route bubbles.
    }

    private void toggleMotion(InterfaceStyle actual) {
        if (actual == InterfaceStyle.STANDARD_TELEGRAM || !isCurrentScope()) return;
        UiVariantProfile before = UiStyleManager.profile();
        UiVariantProfile after = before.withReducedMotion(!before.reducedMotion);
        YumiSettingsRegistry.recordNamedChange(R.string.YumiReducedMotion,
                state(before.reducedMotion), state(after.reducedMotion));
        YumiConfig.setUiVariantProfile(after);
        UiStyleManager.applyProfileChanges();
        refreshStates();
        settingsChanged.run();
    }

    private void applyStyle(InterfaceStyle actual, InterfaceStyle target) {
        if (target == null || target == actual || !isCurrentScope()) return;
        YumiSettingsRegistry.recordNamedChange(R.string.YumiStyleTitle, title(actual), title(target));
        UiStyleManager.setStyle(target);
        refreshStates();
        settingsChanged.run();
    }

    private void toggleRegistry(String key) {
        Boolean before = YumiSettingsRegistry.getBoolean(key);
        if (before == null || !isCurrentScope()) return;
        if (YumiSettingsRegistry.setBoolean(key, !before)) {
            refreshStates();
            settingsChanged.run();
        }
    }
}
