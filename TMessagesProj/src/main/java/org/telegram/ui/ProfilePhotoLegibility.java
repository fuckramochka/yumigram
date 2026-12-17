package org.telegram.ui;

/** Contrast floor for the title over a fully expanded user-profile photo. */
final class ProfilePhotoLegibility {
    static final int CORE_ALPHA = 178;
    static final float CORE_STOP = .76f;
    static final float RADIUS_X_SCALE = 1.70f;
    static final float RADIUS_Y_SCALE = 2.50f;

    private ProfilePhotoLegibility() {}

    static int alpha(float expanded) {
        float t = Math.max(0f, Math.min(1f, (expanded - .55f) / .43f));
        return Math.round(CORE_ALPHA * t * t * (3f - 2f * t));
    }
}
