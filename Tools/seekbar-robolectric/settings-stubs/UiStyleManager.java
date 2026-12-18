package org.telegram.messenger.yumigram.style;

import android.util.TypedValue;

/** A large custom style profile for the isolated Android view fixture. */
public class UiStyleManager {
    public static int textSizeUnit() { return TypedValue.COMPLEX_UNIT_SP; }
    public static float scaledTextSize(float size) { return size * 1.2f; }
}
