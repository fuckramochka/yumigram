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
        // Stronger silhouette within the same dedicated seam; cap depth on very narrow widths.
        float wave = Math.min(bounds.height() * .78f, bounds.width() * (mode == HUB ? .23f : .15f));
        float base = bounds.bottom - wave;
        float width = bounds.width();
        float start = rtl ? bounds.right : bounds.left;
        float direction = rtl ? -1 : 1;
        path.moveTo(start, bounds.top);
        path.lineTo(start, base + wave * (mode == HUB ? .74f : 0f));
        if (mode == HUB) {
            // Align crests to the three fixed quick-slot centers (~.19/.50/.81).
            curve(path, start, direction, width, base, wave, .08f,.71f,.13f,.16f,.20f,.14f);
            curve(path, start, direction, width, base, wave, .25f,.12f,.25f,.98f,.34f,1f);
            curve(path, start, direction, width, base, wave, .40f,1f,.44f,.26f,.50f,.21f);
            curve(path, start, direction, width, base, wave, .55f,.21f,.56f,.85f,.64f,.84f);
            curve(path, start, direction, width, base, wave, .71f,.82f,.75f,.10f,.82f,.08f);
            curve(path, start, direction, width, base, wave, .89f,.06f,.96f,.13f,1f,0f);
        } else {
            // Broad shoulders and a slightly off-center cusp; direction mirrors in RTL.
            curve(path, start, direction, width, base, wave, .12f,.04f,.27f,.08f,.38f,.25f);
            curve(path, start, direction, width, base, wave, .45f,.35f,.495f,.63f,.52f,1f);
            curve(path, start, direction, width, base, wave, .54f,.64f,.58f,.38f,.65f,.23f);
            curve(path, start, direction, width, base, wave, .77f,.06f,.94f,.10f,1f,.02f);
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
