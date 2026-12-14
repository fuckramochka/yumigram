package org.telegram.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

import org.telegram.messenger.yumigram.style.UiStyleManager;
import org.telegram.ui.ActionBar.Theme;

/** Five marks reflect the configured profile. Closing the eyes pauses it. */
final class GhostPreview extends View {
    private final Theme.ResourcesProvider colors;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path body = new Path();
    private final ValueAnimator pulse = ValueAnimator.ofFloat(0f, 1f);
    private int mask = -1;
    private boolean active;
    private float phase = 1f;
    private final Runnable startPulse = () -> {
        if (mask < 0 || !isAttachedToWindow() || getWindowVisibility() != VISIBLE || !isShown()
                || UiStyleManager.isReducedMotionEnabled()) return;
        if (pulse.isRunning()) return;
        phase = 0;
        pulse.start();
    };

    GhostPreview(Context context, Theme.ResourcesProvider colors) {
        super(context);
        this.colors = colors;
        body.moveTo(-30, 25);
        body.lineTo(-30, -5);
        body.cubicTo(-30, -45, 30, -45, 30, -5);
        body.lineTo(30, 25);
        body.quadTo(30, 34, 22, 28);
        body.quadTo(15, 21, 8, 28);
        body.quadTo(0, 36, -8, 28);
        body.quadTo(-15, 21, -22, 28);
        body.quadTo(-30, 34, -30, 25);
        body.close();
        pulse.setDuration(430);
        pulse.addUpdateListener(a -> {
            phase = a.getAnimatedFraction();
            invalidate();
        });
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host,
                    android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(android.widget.Switch.class.getName());
                info.setCheckable(true);
                info.setChecked(active);
                info.setClickable(true);
            }
        });
    }

    boolean showProfile(int value, boolean running) {
        if (mask == value && active == running) return false;
        mask = value;
        active = running;
        schedulePulse();
        invalidate();
        return true;
    }

    private void schedulePulse() {
        pulse.cancel();
        removeCallbacks(startPulse);
        phase = 1;
        if (mask < 0 || !isAttachedToWindow() || getWindowVisibility() != VISIBLE || !isShown()
                || UiStyleManager.isReducedMotionEnabled()) return;
        post(startPulse);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        schedulePulse();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (isShown()) schedulePulse();
        else stopPulse();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE && isShown()) schedulePulse();
        else stopPulse();
    }

    private void stopPulse() {
        removeCallbacks(startPulse);
        if (pulse.isRunning()) pulse.cancel();
        phase = 1;
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(startPulse);
        if (pulse.isRunning()) pulse.cancel();
        phase = 1;
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        int accent = Theme.getColor(Theme.key_featuredStickers_addButton, colors);
        int muted = Theme.getColor(Theme.key_windowBackgroundWhiteGrayText4, colors);
        float unit = Math.min(getWidth() / 144f, getHeight() / 132f);
        float jump = (float) Math.sin(Math.PI * phase);
        canvas.save();
        canvas.translate(getWidth() / 2f, getHeight() / 2f);
        canvas.scale(unit, unit);
        paint.setColor(Theme.multAlpha(active ? accent : muted, .10f));
        canvas.drawCircle(-36, -6, 31 + jump * 3, paint);
        canvas.save();
        canvas.translate(-36, -6 - 7 * jump);
        canvas.scale(.66f, .66f);
        canvas.rotate(jump * (active ? 7 : -7));
        paint.setColor(active ? accent : muted);
        canvas.drawPath(body, paint);
        paint.setColor(Theme.getColor(Theme.key_featuredStickers_buttonText, colors));
        float h = active ? 6 - 4 * jump : 1.5f;
        canvas.drawRoundRect(-13, -4 - h, -6, -4 + h, 4, 4, paint);
        canvas.drawRoundRect(6, -4 - h, 13, -4 + h, 4, 4, paint);
        canvas.restore();
        drawDemoChat(canvas, accent, muted,
                active ? mask : 0);
        for (int i = 0; i < 5; i++) {
            float x = (i - 2) * 21;
            boolean selected = (mask & (1 << i)) != 0;
            paint.setColor(selected ? (active ? accent : muted) : Theme.multAlpha(muted, .22f));
            canvas.drawRoundRect(x - 8, 48, x + 8, 53, 2.5f, 2.5f, paint);
        }
        canvas.restore();
    }

    /** A tiny outgoing-message preview shows the visible effects of the selected profile. */
    private void drawDemoChat(Canvas canvas, int accent, int muted, int effectiveMask) {
        int foreground = Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, colors);
        canvas.save();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.multAlpha(accent, .14f));
        canvas.drawRoundRect(1, -22, 68, 5, 8, 8, paint);
        paint.setColor(Theme.multAlpha(foreground, .26f));
        canvas.drawRoundRect(8, -15, 49, -12, 1.5f, 1.5f, paint);
        canvas.drawRoundRect(8, -8, 39, -5, 1.5f, 1.5f, paint);

        // The story ring reflects whether viewing a story is reported.
        boolean storyHidden = (effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.STORY) != 0;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(storyHidden ? muted : accent);
        canvas.drawCircle(55, -31, 8, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Theme.multAlpha(foreground, .2f));
        canvas.drawCircle(55, -31, 5.2f, paint);
        if (storyHidden) {
            paint.setColor(muted);
            paint.setStrokeWidth(1.5f);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(51, -27, 59, -35, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        // A single check is what remains when read receipts are hidden.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(1.5f);
        paint.setColor((effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.READ) != 0
                ? muted : accent);
        drawCheck(canvas, 52, -6);
        if ((effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.READ) == 0)
            drawCheck(canvas, 57, -6);
        paint.setStyle(Paint.Style.FILL);

        // If typing is not hidden, show the peer-visible typing indicator.
        if ((effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.TYPING) == 0) {
            paint.setColor(Theme.multAlpha(muted, .14f));
            canvas.drawRoundRect(1, 11, 38, 29, 8, 8, paint);
            paint.setColor(muted);
            canvas.drawCircle(12, 20, 1.7f, paint);
            canvas.drawCircle(19, 20, 1.7f, paint);
            canvas.drawCircle(26, 20, 1.7f, paint);
        }

        // The status dot disappears when the profile hides online activity.
        paint.setColor((effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.ONLINE) != 0
                ? muted : accent);
        canvas.drawCircle(62, 12, 3, paint);

        // This small voice bubble becomes muted when listening receipts are hidden.
        boolean voiceHidden = (effectiveMask & org.telegram.messenger.yumigram.YumiGhostController.VOICE) != 0;
        paint.setColor(Theme.multAlpha(voiceHidden ? muted : accent, .16f));
        canvas.drawRoundRect(42, 21, 70, 42, 7, 7, paint);
        paint.setColor(voiceHidden ? muted : accent);
        float[] heights = {3f, 6f, 4f, 8f, 4f, 6f, 3f};
        for (int i = 0; i < heights.length; i++) {
            float x = 47 + i * 2.7f;
            float h = heights[i];
            canvas.drawRoundRect(x, 31 - h, x + 1.4f, 31 + h, .7f, .7f, paint);
        }
        if (voiceHidden) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            canvas.drawLine(61, 38, 66, 33, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        canvas.restore();
    }

    private void drawCheck(Canvas canvas, float x, float y) {
        canvas.drawLine(x - 2, y, x, y + 2, paint);
        canvas.drawLine(x, y + 2, x + 3, y - 2, paint);
    }
}
