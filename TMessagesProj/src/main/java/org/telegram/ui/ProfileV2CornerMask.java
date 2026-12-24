package org.telegram.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/** Repaints the exact backdrop outside a section's rounded quarter-circle. */
final class ProfileV2CornerMask {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    boolean draw(Canvas canvas, Shader backdrop, ColorFilter backdropFilter, int corner, float left, float top, float right, float bottom) {
        if (backdrop == null || corner < 0 || corner > 3) return false;
        final float radius = ProfileV2CornerGeometry.radius(left, top, right, bottom);
        if (radius <= 0f) return false;
        paint.setShader(backdrop);
        paint.setColorFilter(backdropFilter);
        path.rewind();
        path.setFillType(Path.FillType.EVEN_ODD);
        path.addRect(left, top, right, bottom, Path.Direction.CW);
        path.addCircle(ProfileV2CornerGeometry.centerX(corner, left, right),
                ProfileV2CornerGeometry.centerY(corner, top, bottom), radius, Path.Direction.CW);
        // The full circle extends beyond the quadrant. Clip to its square
        // and fill its outside with the list-local shader, not a flat bitmap.
        final int saved = canvas.save();
        canvas.clipRect(left, top, right, bottom);
        canvas.drawPath(path, paint);
        canvas.restoreToCount(saved);
        return true;
    }
}
