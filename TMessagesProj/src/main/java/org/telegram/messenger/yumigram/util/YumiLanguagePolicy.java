package org.telegram.messenger.yumigram.util;

import java.util.HashMap;

/** Policy for immediate bundled labels and optional official Telegram core strings. */
public final class YumiLanguagePolicy {
    /** Official cloud translations are enabled; independent of credential-bearing build configuration. */
    public static volatile boolean USE_OFFICIAL_CLOUD_STRINGS = true;

    private YumiLanguagePolicy() { }

    public static boolean isBundledCode(String code) {
        return "en".equals(code) || "uk".equals(code) || "ru".equals(code) || "de".equals(code);
    }

    public static boolean useBundledOnly(boolean cloudEnabled, boolean bundledAvailable) {
        return bundledAvailable && !cloudEnabled;
    }

    public static boolean shouldFinishSelection(boolean bundledAvailable, boolean loadingRemote) {
        return bundledAvailable || !loadingRemote;
    }

    public static boolean shouldRefreshCatalogSelection(boolean cloudEnabled, boolean wasRemote,
                                                        boolean nowRemote, boolean bundledAvailable) {
        return cloudEnabled && !wasRemote && nowRemote && bundledAvailable;
    }

    private static boolean isOwnedKey(String key) {
        return key != null && (key.startsWith("Yumi") || key.startsWith("YuMi")
                || "AppName".equals(key) || "AppNameBeta".equals(key));
    }

    /** Strip only app-owned names from an official cloud overlay, before hashing.
     * Keep the full original map for cache persistence and version/coverage checks.
     * Custom imported and unofficial packs retain their existing override semantics.
     */
    public static HashMap<String, String> officialOverlay(HashMap<String, String> values, boolean officialRemote) {
        if (!officialRemote) {
            return values;
        }
        HashMap<String, String> filtered = null;
        for (String key : values.keySet()) {
            if (isOwnedKey(key)) {
                if (filtered == null) {
                    filtered = new HashMap<>(values);
                }
                filtered.remove(key);
            }
        }
        return filtered == null ? values : filtered;
    }
}
