package com.exteragram.messenger.badges;

import android.animation.ValueAnimator;
import android.os.Build;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.view.View;
import android.view.MotionEvent;
import android.view.ViewParent;
import java.lang.ref.WeakReference;
import androidx.recyclerview.widget.RecyclerView;


import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.tgnet.TLRPC;
import org.telegram.messenger.yumigram.style.UiStyleManager;

public final class UserBadgeSpan extends ReplacementSpan {
    private final int badge;
    private final YumiBadgeDrawable mark;
    private final WeakReference<View> host;
    private final Rect visibleBounds = new Rect();
    private ValueAnimator timeline;
    private boolean animationStarted;
    private boolean animationRetryScheduled;
    private int animationRetryCount;

    public static UserBadgeSpan forUser(View host, long userId) {
        int badge = UserBadges.badgeFor(userId);
        return badge == 0 ? null : new UserBadgeSpan(host, badge);
    }

    private static final int[] TITLES = {R.string.YumigramBadgeTitle, R.string.YumigramBadgeFrame,
            R.string.YumigramBadgeLayers, R.string.YumigramBadgePixel};
    private static final int[] DESCRIPTIONS = {0, R.string.YumigramBadgeFrameInfo,
            R.string.YumigramBadgeLayersInfo, R.string.YumigramBadgePixelInfo};
    private static final int[] MOTION = {R.string.YumiBadgeStill, R.string.YumiBadgeSoft, R.string.YumiBadgeFull};

    public void open(View host) {
        showInfo(host, badge);
    }

    public CharSequence accessibleTitle() {
        return LocaleController.getString(TITLES[badge]);
    }

    public static void showInfo(View host, int badge) {
        badge = Math.max(1, Math.min(3, badge));
        String name = LocaleController.getString(TITLES[badge]);
        YumiBadgeAnimator preview = new YumiBadgeAnimator(host.getContext(), badge);
        preview.setContentDescription(name);
        new AlertDialog.Builder(host.getContext()).setTitle(name)
                .setView(preview, 140)
                .setMessage(LocaleController.getString(DESCRIPTIONS[badge]))
                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                .show();
    }

    public static void showGallery(View host) {
        android.content.SharedPreferences prefs = host.getContext().getSharedPreferences("yumigram_config", 0);
        int selected = Math.max(0, Math.min(2, prefs.getInt("badgeMotion", 2)));
        String[] choices = new String[6];
        for (int i = 0; i < 3; i++) {
            choices[i] = LocaleController.getString(TITLES[i + 1]);
            choices[i + 3] = (i == selected ? "✓  " : "") + LocaleController.getString(MOTION[i]);
        }
        new AlertDialog.Builder(host.getContext()).setTitle(LocaleController.getString(TITLES[0]))
                .setItems(choices, (dialog, index) -> {
                    if (index < 3) showInfo(host, index + 1);
                    else {
                        int next = index - 3;
                        if (next != selected) {
                            prefs.edit().putInt("badgeMotion", next).apply();
                            org.telegram.messenger.yumigram.settings.YumiSettingsRegistry.recordNamedChange(
                                    R.string.YumigramBadgeTitle,
                                    LocaleController.getString(MOTION[selected]),
                                    LocaleController.getString(MOTION[next]));
                        }
                    }
                }).show();
    }

    public int width(Paint paint) {
        return height(paint);
    }

    public static final class Tap {
        private final RectF target = new RectF();
        private boolean tracking;
        private int badgeId;

        public void clear() {
            target.setEmpty();
        }

        public void draw(UserBadgeSpan badge, Canvas canvas, float x, float center, Paint paint) {
            badgeId = badge.badge;
            final float half = badge.height(paint) / 2f;
            target.set(x, center - half, x + badge.width(paint), center + half);
            badge.drawAt(canvas, x, center, paint);
        }

