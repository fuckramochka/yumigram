package org.telegram.messenger.yumigram.style;

import android.util.SparseIntArray;

import androidx.core.graphics.ColorUtils;

import org.telegram.ui.ActionBar.Theme;

/**
 * Translucent surface colors for the Liquid Glass style. Telegram's GlassEngine / blur3
 * infrastructure supplies the actual refraction behind these surfaces; this overlay only
 * makes the themed surfaces translucent enough for it to be visible.
 */
public final class GlassPalette {

    private GlassPalette() {}

    public static SparseIntArray build(SparseIntArray baseColors, int surfaceAlpha) {
        SparseIntArray colors = new SparseIntArray(28);
        alpha(colors, baseColors, Theme.key_windowBackgroundWhite, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_windowBackgroundGray, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_dialogBackground, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_dialogBackgroundGray, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_actionBarDefault, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_chat_messagePanelBackground, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_chat_attachPhotoBackground, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_actionBarDefaultSubmenuBackground, surfaceAlpha);
        alpha(colors, baseColors, Theme.key_chat_inBubble, 0xF2);
        alpha(colors, baseColors, Theme.key_chat_outBubble, 0xF2);
        return colors;
    }

    private static void alpha(SparseIntArray colors, SparseIntArray baseColors, int key, int alpha) {
        int current = baseColors.get(key, 0);
        if (current == 0) {
            current = Theme.getDefaultColor(key);
        }
        colors.put(key, ColorUtils.setAlphaComponent(current | 0xff000000, alpha));
    }
}
