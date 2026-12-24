package org.telegram.ui.Cells;

import android.graphics.Canvas;
import android.graphics.Paint;

/** ProfileInfoCardView.swift (Telegram-iOS 4334a025) uses a 0.66pt filled
 * rectangle, with the row's existing insets and separator colour. */
final class ProfileV2CardDivider {
    private ProfileV2CardDivider() { }

    static float top(float height, float density) {
        return Math.max(0f, height - .66f * density);
    }

    static void draw(Canvas canvas, Paint ownedPaint, Paint ink,
                     int start, int end, int height, float density) {
        if (end <= start || height <= 0 || !(density > 0f)) return;
        // Copy the existing colour/filter without changing the shared Theme
        // paint. The owner retains this scratch paint across frames.
        ownedPaint.set(ink);
        ownedPaint.setStyle(Paint.Style.FILL);
        ownedPaint.setAntiAlias(true);
        canvas.drawRect(start, top(height, density), end, height, ownedPaint);
    }
}
