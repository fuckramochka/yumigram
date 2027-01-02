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

import org.telegram.ui.YumiDepthOrbitSession.Node;
import org.telegram.ui.YumiDepthOrbitSession.Scope;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/** Native hierarchical settings navigation. Each down action belongs to one
 * rendered layer; only real binary preferences display an on/off state. */
final class YumiDepthOrbitPanel extends LinearLayout {
    private final YumiSettingsActivity owner;
    private final YumiDepthOrbitSession session;
    private final BooleanSupplier current;
    private final Runnable settingsChanged;
    private final YumiorDepthOrbitView orbit;
    private final YumiorOrbitUpdateCheck updateCheck;
    private Scope renderedScope;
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
                orbit.setItemSubtitle(indexOf(Node.UPDATE), getString(R.string.YumiUpdateChecking));
                orbit.setUpdateChecking(true);
            }
            @Override public void onFinished(YumiUpdateManager.UpdateInfo info, boolean hasUpdate) {
                updatePresentationChecking = false;
                orbit.setItemSubtitle(indexOf(Node.UPDATE), hasUpdate ? info.tagName : getString(R.string.YumiUpdateLatest));
                orbit.finishUpdateCheck(hasUpdate);
                owner.showOrbitUpdateResult(hasUpdate ? YumiLocale.formatString("YumiUpdateAvailableDetails",
                        R.string.YumiUpdateAvailableDetails, info.tagName) : getString(R.string.YumiUpdateLatest), false);
            }
            @Override public void onFailure() {
                updatePresentationChecking = false;
                orbit.setItemSubtitle(indexOf(Node.UPDATE), getString(R.string.YumiUpdateCheckFailed));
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
                if (isCurrentScope() && index >= 0 && index < itemCount) actionDown(renderedScope.nodes().get(index));
            }
            @Override public void onDetails(int index) {
                if (isCurrentScope() && index >= 0 && index < itemCount) actionUp(renderedScope.nodes().get(index));
            }
        });
        addView(orbit, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        updatePalette(tokens);
        bindScope();
    }

    boolean closeScope(boolean invoked) {
        if (!isCurrentScope() || session.scope() == Scope.ROOT) return false;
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

    private int indexOf(Node node) {
        return renderedScope == null ? -1 : renderedScope.nodes().indexOf(node);
    }

    private boolean isCurrentUpdateScope() {
        return renderedScope == Scope.OTHER && isCurrentScope();
    }

    private void cancelUpdate() {
        boolean checking = updatePresentationChecking;
        updatePresentationChecking = false;
        updateCheck.cancel();
        orbit.setUpdateChecking(false);
        if (checking && renderedScope == Scope.OTHER) {
            orbit.setItemSubtitle(indexOf(Node.UPDATE), YumiUpdateManager.CURRENT_VERSION);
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

    private static int scopeTitle(Scope scope) {
        return switch (scope) {
            case ROOT -> R.string.YumiSettings;
            case FUNCTIONS -> R.string.YumiOrbitFunctions;
            case VISUAL -> R.string.YumiOrbitVisual;
            case OTHER -> R.string.YumiOrbitOther;
            case STYLES -> R.string.YumiStyleTitle;
            case DATA -> R.string.YumiOrbitData;
        };
    }

    private static String styleActionLabel(InterfaceStyle style, InterfaceStyle actual) {
        return getString(style == actual && style != InterfaceStyle.STANDARD_TELEGRAM
                ? R.string.Disable : R.string.YumiApplyInterfaceStyle);
    }

    private static YumiorDepthOrbitView.Item styleItem(InterfaceStyle style, InterfaceStyle actual) {
        boolean active = actual == style;
        return new YumiorDepthOrbitView.Item(title(style),
                active ? getString(R.string.YumiStyleActive) : "",
                icon(style), active, style != InterfaceStyle.STANDARD_TELEGRAM || !active, true,
                styleActionLabel(style, actual), getString(R.string.YumiStylePreview), true);
    }

    private static YumiorDepthOrbitView.Item itemFor(Node node, InterfaceStyle actual) {
        return switch (node) {
            case FUNCTIONS -> route(R.string.YumiOrbitFunctions, "", R.drawable.yumior_tide_plugins);
            case VISUAL -> route(R.string.YumiOrbitVisual, "", R.drawable.yumior_tide_interface);
            case OTHER -> route(R.string.YumiOrbitOther, "", R.drawable.yumior_tide_diagnostics);
            case PLUGINS -> route(R.string.YumiSectionPlugins, "", R.drawable.yumior_tide_plugins);
            case AI -> route(R.string.YumiMenuAI, "", R.drawable.yumior_tide_ai);
            case CHAT_BEHAVIOR -> route(R.string.YumiOrbitChatBehavior, "", R.drawable.settings_chat);
            case TIKTOK -> route(R.string.YumiSectionTikTok, "", R.drawable.filled_profile_video_24);
            case PRIVACY -> route(R.string.PrivacySettings, "", R.drawable.msg_secret);
            case NOTIFICATIONS -> route(R.string.NotificationsAndSounds, "", R.drawable.msg_notifications);
            case PROFILE -> binary(R.string.YumiProfileV2, R.drawable.msg_contact,
                    enabled("profile_v2"), true, "");
            case INTERFACES -> route(R.string.YumiStyleTitle, title(actual), R.drawable.yumior_tide_interface);
            case PLAYER -> route(R.string.YumiOrbitPlayer, "", R.drawable.yumior_tide_music);
            case THEME -> route(R.string.YumiTideAccentTheme, "", R.drawable.msg_palette);
            case REDUCED_MOTION -> {
                boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
                boolean reduced = custom && UiStyleManager.profile().reducedMotion;
                // Active state is already displayed once by the native orbit.
                yield binary(R.string.YumiReducedMotion, R.drawable.msg_speed, reduced,
                        custom, custom ? "" : title(actual));
            }
            case BADGES -> route(R.string.YumigramBadgeTitle, "", R.drawable.yumior_tide_badge);
            case UPDATE -> new YumiorDepthOrbitView.Item(getString(R.string.YumiMenuUpdate),
                    YumiUpdateManager.CURRENT_VERSION, R.drawable.yumior_tide_update, false,
                    true, true, getString(R.string.YumiUpdateCheckButton), getString(R.string.YumiOrbitOpen), true);
            case DIAGNOSTICS -> route(R.string.YumiDiagnosticsTitle, "", R.drawable.yumior_tide_diagnostics);
            case ABOUT -> route(R.string.YumiAboutApp, "", R.drawable.yumior_tide_about);
            case DEVELOPER -> route(R.string.YumiActionsTitle, "", R.drawable.msg_download_settings);
            case DATA -> route(R.string.YumiOrbitData, "", R.drawable.yumior_tide_backup);
            case HISTORY -> route(R.string.YumiSettingsHistory, "", R.drawable.yumior_tide_history);
            case STANDARD, PIXEL, GLASS, YUMI -> styleItem(node.style(), actual);
            case INTERFACE_SETTINGS -> route(R.string.YumiMenuInterface, "", R.drawable.outline_profile_settings);
            case BACKUP -> route(R.string.YumiStorageBackup, "", R.drawable.yumior_tide_backup);
            case RESET -> route(R.string.YumiResetAll, "", R.drawable.yumior_tide_reset);
        };
    }

    private void bindScope() {
        renderedScope = session.scope();
        InterfaceStyle actual = UiStyleManager.getCurrent();
        ArrayList<YumiorDepthOrbitView.Item> items = new ArrayList<>(renderedScope.nodes().size());
        for (Node node : renderedScope.nodes()) items.add(itemFor(node, actual));
        itemCount = items.size();
        // Keep user selection distinct from persisted setting state.
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
        orbit.setLayer(items, Math.max(0, Math.min(itemCount - 1, session.selectedIndex())), session.depth(),
                session.depth() == 0 ? null : () -> closeScope(true));
        Scope parent = renderedScope.parent();
        orbit.setLayerTitle(parent == null ? null : getString(scopeTitle(renderedScope)));
        orbit.setBackDescription(parent == null ? null : YumiLocale.formatString("YumiOrbitBack",
                R.string.YumiOrbitBack, getString(scopeTitle(parent))));
    }

    /** Re-read settings from their existing owners, never optimistically flip a state. */
    private void refreshStates() {
        InterfaceStyle actual = UiStyleManager.getCurrent();
        if (renderedScope == Scope.STYLES) {
            for (int i = 0; i < renderedScope.nodes().size(); i++) {
                InterfaceStyle style = renderedScope.nodes().get(i).style();
                if (style == null) continue; // Interface settings is a route, not a style.
                boolean active = actual == style;
                orbit.setItemActive(i, active);
                orbit.setItemCanToggle(i, style != InterfaceStyle.STANDARD_TELEGRAM || !active);
                orbit.setItemSubtitle(i, active ? getString(R.string.YumiStyleActive) : "");
                orbit.setItemLabels(i, styleActionLabel(style, actual), getString(R.string.YumiStylePreview));
            }
        } else if (renderedScope == Scope.VISUAL) {
            orbit.setItemActive(indexOf(Node.PROFILE), enabled("profile_v2"));
            orbit.setItemSubtitle(indexOf(Node.INTERFACES), title(actual));
            boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
            boolean reduced = custom && UiStyleManager.profile().reducedMotion;
            orbit.setItemCanToggle(indexOf(Node.REDUCED_MOTION), custom);
            orbit.setItemActive(indexOf(Node.REDUCED_MOTION), reduced);
            orbit.setItemSubtitle(indexOf(Node.REDUCED_MOTION), custom ? "" : title(actual));
        }
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
    }

    private void enterScope(Scope next) {
        if (!isCurrentScope()) return;
        if (session.openScope(next, UiStyleManager.getCurrent())) bindScope();
    }

    private void actionDown(Node node) {
        Scope child = node.childScope();
        if (child != null) {
            enterScope(child);
            return;
        }
        InterfaceStyle actual = UiStyleManager.getCurrent();
        switch (node) {
            case PLUGINS -> owner.openShortcut(5, this);
            case AI -> owner.openShortcut(1, this);
            case CHAT_BEHAVIOR -> owner.openOrbitChatBehavior();
            case TIKTOK -> owner.openOrbitTikTok();
            case PRIVACY -> owner.openOrbitPrivacy();
            case NOTIFICATIONS -> owner.openOrbitNotifications();
            case PROFILE -> toggleRegistry("profile_v2");
            case PLAYER -> owner.openShortcut(3, this);
            case THEME -> owner.openThemeSettings();
            case REDUCED_MOTION -> toggleMotion(actual);
            case BADGES -> owner.openShortcut(4, this);
            case UPDATE -> updateCheck.start();
            case DIAGNOSTICS -> owner.openOrbitDiagnostics();
            case ABOUT -> owner.openOrbitAbout();
            case DEVELOPER -> owner.openOrbitDeveloper();
            case HISTORY -> owner.openOrbitHistory();
            case STANDARD, PIXEL, GLASS, YUMI -> applyStyle(actual,
                    node.style() == actual ? InterfaceStyle.STANDARD_TELEGRAM : node.style());
            case INTERFACE_SETTINGS -> owner.openOrbitInterfaceSettings();
            case BACKUP -> owner.openOrbitBackup();
            case RESET -> owner.openOrbitReset();
            // Navigation was already handled by the typed child scope above.
            case FUNCTIONS, VISUAL, OTHER, INTERFACES, DATA -> { }
        }
    }

    private void actionUp(Node node) {
        if (node.style() != null) owner.openStylePreview(node.style());
        else if (node == Node.UPDATE) owner.openDashboardUpdate();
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
