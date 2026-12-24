package org.telegram.ui;

/** Pixel geometry of the V2 status/level group. Matches the actual rating view
 * (24dp drawable scaled about its left edge) and the text view's scale/pivot. */
final class ProfileV2StatusGeometry {
    private ProfileV2StatusGeometry() {}

    static float badgeLead(int badgeSize, int gap, float visibility) {
        final float v = Math.max(0f, Math.min(1f, visibility));
        return (Math.max(0, badgeSize) + Math.max(0, gap)) * v;
    }

    static float textStart(float pivot, float scale, float padding) {
        return pivot + (padding - pivot) * scale;
    }

    static float textCenter(float pivot, float scale, float padding,
                            float textHeight, float measuredHeight) {
        final float center = textHeight > 0 ? padding + textHeight / 2f : measuredHeight / 2f;
        return pivot + (center - pivot) * scale;
    }

    static float ratingXOffset(int ratingLeft, int ratingWidth, int statusLeft,
                               float pivot, float scale, float padding,
                               int size, int gap, float visibility) {
        if (visibility <= 0f) return 0f;
        // StarRatingView translates the drawable to x=(measuredWidth-size)/2
        // and scales its width from x=0. Keep its end + gap at the text start.
        final int ratingInset = (ratingWidth - size) / 2;
        return ratingLeft + ratingInset + badgeLead(size, gap, visibility)
                - statusLeft - textStart(pivot, scale, padding);
    }

    static float ratingYTranslation(float textTranslation, int statusTop, int ratingTop,
                                    int ratingHeight, int size, float pivot, float scale,
                                    float padding, float textHeight, float measuredHeight) {
        final float ratingCenter = (ratingHeight - size) / 2 + size / 2f;
        return textTranslation + statusTop + textCenter(pivot, scale, padding, textHeight, measuredHeight)
                - ratingTop - ratingCenter;
    }

    static int statusLayoutWidth(float available, float leading, float scale, int padding) {
        return Math.max(1, (int) Math.floor(Math.max(0f, available - Math.max(0f, leading))
                / Math.max(.01f, scale)) + Math.max(0, padding));
    }
}
