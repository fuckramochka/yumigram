package org.telegram.ui;

/** Quarter-circle mask coordinates, including a partially animated square corner. */
final class ProfileV2CornerGeometry {
    private ProfileV2CornerGeometry() {}

    static float centerX(int corner, float left, float right) {
        return (corner & 1) == 0 ? right : left;
    }

    static float centerY(int corner, float top, float bottom) {
        return corner < 2 ? bottom : top;
    }

    static float radius(float left, float top, float right, float bottom) {
        return Math.max(0f, Math.min(right - left, bottom - top));
    }
}
