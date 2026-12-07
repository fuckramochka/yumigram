package org.telegram.messenger.yumigram.style;

import org.telegram.messenger.MessagesController;

/** Account-scoped Yumi display names for existing Telegram dialog filters. */
public final class YumiSpaceLabels {

    private static final String PREFIX = "yumi_space_label_";
    private static final String VISIBILITY_SUFFIX = "_visible";

    private YumiSpaceLabels() {}

    public static String get(int account, int filterId, String fallback) {
        if (account < 0 || filterId <= 0) {
            return fallback;
        }
        String value = MessagesController.getGlobalMainSettings()
                .getString(key(account, filterId), "");
        return value.isEmpty() ? fallback : value;
    }

    public static boolean hasOverride(int account, int filterId) {
        if (account < 0 || filterId <= 0) {
            return false;
        }
        return !MessagesController.getGlobalMainSettings()
                .getString(key(account, filterId), "").isEmpty();
    }

    /** Telegram folders remain visible by default in Yumi. */
    public static boolean isVisible(int account, int filterId) {
        if (account < 0 || filterId <= 0) {
            return true;
        }
        return MessagesController.getGlobalMainSettings()
                .getBoolean(key(account, filterId) + VISIBILITY_SUFFIX, true);
    }

    public static void setVisible(int account, int filterId, boolean visible) {
        if (account < 0 || filterId <= 0) {
            return;
        }
        android.content.SharedPreferences.Editor editor = MessagesController.getGlobalMainSettings().edit();
        if (visible) {
            editor.remove(key(account, filterId) + VISIBILITY_SUFFIX);
        } else {
            editor.putBoolean(key(account, filterId) + VISIBILITY_SUFFIX, false);
        }
        editor.apply();
    }

    /** Empty input removes the alias and restores the Telegram folder's current name. */
    public static void set(int account, int filterId, String name) {
        if (account < 0 || filterId <= 0) {
            return;
        }
        String normalized = name == null ? "" : name.trim().replace('\n', ' ');
        if (normalized.length() > 40) {
            normalized = normalized.substring(0, 40).trim();
        }
        if (normalized.isEmpty()) {
            MessagesController.getGlobalMainSettings().edit()
                    .remove(key(account, filterId)).apply();
        } else {
            MessagesController.getGlobalMainSettings().edit()
                    .putString(key(account, filterId), normalized).apply();
        }
    }

    private static String key(int account, int filterId) {
        return PREFIX + account + "_" + filterId;
    }
}
