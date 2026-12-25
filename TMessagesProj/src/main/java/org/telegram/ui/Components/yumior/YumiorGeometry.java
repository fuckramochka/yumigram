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
        float wave = Math.min(bounds.height() * .44f, bounds.width() * (mode == HUB ? .23f : .15f));
        float base = bounds.bottom - wave;
        float width = bounds.width();
        float start = rtl ? bounds.right : bounds.left;
        float direction = rtl ? -1 : 1;
        path.moveTo(start, bounds.top);
        path.lineTo(start, base + wave * (mode == HUB ? .74f : 0f));
        if (mode == HUB) {
            curve(path, start, direction, width, base, wave, .07f,.75f,.15f,.15f,.24f,.15f);
            curve(path, start, direction, width, base, wave, .29f,.15f,.27f,1f,.34f,1f);
            curve(path, start, direction, width, base, wave, .40f,1f,.49f,.38f,.55f,.38f);
            curve(path, start, direction, width, base, wave, .57f,.62f,.62f,.77f,.66f,.72f);
            curve(path, start, direction, width, base, wave, .73f,.66f,.79f,.12f,.86f,.10f);
            curve(path, start, direction, width, base, wave, .94f,.08f,.98f,.09f,1f,0f);
        } else {
            curve(path, start, direction, width, base, wave, .10f,.10f,.33f,.10f,.42f,.40f);
            curve(path, start, direction, width, base, wave, .48f,.56f,.49f,.81f,.50f,1f);
            curve(path, start, direction, width, base, wave, .51f,.81f,.52f,.56f,.58f,.40f);
            curve(path, start, direction, width, base, wave, .67f,.10f,.90f,.10f,1f,0f);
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
        path.moveTo(x+w*.55f,y);
        path.cubicTo(x+w*.60f,y+h*.19f,x+w,y+h*.33f,x+w,y+h*.63f);
        path.cubicTo(x+w,y+h*.87f,x+w*.80f,y+h,x+w*.52f,y+h);
        path.cubicTo(x+w*.23f,y+h,x,y+h*.88f,x,y+h*.63f);
        path.cubicTo(x,y+h*.38f,x+w*.49f,y+h*.09f,x+w*.55f,y);
        path.close();
    }
}
