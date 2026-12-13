package org.telegram.ui.Components;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.yumigram.style.InterfaceStyle;
import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;

/** Decorative waveform behind the seek control; touch and seeking remain owned by SeekBarView. */
public final class YumiWaveformView extends View {
    private static final int BAR_COUNT = 48;
    private final Theme.ResourcesProvider resourcesProvider;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private final ValueAnimator animator = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
    private float progress;
    private float phase;
    private boolean playing;

    public YumiWaveformView(Context context, Theme.ResourcesProvider resourcesProvider) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);
        animator.setDuration(900);
        animator.setInterpolator(new LinearInterpolator());
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.addUpdateListener(value -> {
            phase = (float) value.getAnimatedValue();
            invalidate();
        });
    }

    public void setProgress(float value) {
        float next = Math.max(0f, Math.min(1f, value));
        if (Math.abs(progress - next) < 0.001f) return;
        progress = next;
        invalidate();
    }

    public void setPlaying(boolean value) {
        playing = value;
        updateAnimation();
    }

    private void updateAnimation() {
        boolean animate = playing && isShown() && isAttachedToWindow()
                && !UiStyleManager.isReducedMotionEnabled()
                && UiStyleManager.getCurrent() != InterfaceStyle.STANDARD_TELEGRAM
                && (android.os.Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
        if (animate && !animator.isStarted()) animator.start();
        else if (!animate && animator.isStarted()) animator.cancel();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnimation();
    }

    @Override protected void onDetachedFromWindow() {
        animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnimation();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateAnimation();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        int active = Theme.getColor(Theme.key_player_progress, resourcesProvider);
        int inactive = Theme.multAlpha(Theme.getColor(Theme.key_player_progressBackground, resourcesProvider), 0.78f);
        boolean reducedMotion = UiStyleManager.isReducedMotionEnabled();
        float gap = AndroidUtilities.dp(1.5f);
        float barWidth = Math.max(AndroidUtilities.dp(1), (getWidth() - gap * (BAR_COUNT - 1)) / BAR_COUNT);
        float center = getHeight() / 2f;
        float minHeight = AndroidUtilities.dp(2);
        float maxHeight = Math.max(minHeight, getHeight() - AndroidUtilities.dp(2));
        for (int i = 0; i < BAR_COUNT; i++) {
            float x = i * (barWidth + gap);
            float seed = (float) (0.18 + 0.82 * Math.abs(Math.sin(i * 0.47) * Math.cos(i * 0.19)));
            float pulse = playing && !reducedMotion
                    ? 0.78f + 0.22f * (float) Math.sin(phase + i * 0.31f) : 1f;
            float height = Math.min(maxHeight, minHeight + maxHeight * seed * pulse);
            bar.set(x, center - height / 2f, Math.min(getWidth(), x + barWidth), center + height / 2f);
            paint.setColor((i + 0.5f) / BAR_COUNT <= progress ? active : inactive);
            canvas.drawRoundRect(bar, barWidth / 2f, barWidth / 2f, paint);
        }
    }
}
