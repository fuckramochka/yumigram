package org.telegram.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.R;
import org.telegram.messenger.yumigram.YumiConfig;
import org.telegram.messenger.yumigram.settings.YumiSettingsRegistry;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.messenger.yumigram.style.UiVariantProfile;
import org.telegram.ui.Components.yumior.YumiorDepthOrbitView;
import org.telegram.ui.Components.yumior.YumiorStyle;
import org.telegram.ui.Components.yumior.YumiorTokens;

import java.util.ArrayList;
import java.util.function.BooleanSupplier;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.yumigram.util.YumiLocale.getString;

/**
 * A native shortcut to actual settings. Route-only bubbles intentionally
 * have no binary switch: Telegram privacy, notifications and theme each
 * have multiple independent settings rather than a synthetic "on" state.
 */
final class YumiDepthOrbitPanel extends LinearLayout {
    private static final int STYLE = 0, MUSIC = 1, PROFILE = 2,
            PRIVACY = 3, NOTIFICATIONS = 4, MOTION = 5, THEME = 6, ROOT_COUNT = 7;
    private final YumiSettingsActivity owner;
    private final YumiDepthOrbitSession session;
    private final BooleanSupplier current;
    private final Runnable settingsChanged;
    private final YumiorDepthOrbitView orbit;
    private final TextView back;
    private boolean nested;

