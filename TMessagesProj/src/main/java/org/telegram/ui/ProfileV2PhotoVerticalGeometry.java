package org.telegram.ui;

/** Expanded user-profile photo coordinates, all inputs in measured pixels.
 * Reference: Telegram-iOS ProfilePhotoMetrics (11 / 19 / 46 / 119 pt). */
final class ProfileV2PhotoVerticalGeometry {
    static final int PHOTO_NAME_ABOVE_DP = 11;
    static final int PHOTO_STATUS_BELOW_DP = 19;
    static final int PHOTO_BUTTONS_BELOW_DP = 46;

    private ProfileV2PhotoVerticalGeometry() {}

    static int extraTail(int buttonsBelow, int actionInset) {
        return Math.max(0, buttonsBelow - actionInset);
    }

    static float photoBottom(float headerBottom, int photoTail) {
        return headerBottom - photoTail;
    }

    static float targetTranslation(float targetCenter, float viewTop, float pivot, float scale,
                                   float paddingTop, float textHeight, float measuredHeight) {
        float center = textHeight > 0 ? paddingTop + textHeight / 2f : measuredHeight / 2f;
        return targetCenter - viewTop - pivot - (center - pivot) * scale;
    }

    static float interpolate(float rest, float expanded, float fraction) {
        final float value = Math.max(0f, Math.min(1f, fraction));
        return rest + (expanded - rest) * value;
    }

    static float actionTop(float photoBottom, int gap, int pillHeight) {
        return photoBottom + gap + pillHeight;
    }

    static float expandProgress(float height, float rest, float full) {
        return Math.max(0f, Math.min(1f, (height - rest) / Math.max(1f, full - rest)));
    }
}
