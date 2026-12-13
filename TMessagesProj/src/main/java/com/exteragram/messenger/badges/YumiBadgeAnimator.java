package com.exteragram.messenger.badges;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.ImageView;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.yumigram.style.UiStyleManager;

final class YumiBadgeAnimator extends ImageView {
    private final ValueAnimator timeline = ValueAnimator.ofInt(0, 1000);
    private final YumiBadgeDrawable mark;
    private float strength;
    private int motion;

    YumiBadgeAnimator(Context context, int id) {
        super(context);
        mark = new YumiBadgeDrawable(id);
        setImageDrawable(mark);
        int inset = AndroidUtilities.dp(16);
        setPadding(inset, inset, inset, inset);
        timeline.setDuration(1000);
        timeline.setInterpolator(new LinearInterpolator());
        timeline.addUpdateListener(a -> {
            if (motion == 0 || UiStyleManager.isReducedMotionEnabled()
                    || Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()) {
                timeline.cancel();
                mark.frame(1000, 0);
                return;
            }
            strength = motion / 2f;
            mark.frame(Math.round(a.getAnimatedFraction() * 1000), strength);
        });
        setOnClickListener(v -> replay());
    }

    void replay() {
        timeline.cancel();
        motion = Math.max(0, Math.min(2,
                getContext().getSharedPreferences("yumigram_config", 0).getInt("badgeMotion", 2)));
        strength = motion / 2f;
        if (strength > 0 && isShown() && !UiStyleManager.isReducedMotionEnabled()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) timeline.start();
        else mark.frame(1000, 0);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        scheduleReplay();
    }
    private final Runnable start = this::replay;

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (!isShown()) stopAnimation();
        else if (isAttachedToWindow()) scheduleReplay();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility != View.VISIBLE) stopAnimation();
        else if (isAttachedToWindow()) scheduleReplay();
    }

    private void scheduleReplay() {
        removeCallbacks(start);
        post(start);
    }

    private void stopAnimation() {
        timeline.cancel();
        mark.frame(1000, 0);
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(start);
        timeline.cancel();
        super.onDetachedFromWindow();
    }
}
