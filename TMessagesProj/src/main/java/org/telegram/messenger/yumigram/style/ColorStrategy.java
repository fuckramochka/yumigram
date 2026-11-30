package org.telegram.messenger.yumigram.style;

public enum ColorStrategy {
    /** No overrides at all: the user's theme is used verbatim. */
    NONE,
    /** MD3 tonal palette generated from the current Telegram accent. */
    MD3_TONAL,
    /** Transparent/refractive surface colors layered on top of the current theme. */
    GLASS_SURFACES
}
