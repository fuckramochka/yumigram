package org.telegram.ui.Components.yumior;

import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;
import android.widget.TextView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.yumigram.style.UiStyleManager;

/** Reusable primitives, only called by explicit settings surfaces. */
public final class YumiorStyle {
    private YumiorStyle() {}
    public static int dp(float dp) { return AndroidUtilities.dp(dp); }

    /** Let Android scale sp with accessibility settings; never force one-line text. */
    public static void text(TextView view, float sp, int color, boolean strong) {
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        view.setTypeface(strong ? Typeface.create("sans-serif-medium", Typeface.NORMAL) : Typeface.DEFAULT);
    }

    public static boolean motionAllowed() {
        return SharedConfig.animationsEnabled() && !UiStyleManager.isReducedMotionEnabled();
    }

    /** Telegram manually mirrors locale layouts; framework RTL is disabled in the manifest. */
    public static boolean isRtl(View view) {
        return LocaleController.isRTL || view.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    /** Width supplied in physical pixels; minimum column width in dp. Keep at least one. */
    public static int responsiveColumns(int availablePx, float minColumnDp, int maxColumns) {
        return Math.max(1, Math.min(Math.max(1, maxColumns), Math.max(0, availablePx) / Math.max(1, dp(minColumnDp))));
    }

    public static Drawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    public static Drawable pill(int color) { return rounded(color, YumiorTokens.PILL_RADIUS_DP); }

    public static Drawable ripple(int fill, int ink, float radiusDp) {
        return new RippleDrawable(ColorStateList.valueOf((ink & 0x00ffffff) | 0x26000000),
                rounded(fill, radiusDp), rounded(0xffffffff, radiusDp));
    }

    public static Drawable seam(YumiorTokens tokens, int mode, boolean rtl) {
        // A narrow semantic accent edge, decorative only; no extra strokes or layers.
        int edge = YumiorTokens.mix(tokens.surface, tokens.accent, .32);
        return new ShapeDrawable(tokens.hero, edge, mode, rtl, false);
    }

    public static Drawable drop(int fill) { return new ShapeDrawable(fill, 0, YumiorGeometry.HUB, false, true); }

    /**
     * Bounds rebuild only; draw is allocation-free and never schedules frames.
     * The caller paints the settings body beneath the transparent lower seam.
     */
    private static final class ShapeDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path(), behind = new Path();
        private final RectF bounds = new RectF();
        private final int fill, seam, mode;
        private final boolean rtl, drop;
        private int alpha = 255;

        ShapeDrawable(int fill, int seam, int mode, boolean rtl, boolean drop) {
            this.fill=fill; this.seam=seam; this.mode=mode; this.rtl=rtl; this.drop=drop;
        }
        @Override protected void onBoundsChange(Rect b) {
            super.onBoundsChange(b);
            bounds.set(b);
            if (drop) YumiorGeometry.dropPath(path, bounds);
            else {
                YumiorGeometry.heroPath(path, bounds, mode, rtl);
                YumiorGeometry.heroPath(behind, bounds, mode, rtl);
                behind.offset(0, Math.min(dp(4), bounds.height() * .05f));
            }
        }
        @Override public void draw(Canvas canvas) {
            final int save = canvas.save();
            canvas.clipRect(getBounds());
            if (!drop) {
                paint.setColor(seam);
                paint.setAlpha(alpha * (seam >>> 24) / 255);
                canvas.drawPath(behind, paint);
            }
            paint.setColor(fill);
            paint.setAlpha(alpha * (fill >>> 24) / 255);
            canvas.drawPath(path, paint);
            canvas.restoreToCount(save);
        }
        @Override public void setAlpha(int value) {
            alpha = Math.max(0, Math.min(255, value));
            invalidateSelf();
        }
        @Override public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
