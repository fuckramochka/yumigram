package org.telegram.ui.music;

import android.animation.*;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import androidx.core.graphics.ColorUtils;

final class DynamicBackgroundView extends View {
    private final Paint paint = new Paint(Paint.DITHER_FLAG);
    private final boolean dark;
    private int tone = 0xff875665;
    private ValueAnimator transition;

    DynamicBackgroundView(Context context, boolean dark) {
        super(context);
        this.dark = dark;
    }

    void tint(int color, boolean animate) {
        if (transition != null) transition.cancel();
        if (!animate) {
            tone = color;
            update();
            return;
        }
        transition = ValueAnimator.ofObject(new ArgbEvaluator(), tone, color);
        transition.setDuration(600);
        transition.addUpdateListener(a -> {
            tone = (int) a.getAnimatedValue();
            update();
        });
        transition.start();
    }

    private void update() {
        int base = dark ? 0xff0b0b13 : 0xfffffafa;
        int top = ColorUtils.blendARGB(tone, base, dark ? .51f : .64f);
        int bottom = ColorUtils.blendARGB(tone, base, .91f);
        paint.setShader(new LinearGradient(0, 0, getWidth() * .65f, Math.max(1, getHeight()), top, bottom, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { update(); }
    @Override protected void onDraw(Canvas canvas) { canvas.drawPaint(paint); }
}
