package org.telegram.ui.Components.yumior;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** Continuous settings sheet with a quiet inset hairline at the end of a native row run.
 * Native middle-row dividers and click/selection behavior stay with the cells.
 */
public final class YumiorGroupSurface extends Drawable implements Theme.Colorable {
    private final Theme.ResourcesProvider provider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean first, last;
    private int color, hairline, alpha = 255;
    private YumiorGroupSurface(Theme.ResourcesProvider provider) {
        this.provider = provider;
        updateColors();
    }
    public static void bind(View view, Theme.ResourcesProvider provider, boolean first, boolean last) {
        final Drawable old = view.getBackground();
        final YumiorGroupSurface surface;
        if (old instanceof YumiorGroupSurface && ((YumiorGroupSurface) old).provider == provider) {
            surface = (YumiorGroupSurface) old;
        } else {
            surface = new YumiorGroupSurface(provider);
            view.setBackground(surface);
        }
        surface.setEdges(first, last);
        surface.updateColors();
    }
    private void setEdges(boolean first, boolean last) {
        if (this.first == first && this.last == last) return;
        this.first = first;
        this.last = last;
        invalidateSelf();
    }
    @Override public void updateColors() {
        final int next = Theme.getColor(Theme.key_windowBackgroundGray, provider);
        final int nextHairline = provider instanceof YumiorControls
                ? ((YumiorControls) provider).getTokens().divider : Theme.getColor(Theme.key_graySectionText, provider);
        if (color == next && hairline == nextHairline) return;
        color = next;
        hairline = nextHairline;
        invalidateSelf();
    }
    @Override public void draw(Canvas canvas) {
        final Rect b = getBounds();
        paint.setColor(color);
        paint.setAlpha(alpha);
        canvas.drawRect(b, paint);
        if (last && b.height() > 0) {
            final float inset = Math.min(AndroidUtilities.dp(18), b.width() / 4f);
            paint.setColor(hairline);
            paint.setAlpha(alpha);
            canvas.drawRect(b.left + inset, b.bottom - 1, b.right - inset, b.bottom, paint);
        }
    }
    @Override public void setAlpha(int value) {
        if (alpha != value) { alpha = value; invalidateSelf(); }
    }
    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
        invalidateSelf();
    }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
