package com.exteragram.messenger.badges;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.view.View;
import android.view.MotionEvent;

import java.lang.ref.WeakReference;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.LocaleController;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.tgnet.TLRPC;

public final class UserBadgeSpan extends ReplacementSpan {
    private static final int[] ICONS = {
        R.drawable.yumigram_badge_1, R.drawable.yumigram_badge_2, R.drawable.yumigram_badge_3
    };
    private final Drawable art;
    private final WeakReference<View> view;
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bounds = new RectF();
    private long start = -1;
    private long nextShine;

    public static UserBadgeSpan forUser(View host, long userId) {
        int badge = UserBadges.badgeFor(userId);
        return badge == 0 ? null : new UserBadgeSpan(host, badge);
    }

    public static void showInfo(View host) {
        new AlertDialog.Builder(host.getContext())
                .setTitle(LocaleController.getString(R.string.YumigramBadgeTitle))
                .setMessage(LocaleController.getString(R.string.YumigramBadgeInfo))
                .setPositiveButton(LocaleController.getString(R.string.OK), null)
                .show();
    }

    public int width(Paint paint) {
        return Math.round((float) height(paint) * art.getIntrinsicWidth() / art.getIntrinsicHeight());
    }

    public static final class Tap {
        private final RectF target = new RectF();
        private boolean tracking;

        public void clear() {
            target.setEmpty();
        }

        public void draw(UserBadgeSpan badge, Canvas canvas, float x, float center, Paint paint) {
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
                if (action == MotionEvent.ACTION_UP && hit) showInfo(host);
            }
            return true;
        }
    }

    private UserBadgeSpan(View host, int badge) {
        art = host.getContext().getDrawable(ICONS[badge - 1]).mutate();
        view = new WeakReference<>(host);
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
        // Use a word object that stays together when a layout wraps its line.
        result.append('\u2060').append("Yumigram");
        result.setSpan(span, result.length() - 8, result.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }

    public static CharSequence ellipsize(CharSequence text, TextPaint paint, int width) {
        if (text instanceof Spanned) {
            Spanned spans = (Spanned) text;
            UserBadgeSpan[] badges = spans.getSpans(0, spans.length(), UserBadgeSpan.class);
            if (badges.length == 1 && spans.getSpanEnd(badges[0]) == spans.length()) {
                UserBadgeSpan badge = badges[0];
                int start = spans.getSpanStart(badge) - 1;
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
        return Math.min(AndroidUtilities.dp(20), Math.round(paint.getTextSize()));
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int from, int to, float x,
                     int top, int baseline, int bottom, Paint paint) {
        drawAt(canvas, x + AndroidUtilities.dp(4), baseline + (paint.ascent() + paint.descent()) / 2, paint);
    }

    public void drawAt(Canvas canvas, float left, float centerY, Paint paint) {
        int height = height(paint);
        int width = width(paint);
        View host = view.get();
        float progress = 1f;
        if (host != null && host.isShown() && host.isAttachedToWindow()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) {
            long now = SystemClock.uptimeMillis();
            if (start < 0) start = now;
            long elapsed = (now - start) % 3500L;
            progress = Math.min(1f, elapsed / 850f);
            if (progress < 1f) host.postInvalidateOnAnimation();
            else if (now >= nextShine) {
                nextShine = now + 3500L - elapsed;
                host.postInvalidateDelayed(nextShine - now);
            }
        }
        canvas.save();
        canvas.translate(left, centerY - height / 2f);
        art.setBounds(0, 0, width, height);
        art.draw(canvas);
        if (progress < 1f) {
            bounds.set(1, 1, width - 1, height - 1);
            float x = width * (progress * 1.6f - .3f);
            shine.setShader(new LinearGradient(x - height, height, x + height, 0,
                    new int[]{0x00FFFFFF, 0x59FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(bounds, height / 2f, height / 2f, shine);
        }
        canvas.restore();
    }
}
