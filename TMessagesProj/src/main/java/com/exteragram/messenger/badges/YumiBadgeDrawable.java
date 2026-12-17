package com.exteragram.messenger.badges;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import androidx.core.graphics.PathParser;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Geometry is immutable and shared across every span, including recycled cells. */
public final class YumiBadgeDrawable extends Drawable {
    static final class Part {
        final Path path;
        final float length;
        final float width;
        final int tint, delay, duration, dx, dy, angle;
        Part(String data, int color, float width, int delay, int duration, int dx, int dy, int angle) {
            this.path = PathParser.createPathFromPathData(data);
            PathMeasure pathMeasure = new PathMeasure(path, false);
            this.length = pathMeasure.getLength();
            this.width = width;
            this.tint = color;
            this.delay = delay;
            this.duration = duration;
            this.dx = dx;
            this.dy = dy;
            this.angle = angle;
        }
    }

    private final Part[] parts;
    private final int cutoutPlate;
    private int lastPlateColor, lastForeground, readableCutout;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private PathMeasure measure;
    private Path segment;
    private int millis = 1000, alpha = 255;
    private float intensity;

    public YumiBadgeDrawable(int id) {
        int index = Math.max(0, Math.min(BadgePaths.MARKS.length - 1, id - 1));
        parts = BadgePaths.MARKS[index];
        int opaqueFill = 0;
        boolean hasWhiteInset = false;
        for (Part part : parts) {
            if (part.tint == Color.WHITE) hasWhiteInset = true;
            else if (opaqueFill == 0 && part.width == 0) opaqueFill = part.tint;
        }
        cutoutPlate = hasWhiteInset ? opaqueFill : 0;
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    void frame(int time, float strength) {
        if (measure == null) {
            measure = new PathMeasure();
            segment = new Path();
        }
        millis = time;
        intensity = strength;
        invalidateSelf();
    }

    static int pigment(int base, int accent, boolean dark) {
        int color = ColorUtils.blendARGB(base, accent, .18f);
        return dark ? ColorUtils.blendARGB(color, Color.WHITE, .35f) : color;
    }

    static int highContrastInset(int plate, int foreground) {
        // Paint replaces alpha below, so evaluate the opaque pigments that
        // are actually displayed in the settled frame.
        plate = ColorUtils.setAlphaComponent(plate, 255);
        foreground = ColorUtils.setAlphaComponent(foreground, 255);
        if (ColorUtils.calculateContrast(foreground, plate) >= 4.5) return foreground;
        return ColorUtils.calculateContrast(Color.WHITE, plate) >= ColorUtils.calculateContrast(Color.BLACK, plate)
                ? Color.WHITE : Color.BLACK;
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        int pixels = Math.min(b.width(), b.height());
        if (pixels <= 0) return;
        float scale = pixels / 24f;
        boolean dark = Theme.isCurrentThemeDark();
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton);
        int insetColor = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText);
        if (cutoutPlate != 0 && pixels <= AndroidUtilities.dp(24)) {
            int plateColor = pigment(cutoutPlate, accent, dark);
            if (readableCutout == 0 || lastPlateColor != plateColor || lastForeground != insetColor) {
                lastPlateColor = plateColor;
                lastForeground = insetColor;
                readableCutout = highContrastInset(plateColor, insetColor);
            }
            insetColor = readableCutout;
        }
        c.save();
        c.translate(b.exactCenterX(), b.exactCenterY());
        float settle = millis <= 750 ? 1 : 1 + .038f * intensity * (float)Math.sin(Math.PI * (1000 - millis) / 250);
        c.scale(scale * settle, scale * settle);
        c.translate(-12, -12);
        for (Part part : parts) {
            float t = Math.min(1, (millis - part.delay) / (float) part.duration);
            if (t <= 0) continue;
            float drift = (1 - t) * (1 - t) * intensity;
            c.save();
            c.translate(part.dx * drift, part.dy * drift);
            c.rotate(part.angle * drift, 12, 12);
            int color = part.tint == Color.WHITE ? insetColor : pigment(part.tint, accent, dark);
            paint.setColor(color);
            paint.setAlpha(Math.round(alpha * Math.min(1, t * 3)));
            if (t < 1) {
                measure.setPath(part.path, false);
                segment.rewind();
                measure.getSegment(0, t * part.length, segment, true);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(part.width > 0 ? part.width : 1.15f);
                c.drawPath(segment, paint);
                if (part.width == 0 && t > .58f) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setAlpha(Math.round(alpha * (t - .58f) / .42f));
                    c.drawPath(part.path, paint);
                }
            } else {
                paint.setStyle(part.width == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
                paint.setStrokeWidth(part.width);
                c.drawPath(part.path, paint);
            }
            if (millis > 520 && millis < 750 && t == 1) {
                float light = (millis - 520) / 230f * 1.38f;
                measure.setPath(part.path, false);
                segment.rewind();
                measure.getSegment(Math.max(0, light - .38f) * part.length,
                        Math.min(1, light) * part.length, segment, true);
                paint.setColor(Color.WHITE);
                paint.setAlpha((int) (alpha * intensity * .66f));
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(part.width > 0 ? part.width * .53f : .7f);
                c.drawPath(segment, paint);
            }
            c.restore();
        }
        c.restore();
    }

    @Override public int getIntrinsicWidth() { return 128; }
    @Override public int getIntrinsicHeight() { return 128; }
    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
