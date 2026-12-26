package org.telegram.ui.Components.yumior;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import static org.telegram.messenger.AndroidUtilities.dp;

/** Shared measured transfer track. Unknown progress is blank; no animation or fake values. */
public final class YumiorProgressTrack extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int surface, outline, accent, percent = -1;

    public YumiorProgressTrack(Context context) {
        super(context);
    }

    public void setTokens(YumiorTokens tokens) {
        int fill = YumiorTokens.ensure(tokens.accent, tokens.rowSurface, 3);
        int edge = YumiorTokens.ensure(tokens.controlOutline, tokens.rowSurface, 3);
        if (surface == tokens.rowSurface && outline == edge && accent == fill) return;
        surface = tokens.rowSurface;
        outline = edge;
        accent = fill;
        invalidate();
    }

    public void setPercent(int percent) {
        int next = percent < 0 ? -1 : Math.min(percent, 100);
        if (this.percent == next) return;
        this.percent = next;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (percent < 0 || getWidth() <= 0 || getHeight() <= 0) return;
        float w = getWidth(), h = getHeight(), radius = h / 2f;
        paint.setColor(outline);
        canvas.drawRoundRect(0, 0, w, h, radius, radius, paint);
        // Unlike two contrasting colors on the card, these separate the
        // actual filled portion from a neutral interior on every palette.
        float inset = Math.min(dp(1), Math.min(w, h) / 4f);
        float innerW = w - inset * 2, innerH = h - inset * 2;
        float innerRadius = innerH / 2f;
        paint.setColor(surface);
        canvas.drawRoundRect(inset, inset, w - inset, h - inset, innerRadius, innerRadius, paint);
        if (percent == 0) return;
        float fill = innerW * percent / 100f;
        paint.setColor(accent);
        boolean rtl = YumiorStyle.isRtl(this);
        float left = rtl ? w - inset - fill : inset;
        float right = rtl ? w - inset : inset + fill;
        float fillRadius = Math.min(innerRadius, fill / 2f);
        canvas.drawRoundRect(left, inset, right, h - inset, fillRadius, fillRadius, paint);
    }
}