    YumiDepthOrbitPanel(Context context, YumiSettingsActivity owner,
                        YumiDepthOrbitSession session, BooleanSupplier current,
                        Runnable settingsChanged, YumiorTokens tokens) {
        super(context);
        this.owner = owner;
        this.session = session;
        this.current = current;
        this.settingsChanged = settingsChanged;
        setOrientation(VERTICAL);
        back = new TextView(context);
        back.setText(getString(R.string.YumiSettings));
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(dp(16), 0, dp(16), 0);
        back.setMinHeight(dp(48));
        back.setFocusable(true);
        back.setClickable(true);
        back.setContentDescription(getString(R.string.YumiSettings));
        back.setOnClickListener(v -> {
            closeScope(true);
        });
        addView(back, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        orbit = new YumiorDepthOrbitView(context);
        orbit.setListener(new YumiorDepthOrbitView.Listener() {
            @Override public void onSelected(int index) {
                if (isCurrentScope()) session.select(index, ROOT_COUNT);
            }

            @Override public void onToggle(int index) {
                if (isCurrentScope()) toggle(index);
            }

            @Override public void onDetails(int index) {
                if (isCurrentScope()) details(index);
            }
        });
        addView(orbit, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        updatePalette(tokens);
        bindScope();
    }

    boolean closeScope(boolean invoked) {
        if (!isCurrentScope() || !nested) return false;
        if (invoked) {
            session.closeStyles();
            bindScope();
        }
        return true;
    }

    private boolean isCurrentScope() {
        return current.getAsBoolean() && nested == session.stylesOpen()
                && isAttachedToWindow() && isShown();
    }

    void updatePalette(YumiorTokens tokens) {
        YumiorStyle.text(back, UiStyleManager.scaledTextSize(14), tokens.accent, true);
        back.setForeground(YumiorStyle.outlineFeedback(tokens.surface, tokens.accent, 12));
        orbit.setPalette(tokens);
    }

    void setHostActive(boolean active) {
        orbit.setHostActive(active);
    }

    private static String state(boolean value) {
        return getString(value ? R.string.YumiOn : R.string.YumiOff);
    }

    private static boolean enabled(String key) {
        return Boolean.TRUE.equals(YumiSettingsRegistry.getBoolean(key));
    }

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

    private static YumiorDepthOrbitView.Item item(int title, String summary, int icon,
                                                   boolean active, boolean toggle, CharSequence details) {
        return new YumiorDepthOrbitView.Item(getString(title), summary, icon,
                active, toggle, true, null, details);
    }

    private void bindScope() {
        nested = session.stylesOpen();
        InterfaceStyle actual = UiStyleManager.getCurrent();
        session.observe(actual);
        ArrayList<YumiorDepthOrbitView.Item> items = new ArrayList<>();
        if (nested) {
            for (InterfaceStyle style : YumiDepthOrbitSession.STYLES) {
                boolean active = actual == style;
                items.add(new YumiorDepthOrbitView.Item(title(style),
                        active ? getString(R.string.YumiStyleActive) : getString(R.string.YumiStylePreview),
                        icon(style), active, style != InterfaceStyle.STANDARD_TELEGRAM || !active, true,
                        style == InterfaceStyle.STANDARD_TELEGRAM ? getString(R.string.YumiApplyInterfaceStyle) : null,
                        getString(R.string.YumiStylePreview)));
            }
        } else {
            items.add(item(R.string.YumiStyleTitle, title(actual),
                    R.drawable.yumior_tide_interface, actual != InterfaceStyle.STANDARD_TELEGRAM,
                    true, getString(R.string.YumiStyleShort)));
            boolean music = enabled("spotify_player");
            items.add(item(R.string.YumiSpotifyPlayer, state(music), R.drawable.yumior_tide_music,
                    music, true, getString(R.string.YumiMusicShort)));
            boolean profile = enabled("profile_v2");
            items.add(item(R.string.YumiProfileV2, state(profile), R.drawable.msg_contact,
                    profile, true, getString(R.string.YumiMenuInterface)));
            items.add(item(R.string.PrivacySettings, "", R.drawable.msg_secret,
                    false, false, getString(R.string.PrivacySettings)));
            items.add(item(R.string.NotificationsAndSounds, "",
                    R.drawable.msg_notifications, false, false, getString(R.string.NotificationsAndSounds)));
            boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
            boolean reduced = custom && UiStyleManager.profile().reducedMotion;
            items.add(item(R.string.YumiReducedMotion, custom ? state(reduced) : title(actual),
                    R.drawable.msg_speed, reduced, custom, getString(R.string.YumiMenuInterface)));
            items.add(item(R.string.YumiTideAccentTheme, "", R.drawable.msg_palette,
                    false, false, getString(R.string.YumiTideAccentTheme)));
        }
        back.setVisibility(nested ? View.VISIBLE : View.GONE);
        orbit.setItems(items, Math.max(0, Math.min(items.size() - 1, session.selectedIndex())));
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
    }

    /** Re-read saved values rather than guessing the result of a setter. */
    private void refreshStates() {
        InterfaceStyle actual = UiStyleManager.getCurrent();
        session.observe(actual);
        if (nested) {
            for (int i = 0; i < YumiDepthOrbitSession.STYLES.length; i++) {
                boolean active = actual == YumiDepthOrbitSession.STYLES[i];
                orbit.setItemActive(i, active);
                orbit.setItemCanToggle(i, YumiDepthOrbitSession.STYLES[i] != InterfaceStyle.STANDARD_TELEGRAM || !active);
                orbit.setItemSubtitle(i, active ? getString(R.string.YumiStyleActive) :
                        getString(R.string.YumiStylePreview));
            }
        } else {
            orbit.setItemActive(STYLE, actual != InterfaceStyle.STANDARD_TELEGRAM);
            orbit.setItemSubtitle(STYLE, title(actual));
            for (int i : new int[] { MUSIC, PROFILE }) {
                boolean active = enabled(i == MUSIC ? "spotify_player" : "profile_v2");
                orbit.setItemActive(i, active);
                orbit.setItemSubtitle(i, state(active));
            }
            boolean custom = actual != InterfaceStyle.STANDARD_TELEGRAM;
            boolean reduced = custom && UiStyleManager.profile().reducedMotion;
            orbit.setItemCanToggle(MOTION, custom);
            orbit.setItemActive(MOTION, reduced);
            orbit.setItemSubtitle(MOTION, custom ? state(reduced) : title(actual));
        }
        orbit.setReducedMotion(!YumiorStyle.motionAllowed());
    }

    private void toggle(int index) {
        InterfaceStyle actual = UiStyleManager.getCurrent();
        if (nested) {
            applyStyle(actual, session.nestedToggleTarget(index, actual));
            return;
        }
        switch (index) {
            case STYLE:
                applyStyle(actual, session.rootToggleTarget(actual));
                return;
            case MUSIC:
                toggleRegistry("spotify_player");
                return;
            case PROFILE:
                toggleRegistry("profile_v2");
                return;
            case MOTION:
                if (actual != InterfaceStyle.STANDARD_TELEGRAM) {
                    UiVariantProfile before = UiStyleManager.profile();
                    UiVariantProfile after = before.withReducedMotion(!before.reducedMotion);
                    YumiSettingsRegistry.recordNamedChange(R.string.YumiReducedMotion,
                            state(before.reducedMotion), state(after.reducedMotion));
                    YumiConfig.setUiVariantProfile(after);
                    UiStyleManager.applyProfileChanges();
                    refreshStates();
                    settingsChanged.run();
                }
                return;
            default:
                // Route-only privacy/notifications/theme deliberately have no toggle.
        }
    }

    private void applyStyle(InterfaceStyle actual, InterfaceStyle target) {
        if (target == null || target == actual || !isCurrentScope()) return;
        // Same persisted style manager/history path as the dedicated style studio.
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

    private void details(int index) {
        if (nested) {
            if (index >= 0 && index < YumiDepthOrbitSession.STYLES.length)
                owner.openStylePreview(YumiDepthOrbitSession.STYLES[index]);
            return;
        }
        switch (index) {
            case STYLE:
                session.openStyles(UiStyleManager.getCurrent());
                bindScope();
                break;
            case MUSIC:
                owner.openSetting("player", R.string.YumiSpotifyPlayer, "spotify_player");
                break;
            case PROFILE:
                owner.openSetting("interface", R.string.YumiProfileV2, "profile_v2");
                break;
            case PRIVACY:
                owner.openOrbitPrivacy();
                break;
            case NOTIFICATIONS:
                owner.openOrbitNotifications();
                break;
            case MOTION:
                owner.openSetting("interface", R.string.YumiReducedMotion);
                break;
            case THEME:
                owner.openThemeSettings();
                break;
        }
    }
}
