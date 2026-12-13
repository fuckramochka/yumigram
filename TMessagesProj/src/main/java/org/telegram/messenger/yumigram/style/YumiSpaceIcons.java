package org.telegram.messenger.yumigram.style;

import org.telegram.messenger.MessagesController;

/** Owner-scoped emoji marks for Yumi spaces; empty means use the folder without a mark. */
public final class YumiSpaceIcons {

    private static final String PREFIX = "yumi_space_icon_";
    private static final String[] ICONS = {"", "📨", "👥", "💼", "📚", "🎮", "📰", "💡", "🌿"};

    private YumiSpaceIcons() {}

    public static String[] choices() {
        return ICONS.clone();
    }

    public static String get(int account, int filterId) {
        if (account < 0 || filterId <= 0) {
            return "";
        }
        return MessagesController.getGlobalMainSettings().getString(key(account, filterId), "");
    }

    public static void set(int account, int filterId, String icon) {
        if (account < 0 || filterId <= 0) {
            return;
        }
        boolean allowed = false;
        for (String choice : ICONS) {
            if (choice.equals(icon)) {
                allowed = true;
                break;
            }
        }
        if (!allowed || icon.isEmpty()) {
            MessagesController.getGlobalMainSettings().edit().remove(key(account, filterId)).apply();
        } else {
            MessagesController.getGlobalMainSettings().edit().putString(key(account, filterId), icon).apply();
        }
    }

    private static String key(int account, int filterId) {
        return YumiSpacePreferences.filterKey(account, PREFIX, filterId);
    }
}
