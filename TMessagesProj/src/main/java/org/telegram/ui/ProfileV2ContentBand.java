package org.telegram.ui;

/** Card-band dimensions on the actual profile fragment, not the device display. */
final class ProfileV2ContentBand {
    private ProfileV2ContentBand() {}

    // Telegram iOS ProfileContentBand: preserve the base margin on phones;
    // wider windows use a centered 674pt section column. Round down symmetrically
    // (the measured card can be one pixel wider on odd widths).
    static int horizontalInset(int windowWidth, int baseInset, int preferredCardWidth) {
        return Math.max(baseInset, Math.max(0, (windowWidth - preferredCardWidth) / 2));
    }

    // RecyclerView subtracts these insets even on narrow phones. Its offscreen
    // measurement must use the same width or wrapping changes the scroll offsets.
    static int sectionWidth(int windowWidth, int horizontalInset) {
        return Math.max(0, windowWidth - 2 * horizontalInset);
    }
}
