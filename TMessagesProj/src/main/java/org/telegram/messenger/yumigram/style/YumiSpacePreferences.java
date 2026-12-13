package org.telegram.messenger.yumigram.style;

import android.content.SharedPreferences;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Owner-scoped keys for customizations attached to account-specific Telegram folders. */
final class YumiSpacePreferences {
    private static final String LABEL = "yumi_space_label_";
    private static final String ICON = "yumi_space_icon_";
    private static final String ORDER = "yumi_space_order_";

    private YumiSpacePreferences() {}

    static String filterKey(int account, String prefix, int filterId) {
        boolean validAccount = account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT;
        long owner = validAccount
                ? UserConfig.getInstance(account).getClientUserId() : 0;
        // Do not let pre-login or invalid account calls write into a shared
        // owner-zero namespace that could leak into another account slot.
        return owner != 0 ? prefix + "u" + owner + "_" + filterId
                : prefix + "slot" + account + "_" + filterId;
    }

    static String orderKey(int account) {
        boolean validAccount = account >= 0 && account < UserConfig.MAX_ACCOUNT_COUNT;
        long owner = validAccount
                ? UserConfig.getInstance(account).getClientUserId() : 0;
        return owner != 0 ? ORDER + "u" + owner : ORDER + "slot" + account;
    }

    /** Called during app startup while logged-in owners are known, before an account slot can be reused. */
    static synchronized void migrateLegacyAccount(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return;
        long owner = UserConfig.getInstance(account).getClientUserId();
        if (owner == 0) return;
        SharedPreferences prefs = MessagesController.getGlobalMainSettings();
        Map<String, ?> all = prefs.getAll();
        SharedPreferences.Editor editor = prefs.edit();
        boolean changed = false;
        String labelPrefix = LABEL + account + "_";
        String iconPrefix = ICON + account + "_";
        String orderKey = ORDER + account;
        for (Map.Entry<String, ?> entry : all.entrySet()) {
            String oldKey = entry.getKey();
            String newKey = null;
            if (oldKey.startsWith(labelPrefix)) newKey = LABEL + "u" + owner + "_" + oldKey.substring(labelPrefix.length());
            else if (oldKey.startsWith(iconPrefix)) newKey = ICON + "u" + owner + "_" + oldKey.substring(iconPrefix.length());
            else if (oldKey.equals(orderKey)) newKey = ORDER + "u" + owner;
            if (newKey == null || newKey.equals(oldKey)) continue;
            if (!prefs.contains(newKey)) put(editor, newKey, entry.getValue());
            editor.remove(oldKey);
            changed = true;
        }
        if (changed) editor.apply();
    }

    /** Legacy slot keys have no owner id, so an inactive slot cannot be migrated safely. */
    static synchronized void discardUnownedLegacyAccount(int account) {
        if (account < 0 || account >= UserConfig.MAX_ACCOUNT_COUNT) return;
        SharedPreferences prefs = MessagesController.getGlobalMainSettings();
        String labelPrefix = LABEL + account + "_";
        String iconPrefix = ICON + account + "_";
        String orderKey = ORDER + account;
        SharedPreferences.Editor editor = prefs.edit();
        boolean changed = false;
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(labelPrefix) || key.startsWith(iconPrefix) || key.equals(orderKey)) {
                editor.remove(key);
                changed = true;
            }
        }
        if (changed) editor.apply();
    }

    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor editor, String key, Object value) {
        if (value instanceof String) editor.putString(key, (String) value);
        else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) editor.putInt(key, (Integer) value);
        else if (value instanceof Long) editor.putLong(key, (Long) value);
        else if (value instanceof Float) editor.putFloat(key, (Float) value);
        else if (value instanceof Set) editor.putStringSet(key, new HashSet<>((Set<String>) value));
    }
}
