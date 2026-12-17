package org.telegram.ui;

/** Keeps the metadata chip from consuming a long caption's share of a fixed-width preview. */
final class PickerPreviewSizing {
    private PickerPreviewSizing() {}

    static boolean stackStatus(int cardContentWidth, int captionWidth, int chipWidth, int gap) {
        int minCaptionWidth = Math.min(captionWidth, cardContentWidth / 2);
        return chipWidth + gap + minCaptionWidth > cardContentWidth;
    }
}
