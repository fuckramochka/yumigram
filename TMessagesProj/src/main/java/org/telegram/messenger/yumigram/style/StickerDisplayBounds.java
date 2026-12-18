package org.telegram.messenger.yumigram.style;

/** Applies the existing compact density to sticker bounds, not to message UI or other media. */
public final class StickerDisplayBounds {
    private StickerDisplayBounds() {}

    public static int maxSide(int currentSidePx, boolean compactDensity, boolean standaloneSticker) {
        return compactDensity && standaloneSticker && currentSidePx > 0
                ? Math.max(1, (int) (currentSidePx * .75f))
                : currentSidePx;
    }
}
