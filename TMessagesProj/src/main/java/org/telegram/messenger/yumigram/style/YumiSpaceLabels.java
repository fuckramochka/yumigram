package org.telegram.messenger.yumigram.style;

import org.telegram.messenger.MessagesController;

/** Owner-scoped Yumi display names for existing Telegram dialog filters. */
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
        String normalized = sanitize(name);
        if (normalized.isEmpty()) {
            MessagesController.getGlobalMainSettings().edit()
                    .remove(key(account, filterId)).apply();
        } else {
            MessagesController.getGlobalMainSettings().edit()
                    .putString(key(account, filterId), normalized).apply();
        }
    }

    /** Drops controls and bidi overrides before text is placed in navigation labels. */
    public static String sanitize(String name) {
        String input = name == null ? "" : name.replace('\n', ' ').replace('\r', ' ').trim();
        StringBuilder clean = new StringBuilder(input.length());
        for (int i = 0; i < input.length();) {
            int codePoint = input.codePointAt(i);
            i += Character.charCount(codePoint);
            if (Character.isISOControl(codePoint) || codePoint >= 0x202A && codePoint <= 0x202E
                    || codePoint >= 0x2066 && codePoint <= 0x206F || codePoint == 0x061C
                    || codePoint == 0x200E || codePoint == 0x200F)
                continue;
            clean.appendCodePoint(codePoint);
        }
        String normalized = clean.toString().trim();
        if (normalized.length() > 40) {
            int end = 40;
            if (Character.isHighSurrogate(normalized.charAt(end - 1))
                    && Character.isLowSurrogate(normalized.charAt(end))) end--;
            normalized = normalized.substring(0, end).trim();
        }
        return normalized;
    }

    private static String key(int account, int filterId) {
        return YumiSpacePreferences.filterKey(account, PREFIX, filterId);
    }
}
