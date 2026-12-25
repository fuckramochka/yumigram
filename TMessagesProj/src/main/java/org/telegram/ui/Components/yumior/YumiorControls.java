package org.telegram.ui.Components.yumior;

import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.view.View;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;

/**
 * Color bridge for built-in Yumigram settings cells. No global theme mutation:
 * the adapter owns one bridge, and only native, explicitly opted-in rows receive it.
 * Native cell rendering, click routing, row identities and accessibility remain intact.
 */
public final class YumiorControls implements Theme.ResourcesProvider {
    private final Theme.ResourcesProvider base;
    private YumiorTokens tokens;
    private int generation = -1;
    private final Paint divider = new Paint(Paint.ANTI_ALIAS_FLAG);

    public YumiorControls(Theme.ResourcesProvider base) {
        this.base = base;
    }

    /** Re-resolve on bind; a theme animation also increments ThemeBind's generation. */
    public void refresh() {
        tokens = null;
    }

    private YumiorTokens colors() {
        int current = Theme.getThemeGenerationId();
        if (tokens == null || generation != current) {
            tokens = YumiorTokens.resolve(base);
            generation = current;
        }
        return tokens;
    }

    /** Immutable already-resolved palette for settings-owned custom forms.
     * Avoid resolving the scoped bridge again (which would tint rows twice).
     */
    public YumiorTokens getTokens() {
        return colors();
    }

    /** Native list rows form one continuous matte sheet, while actual custom controls
     * and dialogs may still use the independent rowSurface role. */
    public void applySurface(View view) {
        applySurface(view, true);
    }

    public void applySurface(View view, boolean row) {
        ThemeBind.backgroundColor(view, Theme.key_windowBackgroundGray, this);
    }

    @Override
    public int getColor(int key) {
        YumiorTokens c = colors();
        if (key == Theme.key_windowBackgroundWhite) return c.rowSurface;
        if (key == Theme.key_windowBackgroundGray || key == Theme.key_graySection) return c.sectionSurface;
        if (key == Theme.key_dialogBackground || key == Theme.key_dialogBackgroundGray) return c.surface;
        if (key == Theme.key_graySectionText) return c.sectionInk;
        if (key == Theme.key_windowBackgroundWhiteBlackText || key == Theme.key_dialogTextBlack
                || key == Theme.key_windowBackgroundCheckText) return c.ink;
        if (key == Theme.key_windowBackgroundWhiteGrayText || key == Theme.key_windowBackgroundWhiteGrayText2
                || key == Theme.key_windowBackgroundWhiteGrayText3 || key == Theme.key_windowBackgroundWhiteGrayText4
                || key == Theme.key_windowBackgroundWhiteGrayText5
                || key == Theme.key_windowBackgroundWhiteGrayIcon || key == Theme.key_dialogIcon
                || key == Theme.key_dialogTextGray || key == Theme.key_dialogTextGray2
                || key == Theme.key_dialogTextGray3) return c.secondaryInk;
        if (key == Theme.key_windowBackgroundWhiteBlueHeader || key == Theme.key_windowBackgroundWhiteBlueText
                || key == Theme.key_windowBackgroundWhiteBlueText2 || key == Theme.key_windowBackgroundWhiteBlueText4
                || key == Theme.key_windowBackgroundWhiteValueText || key == Theme.key_windowBackgroundWhiteLinkText
                || key == Theme.key_dialogTextBlue2 || key == Theme.key_dialogButton
                || key == Theme.key_dialogTextLink || key == Theme.key_dialogLineProgress
                || key == Theme.key_dialog_inlineProgress || key == Theme.key_dialogScrollGlow
                || key == Theme.key_radioBackgroundChecked
                || key == Theme.key_dialogRadioBackgroundChecked || key == Theme.key_switchTrackChecked
                || key == Theme.key_switchTrackBlueChecked || key == Theme.key_switch2TrackChecked) return c.accent;
        if (key == Theme.key_radioBackground || key == Theme.key_dialogRadioBackground
                || key == Theme.key_switchTrack || key == Theme.key_switchTrackBlue
                || key == Theme.key_switch2Track) return c.controlOutline;
        if (key == Theme.key_dialogLineProgressBackground || key == Theme.key_dialog_inlineProgressBackground) return c.rowSurface;
        if (key == Theme.key_switchTrackBlueThumb) return YumiorTokens.ensure(c.ink, c.controlOutline, 3);
        if (key == Theme.key_switchTrackBlueThumbChecked || key == Theme.key_checkboxCheck) return c.onAccent;
        if (key == Theme.key_text_RedRegular || key == Theme.key_text_RedBold || key == Theme.key_fill_RedNormal) return c.error;
        if (key == Theme.key_listSelector || key == Theme.key_settings_listSelector || key == Theme.key_switchTrackBlueSelector
                || key == Theme.key_switchTrackBlueSelectorChecked || key == Theme.key_dialogButtonSelector) return Theme.multAlpha(c.accent, .16f);
        return Theme.getColor(key, base);
    }

    @Override
    public int getCurrentColor(int key) {
        return getColor(key);
    }

    @Override
    public Paint getPaint(String key) {
        if (Theme.key_paint_divider.equals(key)) {
            divider.setColor(colors().divider);
            return divider;
        }
        return base == null ? Theme.getThemePaint(key) : base.getPaint(key);
    }

    @Override
    public Drawable getDrawable(String key) {
        return base == null ? null : base.getDrawable(key);
    }

    @Override
    public boolean isDark() {
        return colors().dark;
    }

    @Override
    public boolean isCompactMode() {
        // This is a settings-only palette, not a chat color override.
        return false;
    }
}