        public boolean handle(View host, MotionEvent event) {
            int action = event.getActionMasked();
            boolean hit = target.contains(event.getX(), event.getY());
            if (action == MotionEvent.ACTION_DOWN) tracking = hit;
            if (!tracking) return false;
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                tracking = false;
                if (action == MotionEvent.ACTION_UP && hit) showInfo(host, badgeId);
            }
            return true;
        }
    }

    private UserBadgeSpan(View host, int badge) {
        this.badge = Math.max(1, Math.min(3, badge));
        this.host = new WeakReference<>(host);
        mark = new YumiBadgeDrawable(this.badge);
    }

    public static CharSequence append(View host, CharSequence name, TLRPC.User user) {
        return append(host, name, user == null ? 0 : user.id, null, 0);
    }

    public static CharSequence append(View host, CharSequence name, long id, TextPaint paint, int width) {
        int badge = UserBadges.badgeFor(id);
        if (badge == 0 || TextUtils.isEmpty(name)) {
            return paint == null ? name : TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
        }
        UserBadgeSpan span = new UserBadgeSpan(host, badge);
        if (paint != null) {
            int remaining = width - span.getSize(paint, "", 0, 0, null);
            if (remaining <= 0) return TextUtils.ellipsize(name, paint, width, TextUtils.TruncateAt.END);
            name = TextUtils.ellipsize(name, paint, remaining, TextUtils.TruncateAt.END);
        }
        SpannableStringBuilder result = new SpannableStringBuilder(name);
        // U+FFFC gives ReplacementSpan one compact object slot without a text label.
        result.append('\uFFFC');
        result.setSpan(span, result.length() - 1, result.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, int width) {
        if (text instanceof Spanned) {
            Spanned spans = (Spanned) text;
            UserBadgeSpan[] badges = spans.getSpans(0, spans.length(), UserBadgeSpan.class);
            if (badges.length == 1 && spans.getSpanEnd(badges[0]) == spans.length()) {
                UserBadgeSpan badge = badges[0];
                int start = spans.getSpanStart(badge);
                int remaining = width - badge.getSize(paint, text, 0, 0, null);
                if (start >= 0 && remaining > 0 && android.text.Layout.getDesiredWidth(text, paint) > width) {
                    return new SpannableStringBuilder(TextUtils.ellipsize(
                            text.subSequence(0, start), paint, remaining, TextUtils.TruncateAt.END))
                            .append(text.subSequence(start, text.length()));
                }
            }
        }
        return TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END);
    }

    @Override
    public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt metrics) {
        return AndroidUtilities.dp(4) + width(paint);
    }

    public int height(Paint paint) {
        return Math.min(AndroidUtilities.dp(20), Math.max(AndroidUtilities.dp(16), Math.round(paint.getTextSize())));
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int from, int to, float x,
                     int top, int baseline, int bottom, Paint paint) {
        drawAt(canvas, x + AndroidUtilities.dp(4), baseline + (paint.ascent() + paint.descent()) / 2, paint);
    }

    public void drawAt(Canvas canvas, float left, float centerY, Paint paint) {
        startAnimationIfNeeded();
        int height = height(paint);
        canvas.save();
        canvas.translate(left, centerY - height / 2f);
        mark.setBounds(0, 0, height, height);
        mark.draw(canvas);
        canvas.restore();
    }

    private void startAnimationIfNeeded() {
        View target = host.get();
        if (animationStarted || target == null || !target.isAttachedToWindow() || !target.isShown()) return;
        int motion = Math.max(0, Math.min(2, target.getContext()
                .getSharedPreferences("yumigram_config", 0).getInt("badgeMotion", 2)));
        if (motion == 0 || UiStyleManager.isReducedMotionEnabled()
                || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            animationStarted = true;
            mark.frame(1000, 0);
            return;
        }
        if (!isVisible(target)) return;
        if (!isRecyclerIdle(target)) {
            if (!animationRetryScheduled && animationRetryCount < 3) {
                animationRetryScheduled = true;
                animationRetryCount++;
                target.postDelayed(() -> {
                    animationRetryScheduled = false;
                    startAnimationIfNeeded();
                }, 300);
            }
            return;
        }
        animationRetryCount = 0;
        animationStarted = true;
        timeline = ValueAnimator.ofInt(0, 1000);
        timeline.setDuration(1000);
        timeline.setInterpolator(new android.view.animation.LinearInterpolator());
        timeline.addUpdateListener(animator -> {
            View current = host.get();
            if (current == null || !current.isAttachedToWindow() || !current.isShown()
                    || !isVisibleAndIdle(current)) {
                animator.cancel();
                mark.frame(1000, 0);
                return;
            }
            if (motion == 0 || UiStyleManager.isReducedMotionEnabled()
                    || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
                animator.cancel();
                mark.frame(1000, 0);
                current.invalidate();
                return;
            }
            mark.frame((int) animator.getAnimatedValue(), motion / 2f);
            current.invalidate();
        });
        timeline.start();
    }

    private boolean isVisibleAndIdle(View target) {
        return isVisible(target) && isRecyclerIdle(target);
    }

    private boolean isVisible(View target) {
        visibleBounds.setEmpty();
        return target.getGlobalVisibleRect(visibleBounds);
    }

    private boolean isRecyclerIdle(View target) {
        for (ViewParent parent = target.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof RecyclerView recyclerView
                    && recyclerView.getScrollState() != RecyclerView.SCROLL_STATE_IDLE) return false;
        }
        return true;
    }
}
