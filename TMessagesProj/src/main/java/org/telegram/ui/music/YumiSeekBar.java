package org.telegram.ui.music;

import android.content.Context;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import androidx.core.graphics.ColorUtils;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import static org.telegram.messenger.AndroidUtilities.dp;

/**
 * Pixel-perfect Apple Music pill scrubber:
 * - Expands smoothly from 7dp to 14dp on press (matching YumiMusic.html .track)
 * - Brightens from luminous translucent white (#ffffffa8) to crisp pure white (#ffffff) with soft drag glow
 * - Displays streaming buffer bar + animated buffering shimmer wave
 * - Vertical fine-scrubbing precision (pull vertically away for 0.5x / 0.25x speed)
 */
final class YumiSeekBar extends View {
    interface Listener {
        void onStartScrub();
        void onScrub(float progress, float precisionScale);
        void onFinishScrub(float progress);
        default void onFinishLocalMark(long millis, float fraction) { onFinishScrub(fraction); }
        default void onCancelScrub() {}
        default boolean canSeek() { return true; }
        default boolean canSeekLocalMark(long millis) { return false; }
        default boolean onAccessibilityLocalMark(long millis) { return false; }
        default boolean onAccessibilitySeek(float progress) {
            onStartScrub();
            onFinishScrub(progress);
            return true;
        }
    }

    private static final int[] LOCAL_MARK_ACTIONS = {
        R.id.acc_action_local_audio_mark_1,
        R.id.acc_action_local_audio_mark_2,
        R.id.acc_action_local_audio_mark_3,
        R.id.acc_action_local_audio_mark_4,
        R.id.acc_action_local_audio_mark_5,
        R.id.acc_action_local_audio_mark_6,
        R.id.acc_action_local_audio_mark_7,
        R.id.acc_action_local_audio_mark_8
    };

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bufferPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shimmerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix shimmerMatrix = new Matrix();
    private final RectF rect = new RectF();
    private LinearGradient shimmerGrad;

    private Listener listener;
    private float progress;
    private float[] localMarks = new float[0];
    private int targetMark;
    private long[] localMarkTimes = new long[0];
    private long[] advertisedLocalMarkTimes;
    private boolean tapOnMark;
    private float downX;
    private final Paint markPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    void setLocalMarks(float[] fractions, long[] millis) {
        localMarks = fractions;
        localMarkTimes = millis;
        advertisedLocalMarkTimes = null;
        tapOnMark = false;
        invalidate();
    }

    private float markX(float fraction, int width) {
        return Math.max(dp(2), Math.min(width - dp(2), fraction * width));
    }

    private int nearestMark(float x, int width) {
        int chosen = -1;
        float distance = dp(8);
        for (int i = 0; i < localMarks.length; i++) {
            float dx = Math.abs(x - markX(localMarks[i], width));
            if (dx <= distance) {
                distance = dx;
                chosen = i;
            }
        }
        return chosen;
    }
    private float bufferedProgress;
    private float expandFraction;
    private final SeekBarInput input = new SeekBarInput();
    private boolean buffering;
    private float lastTouchX;
    private float startTouchY;
    private float startProgress;
    private float lastPrecision = 1f;
    private final int ink;
    private final boolean dark;

