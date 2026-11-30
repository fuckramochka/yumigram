package org.telegram.messenger.yumigram.style;

import android.graphics.Color;
import android.util.SparseIntArray;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.Utilities;
import org.telegram.ui.ActionBar.OKLCH;
import org.telegram.ui.ActionBar.Theme;

/**
 * Builds a Material Design 3 tonal color scheme from a seed color using Telegram's OKLCH
 * implementation. No extra dependency is needed. The result is a sparse map of Telegram
 * {@code key_*} constants to ARGB colors, consumed as a style overlay by {@link Theme}.
 */
public final class Md3Palette {

    private Md3Palette() {}

    private static int tone(double hue, double lightness, double chroma, int alpha) {
        double[] lch = OKLCH.oklch2rgb(new double[] {
                Utilities.clamp(lightness, 1.0, 0.0),
                Math.max(0, chroma),
                hue
        });
        return ColorUtils.setAlphaComponent(OKLCH.rgb(lch), alpha);
    }

    /**
     * @param seed  accent color used as the palette seed
     * @param dark  whether the active theme is dark
     */
    public static SparseIntArray build(int seed, boolean dark) {
        double[] seedLch = OKLCH.rgb2oklch(OKLCH.rgb(seed));
        double hue = Double.isNaN(seedLch[2]) ? 250 : seedLch[2];
        double errorHue = 27;

        int primary, onPrimary, primaryContainer, onPrimaryContainer;
        int secondary, secondaryContainer, onSecondaryContainer;
        int surface, surfaceContainer, surfaceHigh, onSurface, onSurfaceVariant;
        int outline, outlineVariant, selector, error;

        if (dark) {
            primary = tone(hue, .82, .11, 255);
            onPrimary = tone(hue, .22, .06, 255);
            primaryContainer = tone(hue, .34, .09, 255);
            onPrimaryContainer = tone(hue, .90, .05, 255);
            secondary = tone(hue, .82, .05, 255);
            secondaryContainer = tone(hue, .32, .05, 255);
            onSecondaryContainer = tone(hue, .88, .03, 255);
            surface = tone(hue, .16, .008, 255);
            surfaceContainer = tone(hue, .22, .012, 255);
            surfaceHigh = tone(hue, .28, .014, 255);
            onSurface = tone(hue, .90, .008, 255);
            onSurfaceVariant = tone(hue, .74, .022, 255);
            outline = tone(hue, .58, .025, 255);
            outlineVariant = tone(hue, .38, .018, 255);
            selector = ColorUtils.setAlphaComponent(primary, 38);
            error = tone(errorHue, .82, .14, 255);
        } else {
            primary = tone(hue, .46, .14, 255);
            onPrimary = Color.WHITE;
            primaryContainer = tone(hue, .90, .06, 255);
            onPrimaryContainer = tone(hue, .20, .07, 255);
            secondary = tone(hue, .50, .06, 255);
            secondaryContainer = tone(hue, .92, .04, 255);
            onSecondaryContainer = tone(hue, .22, .04, 255);
            surface = tone(hue, .985, .003, 255);
            surfaceContainer = tone(hue, .95, .006, 255);
            surfaceHigh = tone(hue, .90, .009, 255);
            onSurface = tone(hue, .20, .012, 255);
            onSurfaceVariant = tone(hue, .47, .018, 255);
            outline = tone(hue, .62, .018, 255);
            outlineVariant = tone(hue, .80, .012, 255);
            selector = ColorUtils.setAlphaComponent(primary, 26);
            error = tone(errorHue, .55, .16, 255);
        }

        SparseIntArray colors = new SparseIntArray(56);
        put(colors, Theme.key_windowBackgroundWhite, surface);
        put(colors, Theme.key_windowBackgroundGray, surfaceContainer);
        put(colors, Theme.key_dialogBackground, surface);
        put(colors, Theme.key_dialogBackgroundGray, surfaceContainer);
        put(colors, Theme.key_actionBarDefault, surface);
        put(colors, Theme.key_actionBarDefaultTitle, onSurface);
        put(colors, Theme.key_actionBarDefaultSubtitle, onSurfaceVariant);
        put(colors, Theme.key_actionBarDefaultIcon, onSurfaceVariant);
        put(colors, Theme.key_windowBackgroundWhiteBlackText, onSurface);
        put(colors, Theme.key_windowBackgroundWhiteGrayText, onSurfaceVariant);
        put(colors, Theme.key_windowBackgroundWhiteGrayText2, onSurfaceVariant);
        put(colors, Theme.key_windowBackgroundWhiteGrayText3, outline);
        put(colors, Theme.key_dialogTextBlack, onSurface);
        put(colors, Theme.key_dialogTextGray, onSurfaceVariant);
        put(colors, Theme.key_dialogTextGray2, onSurfaceVariant);
        put(colors, Theme.key_dialogTextGray3, outline);
        put(colors, Theme.key_dialogTextHint, outline);
        put(colors, Theme.key_dialogTextLink, primary);
        put(colors, Theme.key_dialogGrayLine, outlineVariant);
        put(colors, Theme.key_divider, outlineVariant);
        put(colors, Theme.key_listSelector, selector);
        put(colors, Theme.key_dialogButton, primary);
        put(colors, Theme.key_dialogButtonSelector, selector);
        put(colors, Theme.key_dialogRadioBackground, outline);
        put(colors, Theme.key_dialogRadioBackgroundChecked, primary);
        put(colors, Theme.key_dialogRoundCheckBox, primary);
        put(colors, Theme.key_dialogRoundCheckBoxCheck, onPrimary);
        put(colors, Theme.key_dialogCheckboxSquareBackground, primary);
        put(colors, Theme.key_checkboxSquareCheck, onPrimary);
        put(colors, Theme.key_switchTrack, outlineVariant);
        put(colors, Theme.key_switchTrackChecked, primary);
        put(colors, Theme.key_switchTrackBlueThumb, surface);
        put(colors, Theme.key_switchTrackBlueThumbChecked, onPrimary);
        put(colors, Theme.key_dialogLineProgress, primary);
        put(colors, Theme.key_dialogLineProgressBackground, secondaryContainer);
        put(colors, Theme.key_dialogInputField, outlineVariant);
        put(colors, Theme.key_windowBackgroundWhiteInputField, outlineVariant);
        put(colors, Theme.key_windowBackgroundWhiteInputFieldActivated, primary);
        put(colors, Theme.key_chat_inBubble, surfaceHigh);
        put(colors, Theme.key_chat_outBubble, primaryContainer);
        put(colors, Theme.key_chat_inTimeText, onSurfaceVariant);
        put(colors, Theme.key_chat_outTimeText, onPrimaryContainer);
        put(colors, Theme.key_chat_messagePanelBackground, surface);
        put(colors, Theme.key_chat_messagePanelHint, outline);
        put(colors, Theme.key_chat_messagePanelIcons, onSurfaceVariant);
        put(colors, Theme.key_chat_serviceBackground, secondaryContainer);
        put(colors, Theme.key_chat_serviceText, onSecondaryContainer);
        put(colors, Theme.key_text_RedBold, error);
        put(colors, Theme.key_text_RedRegular, error);
        return colors;
    }

    private static void put(SparseIntArray colors, int key, int color) {
        colors.put(key, color);
    }
}
