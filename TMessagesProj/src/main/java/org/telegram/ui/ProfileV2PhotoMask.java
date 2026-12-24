package org.telegram.ui;

/**
 * Photo-only corner morph. Geometry follows the iOS profile model using the
 * actual Android photo bounds; screen corner radius is converted into local view pixels.
 */
final class ProfileV2PhotoMask {
    private ProfileV2PhotoMask() {}

    static float clamp(float value, float min, float max) {
        return Float.isNaN(value) ? min : Math.max(min, Math.min(max, value));
    }

    static void fillRadii(float width, float height, float cornerFraction, float screenCornerRadius,
                          float parentScale, float expansion, float[] radii) {
        float progress = clamp(expansion, 0f, 1f);
        float radius = Math.max(0f, Math.min(width, height)) * clamp(cornerFraction, 0f, .5f);
        float scale = parentScale > 0f && !Float.isInfinite(parentScale) ? parentScale : 1f;
        float screenRadius = clamp(screenCornerRadius / scale, 0f, radius);
        float top = radius + (screenRadius - radius) * progress;
        float bottom = radius * (1f - progress);
        for (int i = 0; i < 4; i++) {
            radii[i] = top;
            radii[i + 4] = bottom;
        }
    }
}
