package org.telegram.ui.Components.yumior;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.ActionBar.Theme;

/** One connected, solid-toned section surface, only for the opted-in settings hub.
 * Interior rows meet without seams; only a section's exposed corners are rounded.
 * The native list still owns the full-row selector, click and focus semantics.
 */
public final class YumiorGroupSurface extends Drawable implements Theme.Colorable {
    private final Theme.ResourcesProvider provider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF shape = new RectF();
    private final float[] radii = new float[8];
    private boolean first, last, flat;
    private int color, alpha = 255;
    private YumiorGroupSurface(Theme.ResourcesProvider provider) {
        this.provider = provider;
        updateColors();
    }
    public static void bind(View view, Theme.ResourcesProvider provider, boolean first, boolean last) {
        bind(view, provider, first, last, false);
    }
    public static void bindFlat(View view, Theme.ResourcesProvider provider) {
        bind(view, provider, false, false, true);
    }
    private static void bind(View view, Theme.ResourcesProvider provider, boolean first, boolean last, boolean flat) {
        final Drawable old = view.getBackground();
        final YumiorGroupSurface surface;
        if (old instanceof YumiorGroupSurface && ((YumiorGroupSurface) old).provider == provider) {
            surface = (YumiorGroupSurface) old;
        } else {
            surface = new YumiorGroupSurface(provider);
            view.setBackground(surface);
        }
        surface.setEdges(first, last, flat);
        surface.updateColors();
    }
    /** Flat/reorder/plugin rows may use this drawable family for recycling,
     * but only the connected presentation opts into grouped-row actions. */
    public boolean isGrouped() {
        return !flat;
    }
    private void setEdges(boolean first, boolean last, boolean flat) {
        if (this.first == first && this.last == last && this.flat == flat) return;
        this.first = first;
        this.last = last;
        this.flat = flat;
        rebuildPath(getBounds());
        invalidateSelf();
    }
    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rebuildPath(bounds);
    }
    private void rebuildPath(Rect b) {
        float inset = flat ? 0f : YumiorRowLayout.groupInset(b.width(), AndroidUtilities.dp(12));
        shape.set(b.left + inset, b.top, b.right - inset, b.bottom);
        float radius = flat ? 0f : YumiorRowLayout.groupRadius(shape.width(), shape.height(), AndroidUtilities.dp(16));
        // Only exposed corners: middle rows meet on exact shared edges.
        for (int i = 0; i < radii.length; i++) radii[i] = (i < 4 ? first : last) ? radius : 0f;
        path.reset();
        if (!shape.isEmpty()) path.addRoundRect(shape, radii, Path.Direction.CW);
    }
    @Override public void updateColors() {
        final int next = provider instanceof YumiorControls
                ? (flat ? ((YumiorControls) provider).getTokens().sectionSurface
                : ((YumiorControls) provider).getTokens().rowSurface) : Theme.getColor(Theme.key_windowBackgroundGray, provider);
        if (color == next) return;
        color = next;
        invalidateSelf();
    }
    @Override public void draw(Canvas canvas) {
        paint.setColor(color);
        paint.setAlpha(alpha);
        canvas.drawPath(path, paint);
    }
    /** Clip only selector painting, never the row's native touch bounds.
     * Called with a saved canvas in the RecyclerListView selector's own coordinates.
     */
    public void clipSelector(Canvas canvas, Rect selectorBounds) {
        final Rect local = getBounds();
        final float dx = selectorBounds.left - local.left;
        final float dy = selectorBounds.top - local.top;
        canvas.translate(dx, dy);
        canvas.clipPath(path);
        canvas.translate(-dx, -dy);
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
