package org.telegram.messenger.yumigram.util;

import androidx.annotation.StringRes;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.LocaleController;

/** Uses the same selected app language and fallback as the rest of the interface. */
public class YumiLocale {
    public static String getString(@StringRes int resId) {
        if (resId == 0 || ApplicationLoader.applicationContext == null) {
            return "";
        }
        return LocaleController.getString(resId);
    }

    public static String formatString(String key, int resId, Object... args) {
        return LocaleController.formatString(key, resId, args);
    }
}
