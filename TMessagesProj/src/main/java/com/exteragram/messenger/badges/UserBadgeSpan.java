package com.exteragram.messenger.badges;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.view.View;

import java.lang.ref.WeakReference;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLRPC;

public final class UserBadgeSpan extends ReplacementSpan {
    private static final int[] ICONS = {
        R.drawable.yumigram_badge_1, R.drawable.yumigram_badge_2, R.drawable.yumigram_badge_3
    };
    private final Drawable art;
    private final WeakReference<View> view;
    private long start = -1;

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
        return AndroidUtilities.dp(4) + Math.round(height(paint) * art.getIntrinsicWidth() / art.getIntrinsicHeight());
    }

    private int height(Paint paint) {
        return Math.min(AndroidUtilities.dp(20), Math.round(paint.getTextSize()));
    }

    @Override
    public void draw(Canvas canvas, CharSequence text, int from, int to, float x,
                     int top, int baseline, int bottom, Paint paint) {
        int height = height(paint);
        int width = getSize(paint, text, from, to, null) - AndroidUtilities.dp(4);
        float left = x + AndroidUtilities.dp(4);
        float centerY = baseline + (paint.ascent() + paint.descent()) / 2;
        View host = view.get();
        float scale = 1f;
        if (host != null && host.isShown() && host.isAttachedToWindow()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) {
            long now = SystemClock.uptimeMillis();
            if (start < 0) start = now;
            float progress = (now - start) / 420f;
            if (progress < 1f) {
                scale = 1f - .12f * (1f - progress) * (float) Math.cos(progress * Math.PI * 2);
                host.postInvalidateOnAnimation();
            }
        }
        canvas.save();
        canvas.translate(left, centerY - height / 2f);
        canvas.scale(scale, scale, width / 2f, height / 2f);
        art.setBounds(0, 0, width, height);
        art.draw(canvas);
        canvas.restore();
    }
}