    YumiSeekBar(Context context, int ink, boolean dark) {
        super(context);
        this.ink = ink;
        this.dark = dark;
        trackPaint.setColor(ColorUtils.setAlphaComponent(ink, dark ? 56 : 38));
        bufferPaint.setColor(ColorUtils.setAlphaComponent(ink, dark ? 92 : 68));
        glowPaint.setColor(ColorUtils.setAlphaComponent(ink, dark ? 44 : 26));
        setClickable(true);
        setFocusable(true);
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    void setProgress(float value) {
        float clamped = SeekBarInput.target(value);
        if (Float.isNaN(clamped)) return;
        if (Math.abs(progress - clamped) < 0.0002f) return;
        progress = clamped;
        invalidate();
    }

    void setBufferedProgress(float value) {
        float clamped = SeekBarInput.target(value);
        if (Float.isNaN(clamped)) return;
        if (Math.abs(bufferedProgress - clamped) < 0.003f) return;
        bufferedProgress = clamped;
        invalidate();
    }

    void setBuffering(boolean isBuffering) {
        if (buffering == isBuffering) return;
        buffering = isBuffering;
        invalidate();
    }

    float getProgress() {
        return progress;
    }

    boolean isDragging() {
        return input.pointer() != SeekBarInput.NO_POINTER;
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0) {
            int c0 = ColorUtils.setAlphaComponent(ink, 0);
            int c1 = ColorUtils.setAlphaComponent(ink, dark ? 95 : 70);
            shimmerGrad = new LinearGradient(0, 0, w * 0.42f, 0,
                    new int[]{c0, c1, c0}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
            shimmerPaint.setShader(shimmerGrad);
        }
    }

    void cancelScrub() {
        if (!isDragging()) return;
        input.cancel();
        progress = startProgress;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        if (listener != null) listener.onCancelScrub();
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        int w = getWidth();
        if (w <= 0) {
            cancelScrub();
            return false;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (listener == null || !listener.canSeek()) return false;
                cancelScrub();
                int downIndex = event.getActionIndex();
                input.begin(event.getPointerId(downIndex));
                startProgress = progress;
                lastTouchX = event.getX(downIndex);
                startTouchY = event.getY(downIndex);
                downX = lastTouchX;
                targetMark = nearestMark(downX, w);
                tapOnMark = targetMark >= 0;
                lastPrecision = 1f;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                progress = Math.max(0f, Math.min(1f, lastTouchX / w));
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                if (listener != null) {
                    listener.onStartScrub();
                    listener.onScrub(progress, 1f);
                }
                invalidate();
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                return isDragging();
            case MotionEvent.ACTION_POINTER_UP:
                if (!isDragging()) return false;
                if (input.isOwner(event.getPointerId(event.getActionIndex()))) cancelScrub();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!isDragging()) return false;
                int pointerIndex = event.findPointerIndex(input.pointer());
                if (pointerIndex < 0) {
                    cancelScrub();
                    return true;
                }
                float dy = Math.abs(event.getY(pointerIndex) - startTouchY);
                if (dy > dp(8) || Math.abs(event.getX(pointerIndex) - downX) > dp(8)) tapOnMark = false;
                float precision = dy > dp(90) ? 0.25f : (dy > dp(45) ? 0.5f : 1f);
                if (precision != lastPrecision) {
                    lastPrecision = precision;
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                }
                if (precision == 1f) {
                    progress = Math.max(0f, Math.min(1f, event.getX(pointerIndex) / w));
                } else {
                    float dx = event.getX(pointerIndex) - lastTouchX;
                    progress = Math.max(0f, Math.min(1f, progress + (dx / w) * precision));
                }
                lastTouchX = event.getX(pointerIndex);
                if (listener != null) listener.onScrub(progress, precision);
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (!isDragging()) return false;
                cancelScrub();
                return true;
            case MotionEvent.ACTION_UP:
                if (!isDragging()) return false;
                if (!input.isOwner(event.getPointerId(event.getActionIndex()))) {
                    cancelScrub();
                    return true;
                }
                input.cancel();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                boolean onMark = tapOnMark && targetMark >= 0 && targetMark < localMarks.length
                        && Math.abs(event.getX() - downX) <= dp(8) && Math.abs(event.getY() - startTouchY) <= dp(8);
                if (onMark) progress = localMarks[targetMark];
                tapOnMark = false;
                if (listener != null) {
                    if (onMark) listener.onFinishLocalMark(localMarkTimes[targetMark], progress);
                    else listener.onFinishScrub(progress);
                }
                performClick();
                invalidate();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float targetExpand = isDragging() ? 1f : 0f;
        boolean needsNextFrame = false;
        if (Math.abs(expandFraction - targetExpand) > 0.008f) {
            expandFraction += (targetExpand - expandFraction) * 0.26f;
            needsNextFrame = true;
        } else {
            expandFraction = targetExpand;
        }

        float barHeight = dp(7) + dp(7) * expandFraction;
        float top = (h - barHeight) * 0.5f;
        float radius = barHeight * 0.5f;

        // Track background
        rect.set(0, top, w, top + barHeight);
        canvas.drawRoundRect(rect, radius, radius, trackPaint);

        // Buffered track
        if (bufferedProgress > progress && bufferedProgress > 0.01f) {
            float bufW = Math.max(barHeight, w * bufferedProgress);
            rect.set(0, top, bufW, top + barHeight);
            canvas.drawRoundRect(rect, radius, radius, bufferPaint);
        }

        // Subtle buffering shimmer wave
        if (buffering && shimmerGrad != null) {
            float cycle = (SystemClock.uptimeMillis() % 1300L) / 1300f;
            float tx = -w * 0.45f + cycle * (w * 1.9f);
            shimmerMatrix.setTranslate(tx, 0f);
            shimmerGrad.setLocalMatrix(shimmerMatrix);
            rect.set(0, top, w, top + barHeight);
            canvas.drawRoundRect(rect, radius, radius, shimmerPaint);
            needsNextFrame = true;
        }

        // Soft drag glow halo + filled progress pill (#ffffffa8 idle -> #ffffffff dragging)
        float fillW = w * progress;
        if (fillW > 0.5f) {
            float clampedFill = Math.max(barHeight * 0.65f, fillW);
            if (expandFraction > 0.05f) {
                float pad = dp(3) * expandFraction;
                glowPaint.setAlpha((int) ((dark ? 52 : 30) * expandFraction));
                rect.set(0, top - pad, clampedFill + pad * 0.5f, top + barHeight + pad);
                canvas.drawRoundRect(rect, (barHeight + pad * 2) * 0.5f, (barHeight + pad * 2) * 0.5f, glowPaint);
            }
            int idleAlpha = dark ? 172 : 196;
            progressPaint.setColor(ColorUtils.setAlphaComponent(ink, (int) (idleAlpha + (255 - idleAlpha) * expandFraction)));
            rect.set(0, top, clampedFill, top + barHeight);
            canvas.drawRoundRect(rect, radius, radius, progressPaint);
        }

        for (float mark : localMarks) {
            markPaint.setColor(dark ? 0xFF161622 : 0xFFF9F8FF);
            canvas.drawCircle(markX(mark, w), h * .5f, dp(4), markPaint);
            markPaint.setColor(ink);
            canvas.drawCircle(markX(mark, w), h * .5f, dp(2), markPaint);
        }
        if (needsNextFrame && isAttachedToWindow() && getVisibility() == VISIBLE) {
            postInvalidateOnAnimation();
        }
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        if (listener == null || !listener.canSeek() || !isEnabled()) return;
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0f, 1f, progress));
        if (Build.VERSION.SDK_INT >= 24) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS);
        }
        advertisedLocalMarkTimes = null;
        if (!isDragging()) {
            advertisedLocalMarkTimes = localMarkTimes;
            for (int i = 0; i < Math.min(localMarkTimes.length, LOCAL_MARK_ACTIONS.length); i++) {
                long millis = localMarkTimes[i];
                if (!listener.canSeekLocalMark(millis)) continue;
                String stamp = org.telegram.messenger.AndroidUtilities.formatDuration(
                        (int) Math.min(Integer.MAX_VALUE, millis / 1000L), false);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(LOCAL_MARK_ACTIONS[i],
                        LocaleController.formatString(R.string.AccSeekLocalAudioMark, stamp)));
            }
        }
        if (progress < 1f) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
        if (progress > 0f) info.addAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD);
        info.setScrollable(true);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        // The existing media timeline begins at the physical left in both layouts.
        // Match the drawn track and touch position, not the surrounding text direction.
        if (event.hasNoModifiers()
                && (keyCode == KeyEvent.KEYCODE_DPAD_LEFT || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT)
                && seekDirectly(false, keyCode == KeyEvent.KEYCODE_DPAD_RIGHT, null)) {
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override public boolean performAccessibilityAction(int action, Bundle arguments) {
        for (int i = 0; i < LOCAL_MARK_ACTIONS.length; i++) {
            if (action == LOCAL_MARK_ACTIONS[i]) {
                return isEnabled() && !isDragging() && listener != null
                        && advertisedLocalMarkTimes == localMarkTimes && i < localMarkTimes.length
                        && listener.canSeekLocalMark(localMarkTimes[i])
                        && listener.onAccessibilityLocalMark(localMarkTimes[i]);
            }
        }
        boolean set = Build.VERSION.SDK_INT >= 24
                && action == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.getId();
        boolean forward = action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD;
        if (!set && !forward && action != AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            return super.performAccessibilityAction(action, arguments);
        }
        return seekDirectly(set, forward, arguments);
    }

    private boolean seekDirectly(boolean set, boolean forward, Bundle arguments) {
        if (!isEnabled() || listener == null || !listener.canSeek() || isDragging()) return false;
        float requested = set
                ? SeekBarInput.target(arguments == null ? Float.NaN
                        : arguments.getFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, Float.NaN))
                : SeekBarInput.step(progress, forward);
        if (Float.isNaN(requested) || (!set && requested == progress)) return false;
        if (!listener.onAccessibilitySeek(requested)) return false;
        setProgress(requested);
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        advertisedLocalMarkTimes = null;
        cancelScrub();
        super.onDetachedFromWindow();
    }
}
