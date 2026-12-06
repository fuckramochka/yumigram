package org.telegram.messenger.yumigram.style;

import org.telegram.ui.ActionBar.Theme;

/** Semantic colors resolved from Telegram's active theme, never from a variant palette. */
public final class ThemeRoles {

    public final int background;
    public final int surface;
    public final int elevatedSurface;
    public final int primaryText;
    public final int secondaryText;
    public final int accent;
    public final int outline;
    public final int selection;
    public final int error;
    public final int scrim;
    public final int glassTint;
    public final int incomingMessage;
    public final int outgoingMessage;

    private ThemeRoles(int background, int surface, int elevatedSurface, int primaryText,
                       int secondaryText, int accent, int outline, int selection, int error,
                       int scrim, int glassTint, int incomingMessage, int outgoingMessage) {
        this.background = background;
        this.surface = surface;
        this.elevatedSurface = elevatedSurface;
        this.primaryText = primaryText;
        this.secondaryText = secondaryText;
        this.accent = accent;
        this.outline = outline;
        this.selection = selection;
        this.error = error;
        this.scrim = scrim;
        this.glassTint = glassTint;
        this.incomingMessage = incomingMessage;
        this.outgoingMessage = outgoingMessage;
    }

    /** Resolve at render/bind time so theme changes and per-chat providers remain authoritative. */
    public static ThemeRoles resolve(Theme.ResourcesProvider provider) {
        return new ThemeRoles(
                Theme.getColor(Theme.key_windowBackgroundWhite, provider),
                Theme.getColor(Theme.key_dialogBackground, provider),
                Theme.getColor(Theme.key_windowBackgroundWhiteInputField, provider),
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, provider),
                Theme.getColor(Theme.key_windowBackgroundWhiteGrayText, provider),
                Theme.getColor(Theme.key_windowBackgroundWhiteBlueText, provider),
                Theme.getColor(Theme.key_windowBackgroundWhiteGrayText4, provider),
                Theme.getColor(Theme.key_chat_inBubbleSelected, provider),
                Theme.getColor(Theme.key_text_RedRegular, provider),
                Theme.getColor(Theme.key_dialogBackground, provider),
                Theme.getColor(Theme.key_chat_messagePanelBackground, provider),
                Theme.getColor(Theme.key_chat_inBubble, provider),
                Theme.getColor(Theme.key_chat_outBubble, provider)
        );
    }
}
