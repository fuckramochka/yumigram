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
import android.graphics.drawable.StateListDrawable;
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

    // One local control radius for selectable tiles and their focus/press feedback.
    public static final int CHOICE_RADIUS_DP = 14;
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

    /**
     * Flat selection tile. The chosen state has a quiet solid fill and a border;
     * a real check mark belongs to its option content. Keyboard focus is an
     * independently visible outline even when motion is reduced.
     */
    public static Drawable choiceBackground(int fill, int ink, int outline, boolean checked) {
        return controlBackground(fill, ink, outline, checked ? 1.5f : 0f);
    }

    /** Persistent input boundary, not a pretend checked/selected state. */
    public static Drawable outlinedControlBackground(int fill, int ink, int outline) {
        return controlBackground(fill, ink, outline, 1f);
    }

    private static Drawable controlBackground(int fill, int ink, int outline, float restingStroke) {
        // The fill and text remain identical across states. An ink-tinted
        // ripple can lower exactly 4.5:1 text or 3:1 markers below target on
        // custom themes; an outline changes neither, and works with reduced motion.
        int focusedOutline = YumiorTokens.ensure(ink, fill, 3);
        int restingOutline = YumiorTokens.ensure(outline, fill, 3);
        StateListDrawable base = new StateListDrawable();
        base.addState(new int[]{android.R.attr.state_pressed},
                choiceSurface(fill, focusedOutline, 3f));
        base.addState(new int[]{android.R.attr.state_focused},
                choiceSurface(fill, focusedOutline, 2f));
        base.addState(new int[0], choiceSurface(fill, restingOutline, restingStroke));
        return base;
    }

    private static GradientDrawable choiceSurface(int fill, int outline, float strokeDp) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(fill);
        surface.setCornerRadius(dp(CHOICE_RADIUS_DP));
        if (strokeDp > 0f) surface.setStroke(Math.max(1, dp(strokeDp)), outline);
        return surface;
    }

    public static Drawable seam(YumiorTokens tokens, int mode, boolean rtl) {
        // A narrow semantic accent edge, decorative only; no extra strokes or layers.
        int edge = tokens.seam;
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
                behind.offset(0, Math.min(dp(1), bounds.height() * .025f));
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
