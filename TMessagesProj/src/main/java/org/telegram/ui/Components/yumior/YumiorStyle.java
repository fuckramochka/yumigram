package org.telegram.ui.Components.yumior;

import android.content.res.ColorStateList;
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

    /** Foreground only: never tint text or replace a theme-bound backing. */
    public static Drawable outlineFeedback(int backingFill, int ink, float radiusDp) {
        int contrastOutline = YumiorTokens.ensure(ink, backingFill, 3);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, rounded(0x00000000, radiusDp));
        states.addState(new int[]{android.R.attr.state_pressed}, feedbackOutline(contrastOutline, radiusDp, 3));
        states.addState(new int[]{android.R.attr.state_focused}, feedbackOutline(contrastOutline, radiusDp, 2));
        states.addState(new int[0], rounded(0x00000000, radiusDp));
        return states;
    }

    private static Drawable feedbackOutline(int color, float radiusDp, float strokeDp) {
        GradientDrawable stroke = new GradientDrawable();
        stroke.setColor(0x00000000);
        stroke.setCornerRadius(dp(radiusDp));
        stroke.setStroke(Math.max(1, dp(strokeDp)), color);
        return stroke;
    }

    private static GradientDrawable choiceSurface(int fill, int outline, float strokeDp) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(fill);
        surface.setCornerRadius(dp(CHOICE_RADIUS_DP));
        if (strokeDp > 0f) surface.setStroke(Math.max(1, dp(strokeDp)), outline);
        return surface;
    }
}
