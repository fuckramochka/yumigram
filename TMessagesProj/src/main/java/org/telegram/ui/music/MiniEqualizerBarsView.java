package org.telegram.ui.music;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import static org.telegram.messenger.AndroidUtilities.dp;

/** 4-bar live equalizer indicator for active queue / library rows (zero draw allocations). */
final class MiniEqualizerBarsView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private final float[] heights = {0.35f, 0.72f, 0.52f, 0.85f};
    private boolean active;
    private boolean animate;
    private float energyBoost;

    MiniEqualizerBarsView(Context context, int color, boolean animate) {
        super(context);
        this.animate = animate;
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
    }

    void setColor(int color) {
        paint.setColor(color);
        invalidate();
    }

    void setPlaying(boolean isPlaying) {
        if (active == isPlaying) return;
        active = isPlaying;
        invalidate();
    }

    void setEnergy(float energy) {
        energyBoost = Math.max(0f, Math.min(1f, energy));
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        int count = 4;
        float gap = dp(2);
        float barW = Math.max(dp(2), (w - gap * (count - 1)) / count);
        float radius = barW * 0.5f;

        double t = SystemClock.uptimeMillis() * 0.0065;
        for (int i = 0; i < count; i++) {
            float target;
            if (active && animate) {
                float wave = (float) (0.5 + 0.5 * Math.sin(t * (1.1 + i * 0.37) + i * 1.65));
                target = Math.min(1f, 0.24f + wave * 0.62f + energyBoost * 0.24f);
            } else if (active) {
                target = 0.35f + (i % 2 == 0 ? 0.25f : 0.48f);
            } else {
                target = 0.22f;
            }
            heights[i] += (target - heights[i]) * 0.3f;
            float bh = Math.max(barW, h * heights[i]);
            float left = i * (barW + gap);
            bar.set(left, h - bh, left + barW, h);
            canvas.drawRoundRect(bar, radius, radius, paint);
        }

        if (active && animate && isAttachedToWindow() && getVisibility() == VISIBLE) {
            postInvalidateOnAnimation();
        }
    }
}
