package org.telegram.ui.Components.yumior;

import android.graphics.Path;
import android.graphics.RectF;

/** Native proportional paths for the TIDE silhouette. No clipPath, layers, animation or bitmap. */
public final class YumiorGeometry {
    public static final int HUB = 0, DETAIL = 1;
    private YumiorGeometry() {}

    public static void heroPath(Path path, RectF bounds, int mode, boolean rtl) {
        path.reset();
        if (bounds.isEmpty()) return;
        // Shallow, continuously curved waves rather than angular scallops.
        // The hub crests still align with the three quick slots, mirrored in RTL.
        float wave = Math.min(bounds.height() * (mode == HUB ? .50f : .55f),
                bounds.width() * (mode == HUB ? .13f : .11f));
        float base = bounds.bottom - wave;
        float width = bounds.width();
        float start = rtl ? bounds.right : bounds.left;
        float direction = rtl ? -1 : 1;
        path.moveTo(start, bounds.top);
        path.lineTo(start, base + wave * (mode == HUB ? .65f : .14f));
        if (mode == HUB) {
            curve(path, start, direction, width, base, wave, .07f,.66f,.14f,.22f,.20f,.20f);
            curve(path, start, direction, width, base, wave, .26f,.18f,.29f,.99f,.36f,.98f);
            curve(path, start, direction, width, base, wave, .42f,.97f,.46f,.32f,.50f,.30f);
            curve(path, start, direction, width, base, wave, .55f,.28f,.58f,.85f,.64f,.84f);
            curve(path, start, direction, width, base, wave, .70f,.83f,.75f,.16f,.81f,.14f);
            curve(path, start, direction, width, base, wave, .88f,.12f,.94f,.28f,1f,.02f);
        } else {
            // One soft valley, no sharp cusp through actionable content.
            curve(path, start, direction, width, base, wave, .18f,.15f,.28f,.18f,.39f,.34f);
            curve(path, start, direction, width, base, wave, .46f,.46f,.47f,.94f,.53f,.94f);
            curve(path, start, direction, width, base, wave, .59f,.94f,.60f,.48f,.67f,.34f);
            curve(path, start, direction, width, base, wave, .77f,.20f,.93f,.16f,1f,.08f);
        }
        path.lineTo(start + direction * width, bounds.top);
        path.close();
    }

    private static void curve(Path p, float start, float sign, float w, float base, float wave,
                              float x1, float y1, float x2, float y2, float x3, float y3) {
        p.cubicTo(start + sign * w * x1, base + wave * y1,
                start + sign * w * x2, base + wave * y2, start + sign * w * x3, base + wave * y3);
    }

    public static void dropPath(Path path, RectF b) {
        path.reset();
        if (b.isEmpty()) return;
        float x=b.left, y=b.top, w=b.width(), h=b.height();
        path.moveTo(x+w*.53f,y);
        path.cubicTo(x+w*.60f,y,x+w*.64f,y+h*.14f,x+w*.76f,y+h*.26f);
        path.cubicTo(x+w*.93f,y+h*.41f,x+w,y+h*.53f,x+w,y+h*.68f);
        path.cubicTo(x+w,y+h*.88f,x+w*.80f,y+h,x+w*.52f,y+h);
        path.cubicTo(x+w*.23f,y+h,x,y+h*.88f,x,y+h*.68f);
        path.cubicTo(x,y+h*.53f,x+w*.13f,y+h*.42f,x+w*.27f,y+h*.26f);
        path.cubicTo(x+w*.41f,y+h*.14f,x+w*.46f,y,x+w*.53f,y);
        path.close();
    }
}
